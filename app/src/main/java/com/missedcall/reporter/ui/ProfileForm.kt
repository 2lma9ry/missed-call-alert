package com.missedcall.reporter.ui

import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.missedcall.reporter.Companies
import com.missedcall.reporter.Recipients

/** Name, own phone number, company dropdown (listed companies plus "another company" with a text box). */
class ProfileForm(private val host: Host, private var draft: ProfileDraft, private val onChange: (ProfileDraft) -> Unit) {
    val view = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
    private val k = host.kit
    private val nameErr = k.error(); private val phoneErr = k.error(); private val companyErr = k.error()
    private lateinit var nameField: EditText
    private lateinit var phoneField: EditText
    private lateinit var otherField: EditText

    init {
        val s = host.s
        nameField = k.edit(s.ownerHint, draft.name).also { k.onText(it) { v -> update(draft.copy(name = v)); nameErr.visibility = View.GONE } }
        phoneField = k.edit(s.phoneHint, draft.phone, InputType.TYPE_CLASS_PHONE).also { k.onText(it) { v -> update(draft.copy(phone = v)); phoneErr.visibility = View.GONE } }
        otherField = k.edit(s.companyOtherHint, draft.companyOther).also { k.onText(it) { v -> update(draft.copy(companyOther = v)); companyErr.visibility = View.GONE } }
        otherField.visibility = if (draft.companyChoice == draft.otherChoice) View.VISIBLE else View.GONE
        val items = listOf(s.companyPick) + Companies.TOP + s.companyOtherOption
        val dropdown = k.spinner(items, draft.companyChoice) { pos ->
            if (pos != draft.companyChoice) {
                update(draft.copy(companyChoice = pos)); companyErr.visibility = View.GONE
                otherField.visibility = if (pos == draft.otherChoice) View.VISIBLE else View.GONE
                if (pos == draft.otherChoice) otherField.requestFocus()
            }
        }
        view.addView(nameField); view.addView(nameErr)
        view.addView(phoneField); view.addView(phoneErr)
        view.addView(k.tv(s.companyLabel, 16f, true).apply { setPadding(0, k.dp(12), 0, 0) })
        view.addView(dropdown); view.addView(otherField); view.addView(companyErr)
    }

    private fun update(d: ProfileDraft) { draft = d; onChange(d) }

    /** Checks the fields, shows errors under them and returns the first field with an error (null when fine). */
    fun validate(): View? {
        val s = host.s
        var first: View? = null
        fun flag(err: android.widget.TextView, text: String, at: View) { err.text = text; err.visibility = View.VISIBLE; if (first == null) first = at }
        if (draft.name.isBlank()) flag(nameErr, s.errName, nameField)
        if (draft.phone.isNotBlank() && !Recipients.isValid(draft.phone)) flag(phoneErr, s.errPhone, phoneField)
        if (draft.company().isBlank()) flag(companyErr, s.errCompany, if (draft.companyChoice == draft.otherChoice) otherField else view)
        return first
    }
}
