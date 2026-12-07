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
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.CYAN; strokeWidth = 4f; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val x = width / 2f; val y = height / 2f; val gap = 9f; val len = 18f
        c.drawLine(x-gap-len,y,x-gap,y,p); c.drawLine(x+gap,y,x+gap+len,y,p)
        c.drawLine(x,y-gap-len,x,y-gap,p); c.drawLine(x,y+gap,x,y+gap+len,p)
        c.drawCircle(x,y,2.5f,p)
    }
}
