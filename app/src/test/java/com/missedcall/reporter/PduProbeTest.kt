package com.missedcall.reporter

import android.content.Intent
import android.telephony.SmsMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PduProbeTest {
    private fun pdu(from: String, body: String, at: Long): ByteArray {
        val sb = StringBuilder("00")
        sb.append("04")
        val digits = from.removePrefix("+")
        sb.append(String.format("%02X", digits.length))
        sb.append("91")
        var i = 0
        while (i < digits.length) {
            val a = digits[i]
            val b = if (i + 1 < digits.length) digits[i + 1] else 'F'
            sb.append(b).append(a); i += 2
        }
        sb.append("00"); sb.append("08")
        val c = Calendar.getInstance().apply { timeInMillis = at }
        fun swap(v: Int) = String.format("%02X", (v % 10) * 16 + v / 10)
        sb.append(swap(c.get(Calendar.YEAR) % 100)).append(swap(c.get(Calendar.MONTH) + 1)).append(swap(c.get(Calendar.DAY_OF_MONTH)))
        sb.append(swap(c.get(Calendar.HOUR_OF_DAY))).append(swap(c.get(Calendar.MINUTE))).append(swap(c.get(Calendar.SECOND)))
        sb.append("00")
        val ud = body.toByteArray(Charsets.UTF_16BE)
        sb.append(String.format("%02X", ud.size))
        for (b in ud) sb.append(String.format("%02X", b.toInt() and 0xFF))
        val hex = sb.toString()
        return ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    @Test fun probe() {
        val p = pdu("+20123456789", "كود 1234", System.currentTimeMillis())
        println("PROBE hex=" + p.joinToString("") { String.format("%02X", it) })
        try {
            val arr = android.provider.Telephony.Sms.Intents.getMessagesFromIntent(
                Intent("android.provider.Telephony.SMS_RECEIVED").putExtra("pdus", arrayOf(p)))
            println("PROBE count=" + arr.size)
            arr.forEach { m -> println("PROBE addr=" + m?.originatingAddress + " body=" + m?.messageBody + " ts=" + m?.timestampMillis) }
        } catch (e: Throwable) {
            println("PROBE THREW " + e.javaClass.name + ": " + e.message)
        }
        try {
            val m = SmsMessage.createFromPdu(p, "3gpp")
            println("PROBE direct=" + m?.originatingAddress + " / " + m?.messageBody)
        } catch (e: Throwable) { println("PROBE direct THREW " + e.javaClass.name + ": " + e.message) }
    }
}
