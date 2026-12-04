package com.missedcall.reporter

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.SmsManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object Reporter {
    private fun callerName(c: Context, number: String, cached: String?): String {
        if (number.isEmpty()) return ""
        try {
            if (Perms.has(c, android.Manifest.permission.READ_CONTACTS)) {
                val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
                c.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) { val n = it.getString(0); if (!n.isNullOrBlank()) return n }
                }
            }
        } catch (e: Exception) { }
        return ""
    }

    /**
     * Looks for missed calls NEWER than the baseline that were not reported yet.
     * BASELINE CHECK: the `date > baseline` clause in the query below, plus the explicit guard in the loop.
     * DEDUP: every call-log _id is persisted as processed BEFORE sending (survives reboot).
     */
    fun checkAndReport(c: Context, src: String = "auto"): Int {
        val s = Store(c)
        val prevAt = s.diagAt
        s.diagChecks = s.diagChecks + 1
        s.diagAt = System.currentTimeMillis(); s.diagSource = src
        try { Health.check(c, s, prevAt) } catch (e: Exception) { }
        if (!s.setupDone || !s.monitoring) { s.diagNote = "monitoring is OFF"; return 0 }
        if (!Perms.has(c, android.Manifest.permission.READ_CALL_LOG)) { s.diagNote = "READ_CALL_LOG not granted"; return 0 }
        if (!Perms.has(c, android.Manifest.permission.SEND_SMS)) { s.diagNote = "SEND_SMS not granted"; return 0 }
        val baseline = s.baseline
        if (baseline <= 0L) { s.diagNote = "no baseline"; return 0 }
        class Missed(val id: Long, val date: Long, val number: String, val cached: String?)
        val found = ArrayList<Missed>()
        synchronized(Store.LOCK) {
            var rows = 0
            var newest = ""
            var note = ""
            try {
                // No selection on purpose: some phone ROMs ignore or break SQL selection on the call log.
                // Read the newest rows and filter in code.
                val cur = c.contentResolver.query(CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls._ID, CallLog.Calls.DATE, CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME,
                        CallLog.Calls.TYPE, CallLog.Calls.DURATION),
                    null, null, "${CallLog.Calls.DATE} DESC")
                if (cur == null) note = "call log query returned null (blocked by the phone?)"
                else cur.use {
                    while (it.moveToNext() && rows < 100) {
                        rows++
                        val id = it.getLong(0); val date = it.getLong(1); val type = it.getInt(4); val dur = it.getLong(5)
                        if (rows == 1) newest = "type=$type, " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(date)) + ", dur=${dur}s"
                        if (type != CallLog.Calls.MISSED_TYPE) continue
                        if (date <= baseline) continue            // never report anything from before setup
                        if (s.isProcessed(id)) continue            // already reported
                        s.markProcessed(id)                        // claim it before sending
                        found.add(Missed(id, date, it.getString(2) ?: "", it.getString(3)))
                    }
                }
                if (cur != null && rows == 0) note = "0 call-log rows visible (empty log, or the phone hides it from this app)"
            } catch (e: SecurityException) { note = "SecurityException: " + (e.message ?: "") }
            catch (e: Exception) { note = e.javaClass.simpleName + ": " + (e.message ?: "") }
            s.diagRows = rows; s.diagNewest = newest; s.diagNote = note; s.diagFound = found.size
        }
        dispatch(c, s, found.map { Call(it.id, it.date, it.number, it.cached) })
        return found.size
    }

    class Call(val id: Long, val date: Long, val number: String, val cached: String?)

    /** Decides what to do with newly detected missed calls: active hours, merge, important, daily cap. Detection is NOT affected. */
    fun dispatch(c: Context, s: Store, found: List<Call>) {
        val str = Strings(s.lang == "ar")
        val sorted = found.sortedBy { it.date }
        val rec = s.recipients.size
        val important = s.important
        val used = HashSet<Long>()
        for (m in sorted) {
            if (m.id in used) continue
            val nm = callerName(c, m.number, m.cached).ifEmpty { m.cached ?: "" }
            val number = m.number.ifEmpty { str.unknownNumber }
            val who = if (nm.isEmpty()) number else "$nm $number"
            val isImp = Policy.isImportant(important, m.number)
            if (s.activeOn && !Policy.inWindow(s, m.date)) {
                skip(s, str, who, m.date, "outside"); continue
            }
            // merge repeats of the same number within 5 minutes (important numbers are never merged)
            var count = 1
            var lastDate = m.date
            if (s.mergeOn && !isImp && m.number.isNotEmpty()) {
                val last = s.lastCall(m.number)
                if (last > 0 && m.date - last in 0..Policy.MERGE_MS) {
                    used.add(m.id); skip(s, str, who, m.date, "merged"); s.setLastCall(m.number, m.date); continue
                }
                for (o in sorted) {
                    if (o.id != m.id && o.id !in used && o.number == m.number && o.date >= m.date && o.date - m.date <= Policy.MERGE_MS) {
                        used.add(o.id); count++; lastDate = maxOf(lastDate, o.date)
                    }
                }
            }
            used.add(m.id)
            if (s.capOn && !isImp && s.sentToday() + rec > s.capMax) { skip(s, str, who, m.date, "cap"); continue }
            var txt = Tpl.render(s.template, s.owner, s.company, nm.ifEmpty { number }, number, m.date)
            if (count > 1) txt += str.calledTimes(count)
            if (isImp) txt = str.importantTag + txt
            if (m.number.isNotEmpty()) s.setLastCall(m.number, lastDate)
            send(c, txt, (if (count > 1) "($count) " else "") + who, false, m.date)
        }
    }

    private fun skip(s: Store, str: Strings, who: String, whenMs: Long, why: String) {
        val reason = when (why) {
            "outside" -> str.skipOutside
            "merged" -> str.skipMerged
            else -> str.skipCap
        }
        s.addHistory(JSONObject().put("id", UUID.randomUUID().toString()).put("ts", System.currentTimeMillis()).put("call", whenMs)
            .put("caller", who).put("test", false).put("text", "")
            .put("results", JSONArray().put(JSONObject().put("num", "-").put("status", "skipped").put("reason", reason))))
    }

    /** Sends one SMS per recipient. Returns history entry id. */
    fun send(c: Context, text: String, caller: String, test: Boolean, whenMs: Long): String {
        val s = Store(c)
        val eid = UUID.randomUUID().toString()
        val rec = s.recipients
        val results = JSONArray()
        for (r in rec) results.put(JSONObject().put("num", r).put("status", "queued").put("reason", ""))
        s.addHistory(JSONObject().put("id", eid).put("ts", System.currentTimeMillis()).put("call", whenMs)
            .put("caller", caller).put("test", test).put("text", text).put("results", results))
        val (mgr, note) = Sims.manager(c, s.sim)
        for ((idx, r) in rec.withIndex()) sendTo(c, s, mgr, note, eid, idx, r, text)
        if (!test) s.addSentToday(rec.size)
        return eid
    }

    /** Sends the text of history entry [eid] again to every recipient that failed. Does not count against the daily limit. */
    fun retryFailed(c: Context, eid: String) {
        val s = Store(c)
        val e = s.entry(eid) ?: return
        val text = e.optString("text")
        if (text.isEmpty()) return
        val rs = e.getJSONArray("results")
        val (mgr, note) = Sims.manager(c, s.sim)
        for (i in 0 until rs.length()) {
            val r = rs.getJSONObject(i)
            if (r.optString("status") != "failed") continue
            s.updateResult(eid, i, "queued", note)
            sendTo(c, s, mgr, note, eid, i, r.getString("num"), text)
        }
    }

    private fun sendTo(c: Context, s: Store, mgr: SmsManager, note: String, eid: String, idx: Int, number: String, text: String) {
        try {
            if (note.isNotEmpty()) s.updateResult(eid, idx, "queued", note)
            val parts = mgr.divideMessage(text)
            val sent = ArrayList<PendingIntent>()
            for (p in 0 until parts.size) {
                val i = Intent(c, SmsSentReceiver::class.java).putExtra("eid", eid).putExtra("idx", idx)
                    .putExtra("part", p).putExtra("parts", parts.size).putExtra("note", note)
                sent.add(PendingIntent.getBroadcast(c, (eid + idx + p).hashCode(), i,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            if (parts.size == 1) mgr.sendTextMessage(number, null, text, sent[0], null)
            else mgr.sendMultipartTextMessage(number, null, parts, sent, null)
        } catch (e: Exception) {
            s.updateResult(eid, idx, "failed", e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
        }
    }
}

class SmsSentReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val eid = i.getStringExtra("eid") ?: return
        val idx = i.getIntExtra("idx", 0)
        val part = i.getIntExtra("part", 0); val parts = i.getIntExtra("parts", 1)
        val note = i.getStringExtra("note") ?: ""
        val s = Store(c)
        if (resultCode == android.app.Activity.RESULT_OK) {
            if (part == parts - 1) s.updateResult(eid, idx, "sent", note)
        } else {
            val str = Strings(s.lang == "ar")
            val why = when (resultCode) {
                SmsManager.RESULT_ERROR_GENERIC_FAILURE -> str.failGeneric
                SmsManager.RESULT_ERROR_RADIO_OFF -> str.failRadioOff
                SmsManager.RESULT_ERROR_NULL_PDU -> str.failNullPdu
                SmsManager.RESULT_ERROR_NO_SERVICE -> str.failNoService
                SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> str.failLimit
                else -> "error $resultCode"
            }
            s.updateResult(eid, idx, "failed", why)
        }
    }
}
