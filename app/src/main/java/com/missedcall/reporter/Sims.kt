package com.missedcall.reporter

import android.content.Context
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager

object Sims {
    /** map of slot (1,2) -> subscription id */
    fun subs(c: Context): Map<Int, Pair<Int, String>> {
        val out = HashMap<Int, Pair<Int, String>>()
        try {
            if (!Perms.has(c, android.Manifest.permission.READ_PHONE_STATE)) return out
            val sm = c.getSystemService(SubscriptionManager::class.java)
            for (i in sm.activeSubscriptionInfoList ?: emptyList()) {
                out[i.simSlotIndex + 1] = Pair(i.subscriptionId, i.carrierName?.toString() ?: "")
            }
        } catch (e: Exception) { }
        return out
    }
    fun manager(c: Context, slot: Int): Pair<SmsManager, String> {
        val note: String
        if (slot in 1..2) {
            val s = subs(c)[slot]
            if (s != null) {
                val m = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java).createForSubscriptionId(s.first)
                else @Suppress("DEPRECATION") SmsManager.getSmsManagerForSubscriptionId(s.first)
                return Pair(m, "")
            }
            note = Strings(Store(c).lang == "ar").simMissingNote(slot)
        } else note = ""
        val m = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
        return Pair(m, note)
    }
}
