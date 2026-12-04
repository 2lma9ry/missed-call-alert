package com.missedcall.reporter

import android.content.Context
import android.content.pm.PackageManager

object Perms {
    val required = listOf(
        android.Manifest.permission.SEND_SMS, android.Manifest.permission.READ_CALL_LOG,
        android.Manifest.permission.READ_PHONE_STATE, android.Manifest.permission.READ_CONTACTS
    )
    fun has(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun missing(c: Context) = required.filter { !has(c, it) }
    fun allGranted(c: Context) = missing(c).isEmpty()
}
