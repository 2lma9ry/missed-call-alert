package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.Button
import com.missedcall.reporter.ui.Drafts
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the main screens to PNGs so their layout can be looked at. Not an assertion test. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    private lateinit var app: android.app.Application
    private lateinit var st: Store
    private val w = 1080
    private val h = 2400

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        Drafts.clearSettings(); Drafts.clearWizard(); Drafts.historyShown = Drafts.HISTORY_PAGE; Drafts.historyExpanded.clear()
        st = Store(app)
        st.setupDone = true; st.monitoring = true; st.termsVersion = Terms.VERSION; st.baseline = 1L; st.lang = "ar"
        st.owner = "محمد المصري"; st.company = Companies.TOP[0]; st.recipients = listOf("+201000000001", "+201000000002")
        st.diagAt = System.currentTimeMillis() - 120_000
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
    }

    private fun shot(a: Activity, name: String) {
        val v: View = a.window.decorView
        fun clear(x: View) { x.alpha = 1f; x.translationX = 0f; x.translationY = 0f; (x as? android.view.ViewGroup)?.let { g -> for (i in 0 until g.childCount) clear(g.getChildAt(i)) } }
        clear(v)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val f = File("build/screenshots/$name.png")
        f.parentFile?.mkdirs()
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun open(mode: String): Activity {
        st.theme = mode
        return Robolectric.buildActivity(MainActivity::class.java).setup().get()
    }

    private fun openSettings(mode: String): Activity {
        val a = open(mode)
        val btn = listOf(a.window.decorView).let { _ ->
            val all = ArrayList<View>()
            fun walk(v: View) { all.add(v); (v as? android.view.ViewGroup)?.let { g -> for (i in 0 until g.childCount) walk(g.getChildAt(i)) } }
            walk(a.window.decorView); all.filterIsInstance<Button>()
        }.first { it.text.toString() == "الإعدادات" || it.text.toString() == "Paramètres" }
        btn.performClick()
        return a
    }

    @Test fun dashboardLight() = shot(open(ThemeMode.LIGHT), "dashboard_light")
    @Test fun dashboardDark() = shot(open(ThemeMode.DARK), "dashboard_dark")
    @Test fun settingsLight() = shot(openSettings(ThemeMode.LIGHT), "settings_light")
    @Test fun settingsDark() = shot(openSettings(ThemeMode.DARK), "settings_dark")
    @Test fun wizardLight() {
        st.setupDone = false
        shot(open(ThemeMode.LIGHT), "wizard_light")
    }
    /** Three reports from today, oldest first as stored, so the list order is visible in the render. */
    private fun seedHistory() {
        fun add(id: String, minsAgo: Long, caller: String) = st.addHistory(
            org.json.JSONObject().put("id", id).put("ts", System.currentTimeMillis() - minsAgo * 60_000)
                .put("call", System.currentTimeMillis() - minsAgo * 60_000).put("caller", caller)
                .put("test", false).put("text", "hello")
                .put("results", org.json.JSONArray().put(org.json.JSONObject().put("num", "+201000000001").put("status", "sent"))))
        add("a", 600, "أحمد سيد")
        add("b", 120, "منى عبد الله")
        add("c", 20, "كريم فؤاد")
    }

    @Test fun dashboardWithHistory() { seedHistory(); shot(open(ThemeMode.LIGHT), "dashboard_history") }
    @Test fun dashboardWithHistoryFrench() { st.lang = "fr"; seedHistory(); shot(open(ThemeMode.LIGHT), "dashboard_history_fr") }
    @Test fun dashboardFrench() { st.lang = "fr"; shot(open(ThemeMode.LIGHT), "dashboard_fr") }
    @Test fun settingsFrench() { st.lang = "fr"; shot(openSettings(ThemeMode.LIGHT), "settings_fr") }
    @Test fun termsFrench() { st.lang = "fr"; st.termsVersion = ""; shot(open(ThemeMode.LIGHT), "terms_fr") }
    @Test fun termsEnglish() { st.lang = "en"; st.termsVersion = ""; shot(open(ThemeMode.LIGHT), "terms_en") }
    @Test fun termsLight() {
        st.termsVersion = ""
        shot(open(ThemeMode.LIGHT), "terms_light")
    }
    @Test fun termsDark() {
        st.termsVersion = ""
        shot(open(ThemeMode.DARK), "terms_dark")
    }
}
