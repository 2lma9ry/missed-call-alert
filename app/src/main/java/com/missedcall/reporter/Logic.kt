package com.missedcall.reporter


import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object Tpl {
    fun render(t: String, owner: String, company: String, name: String, number: String, whenMs: Long): String {
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(whenMs))
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(whenMs))
        return t.replace("{owner}", owner).replace("{company}", company).replace("{name}", name)
            .replace("{number}", number).replace("{time}", time).replace("{date}", date)
    }

    private const val GSM = "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
    private const val GSM_EXT = "^{}\\[~]|€\u000c"

    /** returns Triple(chars, segments, unicode) */
    fun count(s: String): Triple<Int, Int, Boolean> {
        var gsm = true
        var units = 0
        for (c in s) {
            when {
                GSM.indexOf(c) >= 0 -> units += 1
                GSM_EXT.indexOf(c) >= 0 -> units += 2
                else -> { gsm = false }
            }
        }
        if (gsm) {
            val seg = if (units == 0) 0 else if (units <= 160) 1 else (units + 152) / 153
            return Triple(units, seg, false)
        }
        val n = s.length
        val seg = if (n == 0) 0 else if (n <= 70) 1 else (n + 66) / 67
        return Triple(n, seg, true)
    }
}

object Perms {
    val required = listOf(
        android.Manifest.permission.SEND_SMS, android.Manifest.permission.READ_CALL_LOG,
        android.Manifest.permission.READ_PHONE_STATE, android.Manifest.permission.READ_CONTACTS
    )
    fun has(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun missing(c: Context) = required.filter { !has(c, it) }
    fun allGranted(c: Context) = missing(c).isEmpty()
}


object Sims {
    /** map of slot (1,2) -> subscription id */
    fun subs(c: Context): Map<Int, Pair<Int, String>> {
        val out = HashMap<Int, Pair<Int, String>>()
        try {
            if (!Perms.has(c, android.Manifest.permission.READ_PHONE_STATE)) return out
            val sm = c.getSystemService(SubscriptionManager::class.java)
            for (i in sm.activeSubscriptionInfoList ?: emptyList()) {
                out[i.simSlotIndex + 1] = Pair(i.subscriptionId, i.carrierName?.toString() ?: "")
            }
        } catch (e: Exception) { }
        return out
    }
    fun manager(c: Context, slot: Int): Pair<SmsManager, String> {
        val note: String
        if (slot in 1..2) {
            val s = subs(c)[slot]
            if (s != null) {
                val m = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java).createForSubscriptionId(s.first)
                else @Suppress("DEPRECATION") SmsManager.getSmsManagerForSubscriptionId(s.first)
                return Pair(m, "")
            }
            note = "SIM $slot not found, default SIM used"
        } else note = ""
        val m = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
        return Pair(m, note)
    }
}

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
        val ar = s.lang == "ar"
        val sorted = found.sortedBy { it.date }
        val rec = s.recipients.size
        val important = s.important
        val used = HashSet<Long>()
        for (m in sorted) {
            if (m.id in used) continue
            val nm = callerName(c, m.number, m.cached).ifEmpty { m.cached ?: "" }
            val unknown = if (ar) "رقم غير معروف" else "Unknown number"
            val number = m.number.ifEmpty { unknown }
            val who = if (nm.isEmpty()) number else "$nm $number"
            val isImp = Policy.isImportant(important, m.number)
            if (s.activeOn && !Policy.inWindow(s, m.date)) {
                skip(s, who, m.date, "outside", ar); continue
            }
            // merge repeats of the same number within 5 minutes (important numbers are never merged)
            var count = 1
            var lastDate = m.date
            if (s.mergeOn && !isImp && m.number.isNotEmpty()) {
                val last = s.lastCall(m.number)
                if (last > 0 && m.date - last in 0..Policy.MERGE_MS) {
                    used.add(m.id); skip(s, who, m.date, "merged", ar); s.setLastCall(m.number, m.date); continue
                }
                for (o in sorted) {
                    if (o.id != m.id && o.id !in used && o.number == m.number && o.date >= m.date && o.date - m.date <= Policy.MERGE_MS) {
                        used.add(o.id); count++; lastDate = maxOf(lastDate, o.date)
                    }
                }
            }
            used.add(m.id)
            if (s.capOn && !isImp && s.sentToday() + rec > s.capMax) { skip(s, who, m.date, "cap", ar); continue }
            var txt = Tpl.render(s.template, s.owner, s.company, nm.ifEmpty { number }, number, m.date)
            if (count > 1) txt += if (ar) " (اتصل $count مرات)" else " (called $count times)"
            if (isImp) txt = (if (ar) "[مهم] " else "[IMPORTANT] ") + txt
            if (m.number.isNotEmpty()) s.setLastCall(m.number, lastDate)
            send(c, txt, (if (count > 1) "($count) " else "") + who, false, m.date)
        }
    }

    private fun skip(s: Store, who: String, whenMs: Long, why: String, ar: Boolean) {
        val reason = when (why) {
            "outside" -> if (ar) "خارج ساعات العمل، مفيش رسالة" else "outside active hours, no SMS"
            "merged" -> if (ar) "اتجمعت مع رسالة المكالمة السابقة من نفس الرقم" else "merged with the previous report from this number"
            else -> if (ar) "وصلت الحد اليومي للرسائل، مفيش رسالة" else "daily SMS limit reached, no SMS"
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
        for ((idx, r) in rec.withIndex()) {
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
                if (parts.size == 1) mgr.sendTextMessage(r, null, text, sent[0], null)
                else mgr.sendMultipartTextMessage(r, null, parts, sent, null)
            } catch (e: Exception) {
                s.updateResult(eid, idx, "failed", e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
            }
        }
        if (!test) s.addSentToday(rec.size)
        return eid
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
            val why = when (resultCode) {
                SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "generic failure"
                SmsManager.RESULT_ERROR_RADIO_OFF -> "radio off / airplane mode"
                SmsManager.RESULT_ERROR_NULL_PDU -> "invalid message"
                SmsManager.RESULT_ERROR_NO_SERVICE -> "no network service"
                SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "SMS limit exceeded"
                else -> "error $resultCode"
            }
            s.updateResult(eid, idx, "failed", why)
        }
    }
}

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
        val ar = s.lang == "ar"
        val parts = ArrayList<String>()
        if (permNew) parts.add(if (ar) "تم إيقاف إذن (" + missing.joinToString("، ") + ") فالمكالمات الفائتة ممكن متتبلغش" else "permission turned off (" + missing.joinToString(", ") + "), missed calls may NOT be reported")
        if (s.gapPending.isNotEmpty()) {
            val mins = s.gapPending.removePrefix("gap:").toLongOrNull() ?: 0L
            parts.add(if (ar) "المراقبة كانت واقفة حوالي ${mins / 60} ساعة" else "monitoring was not running for about ${mins / 60} h")
        }
        val who = s.owner.ifEmpty { "Missed Call Alert" }
        val txt = (if (ar) "تحذير Missed Call Alert ($who): " else "Missed Call Alert warning ($who): ") + parts.joinToString(if (ar) "، " else "; ")
        Reporter.send(c, txt, if (ar) "تحذير النظام" else "System warning", false, now)
        s.warnAt = now; s.warnText = txt
        if (permNew) s.permWarnKey = key
        s.gapPending = ""
    }
}
