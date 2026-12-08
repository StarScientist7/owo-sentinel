package com.owo.sentinel

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Settings live in device-protected storage so the guard also works right after a restart, before unlock. */
object Store {
    @Suppress("DEPRECATION")
    fun p(c: Context): SharedPreferences =
        c.createDeviceProtectedStorageContext().getSharedPreferences("sentinel", Context.MODE_MULTI_PROCESS)
}

/** Locate PIN: kept only as a salted SHA-256; 5 wrong tries lock it for 15 min, doubling each further miss (max 24 h). */
object Pin {
    private const val FREE_TRIES = 5
    private const val LOCK_MS = 15 * 60_000L
    private const val MAX_LOCK_MS = 24 * 3600_000L

    private fun hash(salt: String, pin: String): ByteArray =
        java.security.MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray())

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    fun set(c: Context, pin: String) {
        val salt = hex(ByteArray(16).also { SecureRandom().nextBytes(it) })
        Store.p(c).edit().putString("pinSalt", salt).putString("pinHash", hex(hash(salt, pin)))
            .remove("pin").putInt("pinFails", 0).putLong("pinLockUntil", 0).commit()
    }

    /** older versions kept the PIN as plain text: hash it the first time it is needed */
    private fun migrate(c: Context) {
        val old = Store.p(c).getString("pin", "") ?: ""
        if (old.isNotEmpty()) set(c, old)
    }

    fun isSet(c: Context): Boolean { migrate(c); return !Store.p(c).getString("pinHash", "").isNullOrEmpty() }

    /** true only for the right PIN while not locked; every wrong try counts, even during a lock */
    fun check(c: Context, attempt: String): Boolean {
        migrate(c)
        val p = Store.p(c)
        val salt = p.getString("pinSalt", "") ?: ""
        val want = p.getString("pinHash", "") ?: ""
        if (salt.isEmpty() || want.isEmpty()) return false
        val now = System.currentTimeMillis()
        val locked = now < p.getLong("pinLockUntil", 0)
        val right = java.security.MessageDigest.isEqual(hex(hash(salt, attempt)).toByteArray(), want.toByteArray())
        if (right && !locked) { p.edit().putInt("pinFails", 0).putLong("pinLockUntil", 0).commit(); return true }
        if (right) return false                        // right PIN during a lock: ignored, but not counted as a miss
        val fails = p.getInt("pinFails", 0) + 1
        val e = p.edit().putInt("pinFails", fails)
        if (fails >= FREE_TRIES) e.putLong("pinLockUntil", now + minOf(MAX_LOCK_MS, LOCK_MS shl minOf(fails - FREE_TRIES, 10)))
        e.commit()
        return false
    }
}

object Guard {
    private const val TAG = "OwoSentinel"
    private const val LOST_MS = 24 * 3600_000L        // after a SIM swap: keep reporting for 24 h
    private const val SMS_EVERY_MS = 2 * 3600_000L    // ...with an SMS at most every 2 h (airtime)

    private fun granted(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** one entry per active SIM: slot, carrier, network code and the subscription id (new card = new id) */
    fun sims(c: Context): List<String>? {
        if (!granted(c, Manifest.permission.READ_PHONE_STATE)) return null
        val sm = c.getSystemService(SubscriptionManager::class.java) ?: return null
        return (sm.activeSubscriptionInfoList ?: emptyList()).map {
            "${it.simSlotIndex + 1}|${it.carrierName}|${it.mccString}${it.mncString}|${it.subscriptionId}"
        }.sorted()
    }

    fun pretty(list: List<String>) = list.map { s -> s.split("|").let { "SIM ${it[0]} ${it[1]}" } }

    fun baseline(c: Context): List<String>? =
        Store.p(c).getString("baseline", null)?.let { if (it.isEmpty()) emptyList() else it.split("\n") }

    fun arm(c: Context): List<String>? {
        val now = sims(c) ?: return null
        Store.p(c).edit().putString("baseline", now.joinToString("\n")).putLong("lostUntil", 0)
            .putInt("missing", 0).putString("lastEvent", "armed ${stamp()}").commit()
        return now
    }

    fun stamp(t: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

    /** the periodic / boot check */
    fun check(c: Context, reason: String) {
        val p = Store.p(c)
        val nowMs = System.currentTimeMillis()
        p.edit().putLong("lastCheck", nowMs).commit()
        Widgets.refresh(c)
        retryPending(c)
        lastGasp(c)
        if (Find.locked(c)) Find.showLost(c)
        val now = sims(c) ?: return
        val base = baseline(c) ?: run { arm(c); return }          // first run: learn the SIMs
        val ids = base.map { it.substringAfterLast("|") }.toSet()
        val newSim = now.any { it.substringAfterLast("|") !in ids }
        val missing = if (now.isEmpty() && base.isNotEmpty()) p.getInt("missing", 0) + 1 else 0
        p.edit().putInt("missing", missing).commit()
        val suspicious = newSim || missing >= 2                    // no SIM twice in a row = taken out
        val lostUntil = p.getLong("lostUntil", 0)
        if (suspicious) {
            val first = lostUntil < nowMs
            if (first) p.edit().putLong("lostUntil", nowMs + LOST_MS).commit()
            if (first && p.getBoolean("autoLock", true) && !Find.locked(c)) Find.lock(c, null)   // a strange SIM: lock + lost note at once
            val smsDue = first || nowMs - p.getLong("lastSmsAt", 0) > SMS_EVERY_MS
            alert(c, "sim_change", null, smsDue, reason)
        } else if (now == base && lostUntil > 0) {
            p.edit().putLong("lostUntil", 0).commit()               // the owner's SIMs are back
        }
    }

    /** battery nearly flat: one last location (laptop push; SMS too when the phone is lost or locked) */
    private fun lastGasp(c: Context) {
        val p = Store.p(c)
        val bm = c.getSystemService(BatteryManager::class.java) ?: return
        val bat = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (bm.isCharging || bat > 20) { if (p.getBoolean("gasp", false)) p.edit().putBoolean("gasp", false).commit(); return }
        if (bat > 10 || bat <= 0 || p.getBoolean("gasp", false)) return
        p.edit().putBoolean("gasp", true).commit()
        val urgent = p.getLong("lostUntil", 0) > System.currentTimeMillis() || Find.locked(c)
        alert(c, "last_gasp", null, urgent, "battery $bat%")
    }

    /** a thief photo was taken: send it, encrypted, to the paired laptop (as a file, with the location) */
    fun photo(c: Context, name: String) {
        val f = java.io.File(Find.photoDir(c), name)
        if (!f.exists()) return
        val loc = location(c)
        val rep = JSONObject().put("type", "thief_photo").put("time", stamp())
            .put("lat", loc?.latitude ?: JSONObject.NULL).put("lon", loc?.longitude ?: JSONObject.NULL)
            .put("acc", loc?.accuracy?.toDouble() ?: JSONObject.NULL)
            .put("jpg", Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
        push(c, rep, file = true)
        p(c).edit().putString("lastEvent", "thief photo ${stamp()}").commit()
    }
    private fun p(c: Context) = Store.p(c)

    /** gather location + battery, then SMS (optional) and encrypted push */
    fun alert(c: Context, type: String, replyTo: String?, sendSms: Boolean, reason: String = "") {
        Love.saved(c)
        val p = Store.p(c)
        val loc = location(c)
        val sims = sims(c) ?: emptyList()
        val bat = c.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val rep = JSONObject().put("type", type).put("time", stamp()).put("battery", bat).put("reason", reason)
            .put("sims", JSONArray(pretty(sims)))
            .put("lat", loc?.latitude ?: JSONObject.NULL).put("lon", loc?.longitude ?: JSONObject.NULL)
            .put("acc", loc?.accuracy?.toDouble() ?: JSONObject.NULL)
        val pushed = push(c, rep)
        var smsOk = false
        val to = replyTo ?: p.getString("trusted", "")
        if (sendSms && !to.isNullOrBlank()) smsOk = sms(c, to, smsText(c, type, sims, loc, bat))
        if (smsOk) p.edit().putLong("lastSmsAt", System.currentTimeMillis()).commit()
        p.edit().putString("lastEvent", "$type ${stamp()} · push ${if (pushed) "ok" else "queued"}" +
                (if (sendSms) " · sms ${if (smsOk) "ok" else "failed"}" else "")).commit()
        Log.i(TAG, "alert $type pushed=$pushed sms=$smsOk")
    }

    private fun smsText(c: Context, type: String, sims: List<String>, loc: Location?, bat: Int): String {
        val head = when (type) {
            "sim_change" -> "OWO SENTINEL ALERT: the SIM card in the protected phone was changed." +
                (if (Find.locked(c)) " The phone is locked with a lost note. This SMS came from the new SIM: reply OWO RING <PIN> or OWO LOCATE <PIN> to it." else "")
            "locate" -> "OWO SENTINEL: locate reply."
            "ring" -> "OWO SENTINEL: ringing now, for up to 2 minutes."
            "erase" -> "OWO SENTINEL: ERASING THE PHONE NOW. This is its last report."
            "lock" -> "OWO SENTINEL: locked, with your message on the lock screen. Text OWO FOUND <PIN> when you have it back."
            "last_gasp" -> "OWO SENTINEL: battery almost empty. Last location before it switches off."
            else -> "OWO SENTINEL: test alert."
        }
        val where = loc?.let { "Location: https://maps.google.com/?q=%.5f,%.5f (+-%dm)".format(Locale.US, it.latitude, it.longitude, it.accuracy.toInt()) }
            ?: "Location: unknown (location off or no fix)."
        val simTxt = if (sims.isEmpty()) "No SIM inside." else "SIMs now: " + pretty(sims).joinToString(", ")
        return "$head $simTxt $where Battery $bat%. ${stamp()}"
    }

    /** a plain text answer to an SMS command (no location) */
    fun reply(c: Context, to: String?, text: String, send: Boolean) {
        Log.i(TAG, "reply: $text")
        if (send && !to.isNullOrBlank()) sms(c, to, text)
        Store.p(c).edit().putString("lastEvent", text.removePrefix("OWO SENTINEL: ").take(60) + " ${stamp()}").commit()
    }

    private fun sms(c: Context, to: String, text: String): Boolean = try {
        if (!granted(c, Manifest.permission.SEND_SMS)) false else {
            val sm = c.getSystemService(SmsManager::class.java)
            sm.sendMultipartTextMessage(to, null, sm.divideMessage(text), null, null)
            true
        }
    } catch (e: Exception) {
        Log.w(TAG, "sms failed: $e"); false
    }

    @Suppress("MissingPermission")
    fun location(c: Context): Location? {
        if (!granted(c, Manifest.permission.ACCESS_FINE_LOCATION) && !granted(c, Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        val lm = c.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter {
            try { lm.isProviderEnabled(it) } catch (e: Exception) { false }
        }
        var best: Location? = null
        if (providers.isNotEmpty()) {
            val done = CountDownLatch(providers.size)
            val ex = Executors.newSingleThreadExecutor()
            for (pr in providers) {
                try {
                    lm.getCurrentLocation(pr, null, ex) { l ->
                        synchronized(this) { if (l != null && (best == null || l.accuracy < best!!.accuracy)) best = l }
                        done.countDown()
                    }
                } catch (e: Exception) { done.countDown() }
            }
            done.await(30, TimeUnit.SECONDS)
            ex.shutdown()
        }
        if (best == null) {                                        // fall back to the last known fix
            for (pr in lm.allProviders) {
                try {
                    val l = lm.getLastKnownLocation(pr)
                    if (l != null && (best == null || l.time > best!!.time)) best = l
                } catch (e: Exception) { }
            }
        }
        return best
    }

    // ---------------------------------------------------------------- encrypted push (same format as sentinel.py)
    private fun encrypt(json: String, keyB64: String): String {
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(Base64.decode(keyB64, Base64.DEFAULT), "AES"), GCMParameterSpec(128, nonce))
        return "OWO1:" + Base64.encodeToString(nonce + cipher.doFinal(json.toByteArray()), Base64.NO_WRAP)
    }

    private fun post(server: String, topic: String, body: String): Boolean = try {
        val con = URL("$server/$topic").openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 15000; con.readTimeout = 30000
        if (body.length > 3500) con.setRequestProperty("Filename", "report.owo")   // big (photo): send as an ntfy attachment
        con.outputStream.use { it.write(body.toByteArray()) }
        val ok = con.responseCode in 200..299
        con.disconnect(); ok
    } catch (e: Exception) {
        Log.w(TAG, "push failed: $e"); false
    }

    fun push(c: Context, rep: JSONObject, file: Boolean = false): Boolean {
        val p = Store.p(c)
        val topic = p.getString("topic", null) ?: return false
        val key = p.getString("key", null) ?: return false
        val server = p.getString("server", "https://ntfy.sh")!!
        val body = encrypt(rep.toString(), key)
        if (post(server, topic, body)) return true
        if (file) return false                                      // photos stay on the phone rather than fill the retry queue
        val q = JSONArray(p.getString("pending", "[]")).put(body)   // no internet now: send on a later check
        p.edit().putString("pending", q.toString()).commit()
        return false
    }

    private fun retryPending(c: Context) {
        val p = Store.p(c)
        val q = JSONArray(p.getString("pending", "[]"))
        if (q.length() == 0) return
        val topic = p.getString("topic", null) ?: return
        val server = p.getString("server", "https://ntfy.sh")!!
        val left = JSONArray()
        for (i in 0 until q.length()) if (!post(server, topic, q.getString(i))) left.put(q.getString(i))
        p.edit().putString("pending", left.toString()).commit()
    }
}
