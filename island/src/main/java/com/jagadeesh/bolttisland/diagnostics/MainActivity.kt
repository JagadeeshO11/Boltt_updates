package com.jagadeesh.bolttisland.diagnostics

import android.app.Activity
import android.graphics.Point
import android.graphics.Rect
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var report: TextView
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.setDecorFitsSystemWindows(window, false)

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(24))
            setBackgroundColor(0xFF10131A.toInt())
        }
        val title = TextView(this).apply {
            text = "BOLTT ISLAND\nCamera Cutout Diagnostics"
            textSize = 23f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.START
        }
        val subtitle = TextView(this).apply {
            text = "Live Android DisplayCutout API measurements"
            textSize = 13f
            setTextColor(0xFF9BA8BA.toInt())
            setPadding(0, dp(8), 0, dp(18))
        }
        report = TextView(this).apply {
            textSize = 14f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFFE4EAF4.toInt())
            setText("Waiting for window insets…")
            setTextIsSelectable(true)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(report)
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.displayCutout
            val rects = cutout?.boundingRects.orEmpty()
            val density = resources.displayMetrics.density
            val realSize = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(realSize)
            val rotation = if (android.os.Build.VERSION.SDK_INT >= 30) {
                display?.rotation ?: 0
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.rotation
            }

            val lines = buildString {
                appendLine("DEVICE / DISPLAY")
                appendLine("Physical display : ${realSize.x} × ${realSize.y} px")
                appendLine("Density          : ${String.format(Locale.US, "%.2f", density)}")
                appendLine("Density          : ${String.format(Locale.US, "%.1f", density * 160)} dpi")
                appendLine("Rotation         : $rotation (0=0°, 1=90°, 2=180°, 3=270°)")
                appendLine()
                appendLine("WINDOW INSETS (px)")
                appendLine("Status bar top   : ${bars.top}")
                appendLine("Navigation bottom: ${bars.bottom}")
                appendLine("Cutout safe L/T/R/B: ${cutout?.safeInsetLeft ?: 0} / ${cutout?.safeInsetTop ?: 0} / ${cutout?.safeInsetRight ?: 0} / ${cutout?.safeInsetBottom ?: 0}")
                appendLine()
                appendLine("CUTOUT BOUNDING RECTANGLES (px)")
                if (rects.isEmpty()) {
                    appendLine("No cutout rectangle reported by Android.")
                    appendLine("Check the phone's front-camera cutout display setting.")
                } else {
                    rects.forEachIndexed { index, rect ->
                        appendLine("Cutout ${index + 1}:")
                        appendLine("  XL (left)   = ${rect.left}")
                        appendLine("  XR (right)  = ${rect.right}")
                        appendLine("  XC (center) = ${(rect.left + rect.right) / 2f}")
                        appendLine("  YT (top)    = ${rect.top}")
                        appendLine("  YB (bottom) = ${rect.bottom}")
                        appendLine("  YC (center) = ${(rect.top + rect.bottom) / 2f}")
                        appendLine("  Width × height = ${rect.width()} × ${rect.height()} px")
                    }
                }
                appendLine()
                appendLine("NOTE")
                appendLine("Rect values are Android-reported display-cutout bounds.")
                appendLine("They are not guessed offsets. Re-check after rotation or")
                appendLine("changing the camera-cutout display mode.")
            }
            report.text = lines
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    override fun onResume() {
        super.onResume()
        window.decorView.post { ViewCompat.requestApplyInsets(root) }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
