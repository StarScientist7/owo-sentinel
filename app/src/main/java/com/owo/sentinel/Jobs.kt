package com.owo.sentinel

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.os.Process
import android.provider.Telephony

/** The :guard process exits after each piece of work, so HiOS never holds a frozen copy of it. */
fun endGuardProcessSoon() {
    Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 2000)
}

object Jobs {
    private const val PERIODIC = 1
    private var oneOff = 100
    private val LOCAL = setOf("ring", "lock", "found", "photo", "erase")   // erase: the test copy only pretends (Find.wipeNow)

    fun schedulePeriodic(c: Context) {
        if (BuildConfig.DEBUG) return              // the OWO test copy never watches SIMs or sends anything
        val js = c.getSystemService(JobScheduler::class.java)
        if (js.getPendingJob(PERIODIC) != null) return
        js.schedule(JobInfo.Builder(PERIODIC, ComponentName(c, GuardJob::class.java))
            .setPeriodic(15 * 60_000L).setPersisted(true).build())
    }

    /** run now-ish in the guard process: type = check | locate | test | ring | lock | found | photo */
    fun runNow(c: Context, type: String, to: String? = null, sms: Boolean = true, msg: String? = null) {
        if (BuildConfig.DEBUG && type !in LOCAL) return            // the test copy may ring/lock/snap, never text or report
        val extras = PersistableBundle().apply {
            putString("type", type); putString("to", to); putBoolean("sms", sms && !BuildConfig.DEBUG); putString("msg", msg)
        }
        c.getSystemService(JobScheduler::class.java).schedule(
            JobInfo.Builder(oneOff++ + (System.currentTimeMillis() % 1000).toInt(), ComponentName(c, GuardJob::class.java))
                .setOverrideDeadline(0).setExtras(extras).build())
    }
}

class GuardJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val type = params.extras.getString("type") ?: "check"
        Thread {
            try {
                when (type) {
                    "locate" -> Guard.alert(this, "locate", params.extras.getString("to"), true, "sms command")
                    "ring" -> {                              // reply first (the ring keeps this job busy for up to 2 min)
                        Thread { Guard.alert(this, "ring", params.extras.getString("to"), params.extras.getBoolean("sms"), "sms command") }.start()
                        Find.ring(this)
                    }
                    "lock" -> {
                        Find.lock(this, params.extras.getString("msg"))
                        Guard.alert(this, "lock", params.extras.getString("to"), params.extras.getBoolean("sms"), "sms command")
                    }
                    "found" -> Find.found(this)
                    "erase" -> {
                        val to = params.extras.getString("to")
                        val r = Find.erase(this, params.extras.getString("msg")?.trim()?.equals("CONFIRM", true) == true)
                        if (r == "ERASE") {                  // last word first: where it is, then wipe
                            Guard.alert(this, "erase", to, params.extras.getBoolean("sms"), "sms command")
                            Thread.sleep(8000)                // give the SMS and report time to leave
                            Find.wipeNow(this)
                        } else Guard.reply(this, to, r, params.extras.getBoolean("sms"))
                    }
                    "photo" -> Guard.photo(this, params.extras.getString("to") ?: "")
                    "test" -> Guard.alert(this, "test", null, params.extras.getBoolean("sms", true), "test button")
                    else -> Guard.check(this, "periodic")
                }
            } finally {
                jobFinished(params, false)
                endGuardProcessSoon()
            }
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters) = true
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Jobs.schedulePeriodic(c)
        Find.showLost(c)                           // a locked (lost) phone keeps its message after a restart
        Jobs.runNow(c, "check")                    // SIM swaps usually involve a restart: check straight away
    }
}

/** From any phone: OWO LOCATE <PIN> · OWO RING <PIN> · OWO LOCK <PIN> [message] · OWO FOUND <PIN> · OWO ERASE <PIN> [CONFIRM] */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Pin.isSet(c)) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return
        val body = parts.joinToString("") { it.messageBody ?: "" }.trim()       // a long LOCK message arrives in pieces
        val from = parts.firstOrNull()?.originatingAddress
        val m = CMD.find(body) ?: return
        if (!Pin.check(c, m.groupValues[2])) return
        val type = m.groupValues[1].lowercase()
        Jobs.runNow(c, type, from, msg = m.groupValues[3].ifBlank { null })
    }

    companion object {
        val CMD = Regex("^OWO\\s+(LOCATE|RING|LOCK|FOUND|ERASE)\\s+(\\S+)(?:\\s+([\\s\\S]*))?$", RegexOption.IGNORE_CASE)
    }
}

/** adb only (DUMP permission): sentinel.py pair */
class PairReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val topic = i.getStringExtra("topic") ?: return
        val key = i.getStringExtra("key") ?: return
        Store.p(c).edit().putString("topic", topic).putString("key", key)
            .putString("server", i.getStringExtra("server") ?: "https://ntfy.sh").commit()
        Jobs.schedulePeriodic(c)
        resultCode = -1
    }
}

/** adb only: am broadcast -n com.owo.sentinel/.TestReceiver --es type test|check|arm|simulate [--ez sms false] */
class TestReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.getStringExtra("type") ?: "test") {
            "check" -> Jobs.runNow(c, "check")
            "ring", "lock", "found", "erase" -> Jobs.runNow(c, i.getStringExtra("type")!!, msg = i.getStringExtra("msg"))
            "snap" -> if (BuildConfig.DEBUG) c.startActivity(Intent(c, SnapActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "arm" -> Guard.arm(c)
            "simulate" -> {                          // pretend the SIMs changed: forget the baseline's ids
                val p = Store.p(c)
                p.edit().putString("baseline", "9|SIMULATED|00000|999999").putLong("lostUntil", 0).commit()
                Jobs.runNow(c, "check")
            }
            else -> Jobs.runNow(c, "test", sms = i.getBooleanExtra("sms", true))
        }
        resultCode = -1
    }
}
