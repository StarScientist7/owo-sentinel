package com.owo.sentinel

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.graphics.ImageFormat
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ImageReader
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.UserHandle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import java.io.ByteArrayOutputStream
import java.io.File

/** Find-my-phone: ring, lock with a message, thief photo. Started by SMS commands (see SmsReceiver). */
object Find {
    private const val TAG = "OwoSentinel"
    private const val CH_RING = "ring"
    private const val CH_LOST = "lost"
    private const val N_RING = 41
    private const val N_LOST = 42

    @Volatile var stopRing = false

    fun admin(c: Context) = ComponentName(c, Admin::class.java)
    fun adminOn(c: Context) = c.getSystemService(DevicePolicyManager::class.java).isAdminActive(admin(c))

    private fun channels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_RING, "Ringing", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        nm.createNotificationChannel(NotificationChannel(CH_LOST, "Lost-phone message", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
    }

    // ---------------------------------------------------------------- ring (loud, even on silent)
    /** blocks the calling (job) thread until stopped: phone unlocked, Stop tapped, OWO FOUND, or the time is up */
    fun ring(c: Context, maxMs: Long = 2 * 60_000L) {
        stopRing = false
        channels(c)
        val am = c.getSystemService(AudioManager::class.java)
        val oldVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        var mp: MediaPlayer? = null
        var tone: ToneGenerator? = null
        try {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mp = MediaPlayer().apply { setAudioAttributes(attrs); setDataSource(c, uri); isLooping = true; prepare(); start() }
        } catch (e: Exception) {
            Log.w(TAG, "ring tone failed ($e), using beeps"); mp = null      // e.g. right after a restart, before unlock
            tone = ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME)
        }
        val vib = c.getSystemService(Vibrator::class.java)
        vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 400), 0), attrs)
        val unlocked = object : BroadcastReceiver() { override fun onReceive(x: Context, i: Intent) { stopRing = true } }
        c.registerReceiver(unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED)
        val stop = PendingIntent.getBroadcast(c, 1, Intent(c, StopReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(NotificationManager::class.java).notify(N_RING, Notification.Builder(c, CH_RING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("OWO Sentinel is ringing")
            .setContentText("Someone asked this phone to ring so it can be found.").setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_ALARM)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build()).build())
        val end = System.currentTimeMillis() + maxMs
        try {
            while (!stopRing && System.currentTimeMillis() < end) {
                tone?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 900)
                Thread.sleep(if (tone != null) 1000 else 250)
            }
        } finally {
            try { mp?.stop(); mp?.release() } catch (e: Exception) { }
            tone?.release(); vib?.cancel()
            try { c.unregisterReceiver(unlocked) } catch (e: Exception) { }
            am.setStreamVolume(AudioManager.STREAM_ALARM, oldVol, 0)
            c.getSystemService(NotificationManager::class.java).cancel(N_RING)
        }
    }

    // ---------------------------------------------------------------- lock + message on the lock screen
    fun lock(c: Context, msg: String?) {
        val p = Store.p(c)
        val text = msg?.trim()?.take(160)?.ifEmpty { null } ?: "This phone is lost."
        p.edit().putString("lockMsg", text).putLong("lockedAt", System.currentTimeMillis()).commit()
        if (adminOn(c)) try { c.getSystemService(DevicePolicyManager::class.java).lockNow() } catch (e: Exception) { Log.w(TAG, "lockNow: $e") }
        showLost(c)
    }

    /** the lost note stays on the lock screen; it comes back after a restart until OWO FOUND / "I found it" */
    fun showLost(c: Context) {
        val p = Store.p(c)
        val msg = p.getString("lockMsg", null) ?: return
        channels(c)
        val who = p.getString("trusted", "")
        val body = msg + if (!who.isNullOrBlank()) "\nPlease call the owner: $who" else ""
        c.getSystemService(NotificationManager::class.java).notify(N_LOST, Notification.Builder(c, CH_LOST)
            .setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("This phone is lost")
            .setContentText(body).setStyle(Notification.BigTextStyle().bigText(body))
            .setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC).build())
    }

    /** owner has it back: stop ringing, drop the lost note and lost mode */
    fun found(c: Context) {
        stopRing = true
        Store.p(c).edit().remove("lockMsg").remove("lockedAt").putLong("lostUntil", 0).commit()
        c.getSystemService(NotificationManager::class.java).cancel(N_LOST)
    }

    fun locked(c: Context) = Store.p(c).getString("lockMsg", null) != null

    // ---------------------------------------------------------------- remote erase (off by default)
    fun eraseReady(c: Context) = adminOn(c) &&
        c.getSystemService(DevicePolicyManager::class.java).hasGrantedPolicy(admin(c), android.app.admin.DeviceAdminInfo.USES_POLICY_WIPE_DATA)

    /** step 1 (OWO ERASE <PIN>) arms it for 10 minutes; step 2 (OWO ERASE <PIN> CONFIRM) erases. Returns what to reply. */
    fun erase(c: Context, confirm: Boolean): String {
        val p = Store.p(c)
        if (!p.getBoolean("eraseOn", false)) return "OWO SENTINEL: remote erase is switched off on this phone. Nothing was erased."
        if (!eraseReady(c)) return "OWO SENTINEL: remote erase isn't allowed in the phone's settings. Nothing was erased."
        val now = System.currentTimeMillis()
        if (!confirm || now - p.getLong("eraseAsked", 0) > 10 * 60_000L) {
            p.edit().putLong("eraseAsked", now).commit()
            return "OWO SENTINEL: to ERASE EVERYTHING on this phone, reply within 10 minutes: OWO ERASE <PIN> CONFIRM. This can't be undone, and Sentinel is erased too."
        }
        p.edit().remove("eraseAsked").commit()
        return "ERASE"
    }

    fun wipeNow(c: Context) {
        if (BuildConfig.DEBUG) { Log.w(TAG, "erase: the test copy never erases (would erase now)"); Store.p(c).edit().putString("lastEvent", "erase (test copy: skipped) ${Guard.stamp()}").commit(); return }
        val dpm = c.getSystemService(DevicePolicyManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 34) dpm.wipeDevice(0) else @Suppress("DEPRECATION") dpm.wipeData(0)
    }

    // ---------------------------------------------------------------- thief photos
    fun photoDir(c: Context) = File(c.filesDir, "thief").apply { mkdirs() }
    fun photos(c: Context) = (photoDir(c).listFiles { f -> f.name.endsWith(".jpg") } ?: emptyArray()).sortedByDescending { it.name }

    fun thiefReady(c: Context) = adminOn(c) && Settings.canDrawOverlays(c) &&
        c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun savePhoto(c: Context, jpg: ByteArray): File {
        val f = File(photoDir(c), "${Guard.stamp().replace(" ", "_").replace(":", "")}-${System.currentTimeMillis() % 1000}.jpg")
        f.writeBytes(jpg)
        photos(c).drop(20).forEach { it.delete() }                  // keep the newest 20
        Store.p(c).edit().putInt("photoCount", Store.p(c).getInt("photoCount", 0) + 1).commit()
        return f
    }
}

/** "Stop" on the ringing notification */
class StopReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Find.stopRing = true }
}

/** device admin: lock the screen now (OWO LOCK), and hear about wrong unlock codes (thief photo) */
class Admin : DeviceAdminReceiver() {
    override fun onPasswordFailed(c: Context, i: Intent, user: UserHandle) {
        val p = Store.p(c)
        if (!p.getBoolean("thiefPhoto", false) || !Find.thiefReady(c)) return
        val n = c.getSystemService(DevicePolicyManager::class.java).currentFailedPasswordAttempts
        val now = System.currentTimeMillis()
        if (n < 2 || now - p.getLong("lastSnap", 0) < 30_000) return      // second wrong try on; one photo per 30 s
        p.edit().putLong("lastSnap", now).commit()
        c.startActivity(Intent(c, SnapActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
    }
}

/** invisible, over the lock screen: one front-camera photo, then gone. Each try is fully separate. */
class SnapActivity : Activity() {
    private val th = HandlerThread("snap").apply { start() }
    private val h = Handler(th.looper)
    @Volatile private var done = false
    @Volatile private var gen = 0                     // callbacks from an old try are ignored
    private var parts: Try? = null

    private class Try(val cam: CameraDevice? = null, val reader: ImageReader, val st: SurfaceTexture, val prev: Surface) {
        var c: CameraDevice? = cam
        fun close() {
            try { c?.close() } catch (e: Exception) { }
            try { reader.close() } catch (e: Exception) { }
            try { prev.release(); st.release() } catch (e: Exception) { }
        }
    }

    private fun note(msg: String) {                   // the phone hides app log lines, so keep our own short log
        Log.i("OwoSentinel", "snap: $msg")
        try {
            val f = java.io.File(filesDir, "snap.log")
            if (f.length() > 20_000) f.delete()
            f.appendText("${Guard.stamp()} $msg\n")
        } catch (e: Exception) { }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) { note("no camera permission"); finish(); return }
        note("start")
        h.post { attempt(1) }
        h.postDelayed({ note("gave up (time)"); finishUp() }, 25_000)   // never hang over the lock screen
    }

    override fun onPause() { note("paused"); super.onPause() }

    /** the camera may be busy (TECNO's own intruder photo grabs it at the same moment): wait and try again */
    private fun failed(g: Int, n: Int, why: String) {
        if (g != gen || done) return
        note("try $n failed: $why")
        parts?.close(); parts = null
        if (n < 5) h.postDelayed({ attempt(n + 1) }, 2500) else finishUp()
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun attempt(n: Int) {
        if (done) return
        val g = ++gen
        try {
            val cm = getSystemService(CameraManager::class.java)
            val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT }
                ?: run { note("no front camera"); return finishUp() }
            val ch = cm.getCameraCharacteristics(id)
            val sizes = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!.getOutputSizes(ImageFormat.JPEG)
            val size = sizes.filter { it.width >= 640 }.minByOrNull { it.width * it.height } ?: sizes.first()
            val turn = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            val st = SurfaceTexture(false).apply { setDefaultBufferSize(320, 240) }
            val t = Try(reader = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 2), st = st, prev = Surface(st))
            parts = t
            t.reader.setOnImageAvailableListener({ rr ->
                if (g != gen || done) return@setOnImageAvailableListener
                try {
                    val img = rr.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val buf = img.planes[0].buffer; val bytes = ByteArray(buf.remaining()); buf.get(bytes); img.close()
                    val f = Find.savePhoto(this, shrink(bytes, turn))
                    note("saved ${f.name} (try $n)")
                    Jobs.runNow(this, "photo", f.name)
                } catch (e: Exception) { note("save failed: $e") }
                finishUp()
            }, h)
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(c: CameraDevice) {
                    t.c = c
                    if (g != gen || done) { t.close(); return }
                    try {
                        c.createCaptureSession(listOf(t.prev, t.reader.surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(s: CameraCaptureSession) {
                                if (g != gen || done) return
                                try {
                                    s.setRepeatingRequest(c.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(t.prev) }.build(), null, h)
                                    h.postDelayed({                       // let the exposure settle first
                                        if (g == gen && !done) try {
                                            s.capture(c.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply { addTarget(t.reader.surface) }.build(), null, h)
                                        } catch (e: Exception) { failed(g, n, "capture: $e") }
                                    }, 1200)
                                } catch (e: Exception) { failed(g, n, "preview: $e") }
                            }
                            override fun onConfigureFailed(s: CameraCaptureSession) = failed(g, n, "configure failed")
                        }, h)
                    } catch (e: Exception) { failed(g, n, "session: $e") }
                }
                override fun onDisconnected(c: CameraDevice) { t.c = c; failed(g, n, "disconnected (camera taken by another app)") }
                override fun onError(c: CameraDevice, e: Int) { t.c = c; failed(g, n, "camera error $e") }
            }, h)
        } catch (e: Exception) { failed(g, n, "open: $e") }
    }

    /** upright, about 640 px, small enough to send */
    private fun shrink(jpg: ByteArray, turn: Int): ByteArray = try {
        val bm = BitmapFactory.decodeByteArray(jpg, 0, jpg.size)
        val s = 640f / maxOf(bm.width, bm.height)
        val m = Matrix().apply { postScale(s, s); postRotate(turn.toFloat()); postScale(-1f, 1f) }   // front camera: mirror like a selfie
        val out = Bitmap.createBitmap(bm, 0, 0, bm.width, bm.height, m, true)
        ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 75, it) }.toByteArray()
    } catch (e: Exception) { jpg }

    private fun finishUp() {
        if (done) return; done = true; gen++
        h.post { parts?.close(); parts = null; th.quitSafely() }
        runOnUiThread { finish() }
    }
}
