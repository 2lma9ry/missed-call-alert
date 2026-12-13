package com.missedcall.reporter.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import com.missedcall.reporter.Fix
import com.missedcall.reporter.Level
import com.missedcall.reporter.MonitoringControl
import com.missedcall.reporter.Perms
import com.missedcall.reporter.Reason
import com.missedcall.reporter.Reporter
import com.missedcall.reporter.Runner
import com.missedcall.reporter.StatusRules
import com.missedcall.reporter.Store

/** The top card of the dashboard: one status line (green, amber or red), one fix button, and the monitoring switch. */
class StatusCard(private val host: Host) {
    val view: LinearLayout = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
    private val k = host.kit
    private val s = host.s
    private val st = host.store
    private val title = k.tv("", 18f, true)
    private val detail = k.hint("")
    private lateinit var monitorSwitch: Switch

    private fun makeSwitch() = k.switch(s.monitoringSwitch, st.monitoring) { on ->
        if (on == st.monitoring) return@switch
        if (on) {
            if (!Perms.allGranted(host.activity, st.mode)) { monitorSwitch.isChecked = false; host.requestMissingPermissions(); return@switch }
            MonitoringControl.enable(host.activity, st)
        } else MonitoringControl.disable(host.activity, st)
        update()
    }

    init { monitorSwitch = makeSwitch(); update() }

    fun update() {
        val sms = st.mode == Store.MODE_SMS
        val missing = Perms.missing(host.activity, st.mode)
        val battery = !host.system.batteryUnrestricted()
        val status = if (sms) StatusRules.evaluateSms(st.monitoring, missing, battery)
        else StatusRules.evaluate(st.monitoring, missing, battery, st.diagAt, System.currentTimeMillis())
        val p = k.p
        val (accent, bg) = when (status.level) { Level.GREEN -> p.ok to p.okBg; Level.AMBER -> p.warn to p.warnBg; Level.RED -> p.bad to p.badBg }
        title.text = when (status.reason) {
            Reason.OK -> if (sms) s.statusSmsOn else s.statusGreen(status.minutesSinceCheck ?: 0)
            Reason.BATTERY_RESTRICTED, Reason.NO_RECENT_CHECK -> s.statusAmber
            Reason.MONITORING_OFF -> s.statusOff
            Reason.PERMISSION_MISSING -> s.statusPermission
        }
        title.setTextColor(accent)
        detail.text = when (status.reason) {
            Reason.OK -> if (sms) s.statusSmsDetail else ""
            Reason.BATTERY_RESTRICTED -> s.batteryDetail
            Reason.NO_RECENT_CHECK -> s.staleDetail(status.minutesSinceCheck)
            Reason.MONITORING_OFF -> s.statusOffDetail
            Reason.PERMISSION_MISSING -> s.missingDetail(status.missing.map { s.permName(it) })
        }
        detail.visibility = if (detail.text.isEmpty()) View.GONE else View.VISIBLE
        (title.parent as? android.view.ViewGroup)?.removeView(title)
        (detail.parent as? android.view.ViewGroup)?.removeView(detail)
        (monitorSwitch.parent as? android.view.ViewGroup)?.removeView(monitorSwitch)
        view.removeAllViews()
        val newCard = k.card(bg, accent).also { view.addView(it) }
        newCard.addView(k.row(k.dot(accent), title))
        newCard.addView(detail)
        val fixLabel = when (status.fix) {
            Fix.TURN_ON -> s.fixTurnOn; Fix.GRANT -> s.fixGrant; Fix.BATTERY -> s.fixBattery; Fix.CHECK_NOW -> s.fixCheck; Fix.NONE -> null
        }
        if (fixLabel != null) newCard.addView(k.btn(fixLabel) { fix(status.fix) })
        monitorSwitch.isChecked = st.monitoring
        newCard.addView(monitorSwitch)
    }

    private fun fix(f: Fix) = when (f) {
        Fix.TURN_ON -> {
            if (!Perms.allGranted(host.activity, st.mode)) host.requestMissingPermissions()
            else { MonitoringControl.enable(host.activity, st); update() }
        }
        Fix.GRANT -> host.requestMissingPermissions()
        Fix.BATTERY -> host.system.openBattery()
        Fix.CHECK_NOW -> { val app = host.activity.applicationContext; Runner.run { Reporter.checkAndReport(app, "manual"); host.post(0) { update() } } }
        Fix.NONE -> Unit
    }
}
