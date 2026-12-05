package com.jagadeesh.dynamicisland

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("island_nxt", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 8, 10)
        window.navigationBarColor = Color.rgb(8, 8, 10)
        captureCutout()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) render()
    }

    private lateinit var status: TextView

    private fun captureCutout() {
        window.decorView.post {
            val rect = if (Build.VERSION.SDK_INT >= 28) {
                window.decorView.rootWindowInsets?.displayCutout?.boundingRects?.firstOrNull()
            } else null
            if (rect != null) {
                prefs.edit()
                    .putInt("cutout_center_x", rect.centerX())
                    .putInt("cutout_top", rect.top)
                    .putInt("cutout_bottom", rect.bottom)
                    .putBoolean("cutout_detected", true)
                    .apply()
            } else {
                prefs.edit().putBoolean("cutout_detected", false).apply()
            }
        }
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 52, 28, 28)
            setBackgroundColor(Color.rgb(9, 12, 20))
        }
        val title = TextView(this).apply {
            text = "DYNAMIC ISLAND  NXT"
            textSize = 23f
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val subtitle = TextView(this).apply {
            text = "A camera-aware live pill for your Boltt Ace"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 12, 0, 30)
        }
        status = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(115, 230, 190))
            setPadding(0, 0, 0, 20)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        root.addView(actionButton("Grant display-over-apps permission") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else toast("Overlay permission already granted")
        })
        root.addView(actionButton("Enable notification access") {
            startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        })
        root.addView(actionButton("Start Dynamic Island") {
            if (!Settings.canDrawOverlays(this)) {
                toast("Grant display-over-apps permission first")
            } else {
                val service = Intent(this, IslandService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                toast("Dynamic Island started")
            }
        })
        root.addView(actionButton("Stop Dynamic Island") {
            stopService(Intent(this, IslandService::class.java))
            toast("Dynamic Island stopped")
        })
        root.addView(actionButton("Re-detect camera cutout") {
            captureCutout()
            toast("Cutout measurement refreshed")
        })
        val note = TextView(this).apply {
            text = "Tip: enable notification access for media and notification previews. The island uses Android's overlay permission and can be stopped here anytime."
            textSize = 12f
            setTextColor(Color.rgb(160, 172, 190))
            setPadding(0, 26, 0, 0)
        }
        root.addView(note)
        setContentView(root)
        updateStatus()
    }

    private fun updateStatus() {
        val overlay = Settings.canDrawOverlays(this)
        val detected = prefs.getBoolean("cutout_detected", false)
        status.text = "Overlay: ${if (overlay) "READY" else "NEEDS PERMISSION"}   •   Camera cutout: ${if (detected) "DETECTED" else "AUTO CENTER"}"
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action(); updateStatus() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}