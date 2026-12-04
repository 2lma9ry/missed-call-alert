package com.missedcall.reporter

import android.content.Context

object Health {
    const val GAP_MS = 2 * 60 * 60 * 1000L
    const val MIN_BETWEEN_WARNINGS_MS = 6 * 60 * 60 * 1000L
    private val watched = listOf(android.Manifest.permission.READ_CALL_LOG, android.Manifest.permission.READ_PHONE_STATE, android.Manifest.permission.READ_CONTACTS)

    fun problems(c: Context): List<String> = watched.filter { !Perms.has(c, it) }.map { it.substringAfterLast('.') }

    fun check(c: Context, s: Store, prevAt: Long) {
        if (!s.setupDone || !s.monitoring) return
        val now = System.currentTimeMillis()
        if (prevAt > 0 && now - prevAt > GAP_MS && s.gapPending.isEmpty()) {
            s.gapPending = "gap:" + (now - prevAt) / 60000
        }
        val missing = problems(c)
        val key = missing.joinToString(",")
        if (key.isEmpty()) s.permWarnKey = ""
        val permNew = key.isNotEmpty() && key != s.permWarnKey
        if (!permNew && s.gapPending.isEmpty()) return
        if (!Perms.has(c, android.Manifest.permission.SEND_SMS) || s.recipients.isEmpty()) return
        if (s.activeOn && !Policy.inWindow(s, now)) return            // wait for working hours
        if (s.warnAt > 0 && now - s.warnAt < MIN_BETWEEN_WARNINGS_MS) return
        val str = Strings(s.lang == "ar")
        val parts = ArrayList<String>()
        if (permNew) parts.add(str.warnPermOff(missing.map { str.permName(it) }))
        if (s.gapPending.isNotEmpty()) {
            val mins = s.gapPending.removePrefix("gap:").toLongOrNull() ?: 0L
            parts.add(str.warnGap(mins / 60))
        }
        val who = s.owner.ifEmpty { "Missed Call Alert" }
        val txt = str.warningPrefix(who) + parts.joinToString(str.warnJoin)
        Reporter.send(c, txt, str.systemWarningCaller, false, now)
        s.warnAt = now; s.warnText = txt
        if (permNew) s.permWarnKey = key
        s.gapPending = ""
    }
}
