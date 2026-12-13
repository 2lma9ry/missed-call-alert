package com.missedcall.reporter

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Tpl {
    fun render(t: String, owner: String, company: String, name: String, number: String, whenMs: Long, text: String = ""): String {
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(whenMs))
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(whenMs))
        return t.replace("{owner}", owner).replace("{company}", company).replace("{name}", name)
            .replace("{number}", number).replace("{time}", time).replace("{date}", date)
            .replace("{text}", text)   // last: the incoming message is never itself substituted
    }

    private const val GSM = "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
    private const val GSM_EXT = "^{}\\[~]|€\u000c"

    /** returns Triple(chars, segments, unicode) */
    fun count(s: String): Triple<Int, Int, Boolean> {
        var gsm = true
        var units = 0
        for (c in s) {
            when {
                GSM.indexOf(c) >= 0 -> units += 1
                GSM_EXT.indexOf(c) >= 0 -> units += 2
                else -> { gsm = false }
            }
        }
        if (gsm) {
            val seg = if (units == 0) 0 else if (units <= 160) 1 else (units + 152) / 153
            return Triple(units, seg, false)
        }
        val n = s.length
        val seg = if (n == 0) 0 else if (n <= 70) 1 else (n + 66) / 67
        return Triple(n, seg, true)
    }
}
