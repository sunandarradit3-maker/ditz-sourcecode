package com.ditzstore.space

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager

class CrosshairOverlayService : Service() {
    private var wm: WindowManager? = null
    private var view: View? = null
    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        view = Reticle(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm?.addView(view, params)
    }
    override fun onDestroy() {
        view?.let { runCatching { wm?.removeView(it) } }
        view = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
private class Reticle(context: android.content.Context) : View(context) {
    private val prefs = context.getSharedPreferences("crosshair", android.content.Context.MODE_PRIVATE)
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val shape = prefs.getString("shape", "PLUS") ?: "PLUS"
        val color = when (prefs.getString("color", "CYAN")) {
            "RED" -> android.graphics.Color.RED
            "GREEN" -> android.graphics.Color.GREEN
            else -> android.graphics.Color.CYAN
        }
        val scale = prefs.getFloat("scale", 1f).coerceIn(0.5f, 2.5f)
        val alpha = (prefs.getFloat("alpha", 0.9f).coerceIn(0.1f, 1f) * 255).toInt()
        val offsetX = prefs.getFloat("offset_x", 0f).coerceIn(-500f, 500f)
        val offsetY = prefs.getFloat("offset_y", 0f).coerceIn(-500f, 500f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha
            strokeWidth = 4f * scale
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val x = width / 2f + offsetX
        val y = height / 2f + offsetY
        when (shape) {
            "DOT" -> {
                p.style = Paint.Style.FILL
                c.drawCircle(x, y, 3.5f * scale, p)
            }
            "CIRCLE" -> c.drawCircle(x, y, 16f * scale, p)
            else -> {
                val gap = 9f * scale
                val len = 18f * scale
                c.drawLine(x - gap - len, y, x - gap, y, p)
                c.drawLine(x + gap, y, x + gap + len, y, p)
                c.drawLine(x, y - gap - len, x, y - gap, p)
                c.drawLine(x, y + gap, x, y + gap + len, p)
                p.style = Paint.Style.FILL
                c.drawCircle(x, y, 2.5f * scale, p)
            }
        }
    }
}
