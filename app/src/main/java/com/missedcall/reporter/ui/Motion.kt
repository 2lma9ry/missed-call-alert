package com.missedcall.reporter.ui

import android.animation.ValueAnimator
import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import kotlin.math.abs

/** Small, cheap animations. They are skipped when the user turned animations off in system settings. */
object Motion {
    private const val FAST = 180L
    fun enabled() = ValueAnimator.areAnimatorsEnabled()

    fun fadeIn(v: View, delay: Long = 0, rise: Float = 12f) {
        if (!enabled()) return
        val d = v.resources.displayMetrics.density
        v.alpha = 0f; v.translationY = rise * d
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(FAST).start()
    }

    /** Fades the first few children in one after another when a screen appears. */
    fun stagger(parent: ViewGroup, max: Int = 6) {
        for (i in 0 until minOf(parent.childCount, max)) fadeIn(parent.getChildAt(i), i * 30L, 8f)
    }

    /** Slides a new screen in from the side it was reached from. [forward] follows reading direction. */
    fun slideIn(v: View, forward: Boolean, rtl: Boolean) {
        if (!enabled()) return
        val d = v.resources.displayMetrics.density
        val sign = (if (forward) 1 else -1) * (if (rtl) -1 else 1)
        v.alpha = 0f; v.translationX = 36f * d * sign
        v.animate().alpha(1f).translationX(0f).setDuration(220).start()
    }

    /** A light press effect for buttons. */
    fun pressable(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (enabled()) view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (enabled()) view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
            false
        }
    }
}

/**
 * Wraps a screen and reports horizontal swipes without stealing touches, so scrolling and typing keep working.
 * [onSwipe] gets true for a swipe that goes forward in reading direction (left in English, right in Arabic).
 */
class SwipeLayout(c: Context, private val rtl: Boolean, private val onSwipe: (forward: Boolean) -> Unit) : FrameLayout(c) {
    private val detector = GestureDetector(c, object : GestureDetector.SimpleOnGestureListener() {
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (e1 == null) return false
            val dx = e2.x - e1.x; val dy = e2.y - e1.y
            val d = resources.displayMetrics.density
            if (abs(dx) < 90 * d || abs(dx) < abs(dy) * 2 || abs(vx) < 600 * d) return false
            onSwipe((dx < 0) != rtl)
            return true
        }
    })
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean { detector.onTouchEvent(ev); return super.dispatchTouchEvent(ev) }
}
