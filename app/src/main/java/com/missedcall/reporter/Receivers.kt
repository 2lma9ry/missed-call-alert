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
        if (s.mode == Store.MODE_SMS) return       // the system wakes the app for every message; nothing to restart
        MonitorService.start(c)
        CatchUpJob.schedule(c)
        val app = c.applicationContext
        // catch-up for calls that were missed after setup while the phone was off (still never before the baseline)
        Runner.run { Thread.sleep(8000); Reporter.checkAndReport(app, "boot") }
    }
}

/**
 * SMS mode: the system delivers every incoming message here, even when the app was not running.
 * The broadcast is ignored unless the user turned SMS mode on, so call mode never touches messages.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != android.provider.Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val s = Store(c)
        if (!s.setupDone || !s.monitoring || s.mode != Store.MODE_SMS) return
        if (!Perms.has(c, android.Manifest.permission.RECEIVE_SMS) || !Perms.has(c, android.Manifest.permission.SEND_SMS)) return
        // Parse the PDUs ourselves: this is exactly what the platform's own helper does, and it keeps the
        // receiver testable without the framework helper (which some runtimes stub out).
        val format = i.getStringExtra("format")
        val raw = i.getSerializableExtra("pdus") as? Array<*> ?: return
        val parts = ArrayList<SmsForward.Part>()
        for (p in raw) {
            val bytes = p as? ByteArray ?: continue
            try {
                val msg = if (format != null) android.telephony.SmsMessage.createFromPdu(bytes, format)
                else @Suppress("DEPRECATION") android.telephony.SmsMessage.createFromPdu(bytes)
                if (msg != null) parts.add(SmsForward.Part(msg.originatingAddress ?: "", msg.messageBody ?: "", msg.timestampMillis))
            } catch (e: Exception) { }
        }
        if (parts.isEmpty()) return
        val app = c.applicationContext
        val done = goAsync()
        Thread {
            try { SmsForward.dispatch(app, s, SmsForward.merge(parts)) } catch (e: Exception) { } finally { done?.finish() }
        }.start()
    }
}
