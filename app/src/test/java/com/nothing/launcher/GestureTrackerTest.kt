package com.nothing.launcher

import com.nothing.launcher.gesture.GestureTracker
import com.nothing.launcher.gesture.GestureTracker.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class GestureTrackerTest {
    private fun tracker() = GestureTracker(touchSlop = 10f)

    @Test fun pinchIsNotReinterpretedAsSwipeOrTapAfterPointerLifts() {
        val gestures = tracker()
        gestures.onDown(0f, 0f, true)
        gestures.onPointerDown(100f)
        assertEquals(Action.PINCH, gestures.onMove(0f, 0f, 2, 70f))
        assertEquals(Action.NONE, gestures.onMove(0f, 0f, 2, 60f))
        gestures.onPointerUp()
        assertEquals(Action.NONE, gestures.onMove(0f, -100f, 1, 0f))
        assertEquals(Action.NONE, gestures.onUp(0f, -100f, 500L))
    }

    @Test fun secondPointerCancelsPendingDoubleTap() {
        val gestures = tracker()
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 100L))
        gestures.onDown(0f, 0f, true)
        gestures.onPointerDown(100f)
        gestures.onPointerUp()
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 200L))
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 300L))
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.DOUBLE_TAP, gestures.onUp(0f, 0f, 400L))
    }

    @Test fun ordinarySwipeAndDoubleTapRemainAvailable() {
        val gestures = tracker()
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 100L))
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.DOUBLE_TAP, gestures.onUp(0f, 0f, 200L))
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.NONE, gestures.onMove(0f, -100f, 1, 0f))
        assertEquals(Action.SWIPE_UP, gestures.onUp(0f, -100f, 300L))
    }

    @Test fun interactiveAreaCannotCompleteAnEmptyAreaDoubleTap() {
        val gestures = tracker()
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 100L))
        gestures.onDown(0f, 0f, false)
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 200L))
        gestures.onDown(0f, 0f, true)
        assertEquals(Action.NONE, gestures.onUp(0f, 0f, 300L))
    }
}
