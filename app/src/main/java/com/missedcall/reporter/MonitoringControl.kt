package com.missedcall.reporter

import android.content.Context

/** Turning monitoring on and off. Turning on moves the baseline: calls missed while it was OFF are never reported. */
object MonitoringControl {
    fun enable(c: Context, s: Store) {
        s.baseline = System.currentTimeMillis()
        s.monitoring = true; s.diagAt = 0L; s.gapPending = ""
        applyMode(c, s)
    }
    fun disable(c: Context, s: Store) {
        s.monitoring = false
        MonitorService.stop(c); CatchUpJob.cancel(c)
    }
    /** Switches the mode and restarts the background work it needs. */
    fun setMode(c: Context, s: Store, mode: String) {
        s.mode = mode
        applyMode(c, s)
    }
    /**
     * Starts the background work of the current mode, or stops it.
     * SMS mode needs no service and no catch-up job: the system wakes the app for every incoming message.
     */
    fun applyMode(c: Context, s: Store) {
        if (s.monitoring && s.mode != Store.MODE_SMS) {
            MonitorService.start(c); CatchUpJob.schedule(c)
        } else {
            MonitorService.stop(c); CatchUpJob.cancel(c)
        }
    }
}
