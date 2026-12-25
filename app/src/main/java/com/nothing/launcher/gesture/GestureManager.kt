package com.nothing.launcher.gesture

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.abs

/** Observes dispatchTouchEvent without consuming normal pager/list touches. */
class GestureManager(context: Context, private val callbacks: Callbacks) {
    interface Callbacks {
        fun onSwipeUp()
        fun onSwipeDown()
        fun onDoubleTap()
        fun onPinch()
        fun isDoubleTapArea(event: MotionEvent): Boolean = true
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f
    private var initialPinchDistance = 0f
    private var pinched = false
    private var moved = false
    private var doubleTapArea = true

    fun onTouch(event: MotionEvent, enabled: Boolean) {
        if (!enabled) { reset(); return }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y; moved = false; pinched = false
                doubleTapArea = callbacks.isDoubleTapArea(event)
                initialPinchDistance = 0f
            }
            MotionEvent.ACTION_POINTER_DOWN -> if (event.pointerCount >= 2) {
                initialPinchDistance = distance(event)
                pinched = false
                moved = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2 && initialPinchDistance > 0f) {
                    val ratio = distance(event) / initialPinchDistance
                    if (ratio < 0.78f && !pinched) {
                        pinched = true
                        callbacks.onPinch()
                    }
                } else if (abs(event.x - downX) > touchSlop * 2 || abs(event.y - downY) > touchSlop * 2) {
                    moved = true
                }
            }
            MotionEvent.ACTION_UP -> {
                if (event.pointerCount == 1 && !pinched) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (abs(dy) > touchSlop * 5 && abs(dy) > abs(dx) * 1.4f) {
                        if (dy < 0) callbacks.onSwipeUp() else callbacks.onSwipeDown()
                        reset()
                        return
                    }
                    if (!doubleTapArea) lastTapTime = 0L
                    if (doubleTapArea && !moved && abs(dx) < touchSlop * 2 && abs(dy) < touchSlop * 2) {
                        val now = event.eventTime
                        if (now - lastTapTime < 320L &&
                            abs(event.x - lastTapX) < touchSlop * 3 && abs(event.y - lastTapY) < touchSlop * 3
                        ) {
                            callbacks.onDoubleTap()
                            lastTapTime = 0L
                        } else {
                            lastTapTime = now
                            lastTapX = event.x
                            lastTapY = event.y
                        }
                    }
                }
                resetMovementOnly()
            }
            MotionEvent.ACTION_CANCEL -> reset()
        }
    }

    private fun distance(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
    }

    private fun resetMovementOnly() { moved = false; initialPinchDistance = 0f; pinched = false }
    private fun reset() { resetMovementOnly(); downX = 0f; downY = 0f }
}
