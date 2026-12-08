package com.agrim.arthur

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object ArthurOverlay {
    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private var heardView: TextView? = null
    private var actionView: TextView? = null
    private var statusView: TextView? = null

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun show(
        context: Context,
        heard: String = "",
        action: String = "",
        status: String = "Listening..."
    ) {
        val appContext = context.applicationContext

        if (panel == null) {
            windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

            val container = LinearLayout(appContext).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(appContext, 18), dp(appContext, 16),
                    dp(appContext, 18), dp(appContext, 14))
                background = GradientDrawable().apply {
                    setColor(0xF21B1B2B.toInt())
                    cornerRadius = dp(appContext, 20).toFloat()
                    setStroke(dp(appContext, 1), 0xFF7657FF.toInt())
                }
                elevation = dp(appContext, 12).toFloat()
            }

            val heading = TextView(appContext).apply {
                text = "ARTHUR"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(0xFFB9A7FF.toInt())
            }

            val heard = TextView(appContext).apply {
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(0, dp(appContext, 10), 0, dp(appContext, 8))
            }

            val actionText = TextView(appContext).apply {
                textSize = 14f
                setTextColor(0xFFE0DDF5.toInt())
                setPadding(0, 0, 0, dp(appContext, 8))
            }

            val statusText = TextView(appContext).apply {
                textSize = 12f
                setTextColor(0xFFB9A7FF.toInt())
            }

            val close = Button(appContext).apply {
                text = "Dismiss"
                setOnClickListener { dismiss() }
            }

            container.addView(heading)
            container.addView(heard)
            container.addView(actionText)
            container.addView(statusText)
            container.addView(close)

            heardView = heard
            actionView = actionText
            statusView = statusText
            panel = container

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(appContext, 55)
                width = dp(appContext, 340)
            }

            try {
                windowManager?.addView(container, params)
            } catch (_: Exception) {
                panel = null
                heardView = null
                actionView = null
                statusView = null
                windowManager = null
                return
            }
        }

        update(heard, action, status)
    }

    fun update(heard: String, action: String, status: String) {
        heardView?.text = if (heard.isBlank()) "Waiting for your voice..." else "“$heard”"
        actionView?.text = if (action.isBlank()) "" else "Action: $action"
        statusView?.text = status
    }

    fun dismiss() {
        try {
            panel?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }

        panel = null
        heardView = null
        actionView = null
        statusView = null
        windowManager = null
    }
}
