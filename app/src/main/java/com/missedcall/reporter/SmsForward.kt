package com.missedcall.reporter

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * SMS mode: forwards incoming messages to the chosen recipients.
 *
 * [merge] and [signature] are pure functions so they can be tested without a phone.
 * [dispatch] reuses the same recipients, working hours, important numbers, daily cap and history as the
 * missed-call reports, so both modes behave the same way.
 */
object SmsForward {
    /** One PDU of one broadcast. A long SMS arrives as several parts with the same sender and the same timestamp. */
    data class Part(val address: String, val body: String, val at: Long)
    /** One whole incoming message. */
    data class Msg(val address: String, val body: String, val at: Long)

    /** Joins the parts that belong to the same message (same sender and timestamp) and keeps them in arrival order. */
    fun merge(parts: List<Part>): List<Msg> =
        parts.groupBy { it.address to it.at }
            .map { (key, list) -> Msg(key.first, list.joinToString("") { it.body }, key.second) }
            .sortedBy { it.at }

    /** Identifies one message, so the same broadcast delivered twice is never forwarded twice. */
    fun signature(m: Msg) = m.address + "\u0001" + m.at + "\u0001" + m.body

    /** Forwards every message that was not handled before. */
    fun dispatch(c: Context, s: Store, msgs: List<Msg>) {
        val str = Strings(s.lang)
        val rec = s.recipients.size
        for (m in msgs.sortedBy { it.at }) {
            val sig = signature(m)
            if (s.seenSms(sig)) continue
            s.markSms(sig)                       // claim it before sending, like the call log ids
            if (rec == 0) continue
            val name = ContactNames.lookup(c, m.address) ?: ""
            val number = m.address.ifEmpty { str.unknownNumber }
            val who = if (name.isEmpty()) number else "$name $number"
            val label = str.smsFrom(who)
            val text = Tpl.render(s.smsTemplate, s.owner, s.company, name.ifEmpty { number }, number, m.at, m.body)
            val important = Policy.isImportant(s.important, m.address)
            s.smsAt = System.currentTimeMillis()
            // No working-hours window here on purpose: a message cannot be reported later, and a sender is never
            // filtered (a number, a company name, a short code or an OTP all forward the same way).
            if (s.capOn && !important && s.sentToday() + rec > s.capMax) { skip(s, label, m.at, text, str.skipCap); continue }
            Reporter.send(c, if (important) str.importantTag + text else text, label, false, m.at)
        }
    }

    /** A message that is not sent is still recorded, with its text, so nothing disappears without a trace. */
    private fun skip(s: Store, label: String, whenMs: Long, text: String, reason: String) {
        s.addHistory(JSONObject().put("id", UUID.randomUUID().toString()).put("ts", System.currentTimeMillis())
            .put("call", whenMs).put("caller", label).put("test", false).put("text", text)
            .put("results", JSONArray().put(JSONObject().put("num", "-").put("status", "skipped").put("reason", reason))))
    }
}
