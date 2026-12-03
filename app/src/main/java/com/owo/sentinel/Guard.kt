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
        retryPending(c)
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
            val smsDue = first || nowMs - p.getLong("lastSmsAt", 0) > SMS_EVERY_MS
            alert(c, "sim_change", null, smsDue, reason)
        } else if (now == base && lostUntil > 0) {
            p.edit().putLong("lostUntil", 0).commit()               // the owner's SIMs are back
        }
    }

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
        if (sendSms && !to.isNullOrBlank()) smsOk = sms(c, to, smsText(type, sims, loc, bat))
        if (smsOk) p.edit().putLong("lastSmsAt", System.currentTimeMillis()).commit()
        p.edit().putString("lastEvent", "$type ${stamp()} · push ${if (pushed) "ok" else "queued"}" +
                (if (sendSms) " · sms ${if (smsOk) "ok" else "failed"}" else "")).commit()
        Log.i(TAG, "alert $type pushed=$pushed sms=$smsOk")
    }

    private fun smsText(type: String, sims: List<String>, loc: Location?, bat: Int): String {
        val head = when (type) {
            "sim_change" -> "OWO SENTINEL ALERT: the SIM card in the protected phone was changed."
            "locate" -> "OWO SENTINEL: locate reply."
            else -> "OWO SENTINEL: test alert."
        }
        val where = loc?.let { "Location: https://maps.google.com/?q=%.5f,%.5f (+-%dm)".format(Locale.US, it.latitude, it.longitude, it.accuracy.toInt()) }
            ?: "Location: unknown (location off or no fix)."
        val simTxt = if (sims.isEmpty()) "No SIM inside." else "SIMs now: " + pretty(sims).joinToString(", ")
        return "$head $simTxt $where Battery $bat%. ${stamp()}"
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
        con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 15000; con.readTimeout = 15000
        con.outputStream.use { it.write(body.toByteArray()) }
        val ok = con.responseCode in 200..299
        con.disconnect(); ok
    } catch (e: Exception) {
        Log.w(TAG, "push failed: $e"); false
    }

    fun push(c: Context, rep: JSONObject): Boolean {
        val p = Store.p(c)
        val topic = p.getString("topic", null) ?: return false
        val key = p.getString("key", null) ?: return false
        val server = p.getString("server", "https://ntfy.sh")!!
        val body = encrypt(rep.toString(), key)
        if (post(server, topic, body)) return true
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
