package com.missedcall.reporter

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CallLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

object FakeLog {
    // id, date, number, name, type, duration
    var rows: List<Array<Any?>> = emptyList()
    var returnNull = false
    var throwSecurity = false
}

class FakeCallLogProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, sel: String?, args: Array<out String>?, sort: String?): Cursor? {
        if (FakeLog.throwSecurity) throw SecurityException("denied")
        if (FakeLog.returnNull) return null
        val c = MatrixCursor(arrayOf("_id", "date", "number", "name", "type", "duration"))
        // behave like a ROM that ignores selection entirely and returns newest first
        for (r in FakeLog.rows.sortedByDescending { it[1] as Long }) c.addRow(r)
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DetectionTest {
    private lateinit var app: android.app.Application
    private val base = 1_800_000_000_000L

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        org.robolectric.Robolectric.setupContentProvider(FakeCallLogProvider::class.java, CallLog.AUTHORITY)
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
        val st = Store(app)
        st.setupDone = true; st.monitoring = true; st.termsVersion = Terms.VERSION; st.baseline = base; st.activeOn = false; st.mergeOn = false; st.capOn = false
        st.owner = "Owner"; st.company = "Co"; st.recipients = listOf("+201000000001")
        FakeLog.returnNull = false; FakeLog.throwSecurity = false
    }

    @Test fun detectsMissedCallAfterBaselineOnceOnly() {
        FakeLog.rows = listOf(
            arrayOf(1L, base - 5000, "+201111111111", null, 3, 0L),      // before baseline: ignore
            arrayOf(2L, base + 5000, "+201222222222", "Sara", 3, 0L),   // missed: report
            arrayOf(3L, base + 6000, "+201333333333", null, 1, 40L),    // incoming answered: ignore
            arrayOf(4L, base + 7000, "+201444444444", null, 2, 10L)     // outgoing: ignore
        )
        assertEquals(1, Reporter.checkAndReport(app, "test"))
        val h = Store(app).history()
        assertEquals(1, h.length())
        assertTrue(h.getJSONObject(0).getString("text").contains("+201222222222"))
        // second pass: dedup
        assertEquals(0, Reporter.checkAndReport(app, "test"))
        assertEquals(1, Store(app).history().length())
        val st = Store(app)
        assertEquals(4, st.diagRows); assertTrue(st.diagNewest.startsWith("type=2")); assertEquals(2, st.diagChecks)
    }

    @Test fun newMissedCallLaterIsAlsoDetected() {
        FakeLog.rows = listOf(arrayOf(2L, base + 5000, "+201222222222", null, 3, 0L))
        assertEquals(1, Reporter.checkAndReport(app, "t"))
        FakeLog.rows = FakeLog.rows + listOf(arrayOf<Any?>(9L, base + 90000, "+201555555555", null, 3, 0L))
        assertEquals(1, Reporter.checkAndReport(app, "t"))
        assertEquals(2, Store(app).history().length())
    }

    @Test fun diagnosticsExplainEmptyBlockedAndDenied() {
        FakeLog.rows = emptyList()
        Reporter.checkAndReport(app, "t")
        assertTrue(Store(app).diagNote, Store(app).diagNote.contains("0 call-log rows"))
        FakeLog.returnNull = true
        Reporter.checkAndReport(app, "t")
        assertTrue(Store(app).diagNote, Store(app).diagNote.contains("null"))
        FakeLog.returnNull = false; FakeLog.throwSecurity = true
        assertEquals(0, Reporter.checkAndReport(app, "t"))
        assertTrue(Store(app).diagNote, Store(app).diagNote.contains("SecurityException"))
    }

    @Test fun missingPermissionIsReported() {
        shadowOf(app).denyPermissions(Manifest.permission.READ_CALL_LOG)
        assertEquals(0, Reporter.checkAndReport(app, "t"))
        assertTrue(Store(app).diagNote.contains("READ_CALL_LOG"))
    }

    @Test fun dashboardShowsDiagnosticsAndCheckNowWorks() {
        FakeLog.rows = listOf(arrayOf(2L, base + 5000, "+201222222222", null, 3, 0L))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val texts = ArrayList<String>()
        fun walk(v: android.view.View) { if (v is android.widget.TextView) texts.add(v.text.toString()); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        walk(a.window.decorView)
        assertTrue(texts.toString(), texts.any { it.contains("تشخيص المراقبة") })
        assertTrue(texts.toString(), texts.any { it.contains("آخر فحص") })
    }

    @Test fun catchUpJobSchedules() {
        CatchUpJob.schedule(app)
        val js = app.getSystemService(android.app.job.JobScheduler::class.java)
        assertEquals(1, js.allPendingJobs.size)
        assertEquals(15 * 60 * 1000L, js.allPendingJobs[0].intervalMillis)
    }
}
