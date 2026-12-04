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

    fun schedulePeriodic(c: Context) {
        if (BuildConfig.DEBUG) return              // the OWO test copy never watches SIMs or sends anything
        val js = c.getSystemService(JobScheduler::class.java)
        if (js.getPendingJob(PERIODIC) != null) return
        js.schedule(JobInfo.Builder(PERIODIC, ComponentName(c, GuardJob::class.java))
            .setPeriodic(15 * 60_000L).setPersisted(true).build())
    }

    /** run now-ish in the guard process: type = check | locate | test */
    fun runNow(c: Context, type: String, to: String? = null, sms: Boolean = true) {
        if (BuildConfig.DEBUG) return
        val extras = PersistableBundle().apply {
            putString("type", type); putString("to", to); putBoolean("sms", sms)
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
        Jobs.runNow(c, "check")                    // SIM swaps usually involve a restart: check straight away
    }
}

/** "OWO LOCATE <PIN>" from any phone -> reply with the location */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val pin = Store.p(c).getString("pin", "") ?: ""
        if (pin.length < 4) return
        for (m in Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return) {
            val body = m.messageBody?.trim() ?: continue
            val match = Regex("^OWO\\s+LOCATE\\s+(\\S+)$", RegexOption.IGNORE_CASE).find(body) ?: continue
            if (match.groupValues[1] == pin) Jobs.runNow(c, "locate", m.originatingAddress)
        }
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
