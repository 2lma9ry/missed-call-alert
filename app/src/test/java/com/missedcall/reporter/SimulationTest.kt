package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.telephony.SmsManager
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import org.junit.Assert.assertEquals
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSmsManager
import java.io.File
import java.util.Calendar

/**
 * End-to-end simulation of both modes on the Android runtime: the real activity, the real receivers,
 * the real SmsManager and the real stored state, with an SMS delivered as a real GSM PDU.
 * Also renders the screens to PNG so the result can be looked at.
 *
 * What is checked is what the app can control on a phone: the broadcast reached the receiver, the
 * template was rendered with the right sender and body, the message was handed to the platform's
 * SmsManager for the right recipient, and the history row was written. A delivery receipt needs a
 * radio, which a JVM runtime does not have, so it is never asserted here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi", shadows = [JvmSmsManager::class])
class SimulationTest {
    private lateinit var app: android.app.Application
    private lateinit var st: Store
    private val w = 1080
    private val h = 2400

    @Before fun setUp() { fresh() }

    /** Everything a run must not inherit from the previous one: stored state, shadow SMS state, fake call log. */
    private fun fresh() {
        app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("missedcall", Context.MODE_PRIVATE).edit().clear().commit()
        ShadowSmsManager.reset()
        val sms = shadowOf(app.getSystemService(SmsManager::class.java))
        sms.clearLastSentTextMessageParams()
        sms.clearLastSentMultipartTextMessageParams()
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
        Robolectric.setupContentProvider(FakeCallLogProvider::class.java, android.provider.CallLog.AUTHORITY)
        FakeLog.rows = emptyList(); FakeLog.returnNull = false; FakeLog.throwSecurity = false
        st = Store(app)
        st.setupDone = true; st.monitoring = true; st.termsVersion = Terms.VERSION; st.baseline = 1L
        st.lang = "ar"; st.theme = ThemeMode.LIGHT
        st.owner = "محمد المصري"; st.company = Companies.TOP[0]
        st.recipients = listOf("+201000000001")
        st.activeOn = false; st.capOn = false; st.mode = Store.MODE_CALLS
        st.diagAt = System.currentTimeMillis() - 60_000
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
    }

    // ---------- helpers ----------
    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())
    private fun labels(a: Activity) = all(a.window.decorView).filterIsInstance<TextView>().map { it.text.toString().replace("\u202A", "").replace("\u202C", "") }
    private fun button(a: Activity, text: String) = all(a.window.decorView).filterIsInstance<Button>()
        .firstOrNull { it.text.toString() == text } ?: throw AssertionError("no button '$text' in " + all(a.window.decorView).filterIsInstance<Button>().map { it.text.toString() })

    private fun shot(a: Activity, name: String) {
        val v: View = a.window.decorView
        fun clear(x: View) { x.alpha = 1f; x.translationX = 0f; x.translationY = 0f; (x as? ViewGroup)?.let { g -> for (i in 0 until g.childCount) clear(g.getChildAt(i)) } }
        clear(v)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val f = File("build/screenshots/$name.png")
        f.parentFile?.mkdirs()
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A real SMS-DELIVER PDU with a UCS2 body, so the receiver parses it exactly like the phone does. */
    private fun pdu(from: String, body: String, at: Long): ByteArray {
        val sb = StringBuilder("00")                    // no SMSC
        sb.append("04")                                 // SMS-DELIVER, no validity period
        val digits = from.removePrefix("+")
        sb.append(String.format("%02X", digits.length))
        sb.append(if (from.startsWith("+")) "91" else "81")
        var i = 0
        while (i < digits.length) {
            val a = digits[i]
            val b = if (i + 1 < digits.length) digits[i + 1] else 'F'
            sb.append(b).append(a); i += 2
        }
        sb.append("00")                                 // protocol id
        sb.append("08")                                 // encoding: UCS2
        val c = Calendar.getInstance().apply { timeInMillis = at }
        fun swap(v: Int) = String.format("%02X", (v % 10) * 16 + v / 10)
        sb.append(swap(c.get(Calendar.YEAR) % 100)).append(swap(c.get(Calendar.MONTH) + 1)).append(swap(c.get(Calendar.DAY_OF_MONTH)))
        sb.append(swap(c.get(Calendar.HOUR_OF_DAY))).append(swap(c.get(Calendar.MINUTE))).append(swap(c.get(Calendar.SECOND)))
        sb.append("00")                                 // time zone
        val ud = body.toByteArray(Charsets.UTF_16BE)
        sb.append(String.format("%02X", ud.size))
        for (b in ud) sb.append(String.format("%02X", b.toInt() and 0xFF))
        val hex = sb.toString()
        return ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    /** Hands one broadcast to the receiver exactly as the system does. */
    private fun deliverRaw(raw: ByteArray) {
        SmsReceiver().onReceive(app, Intent("android.provider.Telephony.SMS_RECEIVED").putExtra("pdus", arrayOf(raw)))
    }

    private fun deliver(from: String, body: String) {
        deliverRaw(pdu(from, body, System.currentTimeMillis()))
        // the row is written before the send, so wait for both: the history entry and the hand-off to SmsManager
        waitFor {
            (0 until st.history().length()).any { st.history().getJSONObject(it).optString("caller").startsWith("رسالة من") } &&
                handed() != null
        }
    }

    private fun waitFor(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 8000
        while (System.currentTimeMillis() < end) { if (what()) return; Thread.sleep(100) }
        throw AssertionError("timed out waiting")
    }

    private fun history() = (0 until st.history().length()).map { st.history().getJSONObject(it) }
    /** recipient to text, whichever way the platform was asked to send it (one part or several). */
    private fun handed(): Pair<String, String>? {
        val sh = shadowOf(app.getSystemService(SmsManager::class.java))
        sh.lastSentTextMessageParams?.let { return it.destinationAddress to it.text }
        sh.lastSentMultipartTextMessageParams?.let { return it.destinationAddress to it.parts.joinToString("") }
        return null
    }

    /** The message left the app for the platform: right recipient, right text, and not dropped as skipped. */
    private fun assertHandedToSmsManager(num: String, text: String, entry: org.json.JSONObject) {
        val p = handed()
        assertNotNull("the message never reached SmsManager", p)
        assertEquals("recipient", num, p!!.first)
        assertEquals("text handed to the phone", text, p.second)
        val status = entry.getJSONArray("results").getJSONObject(0).getString("status")
        assertTrue("status $status means the message was dropped", status == "queued" || status == "sent")
    }

    // ---------- the simulation ----------
    @Test fun smsModeEndToEndAndCallModeStillWorks() { simulate() }

    /** The same simulation sixteen times in a row, each from a clean store, clean receiver state and clean shadow. */
    @Test fun sixteenConsecutiveRuns() {
        var passed = 0
        var failed = 0
        val failures = ArrayList<String>()
        for (i in 1..16) {
            fresh()
            try {
                simulate()
                passed++
            } catch (t: Throwable) {
                failed++
                failures.add("run $i: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
        failures.forEach { println("  $it") }
        println("SIXTEEN CONSECUTIVE RUNS: $passed passed, $failed failed")
        assertEquals("16 passed, 0 failed", "$passed passed, $failed failed")
    }

    private fun simulate() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = controller.get()

        // 1. fresh install state: call mode, nothing forwarded yet
        assertEquals(Store.MODE_CALLS, st.mode)
        assertTrue(history().isEmpty())

        // 2. the user opens Settings and switches to SMS mode, then saves
        button(a, "الإعدادات").performClick()
        assertTrue("mode switch is on screen", labels(a).any { it.contains("وضع التطبيق") })
        button(a, "رسايل واردة").performClick()
        assertEquals(Store.MODE_SMS, st.mode)
        shot(a, "sms_settings")
        button(a, "حفظ").performClick()
        assertTrue(labels(a).any { it.contains("الوضع: رسايل واردة") })

        // 3. an SMS arrives, exactly as the system would deliver it
        val body = "كود التحقق 1234"
        val raw = pdu("+20123456789", body, System.currentTimeMillis())
        deliverRaw(raw)
        waitFor {
            (0 until st.history().length()).any { st.history().getJSONObject(it).optString("caller").startsWith("رسالة من") } &&
                handed() != null
        }

        // 4. the receiver fired, the template was built with the sender and the body, and the message
        //    was handed to the phone's SMS manager for the chosen number
        assertEquals("one history row for one message", 1, history().size)
        val e0 = history()[0]
        val text = e0.getString("text")
        assertTrue(text, text.contains(body))
        assertTrue(text, text.contains("محمد المصري"))
        assertTrue("template applied", text.contains("SMS for"))
        assertTrue("sender in the text", text.contains("+20123456789"))
        assertEquals("+201000000001", e0.getJSONArray("results").getJSONObject(0).getString("num"))
        assertHandedToSmsManager("+201000000001", text, e0)

        // 5. and the history shows it as an SMS, not a call
        assertEquals("رسالة من +20123456789", e0.getString("caller"))
        controller.pause(); controller.resume()      // the dashboard rebuilds on resume, so the new row is on screen
        shot(a, "sms_dashboard")

        // 6. a second delivery of the same message is not sent twice
        val before = history().size
        deliverRaw(raw)                 // the very same broadcast, delivered a second time
        Thread.sleep(600)
        assertEquals("duplicate broadcast is ignored", before, history().size)

        // 7. back to call mode: a missed call still produces the missed-call report
        button(a, "الإعدادات").performClick()
        button(a, "مكالمات فايتة").performClick()
        assertEquals(Store.MODE_CALLS, st.mode)
        button(a, "حفظ").performClick()
        val now = System.currentTimeMillis()
        FakeLog.rows = listOf(arrayOf<Any?>(1L, now - 60_000, "+201555555555", "Sara", 3, 0L))
        st.baseline = now - 600_000
        assertEquals(1, Reporter.checkAndReport(app, "simulation"))
        val call = history()[0]
        assertTrue(call.getString("caller"), call.getString("caller").contains("+201555555555"))
        assertTrue(call.getString("text"), call.getString("text").startsWith("Missed call for محمد المصري"))
        assertHandedToSmsManager("+201000000001", call.getString("text"), call)
        shot(a, "calls_dashboard_after")
    }
}
