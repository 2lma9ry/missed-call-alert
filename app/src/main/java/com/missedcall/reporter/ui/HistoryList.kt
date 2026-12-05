package com.missedcall.reporter.ui

import android.view.View
import android.widget.LinearLayout
import com.missedcall.reporter.CallEntry
import com.missedcall.reporter.Day
import com.missedcall.reporter.HistoryModel
import com.missedcall.reporter.Outcome
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Recent reports grouped by day, one line per call. Tap a line for per-recipient detail. Failed calls get a Retry button. */
class HistoryList(private val host: Host) {
    val view = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
    private val k = host.kit
    private val s = host.s

    init { rebuild() }

    fun rebuild() {
        view.removeAllViews()
        val all = HistoryModel.parse(host.store.history()).sortedByDescending { it.time }
        view.addView(k.tv(s.recentReports, 18f, true).apply { setPadding(0, k.dp(12), 0, k.dp(4)) })
        if (all.isEmpty()) { view.addView(k.hint(s.noReports)); return }
        val shown = all.take(Drafts.historyShown)
        for (g in HistoryModel.group(shown, System.currentTimeMillis())) {
            val label = when (g.day) {
                Day.TODAY -> s.today; Day.YESTERDAY -> s.yesterday
                Day.OLDER -> SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(g.startOfDay))
            }
            view.addView(k.tv(label, 14f, true, k.p.hint).apply { setPadding(0, k.dp(10), 0, k.dp(2)) })
            for (e in g.entries) view.addView(row(e))
        }
        if (all.size > shown.size) view.addView(k.outline(s.showMore) { Drafts.historyShown += 20; rebuild() })
        // Rows fade in one after another so a new report lands softly instead of jumping into place.
        Motion.stagger(view, 10)
    }

    private fun row(e: CallEntry): View {
        val p = k.p
        val failed = e.outcome == Outcome.FAILED
        val card = if (failed) k.card(p.badBg, p.bad) else k.card()
        val (mark, color) = when (e.outcome) {
            Outcome.SENT -> "✔" to p.ok; Outcome.FAILED -> "✖" to p.bad; Outcome.PENDING -> "…" to p.hint; Outcome.SKIPPED -> "–" to p.hint
        }
        val name = if (e.test) s.testCaller + "  (" + s.testTag + ")" else com.missedcall.reporter.showNum(e.caller)
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(e.time))
        val head = k.row(
            k.tv(name, 16f, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) },
            k.tv(time, 14f, color = p.hint).apply { setPadding(k.dp(8), 0, k.dp(10), 0) },
            k.tv(mark, 20f, true, color))
        card.addView(head)
        if (failed) {
            e.deliveries.firstOrNull { it.status == "failed" }?.let { card.addView(k.tv(s.reason(it.reason), 14f, color = p.bad)) }
            card.addView(k.small(s.retry, p.bad) { host.retry(e.id) })
        }
        val detail = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
        for (d in e.deliveries) detail.addView(k.tv(deliveryLine(d), 14f, color = if (d.status == "failed") p.bad else p.hint))
        val open = e.id in Drafts.historyExpanded
        detail.visibility = if (open) View.VISIBLE else View.GONE
        card.addView(detail)
        Motion.pressable(card)
        head.setOnClickListener {
            val show = detail.visibility != View.VISIBLE
            if (show) Drafts.historyExpanded.add(e.id) else Drafts.historyExpanded.remove(e.id)
            detail.visibility = if (show) View.VISIBLE else View.GONE
            if (show) Motion.fadeIn(detail, 0, 4f)
        }
        return card
    }

    private fun deliveryLine(d: com.missedcall.reporter.Delivery): String {
        val status = when (d.status) { "sent" -> s.deliverySent; "failed" -> s.deliveryFailed; "skipped" -> s.deliverySkipped; else -> s.deliveryPending }
        val why = s.reason(d.reason)
        if (d.status == "skipped") return status + if (why.isNotEmpty()) ": $why" else ""
        return com.missedcall.reporter.showNum(d.num) + ": " + status + if (why.isNotEmpty()) " ($why)" else ""
    }
}
