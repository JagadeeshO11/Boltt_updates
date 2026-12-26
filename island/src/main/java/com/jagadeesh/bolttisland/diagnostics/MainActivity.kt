package com.jagadeesh.bolttisland.diagnostics

import android.app.Activity
import android.graphics.Point
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
    private lateinit var stage: FrameLayout
    private lateinit var island: TextView
    private lateinit var stats: LinearLayout
    private var expanded = false
    private var lastCutout: android.graphics.Rect? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT

        stage = FrameLayout(this).apply { setBackgroundColor(0xFF090D16.toInt()) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(112), dp(20), dp(36))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(page) }
        stage.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        page.addView(TextView(this).apply {
            text = "BOLTT ISLAND"
            textSize = 12f
            letterSpacing = .18f
            setTextColor(0xFF7C9CFF.toInt())
        })
        page.addView(TextView(this).apply {
            text = "Cutout Studio"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFF4F7FF.toInt())
            setPadding(0, dp(5), 0, dp(4))
        })
        page.addView(TextView(this).apply {
            text = "Your camera geometry, measured live."
            textSize = 14f
            setTextColor(0xFF929DB2.toInt())
            setPadding(0, 0, 0, dp(18))
        })
        page.addView(sectionLabel("LIVE PREVIEW"))
        val previewCard = card()
        previewCard.orientation = LinearLayout.VERTICAL
        previewCard.setPadding(dp(16), dp(14), dp(16), dp(14))
        previewCard.addView(TextView(this).apply {
            text = "CUTOUT-ALIGNED ISLAND"
            textSize = 11f
            letterSpacing = .1f
            setTextColor(0xFF9AA8C0.toInt())
        })
        previewCard.addView(TextView(this).apply {
            text = "Tap the floating pill above to expand it."
            textSize = 13f
            setTextColor(0xFFDDE5F5.toInt())
            setPadding(0, dp(7), 0, 0)
        })
        page.addView(previewCard, marginBottom(dp(16)))

        page.addView(sectionLabel("CUTOUT GEOMETRY"))
        stats = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(stats, marginBottom(dp(16)))

        page.addView(sectionLabel("DISPLAY DETAILS"))
        val displayCard = card()
        displayCard.orientation = LinearLayout.VERTICAL
        displayCard.setPadding(dp(16), dp(14), dp(16), dp(14))
        page.addView(displayCard)

        island = TextView(this).apply {
            text = ""
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            elevation = dp(16).toFloat()
            background = pillBackground()
            contentDescription = "Boltt Island preview. Tap to expand."
            setOnClickListener { toggleIsland() }
        }
        stage.addView(island)
        setContentView(stage)

        ViewCompat.setOnApplyWindowInsetsListener(stage) { _, insets ->
            val cutout = insets.displayCutout
            val rect = cutout?.boundingRects?.firstOrNull()
            lastCutout = rect
            if (rect != null) {
                island.visibility = View.VISIBLE
                val density = resources.displayMetrics.density
                val widthDp = if (expanded) 150 else 104
                val heightDp = if (expanded) 42 else 34
                val centerX = (rect.left + rect.right) / 2f / density
                val p = island.layoutParams as FrameLayout.LayoutParams
                p.width = dp(widthDp)
                p.height = dp(heightDp)
                p.leftMargin = dp((centerX - widthDp / 2f).toInt())
                p.topMargin = dp(((rect.top + rect.bottom) / 2f / density - heightDp / 2f).toInt())
                p.gravity = Gravity.TOP or Gravity.START
                island.layoutParams = p
                island.text = if (expanded) "BOLTT ISLAND" else ""
                island.background = pillBackground()
            } else {
                island.visibility = View.GONE
            }

            val real = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(real)
            val density = resources.displayMetrics.density
            val rotation = if (android.os.Build.VERSION.SDK_INT >= 30) display?.rotation ?: 0 else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.rotation
            }
            stats.removeAllViews()
            if (rect != null) {
                stats.addView(metricRow("XL  •  LEFT", "${rect.left} px", "XR  •  RIGHT", "${rect.right} px"))
                stats.addView(metricRow("XC  •  CENTER", "${(rect.left + rect.right) / 2f} px", "WIDTH", "${rect.width()} px"))
                stats.addView(metricRow("YT  •  TOP", "${rect.top} px", "YB  •  BOTTOM", "${rect.bottom} px"))
                stats.addView(metricRow("YC  •  CENTER", "${(rect.top + rect.bottom) / 2f} px", "HEIGHT", "${rect.height()} px"))
            } else {
                stats.addView(TextView(this).apply {
                    text = "No DisplayCutout rectangle reported."
                    setTextColor(0xFFFFC56D.toInt())
                    textSize = 14f
                })
            }
            displayCard.removeAllViews()
            displayCard.addView(detailRow("Resolution", "${real.x} × ${real.y} px"))
            displayCard.addView(detailRow("Density", "${String.format(Locale.US, "%.1f", density * 160)} dpi"))
            displayCard.addView(detailRow("Scale factor", String.format(Locale.US, "%.2f×", density)))
            displayCard.addView(detailRow("Rotation", "${rotation * 90}°"))
            displayCard.addView(detailRow("Safe top inset", "${cutout?.safeInsetTop ?: 0} px"))
            displayCard.addView(detailRow("Status bar inset", "${insets.getInsets(WindowInsetsCompat.Type.statusBars()).top} px"))
            insets
        }
        ViewCompat.requestApplyInsets(stage)
    }

    private fun toggleIsland() {
        expanded = !expanded
        val r = lastCutout ?: return
        val density = resources.displayMetrics.density
        val width = if (expanded) 150 else 104
        val height = if (expanded) 42 else 34
        val p = island.layoutParams as FrameLayout.LayoutParams
        p.width = dp(width)
        p.height = dp(height)
        p.leftMargin = dp((((r.left + r.right) / 2f / density) - width / 2f).toInt())
        p.topMargin = dp((((r.top + r.bottom) / 2f / density) - height / 2f).toInt())
        island.layoutParams = p
        island.text = if (expanded) "●   BOLTT ISLAND" else "•"
        island.animate().scaleX(1.06f).scaleY(1.06f).setDuration(120).withEndAction {
            island.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }.start()
    }

    private fun card() = LinearLayout(this).apply {
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = GradientDrawable().apply {
            setColor(0xFF151C2A.toInt())
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), 0xFF253148.toInt())
        }
    }

    private fun sectionLabel(value: String) = TextView(this).apply {
        text = value
        textSize = 11f
        letterSpacing = .14f
        setTypeface(null, Typeface.BOLD)
        setTextColor(0xFF8292AF.toInt())
        setPadding(2, dp(4), 0, dp(9))
    }

    private fun metricRow(a: String, av: String, b: String, bv: String) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val left = metricCell(a, av)
            val right = metricCell(b, bv)
            addView(left, LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(8) })
            addView(right, LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginStart = dp(8) })
            setPadding(0, 0, 0, dp(8))
        }

    private fun metricCell(label: String, value: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(13), dp(10), dp(8), dp(10))
        background = GradientDrawable().apply {
            setColor(0xFF151C2A.toInt())
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), 0xFF253148.toInt())
        }
        addView(TextView(this@MainActivity).apply {
            text = label
            textSize = 10f
            setTextColor(0xFF8998B2.toInt())
        })
        addView(TextView(this@MainActivity).apply {
            text = value
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFF3F6FF.toInt())
            setPadding(0, dp(5), 0, 0)
        })
    }

    private fun detailRow(label: String, value: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, dp(8))
        addView(TextView(this@MainActivity).apply {
            text = label
            textSize = 13f
            setTextColor(0xFF9AA8C0.toInt())
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(this@MainActivity).apply {
            text = value
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFEAF0FC.toInt())
        })
    }

    private fun pillBackground() = GradientDrawable().apply {
        setColor(android.graphics.Color.BLACK)
        cornerRadius = dp(40).toFloat()
        setStroke(dp(1), 0xFF30394B.toInt())
    }

    private fun marginBottom(px: Int) = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + .5f).toInt()
}
