package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FeaturesTest {
    private lateinit var app: android.app.Application
    private lateinit var st: Store

    private fun at(h: Int, m: Int = 0, plusSec: Int = 0): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, plusSec); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private var nextId = 1L
    private fun row(date: Long, num: String, type: Int = 3) = arrayOf<Any?>(nextId++, date, num, null, type, 0L)
    private fun detect(vararg rows: Array<Any?>): Int { FakeLog.rows = FakeLog.rows + rows.toList(); return Reporter.checkAndReport(app, "t") }
    private fun sentEntries() = (0 until st.history().length()).map { st.history().getJSONObject(it) }
        .filter { it.getJSONArray("results").getJSONObject(0).getString("status") != "skipped" }
    private fun skipped() = (0 until st.history().length()).map { st.history().getJSONObject(it) }
        .filter { it.getJSONArray("results").getJSONObject(0).getString("status") == "skipped" }

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        Robolectric.setupContentProvider(FakeCallLogProvider::class.java, android.provider.CallLog.AUTHORITY)
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
        st = Store(app)
        st.setupDone = true; st.monitoring = true; st.termsVersion = Terms.VERSION; st.baseline = at(0, 0) - 3600_000
        st.owner = "Owner"; st.company = "Co"; st.recipients = listOf("+201000000001"); st.lang = "en"
        st.activeOn = false; st.mergeOn = true; st.capOn = false
        FakeLog.rows = emptyList(); FakeLog.returnNull = false; FakeLog.throwSecurity = false
    }

    // ---- 1 active hours ----
    @Test fun activeHoursBlockOutsideAndAllowInside() {
        st.activeOn = true; st.activeStart = 11 * 60; st.activeEnd = 20 * 60
        detect(row(at(8, 0), "+201111111111"))
        assertEquals(0, sentEntries().size); assertEquals(1, skipped().size)
        assertTrue(skipped()[0].getJSONArray("results").getJSONObject(0).getString("reason").contains("outside"))
        detect(row(at(12, 0), "+201222222222"))
        assertEquals(1, sentEntries().size)
        detect(row(at(20, 0), "+201333333333"))       // end is exclusive
        assertEquals(1, sentEntries().size)
        // the outside call is processed, never sent later
        Reporter.checkAndReport(app, "t"); assertEquals(1, sentEntries().size)
    }
    @Test fun overnightWindowWorks() {
        st.activeOn = true; st.activeStart = 22 * 60; st.activeEnd = 6 * 60
        assertTrue(Policy.inWindow(st, at(23, 0))); assertTrue(Policy.inWindow(st, at(3, 0)))
        assertFalse(Policy.inWindow(st, at(12, 0)))
    }

    // ---- 2 merge ----
    @Test fun repeatedCallsMergeIntoOneSms() {
        detect(row(at(12, 0), "+201222222222"), row(at(12, 1), "+201222222222"), row(at(12, 3), "+201222222222"))
        val e = sentEntries(); assertEquals(1, e.size)
        assertTrue(e[0].getString("text"), e[0].getString("text").contains("called 3 times"))
        // another call 2 min after the last one: merged into previous, no new SMS
        detect(row(at(12, 5), "+201222222222"))
        assertEquals(1, sentEntries().size); assertEquals(1, skipped().size)
        // later than 5 minutes after: reported again
        detect(row(at(12, 30), "+201222222222"))
        assertEquals(2, sentEntries().size)
        assertFalse(sentEntries()[0].getString("text").contains("times"))
    }
    @Test fun differentNumbersAreNotMerged() {
        detect(row(at(12, 0), "+201222222222"), row(at(12, 1), "+201999999999"))
        assertEquals(2, sentEntries().size)
    }
    @Test fun mergeCanBeTurnedOff() {
        st.mergeOn = false
        detect(row(at(12, 0), "+201222222222"), row(at(12, 1), "+201222222222"))
        assertEquals(2, sentEntries().size)
    }

    // ---- 3 important ----
    @Test fun importantNumbersAreMarkedNeverMergedAndBypassCap() {
        st.important = listOf("01222222222")           // local format must match +20 format
        st.capOn = true; st.capMax = 1
        detect(row(at(12, 0), "+201222222222"), row(at(12, 1), "+201222222222"))
        val e = sentEntries(); assertEquals(2, e.size)
        assertTrue(e.all { it.getString("text").startsWith("[IMPORTANT]") })
        assertTrue(Policy.isImportant(listOf("01222222222"), "+201222222222"))
        assertFalse(Policy.isImportant(listOf("01222222222"), "+201222222223"))
    }

    // ---- 5 cap ----
    @Test fun dailyCapStopsNormalReports() {
        st.capOn = true; st.capMax = 2
        detect(row(at(12, 0), "+201111111111"), row(at(12, 10), "+201222222222"), row(at(12, 20), "+201333333333"))
        assertEquals(2, sentEntries().size); assertEquals(1, skipped().size)
        assertTrue(skipped()[0].getJSONArray("results").getJSONObject(0).getString("reason").contains("limit"))
        assertEquals(2, st.sentToday())
    }

    // ---- 4 health ----
    @Test fun permissionRevokedSendsOneWarning() {
        shadowOf(app).denyPermissions(Manifest.permission.READ_CALL_LOG)
        Reporter.checkAndReport(app, "t")
        val w = sentEntries(); assertEquals(1, w.size)
        assertTrue(w[0].getString("text"), w[0].getString("text").contains("Call log"))
        Reporter.checkAndReport(app, "t"); Reporter.checkAndReport(app, "t")
        assertEquals("no spam", 1, sentEntries().size)
    }
    @Test fun gapSendsWarningAndDefersOutsideHours() {
        st.diagAt = System.currentTimeMillis() - 3 * 3600_000L
        val now = Calendar.getInstance(); val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        st.activeOn = true; st.activeStart = (m + 120) % 1440; st.activeEnd = (m + 180) % 1440   // now is outside
        Reporter.checkAndReport(app, "t")
        assertEquals("deferred outside hours", 0, sentEntries().size)
        assertTrue(st.gapPending.isNotEmpty())
        st.activeOn = false
        Reporter.checkAndReport(app, "t")
        assertEquals(1, sentEntries().size)
        assertTrue(sentEntries()[0].getString("text").contains("not running"))
        assertTrue(st.gapPending.isEmpty())
    }
    @Test fun noWarningWhenAllFine() {
        Reporter.checkAndReport(app, "t"); assertEquals(0, sentEntries().size)
    }

    // ---- UI ----
    private fun allViews(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { allViews(g.getChildAt(it)) } } ?: emptyList())
    private fun texts(a: Activity) = allViews(a.window.decorView).filterIsInstance<TextView>().map { it.text.toString().replace("\u202A","").replace("\u202C","") }
    private fun buttons(a: Activity) = allViews(a.window.decorView).filterIsInstance<Button>()
    private fun edits(a: Activity) = allViews(a.window.decorView).filterIsInstance<EditText>()
    private fun openSettings(): Activity {
        st.lang = "ar"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        buttons(a).first { it.text.toString() == "الإعدادات" }.performClick()
        return a
    }
    @Test fun settingsShowsNewOptionsWithHintsAndSaves() {
        val a = openSettings()
        val t = texts(a)
        assertTrue(t.toString(), t.any { it.contains("خيارات الإرسال") })
        assertTrue(t.any { it.contains("ابعت في ساعات العمل بس") }); assertTrue(t.any { it.contains("اجمع المكالمات المتكررة") })
        assertTrue(t.any { it.contains("حد أقصى للرسايل") }); assertTrue(t.any { it.contains("الأرقام المهمة") })
        assertTrue("hint lines", t.count { it.length > 20 } >= 8)
        assertTrue(buttons(a).any { it.text.toString() == "11:00" }); assertTrue(buttons(a).any { it.text.toString() == "20:00" })
        val cap = edits(a).first { it.text.toString() == "40" }
        cap.setText("12")
        val imp = edits(a).first { it.hint.toString().contains("رقم مهم 1") }
        imp.setText("01222222222")
        buttons(a).first { it.text.toString() == "حفظ" }.performClick()
        assertEquals(12, st.capMax); assertEquals(listOf("01222222222"), st.important)
    }
    @Test fun invalidCapIsRejected() {
        st.capOn = true
        val a = openSettings()
        edits(a).first { it.text.toString() == "40" }.setText("0")
        buttons(a).first { it.text.toString() == "حفظ" }.performClick()
        assertEquals(40, st.capMax)
        assertTrue(texts(a).any { it.contains("1000") })
    }
    @Test fun timeButtonOpensPickerAndImportantContactButtonOpensPicker() {
        val a = openSettings()
        buttons(a).first { it.text.toString() == "11:00" }.performClick()
        assertNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog())
        val contactBtns = allViews(a.window.decorView).filterIsInstance<android.widget.ImageButton>().filter { it.contentDescription == "جهات الاتصال" }
        assertEquals(2, contactBtns.size)   // one recipient field, one important-number field
        contactBtns[1].performClick()
        val started = shadowOf(a).nextStartedActivityForResult
        assertNotNull(started); assertEquals(Intent.ACTION_PICK, started.intent.action)
        assertEquals(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, started.intent.data)
    }
    @Test fun dashboardIsSimpleAdvancedHidesDiagnosticsAndShowsCap() {
        st.lang = "ar"; st.activeOn = true; st.capOn = true; st.capMax = 1; st.addSentToday(1)
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val t = texts(a)
        assertTrue(t.toString(), t.any { it.contains("رسايل النهاردة: 1 من 1") })
        assertTrue(t.any { it.contains("وصلت الحد اليومي") })
        assertTrue(t.any { it.contains("11:00 - 20:00") })
        val diag = allViews(a.window.decorView).filterIsInstance<TextView>().first { it.text.toString().contains("تشخيص المراقبة") }
        fun visible(v: View): Boolean { var x: View? = v; while (x != null) { if (x.visibility != View.VISIBLE) return false; x = x.parent as? View }; return true }
        assertFalse("diagnostics hidden by default", visible(diag))
        buttons(a).first { it.text.toString().startsWith("متقدم") }.performClick()
        assertTrue("visible after tapping Advanced", visible(diag))
    }
    @Test fun dashboardWarnsWhenPermissionOff() {
        st.lang = "ar"; shadowOf(app).denyPermissions(Manifest.permission.READ_CALL_LOG); st.setupDone = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertTrue(texts(a).any { it.contains("ناقص: ") && it.contains("سجل المكالمات") })
    }
    @Test fun englishLanguageShowsEnglishHints() {
        st.lang = "en"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        buttons(a).first { it.text.toString() == "Settings" }.performClick()
        assertTrue(texts(a).any { it.contains("Sending options") }); assertTrue(texts(a).any { it.contains("Daily SMS limit") })
    }
}
