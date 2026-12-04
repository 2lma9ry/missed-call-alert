package com.missedcall.reporter

import android.content.Context

/** Turning monitoring on and off. Turning on moves the baseline: calls missed while it was OFF are never reported. */
object MonitoringControl {
    fun enable(c: Context, s: Store) {
        s.baseline = System.currentTimeMillis()
        s.monitoring = true; s.diagAt = 0L; s.gapPending = ""
        MonitorService.start(c); CatchUpJob.schedule(c)
    }
    fun disable(c: Context, s: Store) {
        s.monitoring = false
        MonitorService.stop(c); CatchUpJob.cancel(c)
    }
}
