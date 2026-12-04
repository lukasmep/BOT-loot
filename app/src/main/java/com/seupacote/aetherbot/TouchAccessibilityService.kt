package com.seupacote.aetherbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.Log
import android.view.accessibility.AccessibilityEvent

class TouchAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: TouchAccessibilityService? = null

        fun clicar(x: Float, y: Float, duracaoMs: Long = 60L): Boolean {
            val service = instance ?: return false
            val path = Path().apply {
                moveTo(x, y)
            }
            val gesto = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, duracaoMs))
                .build()

            return service.dispatchGesture(
                gesto,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        Log.d("AetherBot", "Toque executado em ($x, $y)")
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        Log.w("AetherBot", "Toque cancelado em ($x, $y)")
                    }
                },
                null
            )
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("AetherBot", "TouchAccessibilityService conectado")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
        Log.w("AetherBot", "TouchAccessibilityService interrompido")
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }
}
