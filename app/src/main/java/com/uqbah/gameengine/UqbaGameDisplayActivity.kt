package com.uqbah.gameengine

import android.view.KeyEvent
import android.view.MotionEvent
import com.winlator.XServerDisplayActivity

/**
 * UQBA-branded host Activity for the upstream LGPL runtime display.
 * The inherited X server processes input; UQBA also records normalized events
 * in its bounded input router for diagnostics and future profile-specific maps.
 */
class UqbaGameDisplayActivity : XServerDisplayActivity() {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        RuntimeInputRouter.offerKey(event)
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        RuntimeInputRouter.offerMotion(event)
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val width = window.decorView.width.coerceAtLeast(1).toFloat()
        val height = window.decorView.height.coerceAtLeast(1).toFloat()
        for (index in 0 until event.pointerCount) {
            RuntimeInputRouter.offerTouch(
                pointerId = event.getPointerId(index),
                action = event.actionMasked,
                normalizedX = event.getX(index) / width,
                normalizedY = event.getY(index) / height
            )
        }
        return super.dispatchTouchEvent(event)
    }
}
