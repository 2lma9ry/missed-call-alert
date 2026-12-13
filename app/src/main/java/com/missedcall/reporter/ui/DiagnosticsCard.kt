package com.missedcall.reporter.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.LinearLayout
import com.missedcall.reporter.Perms
import com.missedcall.reporter.Reporter
import com.missedcall.reporter.Runner
import com.missedcall.reporter.Store
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Technical details for finding out why a call was not detected. */
class DiagnosticsCard(private val host: Host) {
    val view: LinearLayout = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
    private val k = host.kit
    private val s = host.s
    private val st = host.store

    init { build() }

    private fun fmt(ms: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))

    private fun shownText(): String {
        val sms = st.mode == Store.MODE_SMS
        val b = StringBuilder()
        b.append(s.diagMode).append(if (sms) s.modeSms else s.modeCalls).append('\n')
        b.append(s.diagMonitoring).append(if (st.monitoring) s.on else s.off).append('\n')
        b.append(s.diagMissing).append(Perms.missing(host.activity, st.mode).map { s.permName(it) }.ifEmpty { listOf(s.none) }.joinToString(", ")).append('\n')
        if (sms) {
            b.append(s.diagLastSms).append(if (st.smsAt == 0L) s.diagNever else fmt(st.smsAt))
        } else {
            b.append(s.diagLastCheck).append(if (st.diagAt == 0L) s.diagNever else fmt(st.diagAt) + " (" + s.diagSource(st.diagSource) + ")").append('\n')
            b.append(s.diagChecks).append(st.diagChecks).append('\n')
            b.append(s.diagRows).append(if (st.diagRows < 0) "-" else st.diagRows.toString()).append('\n')
            b.append(s.diagNewest).append(st.diagNewest.ifEmpty { "-" }).append('\n')
            b.append(s.diagFound).append(st.diagFound)
            if (st.monitoring && st.baseline > 0) b.append('\n').append(s.diagWatching).append(fmt(st.baseline))
        }
        if (st.diagNote.isNotEmpty()) b.append('\n').append(s.diagNoteLabel).append(s.diagNote(st.diagNote))
        if (st.warnAt > 0) b.append('\n').append(s.diagWarning).append(fmt(st.warnAt))
        return b.toString()
    }

    private fun build() {
        val card = k.card()
        card.addView(k.tv(s.diagTitle, 16f, true))
        val text = shownText()
        card.addView(k.tv(text, 14f, color = k.p.hint))
        val out = k.tv("", 14f)
        if (st.mode != Store.MODE_SMS) card.addView(k.btn(s.checkNow) {
            out.text = s.checking
            val app = host.activity.applicationContext
            Runner.run { Reporter.checkAndReport(app, "manual"); host.post(0) { host.render() } }
        })
        card.addView(k.outline(s.copy) {
            // the copy also carries the raw English note, so a maintainer can search the code for it
            val raw = if (st.diagNote.isNotEmpty()) "\nraw note: ${st.diagNote}" else ""
            val clip = host.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clip.setPrimaryClip(ClipData.newPlainText("Missed Call Alert", "Missed Call Alert ${com.missedcall.reporter.BuildConfig.VERSION_NAME}\n$text$raw"))
            host.toast(s.copied)
        })
        card.addView(k.outline(s.autostartOpen) { host.system.openAutostart() })
        card.addView(k.outline(s.batteryOpen) { host.system.openBattery() })
        card.addView(out)
        view.addView(card)
    }
}
