// SmoothAimService.kt
package com.venice.s2vision

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class SmoothAimService : AccessibilityService() {
    companion object {
    var instance: SmoothAimService? = null
}

override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    start()
    android.widget.Toast.makeText(this, "ovl", android.widget.Toast.LENGTH_SHORT).show()
}

override fun onDestroy() {
    instance = null
    super.onDestroy()
}

    private val handler = Handler(Looper.getMainLooper())
    private var enabled = false
    private var busy = false
    private var smooth = 4f          // 1..60: больше = плавнее
    private val zone = 400            // радиус поиска вокруг прицела, px
    private val redThreshold = 1     // сколько красных пикселей = враг
    private val tickMs = 16L          // ~60 Гц

    // текущая позиция «пальца» для плавного движения
    private var curX = 0f
    private var curY = 0f
    private var hasCur = false

    private val loop = object : Runnable {
        override fun run() {
            if (enabled) {
                handler.postDelayed(this, tickMs)
            }
        }
    }

    fun start() {
        if (enabled) return
        enabled = true
        hasCur = false
        handler.post(loop)
    }

    fun stop() {
        enabled = false
        handler.removeCallbacks(loop)
    }

    // вызывается из вашего MediaProjection-колбэка с новым кадром
    fun onFrame(bmp: Bitmap) {
        if (!enabled) return
        android.widget.Toast.makeText(applicationContext, "frame", android.widget.Toast.LENGTH_SHORT).show()
        val cx = bmp.width / 2
        val cy = bmp.height / 2

        var sumX = 0L
        var sumY = 0L
        var count = 0

        for (x in (cx - zone)..(cx + zone)) {
            for (y in (cy - zone)..(cy + zone)) {
                if (x < 0 || y < 0 || x >= bmp.width || y >= bmp.height) continue
                val p = bmp.getPixel(x, y)
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                // красный контур врага
                if (r > 180 && g < 90 && b < 90) {
                    sumX += x
                    sumY += y
                    count++
                }
            }
        }

        if (count < redThreshold) return

        val targetX = (sumX / count).toFloat()
        val targetY = (sumY / count).toFloat()

        if (!hasCur) {
            curX = cx.toFloat()
            curY = cy.toFloat()
            hasCur = true
        }

        // плавное приближение: шаг = (цель - текущая) / smooth
        curX += (targetX - curX) / smooth
        curY += (targetY - curY) / smooth

        swipeTo(curX, curY)
    }

    private fun swipeTo(x: Float, y: Float) {
        if (busy) return
busy = true
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, tickMs))
            .build()
        dispatchGesture(gesture, null, null)
        handler.postDelayed({ busy = false }, tickMs)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
