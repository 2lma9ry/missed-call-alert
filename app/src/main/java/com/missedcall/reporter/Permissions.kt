package com.missedcall.reporter

import android.content.Context
import android.content.pm.PackageManager

object Perms {
    /** Everything the missed-call mode needs. */
    val required = listOf(
        android.Manifest.permission.SEND_SMS, android.Manifest.permission.READ_CALL_LOG,
        android.Manifest.permission.READ_PHONE_STATE, android.Manifest.permission.READ_CONTACTS
    )
    /** SMS mode never reads the call log; it receives messages instead. */
    val smsRequired = listOf(
        android.Manifest.permission.SEND_SMS, android.Manifest.permission.RECEIVE_SMS,
        android.Manifest.permission.READ_PHONE_STATE, android.Manifest.permission.READ_CONTACTS
    )
    fun needed(mode: String) = if (mode == Store.MODE_SMS) smsRequired else required
    fun has(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun missing(c: Context) = required.filter { !has(c, it) }
    fun missing(c: Context, mode: String) = needed(mode).filter { !has(c, it) }
    fun allGranted(c: Context) = missing(c).isEmpty()
    fun allGranted(c: Context, mode: String) = missing(c, mode).isEmpty()
}
