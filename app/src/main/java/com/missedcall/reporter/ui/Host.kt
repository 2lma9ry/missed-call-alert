package com.missedcall.reporter.ui

import android.app.Activity
import android.widget.TextView
import com.missedcall.reporter.ProfileRepository
import com.missedcall.reporter.Store
import com.missedcall.reporter.Strings

enum class Screen { DASH, SETTINGS, TERMS }

/** What the screens may ask of the activity that hosts them. Implemented by MainActivity. */
interface Host {
    val activity: Activity
    val store: Store
    val s: Strings
    val kit: Kit
    val profile: ProfileRepository
    val system: SystemSettings

    /** Opens a screen with a slide animation. */
    fun show(screen: Screen, forward: Boolean = true)
    /** Rebuilds the current screen in place. */
    fun render()
    fun toast(message: String)
    fun post(delayMs: Long, action: () -> Unit)

    /** Asks for every missing permission in one go (or opens App info when Android will not ask again). */
    fun requestMissingPermissions()
    fun askPermission(permission: String)

    fun pickContact(kind: String, index: Int)
    /** Registers who receives the number picked for contact-picker requests of [kind]. */
    /** Hands a picked number to the editor registered for [kind]. */
    fun deliverPicked(kind: String, index: Int, number: String)
    fun onPicked(kind: String, handler: (Int, String) -> Unit)

    fun runTest(output: TextView)
    fun retry(entryId: String)
    fun changeLanguage(code: String)
    fun changeTheme(mode: String)
    /** Switches between missed-call reports and SMS forwarding, asking for the permissions the new mode needs. */
    fun changeMode(mode: String)
    /** Goes back from Settings, asking before unsaved changes are thrown away. */
    fun leaveSettings()

    /** Records that the user accepted the current terms and continues into the app. */
    fun acceptTerms()
}
