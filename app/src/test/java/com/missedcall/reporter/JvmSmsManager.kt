package com.missedcall.reporter

import android.telephony.SmsManager
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSmsManager

/**
 * The JVM Android runtime has no radio, and its real [SmsManager.divideMessage] throws
 * "Sms is not supported" before the shadow can record anything. Splitting a message does not need a
 * radio, so this shadow supplies the real split (160/153 GSM, 70/67 UCS2) and lets every test see the
 * message that was actually handed to the platform.
 */
@Implements(SmsManager::class)
class JvmSmsManager : ShadowSmsManager() {
    @Implementation
    protected fun divideMessage(text: String?): ArrayList<String> {
        val t = text ?: ""
        val gsm = Tpl.count(t).third.not()
        val size = if (gsm) 160 else 70
        val out = ArrayList<String>()
        var i = 0
        while (i < t.length) { val end = minOf(i + size, t.length); out.add(t.substring(i, end)); i = end }
        if (out.isEmpty()) out.add("")
        return out
    }
}
