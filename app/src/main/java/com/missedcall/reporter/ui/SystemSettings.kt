package com.missedcall.reporter.ui

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.missedcall.reporter.Device

/** Opens the phone's own settings pages the app depends on. */
class SystemSettings(private val host: Host) {
    private val a get() = host.activity

    fun openAppInfo() = a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.packageName}")))

    fun batteryUnrestricted() = a.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(a.packageName)

    fun openBattery() {
        try {
            if (!batteryUnrestricted()) {
                a.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${a.packageName}"))); return
            }
            if (Device.isXiaomi() && openXiaomiBatteryPage()) return
            host.toast(host.s.batteryManual)
            openAppInfo()
        } catch (e: Exception) {
            try { a.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (e2: Exception) { openAppInfo() }
        }
    }

    /** The per-app battery page of MIUI / HyperOS, where "No restrictions" is chosen. */
    private fun openXiaomiBatteryPage(): Boolean = try {
        a.startActivity(Intent().setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            .putExtra("package_name", a.packageName).putExtra("package_label", a.getString(com.missedcall.reporter.R.string.app_name)))
        true
    } catch (e: Exception) { false }

    fun openAutostart() {
        val tries = listOf(
            Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT)
        )
        for (i in tries) {
            try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); a.startActivity(i); return } catch (e: Exception) { }
        }
        host.toast(host.s.autostartManual)
        openAppInfo()
    }
}
