package com.missedcall.reporter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
            if (Store(c).mode == Store.MODE_SMS) return       // SMS mode runs without a foreground service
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
        val str = Strings(s.lang)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("monitor", str.notifChannel, NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "monitor")
            .setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle(str.notifTitle)
            .setContentText(str.notifText)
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
