package com.missedcall.reporter.ui

import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.missedcall.reporter.ContactNames
import com.missedcall.reporter.Policy
import com.missedcall.reporter.Store
import com.missedcall.reporter.showNum

/** Main screen: status, recipients, test button, one-line summary, history, advanced diagnostics. */
class DashboardScreen(private val host: Host) {
    private val k = host.kit
    private val s = host.s
    private val st = host.store
    private lateinit var status: StatusCard

    fun build(autoTest: Boolean): View = k.page(onSwipe = { forward -> if (forward) host.show(Screen.SETTINGS, true) }) {
        addView(k.header(s.appName, 22f, k.onBrandButton(s.settings) { host.show(Screen.SETTINGS, true) }))
        status = StatusCard(host)
        addView(status.view)
        addView(modeLine())
        addView(recipientsCard())
        val result = k.tv("", 14f)
        addView(k.btn(s.testBtn) { host.runTest(result) })
        addView(result)
        addView(summaryRow())
        addView(HistoryList(host).view)
        val diag = DiagnosticsCard(host).view
        diag.visibility = View.GONE
        val toggle = k.outline(s.advanced + " ▼") {}
        toggle.setOnClickListener {
            val show = diag.visibility != View.VISIBLE
            diag.visibility = if (show) View.VISIBLE else View.GONE
            toggle.text = s.advanced + if (show) " ▲" else " ▼"
            if (show) Motion.fadeIn(diag, 0, 6f)
        }
        addView(toggle); addView(diag)
        if (autoTest) host.post(400) { host.runTest(result) }
    }

    fun refreshStatus() { if (::status.isInitialized) status.update() }

    /** One tappable line telling which mode is on, since the app can watch calls or messages. */
    private fun modeLine(): View {
        val name = if (st.mode == Store.MODE_SMS) s.modeSms else s.modeCalls
        val line = k.tv(s.modeLine(name) + "  ›", 14f, color = k.p.hint)
        line.setPadding(k.dp(4), k.dp(2), k.dp(4), k.dp(6))
        line.setOnClickListener { host.show(Screen.SETTINGS, true) }
        return line
    }

    private fun recipientsCard(): View {
        val c = k.card()
        c.addView(k.tv(s.recipientsLabel, 14f, color = k.p.hint))
        for (r in st.recipients) {
            val name = ContactNames.lookup(host.activity, r)
            c.addView(k.tv(if (name != null) "$name  ·  ${showNum(r)}" else showNum(r), 17f))
        }
        val simName = when (st.sim) { 1, 2 -> SimPicker.label(host, st.sim); else -> s.simDefaultShort }
        c.addView(k.tv(if (simName == s.simDefaultShort) simName else s.simLine(simName), 15f, color = k.p.hint))
        return c
    }

    /** The old summary card, collapsed into a single tappable line that opens Settings. */
    private fun summaryRow(): View {
        val sent = st.sentToday()
        val hours = if (st.activeOn) showNum(Policy.hhmm(st.activeStart) + " - " + Policy.hhmm(st.activeEnd)) else s.hoursAllDay
        val limit = st.capOn && sent + st.recipients.size > st.capMax
        val line: TextView = k.tv(
            (if (limit) s.limitReached + "  ·  " else "") + s.summaryLine(sent, if (st.capOn) st.capMax else null, hours) + "  ›",
            14f, color = if (limit) k.p.bad else k.p.hint)
        line.setPadding(k.dp(4), k.dp(12), k.dp(4), k.dp(12))
        line.setOnClickListener { host.show(Screen.SETTINGS, true) }
        return line
    }
}
