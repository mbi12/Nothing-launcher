package com.nothing.launcher.gesture

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration

/** Observes dispatchTouchEvent without consuming normal pager/list touches. */
class GestureManager(context: Context, private val callbacks: Callbacks) {
    interface Callbacks {
        fun onSwipeUp()
        fun onSwipeDown()
        fun onDoubleTap()
        fun onPinch()
        fun isDoubleTapArea(event: MotionEvent): Boolean = true
    }

    private val tracker = GestureTracker(ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    fun onTouch(event: MotionEvent, enabled: Boolean) {
        if (!enabled) {
            tracker.onCancel()
            return
        }
        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracker.onDown(event.x, event.y, callbacks.isDoubleTapArea(event))
                GestureTracker.Action.NONE
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) tracker.onPointerDown(distance(event))
                GestureTracker.Action.NONE
            }
            MotionEvent.ACTION_POINTER_UP -> {
                tracker.onPointerUp()
                GestureTracker.Action.NONE
            }
            MotionEvent.ACTION_MOVE -> tracker.onMove(event.x, event.y, event.pointerCount, distance(event))
            MotionEvent.ACTION_UP -> tracker.onUp(event.x, event.y, event.eventTime)
            MotionEvent.ACTION_CANCEL -> {
                tracker.onCancel()
                GestureTracker.Action.NONE
            }
            else -> GestureTracker.Action.NONE
        }
        when (action) {
            GestureTracker.Action.SWIPE_UP -> callbacks.onSwipeUp()
            GestureTracker.Action.SWIPE_DOWN -> callbacks.onSwipeDown()
            GestureTracker.Action.DOUBLE_TAP -> callbacks.onDoubleTap()
            GestureTracker.Action.PINCH -> callbacks.onPinch()
            GestureTracker.Action.NONE -> Unit
        }
    }

    private fun distance(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
    }
}
