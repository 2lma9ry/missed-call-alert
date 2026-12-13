package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import android.widget.Toast
import com.missedcall.reporter.ui.ContactPicker
import com.missedcall.reporter.ui.DashboardScreen
import com.missedcall.reporter.ui.Drafts
import com.missedcall.reporter.ui.Host
import com.missedcall.reporter.ui.Kit
import com.missedcall.reporter.ui.Motion
import com.missedcall.reporter.ui.Palette
import com.missedcall.reporter.ui.Screen
import com.missedcall.reporter.ui.SettingsScreen
import com.missedcall.reporter.ui.SetupWizard
import com.missedcall.reporter.ui.SystemSettings
import com.missedcall.reporter.ui.TermsScreen

/**
 * The only activity. It owns navigation (setup wizard, dashboard, settings), the theme, permission and
 * contact-picker plumbing, and builds one screen class at a time. See ARCHITECTURE.md.
 */
class MainActivity : Activity(), Host {
    companion object {
        const val RC_PICK_CONTACT = 4201
        private const val KEY_SCREEN = "screen"
        private const val KEY_STEP = "step"
    }

    private val ui = Handler(Looper.getMainLooper())
    private var screen = Screen.DASH
    private var wizardStep = 0
    private var autoTestPending = false
    private var dashboard: DashboardScreen? = null
    private var poll: Runnable? = null
    private val statusTick = object : Runnable {
        override fun run() { dashboard?.refreshStatus(); ui.postDelayed(this, 30_000) }
    }
    private val pickHandlers = HashMap<String, (Int, String) -> Unit>()
    private lateinit var picker: ContactPicker

    // ---------- Host ----------
    override val activity: Activity get() = this
    override lateinit var store: Store
    override lateinit var s: Strings
    override lateinit var kit: Kit
    override lateinit var profile: ProfileRepository
    override lateinit var system: SystemSettings

    override fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    override fun post(delayMs: Long, action: () -> Unit) { ui.postDelayed({ action() }, delayMs) }

    // ---------- lifecycle ----------
    override fun onCreate(b: Bundle?) {
        store = Store(this)
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (ThemeMode.isDark(store.theme, night)) setTheme(R.style.AppTheme_Dark)
        super.onCreate(b)
        profile = ProfileRepository(store)
        system = SystemSettings(this)
        picker = ContactPicker(this, RC_PICK_CONTACT)
        if (b != null) {
            screen = Screen.values().getOrElse(b.getInt(KEY_SCREEN)) { Screen.DASH }
            wizardStep = b.getInt(KEY_STEP)
        }
        render()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt(KEY_SCREEN, screen.ordinal); out.putInt(KEY_STEP, wizardStep)
    }

    override fun onResume() {
        super.onResume()
        if (store.setupDone && store.monitoring && Perms.allGranted(this, store.mode)) {
            if (store.mode == Store.MODE_SMS) {
                MonitoringControl.applyMode(this, store)      // no service and no catch-up in SMS mode
            } else {
                MonitorService.start(this); CatchUpJob.schedule(this)
                val app = applicationContext
                Runner.run { Reporter.checkAndReport(app, "app-open"); ui.post { if (screen == Screen.DASH && store.setupDone) render() } }
            }
        }
        if (screen == Screen.DASH || !store.setupDone) render()
        ui.removeCallbacks(statusTick); ui.postDelayed(statusTick, 30_000)
    }

    override fun onPause() {
        super.onPause()
        poll?.let { ui.removeCallbacks(it) }
        ui.removeCallbacks(statusTick)
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) { super.onRequestPermissionsResult(rc, p, r); render() }

    @Deprecated("Back is handled by the app's own navigation")
    override fun onBackPressed() {
        when {
            store.setupDone && screen == Screen.SETTINGS -> leaveSettings()
            !store.setupDone && wizardStep > 0 -> { wizardStep--; render(false) }
            else -> super.onBackPressed()
        }
    }

    // ---------- navigation and rendering ----------
    override fun render() = render(false)

    private fun render(animate: Boolean, forward: Boolean = true) {
        val ar = store.lang == "ar"
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        s = Strings(store.lang)
        kit = Kit(this, Palette(this, ThemeMode.isDark(store.theme, night)), ar)
        pickHandlers.clear()
        val root: View = when {
            store.termsVersion != Terms.VERSION -> { dashboard = null; TermsScreen(this, false).build() }
            !store.setupDone -> {
                dashboard = null
                val wizard = SetupWizard(this)
                wizardStep = wizardStep.coerceIn(0, wizard.steps.size - 1)
                wizard.build(wizardStep, { i -> val fwd = i > wizardStep; wizardStep = i; render(true, fwd) }, {
                    screen = Screen.DASH; autoTestPending = true; render(true)
                })
            }
            screen == Screen.SETTINGS -> { dashboard = null; SettingsScreen(this).build() }
            screen == Screen.TERMS -> { dashboard = null; TermsScreen(this, true).build() }
            else -> DashboardScreen(this).also { dashboard = it }.build(autoTestPending.also { autoTestPending = false })
        }
        setContentView(root)
        window.decorView.setBackgroundColor(kit.p.background)
        if (animate) Motion.slideIn(root, forward, ar)
    }

    override fun show(screen: Screen, forward: Boolean) { this.screen = screen; render(true, forward) }

    override fun leaveSettings() {
        if (!Drafts.settingsDirty) { Drafts.clearSettings(); show(Screen.DASH, false); return }
        AlertDialog.Builder(this).setTitle(s.discardTitle).setMessage(s.discardText)
            .setPositiveButton(s.discard) { _, _ -> Drafts.clearSettings(); show(Screen.DASH, false) }
            .setNegativeButton(s.keepEditing, null).show()
    }

    override fun acceptTerms() {
        store.termsVersion = Terms.VERSION
        store.termsAt = System.currentTimeMillis()
        screen = Screen.DASH
        render(true)
    }

    override fun changeLanguage(code: String) { store.lang = code; render() }
    override fun changeTheme(mode: String) { store.theme = mode; recreate() }

    override fun changeMode(mode: String) {
        if (store.mode == mode) return
        MonitoringControl.setMode(this, store, mode)
        if (!Perms.allGranted(this, mode)) requestMissingPermissions()
        render()
    }

    // ---------- permissions ----------
    override fun requestMissingPermissions() {
        val wanted = Perms.missing(this, store.mode) + (if (Build.VERSION.SDK_INT >= 33 && !Perms.has(this, Manifest.permission.POST_NOTIFICATIONS))
            listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList())
        if (wanted.isEmpty()) return
        // a permission that was asked before and has no rationale was refused for good: only App info can grant it
        val askable = wanted.filter { !(store.permAsked(it) && !shouldShowRequestPermissionRationale(it)) }
        if (askable.isEmpty()) { system.openAppInfo(); return }
        askable.forEach { store.setPermAsked(it) }
        requestPermissions(askable.toTypedArray(), 1)
    }

    override fun askPermission(permission: String) {
        if (store.permAsked(permission) && !shouldShowRequestPermissionRationale(permission)) system.openAppInfo()
        else { store.setPermAsked(permission); requestPermissions(arrayOf(permission), 1) }
    }

    // ---------- contact picker ----------
    override fun pickContact(kind: String, index: Int) = picker.pick(kind, index)
    override fun onPicked(kind: String, handler: (Int, String) -> Unit) { pickHandlers[kind] = handler }
    override fun deliverPicked(kind: String, index: Int, number: String) { pickHandlers[kind]?.invoke(index, number) }

    public override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == RC_PICK_CONTACT) picker.onResult(resultCode == RESULT_OK, data?.data)
    }

    // ---------- test report and retry ----------
    override fun runTest(output: TextView) {
        if (!Perms.has(this, Manifest.permission.SEND_SMS)) { output.text = s.smsNotGranted; return }
        if (store.recipients.isEmpty()) { output.text = s.noRecipients; return }
        val now = System.currentTimeMillis()
        val sms = store.mode == Store.MODE_SMS
        val txt = s.testPrefix + (if (sms)
            Tpl.render(store.smsTemplate, store.owner, store.company, s.testCaller, "+201000000000", now, s.testSmsBody)
        else Tpl.render(store.template, store.owner, store.company, s.testCaller, "+201000000000", now))
        val caller = if (sms) s.smsFrom(s.testCaller + " +201000000000") else s.testCaller + " +201000000000"
        output.text = s.testSending
        Runner.run {
            val eid = Reporter.send(applicationContext, txt, caller, true, now)
            ui.post { watch(eid, output) }
        }
    }

    override fun retry(entryId: String) {
        val app = applicationContext
        Runner.run { Reporter.retryFailed(app, entryId); ui.post { watch(entryId, null) } }
    }

    /** Follows an entry until none of its SMS is still sending, then refreshes the dashboard. */
    private fun watch(eid: String, output: TextView?) {
        var n = 0
        val r = object : Runnable {
            override fun run() {
                val e = HistoryModel.parse(store.history()).firstOrNull { it.id == eid } ?: return
                output?.text = e.deliveries.joinToString("\n") { d ->
                    d.num + ": " + when (d.status) { "sent" -> s.deliverySent; "failed" -> s.deliveryFailed; else -> s.deliveryPending } +
                        (if (d.reason.isNotEmpty()) " (" + s.reason(d.reason) + ")" else "")
                }
                val pending = e.outcome == Outcome.PENDING
                if (pending && n++ < 20) ui.postDelayed(this, 1000)
                else ui.postDelayed({ if (screen == Screen.DASH && store.setupDone) render() }, 500)
            }
        }
        poll = r; ui.post(r)
    }
}
