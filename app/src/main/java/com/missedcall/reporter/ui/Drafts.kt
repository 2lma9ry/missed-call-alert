package com.missedcall.reporter.ui

import com.missedcall.reporter.Companies
import com.missedcall.reporter.Profile
import com.missedcall.reporter.Store

/** Profile fields being edited. [companyChoice]: 0 = nothing chosen, 1..TOP.size = a listed company, TOP.size + 1 = other. */
data class ProfileDraft(val name: String, val phone: String, val companyChoice: Int, val companyOther: String) {
    val otherChoice get() = Companies.TOP.size + 1
    fun company(): String = when {
        companyChoice in 1..Companies.TOP.size -> Companies.TOP[companyChoice - 1]
        companyChoice == otherChoice -> companyOther.trim()
        else -> ""
    }
    fun toProfile() = Profile(name.trim(), phone.trim(), company())

    companion object {
        fun from(p: Profile): ProfileDraft {
            val idx = Companies.TOP.indexOf(p.company)
            return when {
                idx >= 0 -> ProfileDraft(p.name, p.phone, idx + 1, "")
                p.company.isBlank() -> ProfileDraft(p.name, p.phone, 0, "")
                else -> ProfileDraft(p.name, p.phone, Companies.TOP.size + 1, p.company)
            }
        }
    }
}

/** Everything on the Settings screen that is saved with the Save button. */
data class SettingsDraft(
    val profile: ProfileDraft, val recipients: List<String>, val sim: Int, val template: String,
    val activeOn: Boolean, val activeStart: Int, val activeEnd: Int, val mergeOn: Boolean,
    val capOn: Boolean, val capMax: String, val important: List<String>, val smsTemplate: String = ""
) {
    /** Same draft without empty rows, used to tell whether anything really changed. */
    fun normalized() = copy(
        recipients = recipients.map { it.trim() }.filter { it.isNotEmpty() },
        important = important.map { it.trim() }.filter { it.isNotEmpty() },
        profile = profile.copy(name = profile.name.trim(), phone = profile.phone.trim(), companyOther = profile.companyOther.trim()))

    companion object {
        fun from(st: Store, profile: Profile) = SettingsDraft(
            ProfileDraft.from(profile), st.recipients.ifEmpty { listOf("") }, st.sim, st.template,
            st.activeOn, st.activeStart, st.activeEnd, st.mergeOn, st.capOn, st.capMax.toString(),
            st.important.ifEmpty { listOf("") }, st.smsTemplate)
    }
}

/**
 * Edits that must survive the screen being rebuilt (language change, dark mode switch, returning from the
 * contact picker or a permission dialog). Lives in memory for the life of the process.
 */
object Drafts {
    var settings: SettingsDraft? = null
    var settingsSnapshot: SettingsDraft? = null
    var advancedOpen = false

    var wizardProfile: ProfileDraft? = null
    var wizardRecipients: List<String> = listOf("")
    var wizardSim = 0
    var autostartTapped = false
    var batteryTapped = false

    const val HISTORY_PAGE = 5
    var historyShown = HISTORY_PAGE
    val historyExpanded = HashSet<String>()

    val settingsDirty get() = settings?.normalized() != settingsSnapshot?.normalized()

    fun clearSettings() { settings = null; settingsSnapshot = null; advancedOpen = false }
    fun clearWizard() { wizardProfile = null; wizardRecipients = listOf(""); wizardSim = 0; autostartTapped = false; batteryTapped = false }
}
