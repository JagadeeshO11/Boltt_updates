package com.jagadeesh.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.roundToInt

class IslandService : Service() {
    companion object {
        const val ACTION_REFRESH = "com.jagadeesh.dynamicisland.REFRESH"
        private const val CHANNEL = "island_nxt_service"
        private const val NOTIFICATION_ID = 8101
    }

    private lateinit var wm: WindowManager
    private var island: LinearLayout? = null
    private var expanded = false
    private var charging = false
    private var battery = -1
    private var currentTitle = ""
    private var currentText = ""
    private var anchorCenterX = 0
    private var params: WindowManager.LayoutParams? = null
    private val prefs by lazy { getSharedPreferences("island_nxt", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            if (!charging && currentTitle.isBlank()) render()
            handler.postDelayed(this, 60_000L)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    battery = if (level >= 0) (level * 100f / scale).roundToInt() else -1
                    val state = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    charging = state == BatteryManager.BATTERY_STATUS_CHARGING || state == BatteryManager.BATTERY_STATUS_FULL
                    render()
                }
                ACTION_REFRESH -> {
                    currentTitle = prefs.getString("notification_title", "").orEmpty()
                    currentText = prefs.getString("notification_text", "").orEmpty()
                    render()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTIFICATION_ID, serviceNotification())
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(ACTION_REFRESH)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
        currentTitle = prefs.getString("notification_title", "").orEmpty()
        currentText = prefs.getString("notification_text", "").orEmpty()
        showIsland()
        handler.postDelayed(clockTick, 60_000L)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Island service", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun serviceNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Dynamic Island NXT is active")
            .setContentText("Tap the island to expand. Open the app to stop it.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private fun showIsland() {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val cutoutDetected = prefs.getBoolean("cutout_detected", false)
        anchorCenterX = if (cutoutDetected) {
            prefs.getInt("cutout_center_x", resources.displayMetrics.widthPixels / 2)
        } else resources.displayMetrics.widthPixels / 2

        val width = dp(if (cutoutDetected) 174 else 148)
        val height = dp(44)
        val windowType = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(
            width, height, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = (anchorCenterX - width / 2).coerceAtLeast(0)
            y = 0
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        island = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.rgb(34, 36, 42))
            }
            isClickable = true
            setOnClickListener {
                expanded = !expanded
                render()
            }
        }
        try {
            wm.addView(island, params)
        } catch (_: Exception) {
            stopSelf()
            return
        }
        render()
    }

    private fun render() {
        val view = island ?: return
        view.removeAllViews()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val label = TextView(this).apply {
            text = when {
                charging -> "⚡ Charging  ${battery.takeIf { it >= 0 }?.let { "$it%" } ?: ""}"
                currentTitle.isNotBlank() -> "●  ${currentTitle.take(18)}"
                battery >= 0 -> "●  ${battery}%   •   ${java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}"
                else -> "●  Dynamic Island"
            }
            textSize = 11f
            setTextColor(Color.WHITE)
            maxLines = 1
        }
        row.addView(label)
        view.addView(row, LinearLayout.LayoutParams(-1, dp(30)))

        if (expanded) {
            val detail = TextView(this).apply {
                text = when {
                    charging -> "Battery status  •  Tap to collapse"
                    currentTitle.isNotBlank() -> listOf(currentTitle, currentText).filter { it.isNotBlank() }.joinToString("\n").take(90)
                    else -> "Boltt Ace • Dynamic Island NXT"
                }
                textSize = 10f
                setTextColor(Color.rgb(172, 184, 204))
                gravity = Gravity.CENTER
                maxLines = 2
            }
            view.addView(detail, LinearLayout.LayoutParams(-1, dp(38)))
        }

        params?.let { p ->
            p.width = dp(if (expanded) 270 else 174)
            p.height = dp(if (expanded) 82 else 44)
            p.x = (anchorCenterX - p.width / 2).coerceAtLeast(0)
            try { wm.updateViewLayout(view, p) } catch (_: Exception) { }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(receiver) } catch (_: Exception) { }
        island?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        island = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}