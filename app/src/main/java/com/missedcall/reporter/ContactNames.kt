package com.missedcall.reporter

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract

object ContactNames {
    /** The contact name saved for [number], or null when unknown or contacts permission is missing. */
    fun lookup(c: Context, number: String): String? {
        if (!Recipients.isValid(number) || !Perms.has(c, android.Manifest.permission.READ_CONTACTS)) return null
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(Recipients.clean(number)))
            c.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0)?.takeIf { n -> n.isNotBlank() } else null
            }
        } catch (e: Exception) { null }
    }
}
