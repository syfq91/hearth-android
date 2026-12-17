package com.hearth.android.core.ui.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

class TriggerKeySynthesizer(
    private val onDispatchKey: (KeyEvent) -> Boolean,
) {
    private var l2Pressed = false
    private var r2Pressed = false

    fun onGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.action != MotionEvent.ACTION_MOVE) return false
        if ((ev.source and InputDevice.SOURCE_CLASS_JOYSTICK) == 0) return false

        val device = ev.device
        var handled = false

        val l2Value = maxOf(ev.getAxisValue(MotionEvent.AXIS_LTRIGGER), ev.getAxisValue(MotionEvent.AXIS_BRAKE))
        if (device?.hasKeys(KeyEvent.KEYCODE_BUTTON_L2)?.firstOrNull() != true) {
            if (!l2Pressed && l2Value > PRESS_THRESHOLD) {
                l2Pressed = true
                handled = onDispatchKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_L2)) || handled
            } else if (l2Pressed && l2Value < RELEASE_THRESHOLD) {
                l2Pressed = false
                handled = onDispatchKey(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_L2)) || handled
            }
        }

        val r2Value = maxOf(ev.getAxisValue(MotionEvent.AXIS_RTRIGGER), ev.getAxisValue(MotionEvent.AXIS_GAS))
        if (device?.hasKeys(KeyEvent.KEYCODE_BUTTON_R2)?.firstOrNull() != true) {
            if (!r2Pressed && r2Value > PRESS_THRESHOLD) {
                r2Pressed = true
                handled = onDispatchKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_R2)) || handled
            } else if (r2Pressed && r2Value < RELEASE_THRESHOLD) {
                r2Pressed = false
                handled = onDispatchKey(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_R2)) || handled
            }
        }

        return handled
    }

    private companion object {
        const val PRESS_THRESHOLD = 0.5f
        const val RELEASE_THRESHOLD = 0.25f
    }
}
