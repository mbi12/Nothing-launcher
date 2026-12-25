package com.nothing.launcher.gesture

import kotlin.math.abs

/** Pure touch state machine; Android MotionEvent adaptation lives in GestureManager. */
class GestureTracker(private val touchSlop: Float) {
    enum class Action { NONE, SWIPE_UP, SWIPE_DOWN, DOUBLE_TAP, PINCH }

    private var downX = 0f
    private var downY = 0f
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f
    private var hasLastTap = false
    private var initialPinchDistance = 0f
    private var pinched = false
    private var multiTouch = false
    private var moved = false
    private var doubleTapArea = true

    fun onDown(x: Float, y: Float, isDoubleTapArea: Boolean) {
        downX = x
        downY = y
        doubleTapArea = isDoubleTapArea
        moved = false
        multiTouch = false
        pinched = false
        initialPinchDistance = 0f
        if (!isDoubleTapArea) hasLastTap = false
    }

    fun onPointerDown(distance: Float) {
        multiTouch = true
        moved = true
        pinched = false
        initialPinchDistance = distance
        // A multi-touch sequence must not complete a preceding single-finger tap.
        hasLastTap = false
    }

    fun onPointerUp() {
        if (multiTouch) {
            initialPinchDistance = 0f
            moved = true
        }
    }

    fun onMove(x: Float, y: Float, pointerCount: Int, distance: Float): Action {
        if (pointerCount >= 2 && !multiTouch) onPointerDown(distance)
        if (multiTouch) {
            if (pointerCount >= 2 && initialPinchDistance > 0f && !pinched &&
                distance / initialPinchDistance < 0.78f
            ) {
                pinched = true
                return Action.PINCH
            }
            return Action.NONE
        }
        if (abs(x - downX) > touchSlop * 2 || abs(y - downY) > touchSlop * 2) moved = true
        return Action.NONE
    }

    fun onUp(x: Float, y: Float, eventTime: Long): Action {
        if (multiTouch || pinched) {
            hasLastTap = false
            resetMovement()
            return Action.NONE
        }
        val dx = x - downX
        val dy = y - downY
        if (abs(dy) > touchSlop * 5 && abs(dy) > abs(dx) * 1.4f) {
            hasLastTap = false
            resetMovement()
            return if (dy < 0) Action.SWIPE_UP else Action.SWIPE_DOWN
        }
        var result = Action.NONE
        if (doubleTapArea && !moved && abs(dx) < touchSlop * 2 && abs(dy) < touchSlop * 2) {
            val sinceLast = eventTime - lastTapTime
            if (hasLastTap && sinceLast >= 0L && sinceLast < 320L &&
                abs(x - lastTapX) < touchSlop * 3 && abs(y - lastTapY) < touchSlop * 3
            ) {
                result = Action.DOUBLE_TAP
                hasLastTap = false
            } else {
                hasLastTap = true
                lastTapTime = eventTime
                lastTapX = x
                lastTapY = y
            }
        } else {
            hasLastTap = false
        }
        resetMovement()
        return result
    }

    fun onCancel() {
        resetMovement()
        hasLastTap = false
        downX = 0f
        downY = 0f
    }

    private fun resetMovement() {
        moved = false
        multiTouch = false
        pinched = false
        initialPinchDistance = 0f
    }
}
