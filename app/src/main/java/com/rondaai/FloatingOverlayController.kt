package com.rondaai

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class FloatingOverlayController(private val context: Context, private val onTogglePause: () -> Unit) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun shape(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(7), dp(7), dp(7), dp(7))
        background = shape(Color.argb(235, 24, 35, 54), 24)
    }
    private val bubble = TextView(context).apply {
        text = "R"; textSize = 21f; setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        background = shape(Color.rgb(27, 119, 210), 30)
        contentDescription = "RONDA AI"
    }
    private val menu = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
    private val pause = item("إيقاف مؤقت")
    private var attached = false
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(12); y = dp(220) }

    init {
        root.addView(bubble, LinearLayout.LayoutParams(dp(54), dp(54)))
        menu.addView(pause); menu.addView(item("إغلاق القائمة").apply { setOnClickListener { menu.visibility = View.GONE } })
        root.addView(menu)
        bubble.setOnClickListener { menu.visibility = if (menu.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        pause.setOnClickListener { onTogglePause() }
        var sx = 0; var sy = 0; var dx = 0f; var dy = 0f; var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx=params.x; sy=params.y; dx=e.rawX; dy=e.rawY; moved=false; true }
                MotionEvent.ACTION_MOVE -> {
                    val x=(e.rawX-dx).toInt(); val y=(e.rawY-dy).toInt()
                    if (abs(x)>dp(4) || abs(y)>dp(4)) moved=true
                    if (moved) { params.x=sx+x; params.y=sy+y; try { wm.updateViewLayout(root,params) } catch (_:Exception){} }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) bubble.performClick(); true }
                else -> true
            }
        }
    }
    fun show() { if (!attached) try { wm.addView(root,params); attached=true } catch (_:Exception){} }
    fun setPaused(value:Boolean) { pause.text=if(value) "استئناف الالتقاط" else "إيقاف مؤقت" }
    fun hide() { if(attached) { try { wm.removeView(root) } catch (_:Exception){}; attached=false } }
    private fun item(label:String)=TextView(context).apply {
        text=label; textSize=14f; setTextColor(Color.WHITE); gravity=Gravity.CENTER
        setPadding(dp(12),dp(10),dp(12),dp(10)); isClickable=true; isFocusable=true
    }
}
