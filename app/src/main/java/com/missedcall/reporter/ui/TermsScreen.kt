package com.missedcall.reporter.ui

import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import com.missedcall.reporter.R
import com.missedcall.reporter.Strings

/**
 * The terms screen. On first run (and whenever [com.missedcall.reporter.Terms.VERSION] changes) the user must tick the
 * checkbox before continuing; opened from Settings it is read-only.
 */
class TermsScreen(private val host: Host, private val readOnly: Boolean) {
    private val k = host.kit
    private val s = host.s

    /** The terms text for the language the app is set to. Each language has its own resource. */
    private val bodyRes = when (host.store.lang) {
        Strings.EN_CODE -> R.string.terms_body_en
        Strings.FR_CODE -> R.string.terms_body_fr
        else -> R.string.terms_body
    }

    fun build(): View = k.page(onSwipe = { forward -> if (readOnly && !forward) host.show(Screen.SETTINGS, false) }) {
        addView(k.header(s.termsTitle, 22f))
        addView(k.tv(host.activity.getString(bodyRes), 15f, color = k.p.text)
            .apply {
                gravity = Gravity.START or Gravity.TOP
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                setPadding(0, k.dp(8), 0, k.dp(8))
            })
        if (readOnly) {
            addView(k.link(s.back) { host.show(Screen.SETTINGS, false) })
        } else {
            val cb = CheckBox(host.activity).apply {
                text = s.termsCheck; textSize = 16f; setTextColor(k.p.text)
                buttonTintList = ColorStateList.valueOf(k.p.primary)
                setPadding(0, k.dp(12), 0, k.dp(12))
            }
            val err = k.error().apply { text = s.termsMustAccept }
            val go = k.btn(s.termsAccept) { if (cb.isChecked) host.acceptTerms() else err.visibility = View.VISIBLE }
            go.isEnabled = cb.isChecked
            go.alpha = if (cb.isChecked) 1f else 0.55f
            cb.setOnCheckedChangeListener { _, on ->
                go.isEnabled = on
                go.alpha = if (on) 1f else 0.55f
                if (on) err.visibility = View.GONE
            }
            addView(cb)
            addView(err)
            addView(go)
        }
    }
}
