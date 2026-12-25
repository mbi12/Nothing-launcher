package com.nothing.launcher.ui

import android.content.Context
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityManager

/** Short, hardware-friendly animations with system reduced-motion support. */
class AnimationController(private val context: Context) {
    var speed: Int = 1 // 0 off, 1 reduced, 2 standard

    fun duration(base: Long): Long {
        if (!enabled()) return 0L
        return when (speed) { 0 -> 0L; 1 -> (base * 0.55f).toLong(); else -> base }
    }

    fun enabled(): Boolean {
        if (speed == 0) return false
        val scale = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (_: Throwable) { 1f }
        if (scale == 0f) return false
        return try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            am?.isTouchExplorationEnabled != true
        } catch (_: Throwable) { true }
    }

    fun press(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> animateScale(v, 0.92f)
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> animateScale(v, 1f)
            }
            false
        }
    }

    private fun animateScale(view: View, scale: Float) {
        val d = duration(120L)
        view.animate().scaleX(scale).scaleY(scale).setDuration(d).start()
    }

    fun spring(view: View) {
        if (!enabled()) return
        view.scaleX = 0.94f
        view.scaleY = 0.94f
        view.animate().scaleX(1f).scaleY(1f)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.25f))
            .setDuration(duration(220L)).start()
    }

    fun entrance(view: View) {
        if (!enabled()) {
            view.alpha = 1f; view.scaleX = 1f; view.scaleY = 1f; return
        }
        view.alpha = 0f
        view.scaleX = 0.96f
        view.scaleY = 0.96f
        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(duration(220L)).start()
    }

    fun showDrawer(view: View, onEnd: () -> Unit = {}) {
        view.visibility = View.VISIBLE
        if (!enabled()) { view.alpha = 1f; view.translationY = 0f; onEnd(); return }
        view.alpha = 0f
        view.translationY = view.height * 0.12f
        view.animate().alpha(1f).translationY(0f).setDuration(duration(240L))
            .withEndAction(onEnd).start()
    }

    fun hideDrawer(view: View, onEnd: () -> Unit = {}) {
        if (!enabled()) { view.visibility = View.GONE; onEnd(); return }
        view.animate().alpha(0f).translationY(view.height * 0.08f).setDuration(duration(180L))
            .withEndAction { view.visibility = View.GONE; view.alpha = 1f; view.translationY = 0f; onEnd() }.start()
    }
}
