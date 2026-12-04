package com.missedcall.reporter

import org.json.JSONArray
import java.util.Calendar
import java.util.TimeZone

data class Delivery(val num: String, val status: String, val reason: String)
enum class Outcome { SENT, FAILED, PENDING, SKIPPED }

/** One reported call, parsed from the stored history JSON. [time] is the call time. */
data class CallEntry(val id: String, val time: Long, val caller: String, val test: Boolean, val text: String, val deliveries: List<Delivery>) {
    val outcome: Outcome get() = when {
        deliveries.any { it.status == "failed" } -> Outcome.FAILED
        deliveries.any { it.status == "queued" } -> Outcome.PENDING
        deliveries.isNotEmpty() && deliveries.all { it.status == "skipped" } -> Outcome.SKIPPED
        else -> Outcome.SENT
    }
}

enum class Day { TODAY, YESTERDAY, OLDER }
data class DayGroup(val day: Day, val startOfDay: Long, val entries: List<CallEntry>)

object HistoryModel {
    fun parse(arr: JSONArray): List<CallEntry> = (0 until arr.length()).map { i ->
        val e = arr.getJSONObject(i)
        val rs = e.getJSONArray("results")
        CallEntry(
            id = e.getString("id"),
            time = e.optLong("call", e.optLong("ts")).takeIf { it > 0 } ?: e.optLong("ts"),
            caller = e.optString("caller"), test = e.optBoolean("test"), text = e.optString("text"),
            deliveries = (0 until rs.length()).map { j ->
                val r = rs.getJSONObject(j); Delivery(r.optString("num"), r.optString("status"), r.optString("reason"))
            })
    }

    private fun startOfDay(t: Long, zone: TimeZone): Long = Calendar.getInstance(zone).apply {
        timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Groups entries (newest first, as stored) into today / yesterday / older days, keeping their order. */
    fun group(entries: List<CallEntry>, now: Long, zone: TimeZone = TimeZone.getDefault()): List<DayGroup> {
        val today = startOfDay(now, zone)
        val yesterday = Calendar.getInstance(zone).apply { timeInMillis = today; add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        val out = ArrayList<DayGroup>()
        for (e in entries) {
            val d = startOfDay(e.time, zone)
            val kind = when { d >= today -> Day.TODAY; d == yesterday -> Day.YESTERDAY; else -> Day.OLDER }
            val last = out.lastOrNull()
            if (last != null && last.startOfDay == d) out[out.size - 1] = last.copy(entries = last.entries + e)
            else out.add(DayGroup(kind, d, listOf(e)))
        }
        return out
    }
}
