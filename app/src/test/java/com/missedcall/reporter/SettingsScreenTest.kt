package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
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
import org.robolectric.shadows.ShadowContentResolver

/** Minimal fake contacts provider: any query returns one phone number. */
class FakeContactsProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val c = MatrixCursor(arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME))
        c.addRow(arrayOf<Any>("+201234567890", "Ahmed Test"))
        c.addRow(arrayOf<Any>("+201000000002", "Sara Test"))
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsScreenTest {

    private lateinit var app: android.app.Application

    @Before fun setUp() {
        app = RuntimeEnvironment.getApplication()
        val st = Store(app)
        st.setupDone = true
        st.monitoring = false
        st.owner = "Test Owner"
        st.company = "Test Co"
        st.recipients = listOf("+201000000001")
        st.lang = "ar"
        shadowOf(app).grantPermissions(
            Manifest.permission.SEND_SMS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS
        )
    }

    // ---------- helpers ----------
    private fun allViews(v: View): List<View> {
        val out = ArrayList<View>()
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) out.addAll(allViews(v.getChildAt(i)))
        return out
    }
    private fun root(a: Activity) = a.window.decorView
    private fun labels(a: Activity) = allViews(root(a)).filterIsInstance<TextView>().map { it.text.toString() }
    private fun buttons(a: Activity) = allViews(root(a)).filterIsInstance<Button>()
    private fun edits(a: Activity) = allViews(root(a)).filterIsInstance<EditText>()
    private fun buttonWith(a: Activity, text: String): Button =
        buttons(a).firstOrNull { it.text.toString().contains(text) }
            ?: throw AssertionError("no button containing '$text'. buttons=" + buttons(a).map { it.text.toString() })

    private fun openSettings(): Pair<org.robolectric.android.controller.ActivityController<MainActivity>, MainActivity> {
        val ctrl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctrl.get()
        buttonWith(a, "الإعدادات").performClick()
        return Pair(ctrl, a)
    }

    // ---------- the reported bug ----------
    @Test fun settingsOpensWithoutClosing() {
        val (_, a) = openSettings()
        val l = labels(a)
        assertTrue("settings title missing: $l", l.any { it == "الإعدادات" })
        assertTrue("template section missing: $l", l.any { it == "نص الرسالة" })
        assertTrue("preview missing: $l", l.any { it.startsWith("معاينة") })
        assertTrue("segment counter missing: $l", l.any { it.contains("رسالة SMS") })
        assertTrue("language section missing: $l", l.any { it == "اللغة" })
        assertTrue("save button missing", buttons(a).any { it.text.toString() == "حفظ" })
        // template editor present and prefilled
        assertTrue("template editor missing", edits(a).any { it.text.toString() == Store.DEFAULT_TEMPLATE })
        // SIM spinner present
        assertTrue("SIM spinner missing", allViews(root(a)).filterIsInstance<Spinner>().size >= 2)
        // name + company + template + 4 recipient fields
        assertEquals("edit fields", 13, edits(a).size)
        assertEquals("contact buttons", 9, buttons(a).count { it.text.toString().contains("جهات الاتصال") })
    }

    // ---------- template editor / preview / segment counter ----------
    @Test fun templateEditorUpdatesPreviewAndCounter() {
        val (_, a) = openSettings()
        val tpl = edits(a).first { it.text.toString() == Store.DEFAULT_TEMPLATE }
        tpl.setText("{owner} - {name}")
        val l = labels(a)
        assertTrue("preview not updated: $l", l.any { it.contains("Test Owner - ") })
        assertTrue("counter not updated: $l", l.any { it.contains("رسالة SMS") && it.contains("حرف") })
        // force a multi-segment unicode message: 200 Arabic chars -> 3 segments
        tpl.setText("م".repeat(200))
        val l2 = labels(a)
        assertTrue("multi-segment warning missing: $l2", l2.any { it.contains("تحذير") })
    }

    // ---------- contact picker wiring ----------
    @Test fun contactButtonOpensSystemPicker() {
        val (_, a) = openSettings()
        buttonWith(a, "جهات الاتصال").performClick()
        val started = shadowOf(a).nextStartedActivityForResult
        assertNotNull("no activity started by the contacts button", started)
        assertEquals(Intent.ACTION_PICK, started.intent.action)
        assertEquals(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, started.intent.data)
        assertEquals(MainActivity.RC_PICK_CONTACT, started.requestCode)
    }

    @Test fun pickedContactFillsTheNumberField() {
        ShadowContentResolver.registerProviderInternal("com.android.contacts", FakeContactsProvider())
        val (_, a) = openSettings()
        // open the picker for the first recipient row
        buttons(a).filter { it.text.toString().contains("جهات الاتصال") }[0].performClick()
        val uri = Uri.parse("content://com.android.contacts/data/1234")
        a.onActivityResult(MainActivity.RC_PICK_CONTACT, Activity.RESULT_OK, Intent().setData(uri))
        val first = edits(a).firstOrNull { it.text.toString() == "+201234567890" }
        assertNotNull("picked number not written into the field. edits=" + edits(a).map { it.text.toString() }, first)
    }

    @Test fun cancelledOrEmptyPickDoesNotCrash() {
        val (_, a) = openSettings()
        buttons(a).filter { it.text.toString().contains("جهات الاتصال") }[0].performClick()
        a.onActivityResult(MainActivity.RC_PICK_CONTACT, Activity.RESULT_CANCELED, null)
        a.onActivityResult(MainActivity.RC_PICK_CONTACT, Activity.RESULT_OK, Intent())
        assertTrue(labels(a).any { it == "الإعدادات" })
    }

    // ---------- whole settings save path ----------
    @Test fun settingsSavePersistsEverything() {
        val (_, a) = openSettings()
        val fields = edits(a)
        val nameField = fields.first { it.text.toString() == "Test Owner" }
        val companyField = fields.first { it.text.toString() == "Test Co" }
        val tpl = fields.first { it.text.toString() == Store.DEFAULT_TEMPLATE }
        nameField.setText("Test O.")
        companyField.setText("Test Ltd")
        tpl.setText("Missed: {name}")
        fields.filter { it.text.toString().startsWith("+201") }[0].setText("+201111111111")
        buttons(a).first { it.text.toString() == "حفظ" }.performClick()
        val st = Store(app)
        assertEquals("Test O.", st.owner)
        assertEquals("Test Ltd", st.company)
        assertEquals("Missed: {name}", st.template)
        assertTrue("recipients not saved: " + st.recipients, st.recipients.contains("+201111111111"))
        assertTrue("did not return to dashboard: " + labels(a), labels(a).any { it == "Missed Call Alert" })
    }

    // ---------- wizard step 3: same picker, and typed values survive a re-render ----------
    @Test fun wizardStep3HasPickerAndKeepsTypedNumbers() {
        val st = Store(app)
        st.setupDone = false
        st.recipients = emptyList()
        val ctrl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctrl.get()
        buttonWith(a, "ابدأ").performClick()
        // step 1: name + company
        val e1 = edits(a)
        e1[0].setText("Owner")
        e1[1].setText("Test Co")
        buttonWith(a, "التالي").performClick()
        // step 2: permissions already granted
        buttonWith(a, "التالي").performClick()
        // step 3: recipients
        assertEquals("contact buttons in wizard", 4, buttons(a).count { it.text.toString().contains("جهات الاتصال") })
        val numField = edits(a)[0]
        numField.setText("+201000000009")
        // pick a contact into row 2
        buttons(a).filter { it.text.toString().contains("جهات الاتصال") }[1].performClick()
        ShadowContentResolver.registerProviderInternal("com.android.contacts", FakeContactsProvider())
        a.onActivityResult(MainActivity.RC_PICK_CONTACT, Activity.RESULT_OK, Intent().setData(Uri.parse("content://com.android.contacts/data/9")))
        // returning to the app re-renders the wizard: typed value must survive
        ctrl.pause(); ctrl.resume()
        val after = edits(a).map { it.text.toString() }
        assertTrue("typed number lost on re-render: $after", after.contains("+201000000009"))
        assertTrue("picked number lost on re-render: $after", after.contains("+201234567890"))
        buttonWith(a, "التالي").performClick()
        assertEquals(listOf("+201000000009", "+201234567890"), Store(app).recipients)
    }
}
