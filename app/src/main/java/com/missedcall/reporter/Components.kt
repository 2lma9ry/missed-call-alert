package com.missedcall.reporter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.CallLog
import android.telephony.TelephonyManager
import java.util.concurrent.Executors

object Runner {
    private val ex = Executors.newSingleThreadExecutor()
    fun run(f: () -> Unit) { ex.execute { try { f() } catch (e: Exception) { } } }
}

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

class MonitorService : Service() {
    private var rcv: BroadcastReceiver? = null
    private var obs: ContentObserver? = null
    private val handler = Handler(Looper.getMainLooper())
    private val debounce = Runnable { val app = applicationContext; Runner.run { Reporter.checkAndReport(app, "observer") } }
    // safety net while the service is alive: re-check every 60 s even if no broadcast or observer event arrives
    private val tick = object : Runnable {
        override fun run() {
            val app = applicationContext; Runner.run { Reporter.checkAndReport(app, "tick") }
            handler.postDelayed(this, 60_000)
        }
    }

    companion object {
        fun start(c: Context) {
            try {
                val i = Intent(c, MonitorService::class.java)
                c.startForegroundService(i)
            } catch (e: Exception) { /* background start not allowed on this Android version; the manifest receiver still works */ }
        }
        fun stop(c: Context) { c.stopService(Intent(c, MonitorService::class.java)) }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val s = Store(this)
        val ar = s.lang == "ar"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("monitor", if (ar) "المراقبة" else "Monitoring", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "monitor")
            .setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle(if (ar) "Missed Call Alert يعمل" else "Missed Call Alert is running")
            .setContentText(if (ar) "المكالمات الفائتة الجديدة بتتبلغ بالـ SMS" else "New missed calls are reported by SMS")
            .setContentIntent(pi).setOngoing(true).build()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(1, n)
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        if (rcv == null) {
            rcv = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    if (i.getStringExtra(TelephonyManager.EXTRA_STATE) == TelephonyManager.EXTRA_STATE_IDLE) {
                        handler.removeCallbacks(debounce); handler.postDelayed(debounce, 2000)
                        handler.postDelayed(debounce, 6000)
                    }
                }
            }
            registerReceiver(rcv, IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED))
        }
        if (obs == null) {
            obs = object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) { handler.removeCallbacks(debounce); handler.postDelayed(debounce, 1500) }
            }
            try { contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, obs!!) } catch (e: Exception) { }
        }
        handler.postDelayed(debounce, 3000)
        handler.removeCallbacks(tick); handler.postDelayed(tick, 60_000)
        return START_STICKY
    }

    override fun onDestroy() {
        try { rcv?.let { unregisterReceiver(it) } } catch (e: Exception) { }
        try { obs?.let { contentResolver.unregisterContentObserver(it) } } catch (e: Exception) { }
        handler.removeCallbacks(tick)
        rcv = null; obs = null
        super.onDestroy()
    }
}

/** Periodic catch-up (about every 15 min, survives reboot). Works even when the service was killed by the phone. */
class CatchUpJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        val app = applicationContext
        val s = Store(app)
        if (!s.monitoring || !s.setupDone) { jobFinished(p, false); return false }
        Thread {
            try { Reporter.checkAndReport(app, "job") } catch (e: Exception) { }
            jobFinished(p, false)
        }.start()
        return true
    }
    override fun onStopJob(p: JobParameters): Boolean = true

    companion object {
        private const val ID = 4711
        fun schedule(c: Context) {
            try {
                val js = c.getSystemService(JobScheduler::class.java)
                val info = JobInfo.Builder(ID, ComponentName(c, CatchUpJob::class.java))
                    .setPeriodic(15 * 60 * 1000L).setPersisted(true).build()
                js.schedule(info)
            } catch (e: Exception) { }
        }
        fun cancel(c: Context) { try { c.getSystemService(JobScheduler::class.java).cancel(ID) } catch (e: Exception) { } }
    }
}
