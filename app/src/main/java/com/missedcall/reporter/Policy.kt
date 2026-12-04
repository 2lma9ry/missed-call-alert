package com.missedcall.reporter

import java.util.Locale

object Policy {
    const val MERGE_MS = 5 * 60 * 1000L
    fun inWindow(s: Store, whenMs: Long): Boolean {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = whenMs }
        val m = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        val a = s.activeStart; val b = s.activeEnd
        return when {
            a == b -> true
            a < b -> m in a until b
            else -> m >= a || m < b          // overnight window, e.g. 22:00-06:00
        }
    }
    private fun digits(n: String) = n.filter { it.isDigit() }
    fun same(a: String, b: String): Boolean {
        val x = digits(a); val y = digits(b)
        if (x.isEmpty() || y.isEmpty()) return false
        val k = minOf(9, x.length, y.length)
        if (k < 7) return x == y
        return x.takeLast(k) == y.takeLast(k)
    }
    fun isImportant(list: List<String>, number: String) = number.isNotEmpty() && list.any { same(it, number) }
    fun hhmm(m: Int) = String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
}

/** Self-health: warn recipients once when monitoring is broken, and keep a dashboard note. */
