package com.missedcall.reporter

object ThemeMode {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
    fun isDark(mode: String, systemIsNight: Boolean) = when (mode) { DARK -> true; LIGHT -> false; else -> systemIsNight }
}
