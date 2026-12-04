package com.missedcall.reporter.ui

import android.Manifest
import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import com.missedcall.reporter.Perms
import com.missedcall.reporter.Runner

/** Lets the user pick a number from contacts: the system picker, or a built-in list when the phone has no contacts app. */
class ContactPicker(private val host: Host, private val requestCode: Int) {
    private var kind = ""
    private var index = -1

    fun pick(kind: String, index: Int) {
        this.kind = kind; this.index = index
        val a = host.activity
        if (!Perms.has(a, Manifest.permission.READ_CONTACTS)) {
            host.toast(host.s.contactsNeedPermission); host.askPermission(Manifest.permission.READ_CONTACTS); return
        }
        try { a.startActivityForResult(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), requestCode) }
        catch (e: Exception) { showBuiltIn() }
    }

    /** Call from Activity.onActivityResult. */
    fun onResult(ok: Boolean, uri: Uri?) {
        if (!ok) return
        val n = readNumber(uri)
        if (n.isNullOrBlank()) host.toast(host.s.contactReadFail) else host.deliverPicked(kind, index, n)
    }

    private fun readNumber(uri: Uri?): String? {
        if (uri == null) return null
        return try {
            host.activity.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
                if (!c.moveToFirst()) null else {
                    val i = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (i >= 0) c.getString(i) else c.getString(0)
                }
            }
        } catch (e: Exception) { null }
    }

    private fun loadContacts(): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        try {
            host.activity.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")?.use { c ->
                val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (c.moveToNext() && out.size < 2000) {
                    val num = if (pi >= 0) c.getString(pi) else null
                    if (num.isNullOrBlank()) continue
                    out.add(Pair(if (ni >= 0) (c.getString(ni) ?: num) else num, num))
                }
            }
        } catch (e: Exception) { }
        return out
    }

    private fun showBuiltIn() {
        val a = host.activity; val k = host.kit
        @Suppress("DEPRECATION")
        val loading = ProgressDialog.show(a, "", host.s.contactsLoading, true, true)
        val k0 = kind; val i0 = index
        Runner.run {
            val list = loadContacts()
            host.post(0) {
                try { loading.dismiss() } catch (e: Exception) { }
                if (list.isEmpty()) { host.toast(host.s.contactsNone); return@post }
                val search = EditText(a).apply { hint = host.s.contactsSearch }
                val lv = ListView(a)
                var shown = list
                val ad = ArrayAdapter<String>(a, android.R.layout.simple_list_item_1, ArrayList(shown.map { "${it.first} - ${it.second}" }))
                lv.adapter = ad
                k.onText(search) { q ->
                    shown = if (q.isBlank()) list else list.filter { it.first.contains(q, true) || it.second.contains(q) }
                    ad.clear(); ad.addAll(shown.map { "${it.first} - ${it.second}" }); ad.notifyDataSetChanged()
                }
                val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(k.dp(12), k.dp(8), k.dp(12), 0); addView(search); addView(lv) }
                val dlg = AlertDialog.Builder(a).setTitle(host.s.contactsPickTitle).setView(box).setNegativeButton(host.s.cancel, null).create()
                lv.setOnItemClickListener { _, _, pos, _ ->
                    if (pos in shown.indices) { dlg.dismiss(); host.deliverPicked(k0, i0, shown[pos].second) }
                }
                dlg.show()
            }
        }
    }
}
