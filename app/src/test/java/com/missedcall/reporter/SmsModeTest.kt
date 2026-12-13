package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

/** The pure part of SMS forwarding: joining the parts of one message and identifying it. */
class SmsForwardTest {
    @Test fun partsOfOneMessageAreJoined() {
        val at = 1_800_000_000_000L
        val msgs = SmsForward.merge(listOf(
            SmsForward.Part("+201111111111", "Hello ", at),
            SmsForward.Part("+201111111111", "world", at)))
        assertEquals(1, msgs.size)
        assertEquals("Hello world", msgs[0].body)
        assertEquals("+201111111111", msgs[0].address)
        assertEquals(at, msgs[0].at)
    }
    @Test fun twoMessagesFromTheSameSenderStayApart() {
        val msgs = SmsForward.merge(listOf(
            SmsForward.Part("+201111111111", "one", 1000L),
            SmsForward.Part("+201111111111", "two", 2000L)))
        assertEquals(listOf("one", "two"), msgs.map { it.body })
    }
    @Test fun differentSendersInOneBroadcastAreSeparateAndOrdered() {
        val msgs = SmsForward.merge(listOf(
            SmsForward.Part("+201222222222", "b", 2000L),
            SmsForward.Part("+201111111111", "a", 1000L)))
        assertEquals(listOf("a", "b"), msgs.map { it.body })
    }
    @Test fun signatureIdentifiesTheMessage() {
        val m = SmsForward.Msg("+2011", "hi", 5L)
        assertEquals(SmsForward.signature(m), SmsForward.signature(m.copy()))
        assertNotEquals(SmsForward.signature(m), SmsForward.signature(m.copy(body = "hi!")))
        assertNotEquals(SmsForward.signature(m), SmsForward.signature(m.copy(at = 6L)))
    }
    @Test fun templateKeepsTheIncomingTextVerbatim() {
        val txt = Tpl.render("SMS for {owner} from {name} {number}: {text}", "O", "C", "Sara", "+2011", 0L, "code {owner} 1234")
        assertEquals("SMS for O from Sara +2011: code {owner} 1234", txt)
    }
    @Test fun callTemplateIsUnchangedWhenNoTextIsGiven() {
        assertEquals("Missed call for O: Sara +2011 at 02:00",
            Tpl.render("Missed call for {owner}: {name} {number} at {time}", "O", "C", "Sara", "+2011",
                Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 2); set(Calendar.MINUTE, 0) }.timeInMillis))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [JvmSmsManager::class])
class SmsModeTest {
    private lateinit var app: android.app.Application
    private lateinit var st: Store

    private fun at(h: Int, m: Int = 0): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
        st = Store(app)
        st.setupDone = true; st.monitoring = true; st.termsVersion = Terms.VERSION; st.mode = Store.MODE_SMS
        st.owner = "Owner"; st.company = "Co"; st.recipients = listOf("+201000000001"); st.lang = "en"
        st.activeOn = false; st.mergeOn = true; st.capOn = false
        shadowOf(app.getSystemService(android.os.PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
    }

    private fun history() = (0 until st.history().length()).map { st.history().getJSONObject(it) }
    private fun msg(body: String, from: String = "+201222222222", whenMs: Long = at(12, 0)) =
        SmsForward.Msg(from, body, whenMs)

    // ---- forwarding ----
    @Test fun forwardsToEveryRecipient() {
        st.recipients = listOf("+201000000001", "+201000000002")
        SmsForward.dispatch(app, st, listOf(msg("Hello there")))
        val e = history()
        assertEquals(1, e.size)
        assertEquals(2, e[0].getJSONArray("results").length())
        assertTrue(e[0].getString("text"), e[0].getString("text").contains("Hello there"))
        assertTrue(e[0].getString("caller"), e[0].getString("caller").startsWith("SMS from"))
        assertEquals(2, st.sentToday())
    }
    @Test fun theSameMessageIsNeverForwardedTwice() {
        SmsForward.dispatch(app, st, listOf(msg("once")))
        SmsForward.dispatch(app, st, listOf(msg("once")))
        assertEquals(1, history().size)
    }
    @Test fun importantSenderIsTaggedAndBypassesTheCap() {
        st.important = listOf("01222222222"); st.capOn = true; st.capMax = 1
        SmsForward.dispatch(app, st, listOf(msg("urgent")))
        val e = history()
        assertEquals(1, e.size)
        assertTrue(e[0].getString("text").startsWith("[IMPORTANT]"))
    }
    @Test fun workingHoursNeverStopSmsForwarding() {
        st.activeOn = true; st.activeStart = 11 * 60; st.activeEnd = 20 * 60
        SmsForward.dispatch(app, st, listOf(msg("night message", whenMs = at(23, 0))))
        val e = history()[0]
        assertEquals("a message cannot wait for the window", "queued", e.getJSONArray("results").getJSONObject(0).getString("status"))
        assertTrue(e.getString("text").contains("night message"))
    }
    @Test fun anAlphanumericSenderForwardsLikeANumber() {
        SmsForward.dispatch(app, st, listOf(msg("Your Facebook code is 483920", from = "Facebook")))
        val e = history()[0]
        assertEquals("Facebook", e.getString("caller").removePrefix("SMS from "))
        assertTrue(e.getString("text"), e.getString("text").contains("Your Facebook code is 483920"))
        assertEquals("queued", e.getJSONArray("results").getJSONObject(0).getString("status"))
    }
    @Test fun anEmptySenderStillForwards() {
        SmsForward.dispatch(app, st, listOf(msg("code 1111", from = "")))
        assertTrue(history()[0].getString("text").contains("code 1111"))
    }
    @Test fun theDailyCapStopsForwarding() {
        st.capOn = true; st.capMax = 1
        SmsForward.dispatch(app, st, listOf(msg("one", whenMs = at(10, 0)), msg("two", whenMs = at(10, 5))))
        val statuses = history().map { it.getJSONArray("results").getJSONObject(0).getString("status") }
        assertTrue(statuses.toString(), statuses.contains("skipped"))
        assertEquals(1, st.sentToday())
    }

    // ---- permissions follow the mode ----
    @Test fun eachModeAsksOnlyForWhatItNeeds() {
        assertTrue(Perms.needed(Store.MODE_SMS).contains(Manifest.permission.RECEIVE_SMS))
        assertFalse(Perms.needed(Store.MODE_SMS).contains(Manifest.permission.READ_CALL_LOG))
        assertFalse("call mode never asks for SMS receiving", Perms.needed(Store.MODE_CALLS).contains(Manifest.permission.RECEIVE_SMS))
        shadowOf(app).denyPermissions(Manifest.permission.RECEIVE_SMS)
        assertTrue(Perms.missing(app, Store.MODE_SMS).contains(Manifest.permission.RECEIVE_SMS))
        assertFalse(Perms.missing(app, Store.MODE_CALLS).contains(Manifest.permission.RECEIVE_SMS))
    }

    // ---- the manifest ----
    @Test fun manifestDeclaresTheSmsReceiverAndItsPermission() {
        val pm = app.packageManager
        val info = pm.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_RECEIVERS)
        assertTrue((info.requestedPermissions ?: emptyArray()).toList().contains(Manifest.permission.RECEIVE_SMS))
        assertTrue(info.receivers?.map { it.name }?.contains("com.missedcall.reporter.SmsReceiver") == true)
    }
    @Test fun receiverDoesNothingUnlessSmsModeIsOn() {
        val i = Intent("android.provider.Telephony.SMS_RECEIVED")
        st.mode = Store.MODE_CALLS
        SmsReceiver().onReceive(app, i)
        st.mode = Store.MODE_SMS
        SmsReceiver().onReceive(app, i)          // no PDUs in the intent: nothing to do, and no crash
        assertTrue(history().isEmpty())
    }

    // ---- UI ----
    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())
    private fun labels(a: Activity) = all(a.window.decorView).filterIsInstance<TextView>().map { it.text.toString().replace("\u202A", "").replace("\u202C", "") }
    private fun buttons(a: Activity) = all(a.window.decorView).filterIsInstance<Button>()
    private fun edits(a: Activity) = all(a.window.decorView).filterIsInstance<EditText>()

    @Test fun settingsSwitchesModeAndSwapsTheTemplate() {
        st.mode = Store.MODE_CALLS; st.lang = "ar"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        buttons(a).first { it.text.toString() == "الإعدادات" }.performClick()
        assertTrue(labels(a).any { it.contains("وضع التطبيق") })
        assertTrue(edits(a).any { it.text.toString() == Store.DEFAULT_TEMPLATE })
        buttons(a).first { it.text.toString() == "رسايل واردة" }.performClick()
        assertEquals(Store.MODE_SMS, st.mode)
        assertTrue(labels(a).any { it.contains("أي مرسل وأي وقت") })
        assertTrue(edits(a).any { it.text.toString() == Store.DEFAULT_SMS_TEMPLATE })
        assertFalse(edits(a).any { it.text.toString() == Store.DEFAULT_TEMPLATE })
        edits(a).first { it.text.toString() == Store.DEFAULT_SMS_TEMPLATE }.setText("من {name}: {text}")
        buttons(a).first { it.text.toString() == "حفظ" }.performClick()
        assertEquals("من {name}: {text}", st.smsTemplate)
    }
    @Test fun smsTemplatePreviewShowsTheIncomingMessage() {
        st.lang = "ar"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        buttons(a).first { it.text.toString() == "الإعدادات" }.performClick()
        val l = labels(a).joinToString("\n")
        assertTrue(l, l.contains("كود التحقق 1234"))
    }
    @Test fun dashboardShowsTheModeAndTheSmsStatus() {
        st.lang = "ar"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val l = labels(a)
        assertTrue(l.toString(), l.any { it.contains("الوضع: رسايل واردة") })
        assertTrue(l.toString(), l.any { it.contains("شغال، بيحوّل الرسايل الواردة") })
    }
    @Test fun smsStatusGoesRedWhenReceivingIsNotAllowed() {
        shadowOf(app).denyPermissions(Manifest.permission.RECEIVE_SMS)
        st.lang = "ar"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val l = labels(a)
        assertTrue(l.toString(), l.any { it.contains("ناقص: ") && it.contains("استقبال الرسائل") })
        assertTrue(buttons(a).any { it.text.toString() == "امنح الأذونات" })
    }
    @Test fun callModeIsUntouchedByDefault() {
        st.mode = Store.MODE_CALLS; st.lang = "ar"
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val l = labels(a)
        assertTrue(l.toString(), l.any { it.contains("الوضع: مكالمات فايتة") })
        assertFalse(l.any { it.contains("بيحوّل الرسايل") })
        assertFalse(Perms.needed(Store.MODE_CALLS).contains(Manifest.permission.RECEIVE_SMS))
    }
}
