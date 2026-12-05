package com.missedcall.reporter.ui

import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.missedcall.reporter.ContactNames
import com.missedcall.reporter.R
import com.missedcall.reporter.Recipients

/**
 * One number field, a small contacts icon next to it, the contact name under it when known, an error line under it,
 * and an "Add another number" button until [max] fields exist. The numbers live in the caller's draft through [get] and [set].
 */
class RecipientsEditor(
    private val host: Host, private val kind: String, private val max: Int,
    private val hintFor: (index: Int) -> String,
    private val get: () -> List<String>, private val set: (List<String>) -> Unit
) {
    val view = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
    private val fields = ArrayList<EditText>()
    private val errors = ArrayList<TextView>()

    init { host.onPicked(kind) { i, number -> fields.getOrNull(i)?.let { it.setText(number); it.setSelection(it.text.length) } }; build() }

    private fun build() {
        val k = host.kit
        view.removeAllViews(); fields.clear(); errors.clear()
        if (get().isEmpty()) set(listOf(""))
        val list = get()
        for (i in list.indices) {
            val e = k.edit(hintFor(i), list[i], InputType.TYPE_CLASS_PHONE).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            val pick = ImageButton(host.activity).apply {
                setImageResource(R.drawable.ic_contact); imageTintList = android.content.res.ColorStateList.valueOf(k.p.hint)
                setBackgroundColor(android.graphics.Color.TRANSPARENT); contentDescription = host.s.contactsIcon
                layoutParams = LinearLayout.LayoutParams(k.dp(44), k.dp(44))
                setOnClickListener { host.pickContact(kind, i) }
            }
            val name = k.hint("").apply { visibility = View.GONE }
            val err = k.error()
            k.onText(e) { v ->
                set(get().toMutableList().also { l -> if (i < l.size) l[i] = v })
                val n = ContactNames.lookup(host.activity, v)
                name.text = n ?: ""; name.visibility = if (n == null) View.GONE else View.VISIBLE
                err.visibility = View.GONE
            }
            val cells = mutableListOf<View>(e, pick)
            if (list.size > 1) {
                cells.add(ImageButton(host.activity).apply {
                    setImageResource(R.drawable.ic_close)
                    imageTintList = android.content.res.ColorStateList.valueOf(k.p.hint)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    contentDescription = host.s.removeNumber
                    layoutParams = LinearLayout.LayoutParams(k.dp(40), k.dp(40))
                    setOnClickListener {
                        set(get().toMutableList().also { l -> if (i < l.size) l.removeAt(i) })
                        build()
                    }
                })
            }
            view.addView(k.row(*cells.toTypedArray())); view.addView(name); view.addView(err)
            fields.add(e); errors.add(err)
            ContactNames.lookup(host.activity, list[i])?.let { name.text = it; name.visibility = View.VISIBLE }
        }
        if (list.size < max) view.addView(k.outline(host.s.addAnother) {
            set(get() + ""); build(); fields.last().requestFocus()
        })
    }

    /** Shows [errs] (index to error) under the matching fields and returns the first field that has an error. */
    fun showErrors(errs: Map<Int, Recipients.Error>): View? {
        errors.forEachIndexed { i, tv ->
            val e = errs[i]
            tv.text = when (e) {
                Recipients.Error.EMPTY -> host.s.errEmpty
                Recipients.Error.INVALID -> host.s.errInvalid
                Recipients.Error.DUPLICATE -> host.s.errDuplicate
                null -> ""
            }
            tv.visibility = if (e == null) View.GONE else View.VISIBLE
        }
        return errs.keys.minOrNull()?.let { fields.getOrNull(it) }
    }
}
