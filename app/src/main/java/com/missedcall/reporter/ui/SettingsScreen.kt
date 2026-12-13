package com.missedcall.reporter.ui

import android.app.TimePickerDialog
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.missedcall.reporter.MonitorService
import com.missedcall.reporter.Policy
import com.missedcall.reporter.Recipients
import com.missedcall.reporter.Store
import com.missedcall.reporter.Strings
import com.missedcall.reporter.Tpl
import com.missedcall.reporter.ThemeMode

/**
 * Settings. Everything edited here lives in [Drafts.settings] until Save is tapped, so the screen can be rebuilt at any
 * time (language, dark mode, contact picker) without losing input. Leaving with unsaved changes asks first.
 * Language and appearance apply at once and are not part of the draft.
 */
class SettingsScreen(private val host: Host) {
    private val k = host.kit
    private val s = host.s
    private val st = host.store

    private fun draft(): SettingsDraft = Drafts.settings ?: SettingsDraft.from(st, host.profile.load()).also {
        Drafts.settings = it; Drafts.settingsSnapshot = it
    }
    private fun edit(f: (SettingsDraft) -> SettingsDraft) { Drafts.settings = f(draft()) }

    fun build(): View = k.page(onSwipe = { forward -> if (!forward) host.leaveSettings() }) {
        val d = draft()
        addView(k.header(s.settings, 22f))

        addView(k.section(s.languageTitle))
        addView(k.segmented(Strings.LANG_NAMES, Strings.LANGS.indexOf(st.lang).coerceAtLeast(0)) { host.changeLanguage(Strings.LANGS[it]) })
        addView(k.section(s.themeTitle))
        val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
        addView(k.segmented(listOf(s.themeSystem, s.themeLight, s.themeDark), modes.indexOf(st.theme).coerceAtLeast(0)) { host.changeTheme(modes[it]) })

        addView(k.section(s.modeTitle))
        val smsMode = st.mode == Store.MODE_SMS
        addView(k.segmented(listOf(s.modeCalls, s.modeSms), if (smsMode) 1 else 0) { host.changeMode(if (it == 1) Store.MODE_SMS else Store.MODE_CALLS) })
        addView(k.hint(if (smsMode) s.modeSmsHint else s.modeCallsHint))

        addView(k.section(s.profileTitle))
        val profile = ProfileForm(host, d.profile) { p -> edit { it.copy(profile = p) } }
        addView(profile.view)

        addView(k.section(s.recipientsLabel))
        val recipients = RecipientsEditor(host, "recipient", 4, { s.numberHint(it + 1, it == 0) }, { draft().recipients }) { l -> edit { it.copy(recipients = l) } }
        addView(recipients.view)
        addView(SimPicker.build(host, d.sim) { v -> edit { it.copy(sim = v) } })

        addView(k.section(s.templateTitle))
        val tpl = k.edit("", if (smsMode) d.smsTemplate else d.template, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE).apply { gravity = Gravity.TOP or Gravity.START; minLines = 2 }
        val preview = k.tv("", 15f); val tooLong = k.tv(s.previewTooLong, 14f, true, k.p.bad); val tplErr = k.error()
        fun updatePreview() {
            val p = draft().profile
            val current = if (smsMode) draft().smsTemplate else draft().template
            val rendered = Tpl.render(current, p.name.trim(), p.company(), s.previewName, "+201000000000", System.currentTimeMillis(),
                if (smsMode) s.previewSmsText else "")
            preview.text = s.preview(rendered)
            tooLong.visibility = if (Tpl.count(rendered).second > 1) View.VISIBLE else View.GONE
        }
        k.onText(tpl) { v ->
            if (smsMode) edit { it.copy(smsTemplate = v) } else edit { it.copy(template = v) }
            tplErr.visibility = View.GONE; updatePreview()
        }
        addView(tpl)
        if (smsMode) addView(k.hint(s.smsTemplateHint))
        addView(tplErr); addView(preview); addView(tooLong); updatePreview()

        addView(k.section(s.sendingOptions))
        addView(k.switch(s.activeSwitch, d.activeOn) { v -> edit { it.copy(activeOn = v) } })
        addView(k.hint(s.activeHint))
        addView(k.row(k.tv(s.from + " ", 16f), timeButton(d.activeStart) { v -> edit { it.copy(activeStart = v) } },
            k.tv(" " + s.to + " ", 16f), timeButton(d.activeEnd) { v -> edit { it.copy(activeEnd = v) } }))
        addView(k.switch(s.mergeSwitch, d.mergeOn) { v -> edit { it.copy(mergeOn = v) } }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = k.dp(12) })
        addView(k.hint(s.mergeHint))
        addView(k.switch(s.capSwitch, d.capOn) { v -> edit { it.copy(capOn = v) } })
        val capEd = k.edit(s.capCountHint, d.capMax, InputType.TYPE_CLASS_NUMBER); val capErr = k.error()
        k.onText(capEd) { v -> edit { it.copy(capMax = v) }; capErr.visibility = View.GONE }
        addView(capEd); addView(capErr)
        addView(k.hint(s.capHint))

        // ---- Advanced fold: important numbers ----
        val fold = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
        val important = RecipientsEditor(host, "important", 5, { s.importantHint(it + 1) }, { draft().important }) { l -> edit { it.copy(important = l) } }
        fold.addView(k.tv(s.importantLabel, 17f, true))
        fold.addView(k.hint(s.importantHelp))
        fold.addView(important.view)
        fold.visibility = if (Drafts.advancedOpen) View.VISIBLE else View.GONE
        val toggle = k.outline(s.advanced + if (Drafts.advancedOpen) " ▲" else " ▼") {}
        toggle.setOnClickListener {
            Drafts.advancedOpen = !Drafts.advancedOpen
            fold.visibility = if (Drafts.advancedOpen) View.VISIBLE else View.GONE
            toggle.text = s.advanced + if (Drafts.advancedOpen) " ▲" else " ▼"
            if (Drafts.advancedOpen) Motion.fadeIn(fold, 0, 6f)
        }
        addView(toggle); addView(fold)

        addView(k.btn(s.save) {
            val cur = draft()
            var first: View? = profile.validate()
            val rec = Recipients.validate(cur.recipients, requireOne = true)
            recipients.showErrors(rec.errors)?.let { if (first == null) first = it }
            val imp = Recipients.validate(cur.important, requireOne = false)
            important.showErrors(imp.errors)?.let { if (first == null) { Drafts.advancedOpen = true; fold.visibility = View.VISIBLE; first = it } }
            if (smsMode && cur.smsTemplate.isBlank()) { tplErr.text = s.templateError; tplErr.visibility = View.VISIBLE; if (first == null) first = tpl }
            if (!smsMode && cur.template.isBlank()) { tplErr.text = s.templateError; tplErr.visibility = View.VISIBLE; if (first == null) first = tpl }
            val cap = cur.capMax.trim().toIntOrNull()
            if (cur.capOn && (cap == null || cap < 1 || cap > 1000)) { capErr.text = s.errCap; capErr.visibility = View.VISIBLE; if (first == null) first = capEd }
            first?.let { k.scrollTo(it); return@btn }
            host.profile.save(cur.profile.toProfile())
            st.recipients = rec.numbers; st.sim = cur.sim; st.template = cur.template; st.smsTemplate = cur.smsTemplate
            st.activeOn = cur.activeOn; st.activeStart = cur.activeStart; st.activeEnd = cur.activeEnd
            st.mergeOn = cur.mergeOn; st.capOn = cur.capOn
            if (cap != null && cap in 1..1000) st.capMax = cap
            st.important = imp.numbers.distinct()
            if (st.monitoring) MonitorService.start(host.activity)
            Drafts.clearSettings()
            host.toast(s.saved); host.show(Screen.DASH, false)
        })
        addView(k.link(s.termsTitle) { host.show(Screen.TERMS, true) })
        addView(k.link(s.back) { host.leaveSettings() })
    }

    private fun timeButton(initial: Int, onSet: (Int) -> Unit) = run {
        var cur = initial
        k.outline(Policy.hhmm(cur)) {}.also { b ->
            b.layoutParams = LinearLayout.LayoutParams(-2, -2)
            b.setOnClickListener {
                TimePickerDialog(host.activity, { _, h, m -> cur = h * 60 + m; b.text = Policy.hhmm(cur); onSet(cur) }, cur / 60, cur % 60, true).show()
            }
        }
    }
}
