package com.missedcall.reporter.ui

import android.view.View
import android.widget.LinearLayout
import com.missedcall.reporter.Sims

/** "Send SMS from" dropdown: system default, SIM 1, SIM 2. */
object SimPicker {
    fun label(host: Host, slot: Int): String = host.s.simName(slot, Sims.subs(host.activity)[slot]?.second ?: "")

    fun build(host: Host, selected: Int, onChange: (Int) -> Unit): View {
        val k = host.kit
        val box = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, k.dp(8), 0, 0) }
        box.addView(k.tv(host.s.simLabel, 16f, true))
        box.addView(k.spinner(listOf(host.s.simDefault, label(host, 1), label(host, 2)), selected.coerceIn(0, 2), onChange))
        return box
    }
}
