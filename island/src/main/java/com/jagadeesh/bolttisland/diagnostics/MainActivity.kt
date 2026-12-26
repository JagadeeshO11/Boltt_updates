package com.jagadeesh.bolttisland.diagnostics

import android.app.Activity
import android.graphics.Point
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var report: TextView
    private lateinit var stage: FrameLayout
    private lateinit var island: TextView
    private var expanded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.setDecorFitsSystemWindows(window, false)

        stage = FrameLayout(this).apply {
            setBackgroundColor(0xFF10131A.toInt())
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(24))
        }
        val title = TextView(this).apply {
            text = "BOLTT ISLAND\nCamera Cutout Diagnostics"
            textSize = 23f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.START
        }
        val subtitle = TextView(this).apply {
            text = "Live cutout detection + Dynamic Island preview"
            textSize = 13f
            setTextColor(0xFF9BA8BA.toInt())
            setPadding(0, dp(8), 0, dp(18))
        }
        report = TextView(this).apply {
            textSize = 14f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFFE4EAF4.toInt())
            text = "Waiting for window insets…"
            setTextIsSelectable(true)
        }
        content.addView(title)
        content.addView(subtitle)
        content.addView(report)
        val scroll = ScrollView(this).apply { addView(content) }
        stage.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        island = TextView(this).apply {
            text = "●"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF000000.toInt())
            elevation = dp(12).toFloat()
            setPadding(dp(18), 0, dp(18), 0)
            contentDescription = "Boltt Island preview. Tap to expand."
            setOnClickListener { toggleIsland() }
        }
        stage.addView(island)
        setContentView(stage)

        ViewCompat.setOnApplyWindowInsetsListener(stage) { _, insets ->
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

            val first = rects.firstOrNull()
            if (first != null) {
                // DisplayCutout bounds are physical pixels. Convert to this view's dp layout space.
                val centerXdp = ((first.left + first.right) / 2f) / density
                val topDp = first.top / density
                val widthDp = if (expanded) 176 else 132
                val heightDp = if (expanded) 48 else 38
                val params = island.layoutParams as FrameLayout.LayoutParams
                params.width = dp(widthDp)
                params.height = dp(heightDp)
                params.leftMargin = (centerXdp - widthDp / 2f).toInt().let { dp(it) }
                params.topMargin = dp(topDp.toInt())
                params.gravity = Gravity.TOP or Gravity.START
                island.layoutParams = params
                island.text = if (expanded) "●  Boltt Island   •   Active" else "●"
                island.background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(android.graphics.Color.BLACK)
                    cornerRadius = dp(heightDp / 2).toFloat()
                    setStroke(dp(1), 0xFF252A33.toInt())
                }
            } else {
                island.visibility = View.GONE
            }

            report.text = buildString {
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
                appendLine("ISLAND PREVIEW")
                appendLine("Black pill is positioned from the live cutout center.")
                appendLine("Tap the pill to expand/collapse the preview.")
                appendLine("This is an in-app preview, not yet a system-wide overlay.")
            }
            insets
        }
        ViewCompat.requestApplyInsets(stage)
    }

    private fun toggleIsland() {
        expanded = !expanded
        ViewCompat.requestApplyInsets(stage)
        island.animate().scaleX(1.04f).scaleY(1.04f).setDuration(100)
            .withEndAction {
                island.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
            }.start()
    }

    override fun onResume() {
        super.onResume()
        window.decorView.post { ViewCompat.requestApplyInsets(stage) }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
