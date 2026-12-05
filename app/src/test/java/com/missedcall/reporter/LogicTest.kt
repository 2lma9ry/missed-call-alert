package com.missedcall.reporter

import com.missedcall.reporter.ui.ProfileDraft
import com.missedcall.reporter.ui.SettingsDraft
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class StatusRulesTest {
    private val now = 1_000_000_000_000L
    private fun eval(mon: Boolean = true, missing: List<String> = emptyList(), battery: Boolean = false, last: Long = now - 60_000) =
        StatusRules.evaluate(mon, missing, battery, last, now)

    @Test fun greenWhenEverythingIsFine() {
        val s = eval(); assertEquals(Level.GREEN, s.level); assertEquals(Fix.NONE, s.fix); assertEquals(1L, s.minutesSinceCheck)
    }
    @Test fun redWhenMonitoringIsOff() { val s = eval(mon = false); assertEquals(Level.RED, s.level); assertEquals(Fix.TURN_ON, s.fix) }
    @Test fun redWhenPermissionMissing() {
        val s = eval(missing = listOf("android.permission.SEND_SMS")); assertEquals(Level.RED, s.level); assertEquals(Fix.GRANT, s.fix)
    }
    @Test fun amberWhenBatteryRestricted() { val s = eval(battery = true); assertEquals(Level.AMBER, s.level); assertEquals(Fix.BATTERY, s.fix) }
    @Test fun amberAfterTwentyMinutesWithoutCheck() {
        assertEquals(Level.GREEN, eval(last = now - 19 * 60_000).level)
        val s = eval(last = now - 20 * 60_000); assertEquals(Level.AMBER, s.level); assertEquals(Fix.CHECK_NOW, s.fix)
    }
    @Test fun amberWhenNeverChecked() { val s = eval(last = 0); assertEquals(Level.AMBER, s.level); assertNull(s.minutesSinceCheck) }
    @Test fun offBeatsEverythingElse() { assertEquals(Reason.MONITORING_OFF, eval(mon = false, missing = listOf("x"), battery = true, last = 0).reason) }
    @Test fun permissionBeatsBattery() { assertEquals(Reason.PERMISSION_MISSING, eval(missing = listOf("x"), battery = true).reason) }
}

class HistoryModelTest {
    private val zone = TimeZone.getTimeZone("Africa/Cairo")
    private fun at(dayOffset: Int, h: Int, m: Int = 0): Long = Calendar.getInstance(zone).apply {
        set(2026, Calendar.DECEMBER, 5, h, m, 0); set(Calendar.MILLISECOND, 0); add(Calendar.DAY_OF_YEAR, dayOffset)
    }.timeInMillis
    private fun entry(id: String, t: Long, vararg status: String) = CallEntry(id, t, "Ali", false, "txt", status.mapIndexed { i, s -> Delivery("+2010$i", s, "") })

    @Test fun groupsIntoTodayYesterdayAndOlder() {
        val list = listOf(entry("a", at(0, 14)), entry("b", at(0, 9)), entry("c", at(-1, 22)), entry("d", at(-3, 10)))
        val g = HistoryModel.group(list, at(0, 15), zone)
        assertEquals(listOf(Day.TODAY, Day.YESTERDAY, Day.OLDER), g.map { it.day })
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("d")), g.map { it.entries.map { e -> e.id } })
    }
    @Test fun justAfterMidnightIsStillYesterday() {
        val g = HistoryModel.group(listOf(entry("a", at(-1, 23, 59))), at(0, 0, 1), zone)
        assertEquals(Day.YESTERDAY, g[0].day)
    }
    @Test fun emptyListGivesNoGroups() { assertTrue(HistoryModel.group(emptyList(), at(0, 1), zone).isEmpty()) }
    @Test fun outcomeRules() {
        assertEquals(Outcome.SENT, entry("a", 1, "sent", "sent").outcome)
        assertEquals(Outcome.FAILED, entry("a", 1, "sent", "failed").outcome)
        assertEquals(Outcome.PENDING, entry("a", 1, "sent", "queued").outcome)
        assertEquals(Outcome.SKIPPED, entry("a", 1, "skipped").outcome)
        assertEquals(Outcome.FAILED, entry("a", 1, "queued", "failed").outcome)
    }
}

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class HistoryParseTest {
    @Test fun parsesStoredJson() {
        val arr = JSONArray().put(JSONObject().put("id", "x").put("ts", 5L).put("call", 9L).put("caller", "Sara +20100").put("test", true).put("text", "hi")
            .put("results", JSONArray().put(JSONObject().put("num", "+2011").put("status", "failed").put("reason", "no network service"))))
        val e = HistoryModel.parse(arr)[0]
        assertEquals(9L, e.time); assertTrue(e.test); assertEquals(Outcome.FAILED, e.outcome); assertEquals("no network service", e.deliveries[0].reason)
    }
}

class RecipientsTest {
    @Test fun cleansAndAccepts() {
        val r = Recipients.validate(listOf("+20 100-000-0001", ""), true); assertTrue(r.ok); assertEquals(listOf("+201000000001"), r.numbers)
    }
    @Test fun emptyFirstFieldIsAnError() { assertEquals(Recipients.Error.EMPTY, Recipients.validate(listOf("", ""), true).errors[0]) }
    @Test fun emptyIsFineWhenNotRequired() { assertTrue(Recipients.validate(listOf(""), false).ok) }
    @Test fun invalidAndDuplicateAreReportedPerField() {
        val r = Recipients.validate(listOf("+201000000001", "abc", "+201000000001"), true)
        assertEquals(Recipients.Error.INVALID, r.errors[1]); assertEquals(Recipients.Error.DUPLICATE, r.errors[2]); assertFalse(r.ok)
    }
}

class StringsTest {
    @Test fun storedReasonsAreTranslatedFromEitherLanguage() {
        assertEquals("مفيش شبكة", Strings.AR.reason("no network service"))
        assertEquals("no network service", Strings.EN.reason("مفيش شبكة"))
        assertTrue(Strings.AR.reason("SIM 2 not found, default SIM used").contains("الشريحة 2"))
        assertTrue(Strings.AR.reason("error 7").contains("7"))
        assertEquals(Strings.AR.failSecurity, Strings.AR.reason("SecurityException: denied"))
        assertEquals("", Strings.AR.reason(""))
    }
    @Test fun permissionsGetPlainNames() {
        assertEquals("إرسال الرسائل", Strings.AR.permName("android.permission.SEND_SMS"))
        assertEquals("Call log", Strings.EN.permName("READ_CALL_LOG"))
    }
    @Test fun arabicHasNoRawEnglishValues() {
        assertEquals("شغالة", Strings.AR.on); assertEquals("مفيش", Strings.AR.none)
        assertEquals("تجربة", Strings.AR.testTag)
    }
    @Test fun diagnosticsNotesAreTranslated() {
        assertEquals("المراقبة متوقفة", Strings.AR.diagNote("monitoring is OFF"))
        assertTrue(Strings.AR.diagNote("READ_CALL_LOG not granted").contains("سجل المكالمات"))
    }
}

class ProfileTest {
    @Test fun listedCompanyMapsToDropdownIndex() {
        val d = ProfileDraft.from(Profile("A", "", Companies.TOP[2]))
        assertEquals(3, d.companyChoice); assertEquals(Companies.TOP[2], d.company())
    }
    @Test fun unknownCompanyMapsToOther() {
        val d = ProfileDraft.from(Profile("A", "", "My Co"))
        assertEquals(Companies.TOP.size + 1, d.companyChoice); assertEquals("My Co", d.company())
    }
    @Test fun noCompanyMeansNothingChosen() { assertEquals("", ProfileDraft.from(Profile("A", "", "")).company()) }
    @Test fun otherChoiceUsesTheTypedName() { assertEquals("Zed", ProfileDraft("A", "", Companies.TOP.size + 1, " Zed ").company()) }
    @Test fun deviceDetection() {
        assertTrue(Device.isXiaomi("Xiaomi", "Redmi")); assertTrue(Device.isXiaomi("Xiaomi", "POCO")); assertFalse(Device.isXiaomi("samsung", "samsung"))
    }
    @Test fun emptyRowsDoNotCountAsChanges() {
        val a = SettingsDraft(ProfileDraft("A", "", 1, ""), listOf("+201000000001"), 0, "t", true, 0, 1, true, true, "40", listOf(""))
        assertEquals(a.normalized(), a.copy(recipients = listOf("+201000000001", ""), important = emptyList()).normalized())
        assertFalse(a.normalized() == a.copy(template = "u").normalized())
    }

    @Test fun companyListIsTheVerifiedOrder() {
        assertEquals(
            listOf("Teleperformance Egypt", "Concentrix Egypt", "Xceed", "VOIS Egypt", "Sutherland Egypt",
                "RAYA CX", "iSON Xperiences", "Foundever Egypt", "ETISAL International", "Intelcia Egypt"),
            Companies.TOP
        )
    }
}
