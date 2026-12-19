package com.jagadeesh.bolttisland

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 14, 27)
    private val panel = Color.rgb(20, 29, 48)
    private val accent = Color.rgb(105, 112, 255)
    private val muted = Color.rgb(166, 180, 205)
    private lateinit var root: FrameLayout
    private lateinit var desktop: LinearLayout
    private lateinit var startPanel: LinearLayout
    private var startOpen = false
    private var apps: List<ResolveInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.rgb(8, 12, 23)
        window.setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        apps = loadApps()
        buildDesktop()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun label(text: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun loadApps(): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .filterNot {
                val p = it.activityInfo.packageName.lowercase(Locale.ROOT)
                p == packageName || p == "com.android.settings" || p == "com.oplus.settings" ||
                    p == "com.coloros.settings" || p.contains("permissioncontroller")
            }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.ROOT) }
    }

    private fun buildDesktop() {
        root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(9, 17, 38), Color.rgb(19, 35, 63), Color.rgb(34, 42, 78)))
        }
        desktop = column().apply { setPadding(dp(26), dp(24), dp(26), dp(0)) }
        val header = row()
        header.addView(label("REALME", 13f, Color.rgb(158, 177, 255), true))
        header.addView(label("  OS NXT", 22f, Color.WHITE, true))
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(label("DESKTOP EDITION  •  RMX3491", 10f, muted, true))
        desktop.addView(header)
        desktop.addView(space(18))

        val body = row().apply { gravity = Gravity.TOP }
        val left = column().apply { gravity = Gravity.TOP }
        left.addView(label("Your workspace", 25f, Color.WHITE, true))
        left.addView(label("Apps, files and tools in one place.", 12f, muted))
        left.addView(space(18))
        val quick = row()
        quick.addView(quickTile("▣", "Files") { openFiles() })
        quick.addView(spaceHorizontal(12))
        quick.addView(quickTile("◎", "Browser") { openBrowser() })
        quick.addView(spaceHorizontal(12))
        quick.addView(quickTile("◉", "Camera") { launchByHint("camera") })
        left.addView(quick)
        left.addView(space(18))
        left.addView(label("RECENTLY AVAILABLE APPS", 10f, Color.rgb(158, 177, 255), true))
        left.addView(space(8))
        val featured = apps.take(6)
        val appRow = row()
        featured.forEachIndexed { index, info ->
            if (index > 0) appRow.addView(spaceHorizontal(10))
            appRow.addView(appTile(info, 88))
        }
        left.addView(appRow)
        body.addView(left, LinearLayout.LayoutParams(0, -1, 1.0f))

        val right = column().apply {
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(20), dp(22), dp(20))
            background = rounded(Color.argb(75, 255, 255, 255), 24)
        }
        right.addView(label(SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()), 15f, muted, true))
        right.addView(label(SimpleDateFormat("dd", Locale.getDefault()).format(Date()), 64f, Color.WHITE, true))
        right.addView(label(SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()), 15f, Color.WHITE))
        right.addView(space(15))
        right.addView(label("Snapdragon 680  •  Android 13", 10f, muted))
        body.addView(right, LinearLayout.LayoutParams(dp(230), -1))
        desktop.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))

        val taskbar = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded(Color.argb(225, 15, 22, 39), 22)
        }
        val start = label("◈  NXT", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), dp(10), dp(16), dp(10))
            background = rounded(accent, 14); setOnClickListener { toggleStart() }
        }
        taskbar.addView(start)
        taskbar.addView(spaceHorizontal(10))
        listOf("▣" to "Files", "◎" to "Web", "◉" to "Camera").forEach { (glyph, name) ->
            taskbar.addView(label(glyph, 21f, Color.WHITE).apply {
                gravity = Gravity.CENTER; setPadding(dp(13), dp(5), dp(13), dp(5))
                setOnClickListener { when (name) { "Files" -> openFiles(); "Web" -> openBrowser(); else -> launchByHint("camera") } }
            })
        }
        taskbar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        taskbar.addView(label(SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()), 13f, Color.WHITE, true))
        val taskbarWrap = FrameLayout(this).apply {
            setPadding(dp(22), 0, dp(22), dp(14))
            addView(taskbar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        }
        desktop.addView(taskbarWrap, LinearLayout.LayoutParams(-1, dp(66)))
        root.addView(desktop)
        startPanel = makeStartPanel()
        val panelParams = FrameLayout.LayoutParams(dp(370), dp(430), Gravity.BOTTOM or Gravity.LEFT).apply {
            leftMargin = dp(22); bottomMargin = dp(84)
        }
        root.addView(startPanel, panelParams)
        startPanel.visibility = View.GONE
        setContentView(root)
    }

    private fun space(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun spaceHorizontal(width: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(width), 1) }

    private fun quickTile(glyph: String, name: String, action: () -> Unit) = column().apply {
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(14), dp(18), dp(14))
        background = rounded(Color.argb(100, 255, 255, 255), 18)
        addView(label(glyph, 30f, Color.WHITE, true))
        addView(label(name, 12f, Color.WHITE, true))
        setOnClickListener { action() }
    }

    private fun appTile(info: ResolveInfo, width: Int = 92): View = column().apply {
        gravity = Gravity.CENTER
        setPadding(dp(7), dp(8), dp(7), dp(8))
        layoutParams = LinearLayout.LayoutParams(dp(width), dp(100))
        val icon = ImageView(this@MainActivity).apply {
            setImageDrawable(info.loadIcon(packageManager))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        }
        addView(icon)
        addView(label(info.loadLabel(packageManager).toString(), 10.5f, Color.WHITE).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        setOnClickListener { launch(info) }
    }

    private fun makeStartPanel(): LinearLayout = column().apply {
        setPadding(dp(18), dp(17), dp(18), dp(14))
        background = rounded(Color.rgb(23, 31, 51), 24)
        elevation = dp(20).toFloat()
        addView(label("NXT APP LAUNCHER", 11f, Color.rgb(158, 177, 255), true))
        addView(space(10))
        val search = EditText(this@MainActivity).apply {
            hint = "Search apps"; textSize = 14f; setSingleLine(true)
            setTextColor(Color.WHITE); setHintTextColor(muted)
            background = rounded(Color.rgb(38, 49, 73), 14)
            setPadding(dp(13), dp(9), dp(13), dp(9))
        }
        addView(search, LinearLayout.LayoutParams(-1, dp(44)))
        addView(space(10))
        val scroll = ScrollView(this@MainActivity)
        val list = column()
        fun populate(filter: String) {
            list.removeAllViews()
            apps.filter { it.loadLabel(packageManager).toString().contains(filter, true) }
                .forEach { info ->
                    val item = row().apply {
                        setPadding(dp(8), dp(7), dp(8), dp(7))
                        addView(ImageView(this@MainActivity).apply {
                            setImageDrawable(info.loadIcon(packageManager))
                            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                        })
                        addView(label("  " + info.loadLabel(packageManager), 14f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
                        setOnClickListener { launch(info); closeStart() }
                    }
                    list.addView(item)
                }
        }
        populate("")
        scroll.addView(list)
        addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { populate(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        addView(space(7))
        addView(label("Phone settings are intentionally not pinned here.", 10f, muted))
    }

    private fun toggleStart() {
        startOpen = !startOpen
        startPanel.visibility = if (startOpen) View.VISIBLE else View.GONE
    }
    private fun closeStart() { startOpen = false; startPanel.visibility = View.GONE }
    override fun onBackPressed() {
        if (startOpen) closeStart() else super.onBackPressed()
    }

    private fun launch(info: ResolveInfo) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(info.activityInfo.packageName, info.activityInfo.name)
        try { startActivity(intent) } catch (_: Exception) { Toast.makeText(this, "App could not be opened", Toast.LENGTH_SHORT).show() }
    }
    private fun launchByHint(hint: String) {
        val found = apps.firstOrNull { it.loadLabel(packageManager).toString().contains(hint, true) }
        if (found != null) launch(found) else Toast.makeText(this, "No matching app installed", Toast.LENGTH_SHORT).show()
    }
    private fun openFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
        try { startActivity(intent) } catch (_: Exception) { Toast.makeText(this, "No file manager available", Toast.LENGTH_SHORT).show() }
    }
    private fun openBrowser() {
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))
        try { startActivity(intent) } catch (_: Exception) { Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show() }
    }
}
