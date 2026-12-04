package com.missedcall.reporter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

/** Fallback path that works even when the service is not alive: fires when a call ends. */
class PhoneStateReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_IDLE) return
        val s = Store(c)
        if (!s.monitoring || !s.setupDone) return
        val pr = goAsync()
        val app = c.applicationContext
        Thread {
            try {
                // the call log row is written a moment after the call ends: check twice, dedup makes it safe
                Thread.sleep(1500); Reporter.checkAndReport(app, "call-ended")
                Thread.sleep(3500); Reporter.checkAndReport(app, "call-ended")
            } catch (e: Exception) { } finally { pr.finish() }
        }.start()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val s = Store(c)
        if (!s.monitoring || !s.setupDone) return
        MonitorService.start(c)
        CatchUpJob.schedule(c)
        val app = c.applicationContext
        // catch-up for calls that were missed after setup while the phone was off (still never before the baseline)
        Runner.run { Thread.sleep(8000); Reporter.checkAndReport(app, "boot") }
    }
}
