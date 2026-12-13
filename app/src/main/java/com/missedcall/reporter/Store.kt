package com.missedcall.reporter

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** All settings, profile, baseline, dedup records and history live here (app-private SharedPreferences). */
class Store(ctx: Context) {
    private val sp: SharedPreferences =
        ctx.applicationContext.getSharedPreferences("missedcall", Context.MODE_PRIVATE)

    companion object {
        val LOCK = Any()
        const val DEFAULT_TEMPLATE = "Missed call for {owner}: {name} {number} at {time}"
        const val DEFAULT_SMS_TEMPLATE = "SMS for {owner} from {name} {number} at {time}: {text}"
        /** Missed-call reports (the default) or forwarding of incoming SMS. */
        const val MODE_CALLS = "calls"
        const val MODE_SMS = "sms"
        const val MAX_HISTORY = 100
        const val MAX_PROCESSED = 3000
        const val MAX_SMS_SEEN = 100
    }

    /** What the app watches: missed calls ([MODE_CALLS], the default) or incoming SMS ([MODE_SMS]). */
    var mode: String
        get() = if (sp.getString("mode", MODE_CALLS) == MODE_SMS) MODE_SMS else MODE_CALLS
        set(v) { sp.edit().putString("mode", v).commit() }
    /** The message sent in SMS mode; {text} is the incoming message. */
    var smsTemplate: String
        get() = sp.getString("sms_template", DEFAULT_SMS_TEMPLATE) ?: DEFAULT_SMS_TEMPLATE
        set(v) { sp.edit().putString("sms_template", v).commit() }
    /** When an incoming SMS was last handled (diagnostics only). */
    var smsAt: Long get() = sp.getLong("sms_at", 0L); set(v) { sp.edit().putLong("sms_at", v).commit() }

    var owner: String get() = sp.getString("owner", "") ?: ""; set(v) { sp.edit().putString("owner", v).commit() }
    var company: String get() = sp.getString("company", "") ?: ""; set(v) { sp.edit().putString("company", v).commit() }
    var sim: Int get() = sp.getInt("sim", 0); set(v) { sp.edit().putInt("sim", v).commit() } // 0 default, 1, 2
    var template: String
        get() = sp.getString("template", DEFAULT_TEMPLATE) ?: DEFAULT_TEMPLATE
        set(v) { sp.edit().putString("template", v).commit() }
    /** The user's own phone number (profile). Optional, local only. */
    var phone: String get() = sp.getString("phone", "") ?: ""; set(v) { sp.edit().putString("phone", v).commit() }
    /** "system", "light" or "dark" (see ThemeMode). */
    var theme: String get() = sp.getString("theme", ThemeMode.SYSTEM) ?: ThemeMode.SYSTEM; set(v) { sp.edit().putString("theme", v).commit() }
    var lang: String get() = sp.getString("lang", "ar") ?: "ar"; set(v) { sp.edit().putString("lang", v).commit() }
    /** Epoch millis. Only calls AFTER this are ever reported. 0 = not set up yet. */
    var baseline: Long get() = sp.getLong("baseline", 0L); set(v) { sp.edit().putLong("baseline", v).commit() }
    var monitoring: Boolean get() = sp.getBoolean("monitoring", false); set(v) { sp.edit().putBoolean("monitoring", v).commit() }
    var setupDone: Boolean get() = sp.getBoolean("setupDone", false); set(v) { sp.edit().putBoolean("setupDone", v).commit() }
    /** The terms version the user accepted ("" = never). See [Terms]. */
    var termsVersion: String get() = sp.getString("terms_v", "") ?: ""; set(v) { sp.edit().putString("terms_v", v).commit() }
    /** When the terms were accepted, epoch millis. */
    var termsAt: Long get() = sp.getLong("terms_at", 0L); set(v) { sp.edit().putLong("terms_at", v).commit() }
    // ---- v2.1 options ----
    var activeOn: Boolean get() = sp.getBoolean("act_on", true); set(v) { sp.edit().putBoolean("act_on", v).commit() }
    var activeStart: Int get() = sp.getInt("act_start", 11 * 60); set(v) { sp.edit().putInt("act_start", v).commit() }  // minutes from midnight
    var activeEnd: Int get() = sp.getInt("act_end", 20 * 60); set(v) { sp.edit().putInt("act_end", v).commit() }
    var mergeOn: Boolean get() = sp.getBoolean("merge_on", true); set(v) { sp.edit().putBoolean("merge_on", v).commit() }
    var capOn: Boolean get() = sp.getBoolean("cap_on", true); set(v) { sp.edit().putBoolean("cap_on", v).commit() }
    var capMax: Int get() = sp.getInt("cap_max", 40); set(v) { sp.edit().putInt("cap_max", v).commit() }
    var important: List<String>
        get() = (sp.getString("important", "") ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        set(v) { sp.edit().putString("important", v.joinToString("\n")).commit() }
    private var dayKey: String get() = sp.getString("day_key", "") ?: ""; set(v) { sp.edit().putString("day_key", v).commit() }
    private var dayCnt: Int get() = sp.getInt("day_cnt", 0); set(v) { sp.edit().putInt("day_cnt", v).commit() }
    private fun today() = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    fun sentToday(): Int = synchronized(LOCK) { if (dayKey == today()) dayCnt else 0 }
    fun addSentToday(n: Int) = synchronized(LOCK) { if (dayKey != today()) { dayKey = today(); dayCnt = 0 }; dayCnt = dayCnt + n }
    /** number -> last reported call time, for merging repeated calls */
    fun lastCall(num: String): Long = synchronized(LOCK) { try { JSONObject(sp.getString("last_call", "{}") ?: "{}").optLong(num, 0L) } catch (e: Exception) { 0L } }
    fun setLastCall(num: String, t: Long) = synchronized(LOCK) {
        val o = try { JSONObject(sp.getString("last_call", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        o.put(num, t)
        if (o.length() > 200) { val k = o.keys().next(); o.remove(k) }
        sp.edit().putString("last_call", o.toString()).commit()
    }
    // health warning state
    var permWarnKey: String get() = sp.getString("h_perm", "") ?: ""; set(v) { sp.edit().putString("h_perm", v).commit() }
    var gapPending: String get() = sp.getString("h_gap", "") ?: ""; set(v) { sp.edit().putString("h_gap", v).commit() }
    var warnAt: Long get() = sp.getLong("h_at", 0L); set(v) { sp.edit().putLong("h_at", v).commit() }
    var warnText: String get() = sp.getString("h_text", "") ?: ""; set(v) { sp.edit().putString("h_text", v).commit() }

    // ---- diagnostics (shown on the dashboard) ----
    var diagAt: Long get() = sp.getLong("d_at", 0L); set(v) { sp.edit().putLong("d_at", v).commit() }
    var diagSource: String get() = sp.getString("d_src", "") ?: ""; set(v) { sp.edit().putString("d_src", v).commit() }
    var diagRows: Int get() = sp.getInt("d_rows", -1); set(v) { sp.edit().putInt("d_rows", v).commit() }
    var diagNewest: String get() = sp.getString("d_newest", "") ?: ""; set(v) { sp.edit().putString("d_newest", v).commit() }
    var diagNote: String get() = sp.getString("d_note", "") ?: ""; set(v) { sp.edit().putString("d_note", v).commit() }
    var diagFound: Int get() = sp.getInt("d_found", 0); set(v) { sp.edit().putInt("d_found", v).commit() }
    var diagChecks: Int get() = sp.getInt("d_checks", 0); set(v) { sp.edit().putInt("d_checks", v).commit() }
    fun permAsked(p: String) = sp.getBoolean("asked_$p", false)
    fun setPermAsked(p: String) { sp.edit().putBoolean("asked_$p", true).commit() }

    var recipients: List<String>
        get() = (sp.getString("recipients", "") ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        set(v) { sp.edit().putString("recipients", v.joinToString("\n")).commit() }

    // ---- dedup ----
    fun seenSms(sig: String): Boolean = synchronized(LOCK) {
        val a = try { JSONArray(sp.getString("sms_seen", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        (0 until a.length()).any { a.optString(it) == sig }
    }
    fun markSms(sig: String) = synchronized(LOCK) {
        val old = try { JSONArray(sp.getString("sms_seen", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        val out = JSONArray()
        for (i in 0 until old.length()) if (old.optString(i) != sig) out.put(old.optString(i))
        out.put(sig)
        while (out.length() > MAX_SMS_SEEN) out.remove(0)
        sp.edit().putString("sms_seen", out.toString()).commit()
    }

    fun isProcessed(id: Long): Boolean = synchronized(LOCK) {
        (sp.getString("processed", "") ?: "").split(",").contains(id.toString())
    }
    fun markProcessed(id: Long) = synchronized(LOCK) {
        val list = (sp.getString("processed", "") ?: "").split(",").filter { it.isNotEmpty() }.toMutableList()
        if (!list.contains(id.toString())) list.add(id.toString())
        while (list.size > MAX_PROCESSED) list.removeAt(0)
        sp.edit().putString("processed", list.joinToString(",")).commit()
    }

    // ---- history ----
    fun history(): JSONArray = synchronized(LOCK) {
        try { JSONArray(sp.getString("history", "[]")) } catch (e: Exception) { JSONArray() }
    }
    fun addHistory(e: JSONObject) = synchronized(LOCK) {
        val old = history()
        val out = JSONArray()
        out.put(e)
        for (i in 0 until minOf(old.length(), MAX_HISTORY - 1)) out.put(old.get(i))
        sp.edit().putString("history", out.toString()).commit()
    }
    fun updateResult(eid: String, idx: Int, status: String, reason: String) = synchronized(LOCK) {
        val h = history()
        for (i in 0 until h.length()) {
            val e = h.getJSONObject(i)
            if (e.getString("id") == eid) {
                val r = e.getJSONArray("results").getJSONObject(idx)
                // never downgrade a failure to sent
                if (r.optString("status") == "failed" && status == "sent") break
                r.put("status", status); r.put("reason", reason)
                break
            }
        }
        sp.edit().putString("history", h.toString()).commit()
    }
    fun entry(eid: String): JSONObject? = synchronized(LOCK) {
        val h = history()
        for (i in 0 until h.length()) if (h.getJSONObject(i).getString("id") == eid) return h.getJSONObject(i)
        null
    }
}
