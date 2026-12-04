package com.missedcall.reporter

import android.os.Build

object Device {
    /** True on Xiaomi, Redmi and POCO phones, which kill background apps unless Autostart and battery are allowed. */
    fun isXiaomi(manufacturer: String = Build.MANUFACTURER, brand: String = Build.BRAND): Boolean {
        val m = "$manufacturer $brand".lowercase()
        return listOf("xiaomi", "redmi", "poco").any { m.contains(it) }
    }
}
