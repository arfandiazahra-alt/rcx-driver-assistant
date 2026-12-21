package com.rcx.driverassistant

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class FloatingAssistantService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun type() = if (Build.VERSION.SDK_INT >= 26)
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = TextView(this).apply {
            text = "RCX"; textSize = 14f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.rgb(229,57,53))
                setStroke(dp(2), Color.WHITE)
            }
            contentDescription = "RCX Driver Assistant"
        }
        params = WindowManager.LayoutParams(dp(58), dp(58), type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = dp(15); y = dp(180) }
        var x0 = 0; var y0 = 0; var tx = 0f; var ty = 0f; var dragged = false
        view.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { x0=params.x; y0=params.y; tx=e.rawX; ty=e.rawY; dragged=false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx=(e.rawX-tx).toInt(); val dy=(e.rawY-ty).toInt()
                    if (kotlin.math.abs(dx)>dp(5) || kotlin.math.abs(dy)>dp(5)) dragged=true
                    params.x=x0+dx; params.y=y0+dy
                    runCatching { wm.updateViewLayout(view, params) }; true
                }
                MotionEvent.ACTION_UP -> { if (!dragged) togglePanel(); true }
                else -> true
            }
        }
        bubble = view
        wm.addView(view, params)
    }

    private fun togglePanel() {
        if (panel != null) { removePanel(); return }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(15),dp(13),dp(15),dp(13))
            background = GradientDrawable().apply { setColor(Color.rgb(27,29,34)); cornerRadius=dp(15).toFloat(); setStroke(dp(1),Color.rgb(229,57,53)) }
        }
        box.addView(TextView(this).apply {
            text="RCX DRIVER ASSISTANT"; textSize=13f; setTextColor(Color.WHITE); typeface=Typeface.DEFAULT_BOLD
        })
        box.addView(TextView(this).apply {
            text="Panel kontrol lokal aktif. Untuk input dan riwayat, buka aplikasi RCX."
            textSize=12f; setTextColor(Color.LTGRAY); setPadding(0,dp(8),0,0)
        })
        val p=WindowManager.LayoutParams(dp(245),WindowManager.LayoutParams.WRAP_CONTENT,type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.START; x=params.x; y=params.y+dp(66) }
        panel=box; wm.addView(box,p)
    }

    private fun removePanel() { panel?.let { runCatching { wm.removeView(it) } }; panel=null }
    override fun onDestroy() {
        removePanel(); bubble?.let { runCatching { wm.removeView(it) } }; bubble=null
        super.onDestroy()
    }
}
