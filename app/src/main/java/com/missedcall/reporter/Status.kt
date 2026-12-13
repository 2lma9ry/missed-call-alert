package com.missedcall.reporter

enum class Level { GREEN, AMBER, RED }
enum class Reason { OK, MONITORING_OFF, PERMISSION_MISSING, BATTERY_RESTRICTED, NO_RECENT_CHECK }
/** The one button shown on the status card for a problem. */
enum class Fix { NONE, TURN_ON, GRANT, BATTERY, CHECK_NOW }

data class Status(val level: Level, val reason: Reason, val fix: Fix, val minutesSinceCheck: Long?, val missing: List<String>)

/** Decides the dashboard status line. Pure function, no Android calls. */
object StatusRules {
    const val STALE_MINUTES = 20L

    fun evaluate(monitoring: Boolean, missingPerms: List<String>, batteryRestricted: Boolean, lastCheckAt: Long, now: Long): Status {
        val minutes = if (lastCheckAt <= 0L) null else maxOf(0L, (now - lastCheckAt) / 60_000)
        fun st(l: Level, r: Reason, f: Fix) = Status(l, r, f, minutes, missingPerms)
        return when {
            !monitoring -> st(Level.RED, Reason.MONITORING_OFF, Fix.TURN_ON)
            missingPerms.isNotEmpty() -> st(Level.RED, Reason.PERMISSION_MISSING, Fix.GRANT)
            batteryRestricted -> st(Level.AMBER, Reason.BATTERY_RESTRICTED, Fix.BATTERY)
            minutes == null || minutes >= STALE_MINUTES -> st(Level.AMBER, Reason.NO_RECENT_CHECK, Fix.CHECK_NOW)
            else -> st(Level.GREEN, Reason.OK, Fix.NONE)
        }
    }

    /** SMS mode has no periodic check: the system wakes the app for every message, so only state, permissions and battery matter. */
    fun evaluateSms(monitoring: Boolean, missingPerms: List<String>, batteryRestricted: Boolean): Status = when {
        !monitoring -> Status(Level.RED, Reason.MONITORING_OFF, Fix.TURN_ON, null, missingPerms)
        missingPerms.isNotEmpty() -> Status(Level.RED, Reason.PERMISSION_MISSING, Fix.GRANT, null, missingPerms)
        batteryRestricted -> Status(Level.AMBER, Reason.BATTERY_RESTRICTED, Fix.BATTERY, null, missingPerms)
        else -> Status(Level.GREEN, Reason.OK, Fix.NONE, null, missingPerms)
    }
}
