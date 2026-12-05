package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import com.missedcall.reporter.ui.Drafts
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiTest {
    private lateinit var app: android.app.Application
    private lateinit var st: Store

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        Drafts.clearSettings(); Drafts.clearWizard(); Drafts.historyShown = Drafts.HISTORY_PAGE; Drafts.historyExpanded.clear()
        st = Store(app)
        st.setupDone = true; st.monitoring = true; st.termsVersion = Terms.VERSION; st.baseline = 1L; st.lang = "ar"; st.theme = ThemeMode.LIGHT
        st.owner = "Test Owner"; st.company = Companies.TOP[0]; st.recipients = listOf("+201000000001")
        st.diagAt = System.currentTimeMillis() - 120_000
        grant(true)
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
    }
    @After fun tearDown() { ReflectionHelpers.setStaticField(android.os.Build::class.java, "MANUFACTURER", "robolectric") }

    private fun grant(all: Boolean) {
        if (all) shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
    }
    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())
    private fun root(a: Activity) = a.window.decorView
    private fun shown(v: View): Boolean { var x: View? = v; while (x != null) { if (x.visibility != View.VISIBLE) return false; x = x.parent as? View }; return true }
    private fun labels(a: Activity) = all(root(a)).filterIsInstance<TextView>().filter { shown(it) }.map { it.text.toString().replace("\u202A", "").replace("\u202C", "") }
    private fun buttons(a: Activity) = all(root(a)).filterIsInstance<Button>()
    private fun button(a: Activity, text: String) = buttons(a).firstOrNull { it.text.toString().contains(text) }
        ?: throw AssertionError("no button '$text'. buttons=" + buttons(a).map { it.text.toString() })
    private fun edits(a: Activity) = all(root(a)).filterIsInstance<EditText>()
    private fun launch() = Robolectric.buildActivity(MainActivity::class.java).setup()
    private fun openSettings(): MainActivity { val c = launch(); val a = c.get(); button(a, "الإعدادات").performClick(); return a }
    private fun addHistory(id: String, caller: String, status: String, reason: String = "", at: Long = System.currentTimeMillis()) =
        st.addHistory(JSONObject().put("id", id).put("ts", at).put("call", at).put("caller", caller).put("test", false).put("text", "hello")
            .put("results", JSONArray().put(JSONObject().put("num", "+201000000001").put("status", status).put("reason", reason))))

    // ---------- dashboard ----------
    @Test fun dashboardOrderIsStatusRecipientsTestHistory() {
        addHistory("h1", "Ali", "sent")
        val a = launch().get()
        val l = labels(a)
        val i = { t: String -> l.indexOfFirst { it.contains(t) } }
        assertTrue("status first: $l", i("شغال، آخر فحص") in 0 until i("الأرقام اللي هتستلم التقرير"))
        assertTrue(i("الأرقام اللي هتستلم التقرير") < i("الشريحة"))
        assertTrue(i("الشريحة") < i("إرسال تقرير تجريبي"))
        assertTrue(i("إرسال تقرير تجريبي") < i("رسايل النهاردة"))
        assertTrue(i("رسايل النهاردة") < i("آخر التقارير"))
        assertTrue(l.contains("النهاردة"))
        assertTrue(l.any { it.contains("Ali") })
        assertFalse("hint removed", l.any { it.contains("شغّله عشان") || it.contains("مش لازم تفتحه") })
    }
    @Test fun testButtonIsFullWidth() { val a = launch().get(); assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, button(a, "إرسال تقرير تجريبي").layoutParams.width) }
    @Test fun summaryLineOpensSettings() {
        val a = launch().get()
        all(root(a)).filterIsInstance<TextView>().first { it.text.toString().contains("رسايل النهاردة") }.performClick()
        assertTrue(labels(a).any { it == "الإعدادات" })
    }
    @Test fun statusIsRedWithOneFixButtonWhenMonitoringOff() {
        st.monitoring = false
        val a = launch().get()
        assertTrue(labels(a).contains("المراقبة متوقفة")); button(a, "شغّل المراقبة")
    }
    @Test fun statusNamesMissingPermissionInPlainArabic() {
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS)
        val a = launch().get()
        val l = labels(a)
        assertTrue("$l", l.any { it.contains("ناقص: ") && it.contains("إرسال الرسائل") }); assertFalse(l.any { it.contains("SEND_SMS") })
        button(a, "امنح الأذونات")
    }
    @Test fun failedHistoryShowsArabicReasonAndRetry() {
        addHistory("f1", "Omar", "failed", "no network service")
        val a = launch().get()
        assertTrue(labels(a).contains("مفيش شبكة")); button(a, "إعادة المحاولة")
    }
    @Test fun historyShowsFiveThenShowMore() {
        for (i in 1..8) addHistory("e$i", "Caller$i", "sent")
        val a = launch().get()
        assertEquals(5, labels(a).count { it.startsWith("Caller") })
        button(a, "عرض المزيد").performClick()
        assertEquals(8, labels(a).count { it.startsWith("Caller") })
    }
    @Test fun historyRowExpandsToRecipientDetail() {
        addHistory("x1", "Mona", "sent")
        val a = launch().get()
        assertFalse(labels(a).any { it.startsWith("+201000000001:") })
        all(root(a)).filterIsInstance<TextView>().first { it.text.toString() == "Mona" }.let { (it.parent as View).performClick() }
        assertTrue(labels(a).any { it.startsWith("+201000000001: تم الإرسال") })
    }
    @Test fun diagnosticsAreTranslatedAndCopyable() {
        st.diagNote = "monitoring is OFF"
        val a = launch().get()
        button(a, "متقدم").performClick()
        val l = labels(a).joinToString("\n")
        assertTrue(l.contains("المراقبة: شغالة")); assertTrue(l.contains("أذونات ناقصة: مفيش"))
        assertFalse(l.contains(" ON")); assertFalse(l.contains("none"))
        button(a, "نسخ").performClick()
        val clip = (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip!!
        assertTrue(clip.getItemAt(0).text.contains("Missed Call Alert " + BuildConfig.VERSION_NAME))
    }
    @Test fun noEnglishLeaksInArabicDashboard() {
        addHistory("t1", "x", "sent"); st.diagNote = "no baseline"
        val a = launch().get(); button(a, "متقدم").performClick()
        val bad = labels(a).filter { it.contains("[TEST]") || Regex("\\b(ON|OFF)\\b").containsMatchIn(it) || it.contains("none") }
        assertTrue("english leaks: $bad", bad.isEmpty())
    }

    // ---------- settings ----------
    @Test fun settingsLanguageAndThemeNearTop() {
        val a = openSettings(); val l = labels(a)
        assertTrue(l.indexOf("اللغة") in 1..3); assertTrue(l.indexOf("المظهر") in 2..5)
        assertTrue(l.indexOf("اللغة") < l.indexOf("نص الرسالة"))
    }
    @Test fun recipientsUseOneFieldAddAnotherAndContactIcon() {
        val a = openSettings()
        assertEquals(1, edits(a).count { it.text.toString().startsWith("+201") })
        assertTrue(labels(a).contains("الأرقام اللي هتستلم التقرير"))
        assertTrue(all(root(a)).filterIsInstance<ImageButton>().any { it.contentDescription == "جهات الاتصال" })
        button(a, "رقم تاني").performClick()
        assertEquals(2, edits(a).count { it.hint?.toString()?.startsWith("رقم ") == true && !it.hint.toString().startsWith("رقم مهم") })
    }
    @Test fun importantNumbersLiveInAdvancedFold() {
        val a = openSettings()
        val field = edits(a).first { it.hint?.toString()?.startsWith("رقم مهم") == true }
        assertNotNull(field)
        var v: View = field; var hidden = false
        while (v.parent is View) { if (v.visibility != View.VISIBLE) hidden = true; v = v.parent as View }
        assertTrue("fold closed by default", hidden)
        button(a, "متقدم").performClick()
        v = field; hidden = false
        while (v.parent is View) { if (v.visibility != View.VISIBLE) hidden = true; v = v.parent as View }
        assertFalse(hidden)
    }
    @Test fun invalidNumberShowsErrorUnderField() {
        val a = openSettings()
        edits(a).first { it.text.toString().startsWith("+201") }.setText("abc")
        button(a, "حفظ").performClick()
        assertTrue(labels(a).contains("الرقم غير صالح.")); assertTrue(labels(a).contains("الإعدادات"))
    }
    @Test fun backWithUnsavedChangesAsksFirst() {
        val a = openSettings()
        edits(a).first { it.text.toString() == "Test Owner" }.setText("Changed")
        a.onBackPressed()
        val d = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull("discard dialog", d); assertTrue(d.isShowing)
        assertTrue(labels(a).contains("الإعدادات"))
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(labels(a).contains("آخر التقارير")); assertEquals("Test Owner", Store(app).owner)
    }
    @Test fun backWithoutChangesLeavesDirectly() {
        val a = openSettings(); a.onBackPressed(); assertTrue(labels(a).contains("آخر التقارير"))
    }
    @Test fun saveStoresProfileAndReturns() {
        val a = openSettings()
        edits(a).first { it.text.toString() == "Test Owner" }.setText("New Name")
        edits(a).first { it.hint?.toString()?.startsWith("رقمك") == true }.setText("+201555555555")
        button(a, "حفظ").performClick()
        val s = Store(app)
        assertEquals("New Name", s.owner); assertEquals("+201555555555", s.phone); assertEquals(Companies.TOP[0], s.company)
        assertTrue(labels(a).contains("آخر التقارير"))
    }
    @Test fun companyDropdownHasElevenChoicesAndOtherOpensTextBox() {
        val a = openSettings()
        val dd = all(root(a)).filterIsInstance<Spinner>().first { it.adapter.count == Companies.TOP.size + 2 }
        assertEquals("شركة تانية", dd.adapter.getItem(Companies.TOP.size + 1))
        val other = edits(a).first { it.hint?.toString() == "اكتب اسم الشركة" }
        assertEquals(View.GONE, other.visibility)
        dd.setSelection(Companies.TOP.size + 1)
        assertEquals(View.VISIBLE, other.visibility)
    }
    @Test fun templateShowsPreviewAndOneWarningNoCounters() {
        val a = openSettings()
        val t = edits(a).first { it.text.toString() == Store.DEFAULT_TEMPLATE }
        assertTrue(labels(a).any { it.startsWith("معاينة") })
        val others = labels(a) - t.text.toString()
        assertFalse(others.any { it.contains("حرف،") || it.contains("{owner}") })
        assertFalse(labels(a).any { it.startsWith("تحذير: الرسالة") })
        t.setText("م".repeat(200))
        assertEquals(1, labels(a).count { it.startsWith("تحذير: الرسالة") })
    }
    @Test fun languageSwitchAppliesImmediatelyAndKeepsEdits() {
        val a = openSettings()
        edits(a).first { it.text.toString() == "Test Owner" }.setText("Typed")
        button(a, "English").performClick()
        assertEquals("en", Store(app).lang)
        assertTrue(labels(a).contains("Language"))
        assertTrue(edits(a).any { it.text.toString() == "Typed" })
    }
    @Test fun themeChoiceIsSavedAndRecreatesTheActivity() {
        val a = openSettings(); button(a, "غامق").performClick()
        assertEquals(ThemeMode.DARK, Store(app).theme)
    }
    @Test fun pickedContactFillsTheField() {
        ShadowContentResolver.registerProviderInternal("com.android.contacts", object : android.content.ContentProvider() {
            override fun onCreate() = true
            override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) =
                android.database.MatrixCursor(arrayOf("data1")).also { it.addRow(arrayOf<Any>("+201234567890")) }
            override fun getType(u: Uri): String? = null
            override fun insert(u: Uri, v: android.content.ContentValues?): Uri? = null
            override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
            override fun update(u: Uri, v: android.content.ContentValues?, s: String?, a: Array<out String>?) = 0
        })
        val a = openSettings()
        all(root(a)).filterIsInstance<ImageButton>().first { it.contentDescription == "جهات الاتصال" }.performClick()
        val started = shadowOf(a).nextStartedActivityForResult
        assertEquals(Intent.ACTION_PICK, started.intent.action); assertEquals(MainActivity.RC_PICK_CONTACT, started.requestCode)
        a.onActivityResult(MainActivity.RC_PICK_CONTACT, Activity.RESULT_OK, Intent().setData(Uri.parse("content://com.android.contacts/data/1")))
        assertTrue(edits(a).any { it.text.toString() == "+201234567890" })
        a.onActivityResult(MainActivity.RC_PICK_CONTACT, Activity.RESULT_CANCELED, null)
    }

    // ---------- first run ----------
    private fun wizard(xiaomi: Boolean): MainActivity {
        ReflectionHelpers.setStaticField(android.os.Build::class.java, "MANUFACTURER", if (xiaomi) "Xiaomi" else "samsung")
        ReflectionHelpers.setStaticField(android.os.Build::class.java, "BRAND", if (xiaomi) "Redmi" else "samsung")
        st.setupDone = false; st.recipients = emptyList(); st.owner = ""; st.company = ""
        val a = launch().get()
        button(a, "ابدأ").performClick()
        edits(a)[0].setText("Owner")
        all(root(a)).filterIsInstance<Spinner>().first().setSelection(2)
        button(a, "التالي").performClick()
        return a
    }
    @Test fun wizardNeedsNameAndCompany() {
        st.setupDone = false; st.owner = ""; st.company = ""
        val a = launch().get(); button(a, "ابدأ").performClick(); button(a, "التالي").performClick()
        assertTrue(labels(a).contains("اكتب الاسم.")); assertTrue(labels(a).contains("اختار الشركة أو اكتب اسمها."))
    }
    @Test fun xiaomiStepShownOnlyOnXiaomiAndGatesNext() {
        val a = wizard(true)
        button(a, "التالي").performClick()  // permissions already granted
        assertTrue(labels(a).any { it.contains("إعدادات شاومي") })
        button(a, "التالي").performClick()
        assertTrue("blocked until both buttons tapped", labels(a).contains("اضغط الزرارين الأول."))
        button(a, "Autostart").performClick(); button(a, "بدون قيود").performClick()
        button(a, "التالي").performClick()
        assertTrue(labels(a).contains("الأرقام والشريحة"))
    }
    @Test fun nonXiaomiSkipsXiaomiStep() {
        val a = wizard(false)
        button(a, "التالي").performClick()
        assertTrue(labels(a).contains("الأرقام والشريحة")); assertFalse(labels(a).any { it.contains("إعدادات شاومي") })
    }
    @Test fun restrictedSettingsHelpOnlyWhenSmsDenied() {
        st.setupDone = false; st.owner = "O"; st.company = Companies.TOP[0]
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS)
        val c = launch(); val a = c.get()
        button(a, "ابدأ").performClick(); button(a, "التالي").performClick()
        assertFalse(labels(a).contains("إذن الرسايل اترفض"))
        button(a, "امنح كل الأذونات").performClick()
        a.onRequestPermissionsResult(1, arrayOf(Manifest.permission.SEND_SMS), intArrayOf(-1))
        assertTrue(labels(a).contains("إذن الرسايل اترفض"))
        assertEquals(1, buttons(a).count { it.text.toString() == "امنح كل الأذونات" })
    }
    @Test fun finishStartsMonitoringAndSendsATest() {
        val a = wizard(false)
        button(a, "التالي").performClick()
        edits(a)[0].setText("+201000000009"); button(a, "التالي").performClick()
        assertTrue(labels(a).any { it.contains("هنبعت رسالة تجربة") && it.contains("+201000000009") })
        button(a, "إنهاء").performClick()
        val looper = shadowOf(android.os.Looper.getMainLooper())
        looper.idleFor(java.time.Duration.ofSeconds(1)); Thread.sleep(800); looper.idleFor(java.time.Duration.ofSeconds(2))
        val s = Store(app)
        assertTrue(s.setupDone && s.monitoring)
        assertTrue("test SMS recorded", (0 until s.history().length()).any { s.history().getJSONObject(it).getBoolean("test") })
    }

    // ---- v2.3.0 ----
    @Test fun termsGateBlocksUntilAccepted() {
        st.termsVersion = ""
        val a = launch().get()
        assertTrue(labels(a).any { it.contains("الشروط والأحكام") })
        assertFalse(labels(a).contains("آخر التقارير"))
        val agree = { buttons(a).first { it.text.toString() == "موافق" } }
        assertFalse("agree is blocked until the box is ticked", agree().isEnabled)
        assertEquals("", st.termsVersion)
        all(root(a)).filterIsInstance<android.widget.CheckBox>().first().isChecked = true
        assertTrue(agree().isEnabled)
        agree().performClick()
        assertEquals(Terms.VERSION, st.termsVersion)
        assertTrue(st.termsAt > 0)
        assertTrue(labels(a).contains("آخر التقارير"))
    }
    @Test fun termsAreReadableFromSettings() {
        val a = openSettings()
        all(root(a)).filterIsInstance<TextView>().first { it.text.toString() == "الشروط والأحكام" }.performClick()
        assertTrue(labels(a).any { it.contains("مفيش سيرفر") })
        assertFalse(all(root(a)).filterIsInstance<android.widget.CheckBox>().any())
    }
    @Test fun addedRecipientCanBeRemovedAgain() {
        val a = openSettings()
        val rows = { edits(a).count { e -> e.hint?.toString()?.let { it.startsWith("رقم ") && !it.contains("مهم") } == true } }
        val before = rows()
        button(a, "+ رقم تاني")!!.performClick()
        assertEquals(before + 1, rows())
        all(root(a)).filterIsInstance<ImageButton>().filter { it.contentDescription == "شيل الرقم" }.first().performClick()
        assertEquals(before, rows())
    }
}
