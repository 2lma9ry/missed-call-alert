package com.missedcall.reporter.ui

import android.content.Context
import com.missedcall.reporter.R

/** The colors of the app, light or OLED dark. Values come from res/values/colors.xml; screens never write a color literal. */
class Palette(private val ctx: Context, val dark: Boolean) {
    private fun c(id: Int) = ctx.getColor(id)
    private fun pick(light: Int, night: Int) = c(if (dark) night else light)

    /** Header and hero gradient: navy, top-left to bottom-right. */
    val gradientStart = c(R.color.brandNavy)
    val gradientEnd = c(R.color.brandNavyDeep)
    /** Text and icons on the gradient. */
    val onGradient = c(R.color.onBrand)
    /** Brand accent (teal): primary buttons, switches, selected segments. */
    val primary = c(R.color.brandAccent)
    /** Text on the accent. */
    val onPrimary = c(R.color.onAccent)
    /** Brand color used for links, ticks and outlines on a surface. */
    val brandText = pick(R.color.brandInkLight, R.color.brandAccentDark)

    val background = pick(R.color.surfaceLightAlt, R.color.surfaceDark)
    val card = pick(R.color.surfaceLight, R.color.surfaceDarkAlt)
    /** A card that sits on top of another card in dark mode. */
    val cardRaised = pick(R.color.surfaceLightAlt, R.color.surfaceDarkRaised)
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
