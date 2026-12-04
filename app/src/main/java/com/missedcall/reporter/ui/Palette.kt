package com.missedcall.reporter.ui

import android.content.Context
import com.missedcall.reporter.R

/** The colors of the app, light or dark. Values come from res/values/colors.xml. Screens never write a color literal. */
class Palette(private val ctx: Context, val dark: Boolean) {
    private fun c(id: Int) = ctx.getColor(id)
    private fun pick(light: Int, night: Int) = c(if (dark) night else light)

    val gradientStart = c(R.color.brandGradientStart)
    val gradientEnd = c(R.color.brandGradientEnd)
    val primary = c(R.color.brandPrimary)
    val onPrimary = c(R.color.onBrand)
    /** Brand color used for text, ticks and outlines on the surface (lighter in dark mode). */
    val brandText = pick(R.color.brandPrimary, R.color.brandOnDark)

    val background = pick(R.color.surfaceLightAlt, R.color.surfaceDark)
    val card = pick(R.color.surfaceLight, R.color.surfaceDarkAlt)
    val stroke = pick(R.color.strokeLight, R.color.strokeDark)
    val text = pick(R.color.textPrimaryLight, R.color.textPrimaryDark)
    val hint = pick(R.color.textSecondaryLight, R.color.textSecondaryDark)

    val ok = pick(R.color.okLight, R.color.okDark)
    val okBg = pick(R.color.okBgLight, R.color.okBgDark)
    val warn = pick(R.color.warnLight, R.color.warnDark)
    val warnBg = pick(R.color.warnBgLight, R.color.warnBgDark)
    /** Alert states only: missed call problems, failures, errors. */
    val alert = c(R.color.alertAccent)
    val bad = pick(R.color.alertTextLight, R.color.alertTextDark)
    val badBg = pick(R.color.alertBgLight, R.color.alertBgDark)
}
