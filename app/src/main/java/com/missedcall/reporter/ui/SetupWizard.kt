package com.missedcall.reporter.ui

import android.Manifest
import android.view.View
import android.widget.LinearLayout
import com.missedcall.reporter.Device
import com.missedcall.reporter.MonitoringControl
import com.missedcall.reporter.Perms
import com.missedcall.reporter.Recipients

enum class Step { INTRO, PROFILE, PERMISSIONS, XIAOMI, RECIPIENTS, FINISH }

/** First-run setup. The Xiaomi step only exists on Xiaomi, Redmi and POCO phones. */
class SetupWizard(private val host: Host, private val xiaomi: Boolean = Device.isXiaomi()) {
    private val k = host.kit
    private val s = host.s
    private val st = host.store

    val steps: List<Step> = listOf(Step.INTRO, Step.PROFILE, Step.PERMISSIONS) +
        (if (xiaomi) listOf(Step.XIAOMI) else emptyList()) + listOf(Step.RECIPIENTS, Step.FINISH)

    /** Returns the screen for step number [index] and a function that goes one step forward or back. */
    fun build(index: Int, go: (Int) -> Unit, done: () -> Unit): View {
        val step = steps[index.coerceIn(0, steps.size - 1)]
        return k.page {
            addView(k.tv(s.stepOf(index + 1, steps.size), 14f, color = k.p.hint))
            when (step) {
                Step.INTRO -> {
                    addView(k.header(s.appName, 28f))
                    addView(k.tv(s.introText, 18f))
                    addView(k.btn(s.start) { go(index + 1) })
                }
                Step.PROFILE -> profile(index, go)
                Step.PERMISSIONS -> permissions(index, go)
                Step.XIAOMI -> xiaomiStep(index, go)
                Step.RECIPIENTS -> recipients(index, go)
                Step.FINISH -> finish(done)
            }
            if (index > 0) addView(k.link(s.back) { go(index - 1) })
        }
    }

    private fun LinearLayout.profile(index: Int, go: (Int) -> Unit) {
        addView(k.tv(s.profileTitle, 24f, true))
        addView(k.tv(s.profileIntro))
        val d = Drafts.wizardProfile ?: ProfileDraft.from(host.profile.load()).also { Drafts.wizardProfile = it }
        val form = ProfileForm(host, d) { Drafts.wizardProfile = it }
        addView(form.view)
        addView(k.btn(s.next) {
            val bad = form.validate()
            if (bad != null) { k.scrollTo(bad); return@btn }
            host.profile.save((Drafts.wizardProfile ?: d).toProfile())
            go(index + 1)
        })
    }

    private fun LinearLayout.permissions(index: Int, go: (Int) -> Unit) {
        addView(k.tv(s.permsTitle, 24f, true))
        addView(k.tv(s.permsIntro))
        for (p in Perms.required) {
            val ok = Perms.has(host.activity, p)
            addView(k.tv((if (ok) "✔  " else "✖  ") + s.permName(p), 17f, color = if (ok) k.p.ok else k.p.bad))
        }
        if (!Perms.allGranted(host.activity)) addView(k.btn(s.grantAll) { host.requestMissingPermissions() })
        if (!xiaomi) batteryRow()
        if (!Perms.has(host.activity, Manifest.permission.SEND_SMS) && st.permAsked(Manifest.permission.SEND_SMS)) {
            val c = k.card(k.p.warnBg, k.p.warn)
            c.addView(k.tv(s.restrictedTitle, 16f, true, k.p.warn))
            c.addView(k.tv(s.restrictedHelp, 15f))
            c.addView(k.outline(s.openAppInfo) { host.system.openAppInfo() })
            addView(c)
        }
        val err = k.error(); addView(err)
        addView(k.btn(s.next) {
            if (!Perms.allGranted(host.activity)) { err.text = s.permsFirst; err.visibility = View.VISIBLE } else go(index + 1)
        })
    }

    private fun LinearLayout.batteryRow() {
        val ok = host.system.batteryUnrestricted()
        val c = k.card()
        c.addView(k.tv((if (ok) "✔  " else "•  ") + s.batteryRecommended, 16f))
        if (!ok) c.addView(k.outline(s.batterySettings) { host.system.openBattery() })
        addView(c)
    }

    private fun LinearLayout.xiaomiStep(index: Int, go: (Int) -> Unit) {
        addView(k.tv(s.xiaomiTitle, 24f, true))
        addView(k.tv(s.xiaomiIntro))
        val auto = Drafts.autostartTapped
        val battery = Drafts.batteryTapped || host.system.batteryUnrestricted()
        addView(bigButton(s.autostartBtn, auto) { Drafts.autostartTapped = true; host.system.openAutostart() })
        addView(bigButton(s.batteryBtn, battery) { Drafts.batteryTapped = true; host.system.openBattery() })
        addView(k.hint(s.batteryHow))
        val err = k.error(); addView(err)
        addView(k.btn(s.next) {
            if (!(Drafts.autostartTapped && (Drafts.batteryTapped || host.system.batteryUnrestricted()))) {
                err.text = s.xiaomiFirst; err.visibility = View.VISIBLE
            } else go(index + 1)
        })
    }

    private fun bigButton(label: String, done: Boolean, onClick: () -> Unit): View {
        val b = k.btn(if (done) "✔  $label  ·  ${s.doneMark}" else label, onClick)
        b.minimumHeight = k.dp(64); b.textSize = 18f
        return b
    }

    private fun LinearLayout.recipients(index: Int, go: (Int) -> Unit) {
        addView(k.tv(s.recipientsStepTitle, 24f, true))
        addView(k.tv(s.recipientsLabel, 16f, true))
        val editor = RecipientsEditor(host, "recipient", 4, { s.numberHint(it + 1, it == 0) }, { Drafts.wizardRecipients }) { Drafts.wizardRecipients = it }
        addView(editor.view)
        addView(SimPicker.build(host, Drafts.wizardSim) { Drafts.wizardSim = it })
        addView(k.btn(s.next) {
            val r = Recipients.validate(Drafts.wizardRecipients, requireOne = true)
            val bad = editor.showErrors(r.errors)
            if (bad != null) { k.scrollTo(bad); return@btn }
            st.recipients = r.numbers; st.sim = Drafts.wizardSim
            go(index + 1)
        })
    }

    private fun LinearLayout.finish(done: () -> Unit) {
        addView(k.tv(s.finishTitle, 24f, true))
        addView(k.tv(s.finishLine1, 18f, true))
        addView(k.tv(s.finishTest(st.recipients.joinToString(", "))))
        addView(k.btn(s.finishBtn) {
            MonitoringControl.enable(host.activity, st)   // BASELINE: nothing older than this moment is ever reported
            st.setupDone = true
            Drafts.clearWizard()
            done()
        })
    }
}
