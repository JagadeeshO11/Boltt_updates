package com.jagadeesh.bolttshifts

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.view.WindowCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Boltt Shifts
 * Personal attendance, monthly roster and payroll tracker.
 * All personal data is persisted on-device in SharedPreferences.
 */
class MainActivity : Activity() {
    private val store by lazy { getSharedPreferences("boltt_shifts_local_v1", MODE_PRIVATE) }
    private var month = YearMonth.now()
    private var selectedDate = LocalDate.now()
    private var page = Page.OVERVIEW
    private lateinit var body: LinearLayout
    private val navy = Color.rgb(8, 14, 29)
    private val glass = Color.argb(224, 27, 39, 64)
    private val glassSoft = Color.argb(180, 37, 52, 79)
    private val white = Color.rgb(244, 247, 255)
    private val secondary = Color.rgb(161, 176, 201)
    private val violet = Color.rgb(148, 135, 255)
    private val cyan = Color.rgb(91, 221, 210)
    private val green = Color.rgb(96, 218, 165)
    private val amber = Color.rgb(247, 190, 104)

    private enum class Page { OVERVIEW, CALENDAR, PAYROLL, SETTINGS }
    private data class Entry(val date: String, val shift: String, val hours: Double, val night: Boolean, val note: String, val id: Long)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = navy
        window.navigationBarColor = navy
        if (store.getString("employee_id", null) == null && store.getString("employee_name", null) == null) {
            // Profile is optional to view the app, but prompted once for first-time setup.
            showProfileDialog(firstRun = true)
        } else render()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int = 20, stroke: Int = Color.argb(65, 255, 255, 255)) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke) }
    private fun text(value: String, size: Float = 14f, color: Int = white, bold: Boolean = false) =
        TextView(this).apply { text = value; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD) }
    private fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun horizontal() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun space(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun panel() = vertical().apply {
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = rounded(glass, 22)
        elevation = dp(3).toFloat()
    }
    private fun action(label: String, primary: Boolean = false) =
        text(label, 13f, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(if (primary) Color.rgb(91, 83, 180) else glassSoft, 14)
            isClickable = true; isFocusable = true
        }
    private fun field(hintText: String, value: String = "", type: Int = InputType.TYPE_CLASS_TEXT) =
        EditText(this).apply {
            hint = hintText; setText(value); inputType = type
            setTextColor(white); setHintTextColor(secondary)
            background = rounded(Color.argb(145, 12, 21, 40), 13)
            setPadding(dp(13), dp(11), dp(13), dp(11))
            textSize = 14f
        }

    private fun render() {
        val root = vertical().apply { setBackgroundColor(navy); setPadding(dp(16), dp(12), dp(16), dp(8)) }
        val header = horizontal()
        val brand = vertical()
        brand.addView(text("BOLTT SHIFTS", 20f, white, true))
        brand.addView(text("ATTENDANCE  •  PAYROLL", 10f, secondary, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(action("PROFILE").apply { setOnClickListener { showProfileDialog(false) } })
        root.addView(header)
        root.addView(space(13))
        val scroll = ScrollView(this).apply { isFillViewport = false; clipToPadding = false; setPadding(0, 0, 0, dp(12)) }
        body = vertical()
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = horizontal().apply { background = rounded(Color.rgb(16, 25, 45), 18); setPadding(dp(5), dp(5), dp(5), dp(5)) }
        listOf(Page.OVERVIEW to "Overview", Page.CALENDAR to "Calendar", Page.PAYROLL to "Payroll", Page.SETTINGS to "Settings").forEach { (target, label) ->
            val chosen = page == target
            nav.addView(text(label, 11f, if (chosen) white else secondary, chosen).apply {
                gravity = Gravity.CENTER; setPadding(dp(3), dp(13), dp(3), dp(13))
                if (chosen) background = rounded(Color.rgb(74, 69, 137), 13)
                setOnClickListener { page = target; render() }
            }, LinearLayout.LayoutParams(0, dp(43), 1f))
        }
        root.addView(nav)
        setContentView(root)
        when (page) {
            Page.OVERVIEW -> overview()
            Page.CALENDAR -> calendar()
            Page.PAYROLL -> payroll()
            Page.SETTINGS -> settings()
        }
    }

    private fun entries(): MutableList<Entry> {
        val raw = try { JSONArray(store.getString("attendance_entries", "[]")) } catch (_: Exception) { JSONArray() }
        return (0 until raw.length()).mapNotNull { i ->
            val o = raw.optJSONObject(i) ?: return@mapNotNull null
            Entry(o.optString("date"), o.optString("shift", "OFF"), o.optDouble("hours"), o.optBoolean("night"), o.optString("note"), o.optLong("id"))
        }.toMutableList()
    }
    private fun saveEntries(items: List<Entry>) {
        val array = JSONArray()
        items.forEach { e ->
            array.put(JSONObject().put("id", e.id).put("date", e.date).put("shift", e.shift)
                .put("hours", e.hours).put("night", e.night).put("note", e.note))
        }
        store.edit().putString("attendance_entries", array.toString()).apply()
    }
    private fun entry(date: LocalDate) = entries().firstOrNull { it.date == date.toString() }
    private fun upsert(entry: Entry) { saveEntries(entries().filterNot { it.date == entry.date } + entry) }
    private fun remove(date: String) { saveEntries(entries().filterNot { it.date == date }) }
    private fun money(key: String, fallback: Double) = store.getString(key, fallback.toString())?.toDoubleOrNull() ?: fallback
    private fun rupees(value: Double) = "₹" + "%,.0f".format(Locale("en", "IN"), value)

    private fun profileName() = store.getString("employee_name", "")?.ifBlank { "Your profile" } ?: "Your profile"
    private fun overview() {
        val now = LocalDate.now()
        val records = entries().filter { runCatching { YearMonth.from(LocalDate.parse(it.date)) }.getOrNull() == month }
        val summary = calculate(records)
        val hero = panel()
        hero.addView(text("GOOD DAY, ${profileName().uppercase(Locale.getDefault())}", 12f, cyan, true))
        hero.addView(space(6))
        hero.addView(text("Your shifts, clearly in view.", 22f, white, true))
        hero.addView(space(12))
        hero.addView(text("ESTIMATED TAKE-HOME • ${month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}", 10f, secondary, true))
        hero.addView(text(rupees(summary), 34f, white, true))
        hero.addView(text("Based on saved attendance and your payroll settings", 11f, secondary))
        body.addView(hero); body.addView(space(12))
        val metrics = panel()
        metrics.addView(text("MONTHLY SNAPSHOT", 11f, violet, true)); metrics.addView(space(10))
        val row = horizontal()
        metric(row, records.count { it.shift != "OFF" }.toString(), "Work days", cyan)
        metric(row, records.count { it.shift == "OFF" }.toString(), "Week offs", amber)
        metric(row, records.sumOf { it.hours }.toInt().toString(), "OT hours", green)
        metrics.addView(row); body.addView(metrics); body.addView(space(12))
        val card = panel()
        card.addView(text("YOUR MONTH", 11f, violet, true)); card.addView(space(8))
        val monthRow = horizontal()
        monthRow.addView(action("‹").apply { setOnClickListener { month = month.minusMonths(1); render() } }, LinearLayout.LayoutParams(dp(43), dp(42)))
        monthRow.addView(text(month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.year, 16f, white, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f))
        monthRow.addView(action("›").apply { setOnClickListener { month = month.plusMonths(1); render() } }, LinearLayout.LayoutParams(dp(43), dp(42)))
        card.addView(monthRow); card.addView(space(8))
        addCalendarGrid(card, compact = true)
        card.addView(space(9))
        card.addView(action("Open full calendar", true).apply { setOnClickListener { page = Page.CALENDAR; render() } })
        body.addView(card); body.addView(space(12))
        val profile = panel()
        profile.addView(text("PAYROLL AT A GLANCE", 11f, violet, true)); profile.addView(space(8))
        val base = money("base_salary", 18300.0)
        val otRate = money("ot_rate", 179.0)
        line(profile, "Monthly base", rupees(base))
        line(profile, "Hourly OT rate", rupees(otRate))
        line(profile, "Night shift allowance", rupees(money("night_allowance", 50.0)) + " / shift")
        profile.addView(space(8))
        profile.addView(action("Review monthly salary", true).apply { setOnClickListener { page = Page.PAYROLL; render() } })
        body.addView(profile)
    }
    private fun metric(parent: LinearLayout, value: String, label: String, color: Int) {
        val item = vertical().apply { gravity = Gravity.CENTER; setPadding(dp(3), dp(6), dp(3), dp(6)) }
        item.addView(text(value, 23f, color, true))
        item.addView(text(label, 10f, secondary))
        parent.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
    }
    private fun line(parent: LinearLayout, label: String, value: String) {
        val r = horizontal()
        r.addView(text(label, 12f, secondary), LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(text(value, 13f, white, true))
        parent.addView(r); parent.addView(space(7))
    }

    private fun addCalendarGrid(parent: LinearLayout, compact: Boolean) {
        val labels = listOf("S", "M", "T", "W", "T", "F", "S")
        val header = horizontal()
        labels.forEach { label -> header.addView(text(label, 10f, secondary, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, dp(27), 1f)) }
        parent.addView(header)
        val offset = month.atDay(1).dayOfWeek.value % 7
        val count = ((offset + month.lengthOfMonth() + 6) / 7) * 7
        var index = 0
        while (index < count) {
            val row = horizontal()
            repeat(7) {
                val day = index - offset + 1
                if (day in 1..month.lengthOfMonth()) {
                    val date = month.atDay(day)
                    val record = entry(date)
                    val today = date == LocalDate.now()
                    val fill = when {
                        date == selectedDate && !compact -> Color.rgb(86, 77, 173)
                        record?.shift == "B" -> Color.argb(150, 36, 117, 108)
                        record?.shift == "C" -> Color.argb(155, 93, 72, 145)
                        record?.shift == "OFF" -> Color.argb(150, 126, 91, 50)
                        today -> Color.rgb(49, 67, 95)
                        else -> Color.TRANSPARENT
                    }
                    val cell = vertical().apply {
                        gravity = Gravity.CENTER
                        setPadding(0, dp(5), 0, dp(4))
                        background = rounded(fill, 10, if (today) cyan else Color.TRANSPARENT)
                        addView(text(day.toString(), if (compact) 11f else 13f, white, today || record != null).apply { gravity = Gravity.CENTER })
                        val dot = when (record?.shift) { "B" -> "B"; "C" -> "C"; "OFF" -> "O"; else -> if (today) "•" else "" }
                        addView(text(dot, 8f, if (record?.shift == "OFF") amber else cyan, true).apply { gravity = Gravity.CENTER })
                        setOnClickListener { selectedDate = date; if (!compact) editEntry(date) else { page = Page.CALENDAR; render() } }
                    }
                    row.addView(cell, LinearLayout.LayoutParams(0, dp(if (compact) 38 else 49), 1f))
                } else row.addView(View(this), LinearLayout.LayoutParams(0, dp(if (compact) 38 else 49), 1f))
                index++
            }
            parent.addView(row)
        }
        parent.addView(space(7))
        parent.addView(text("B  Day shift     C  Night shift     O  Week off", 10f, secondary))
    }

    private fun calendar() {
        val top = horizontal()
        top.addView(text("Attendance calendar", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(action("＋ Add shift", true).apply { setOnClickListener { editEntry(selectedDate) } })
        body.addView(top); body.addView(text("Tap a date to view or edit its attendance record.", 12f, secondary)); body.addView(space(12))
        val cal = panel()
        val title = horizontal()
        title.addView(action("‹").apply { setOnClickListener { month = month.minusMonths(1); selectedDate = month.atDay(1); render() } })
        title.addView(text(month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.year, 16f, white, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f))
        title.addView(action("›").apply { setOnClickListener { month = month.plusMonths(1); selectedDate = month.atDay(1); render() } })
        cal.addView(title); cal.addView(space(10)); addCalendarGrid(cal, compact = false)
        body.addView(cal); body.addView(space(12))
        val dateCard = panel()
        dateCard.addView(text(selectedDate.toString(), 17f, white, true))
        dateCard.addView(space(6))
        val record = entry(selectedDate)
        if (record == null) dateCard.addView(text("No attendance record for this date.", 13f, secondary))
        else {
            line(dateCard, "Shift", record.shift)
            line(dateCard, "Overtime hours", record.hours.toString())
            line(dateCard, "Night allowance", if (record.night) "Eligible" else "Not applied")
            if (record.note.isNotBlank()) line(dateCard, "Note", record.note)
        }
        dateCard.addView(space(8))
        val actions = horizontal()
        actions.addView(action(if (record == null) "Add record" else "Edit record", true).apply { setOnClickListener { editEntry(selectedDate) } },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        actions.addView(View(this), LinearLayout.LayoutParams(dp(8), 1))
        actions.addView(action("Delete").apply { setOnClickListener { remove(selectedDate.toString()); render() } }, LinearLayout.LayoutParams(dp(88), dp(44)))
        dateCard.addView(actions)
        body.addView(dateCard)
    }

    private fun editEntry(date: LocalDate) {
        val existing = entry(date)
        val shiftChoices = arrayOf("B", "C", "OFF", "LEAVE", "HOLIDAY")
        val shiftSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, shiftChoices)
            setSelection(shiftChoices.indexOf(existing?.shift ?: "B").coerceAtLeast(0))
        }
        val hours = field("Overtime hours", existing?.hours?.toString() ?: "0", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        val night = CheckBox(this).apply { text = "Night shift allowance applies"; setTextColor(white); buttonTintList = android.content.res.ColorStateList.valueOf(cyan); isChecked = existing?.night ?: false }
        val note = field("Optional note", existing?.note ?: "")
        val dateLabel = text("DATE  •  $date   ✎", 13f, cyan, true).apply {
            setPadding(0, dp(8), 0, dp(8))
            setOnClickListener {
                DatePickerDialog(this@MainActivity, { _, y, m, d ->
                    selectedDate = LocalDate.of(y, m + 1, d)
                    editEntry(selectedDate)
                }, date.year, date.monthValue - 1, date.dayOfMonth).show()
            }
        }
        val form = vertical().apply {
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(dateLabel); addView(text("SHIFT TYPE", 10f, secondary, true)); addView(shiftSpinner)
            addView(text("OVERTIME", 10f, secondary, true)); addView(hours)
            addView(night); addView(note)
        }
        android.app.AlertDialog.Builder(this).setTitle(if (existing == null) "Add attendance" else "Edit attendance")
            .setView(form).setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                val h = hours.text.toString().toDoubleOrNull()
                if (h == null || h < 0 || h > 24) {
                    Toast.makeText(this, "Enter overtime between 0 and 24 hours.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val chosenDate = dateLabel.text.toString().substringAfter("• ").substringBefore("   ")
                val chosen = LocalDate.parse(chosenDate)
                upsert(Entry(chosen.toString(), shiftSpinner.selectedItem.toString(), h, night.isChecked,
                    note.text.toString().trim(), existing?.id ?: System.currentTimeMillis()))
                selectedDate = chosen; month = YearMonth.from(chosen); render()
            }.show()
    }

    private fun calculate(records: List<Entry>): Double {
        val base = money("base_salary", 18300.0)
        val hourly = money("ot_rate", 179.0)
        val fullDay = money("full_day_ot", 1600.0)
        val nightRate = money("night_allowance", 50.0)
        val pfRate = money("pf_rate", 12.0) / 100.0
        val esiRate = money("esi_rate", 0.0) / 100.0
        val deduction = money("other_deductions", 0.0)
        val hourlyTotal = records.sumOf { it.hours } * hourly
        val fullDayTotal = records.count { it.note.startsWith("[FULL_DAY_OT]") } * fullDay
        val nights = records.count { it.night }
        val gross = base + hourlyTotal + fullDayTotal + nights * nightRate
        // The profile setting is the employee PF/ESI deduction base. Default is base salary.
        val pf = base * pfRate
        val esi = base * esiRate
        return (gross - pf - esi - deduction).coerceAtLeast(0.0)
    }

    private fun payroll() {
        val records = entries().filter { runCatching { YearMonth.from(LocalDate.parse(it.date)) }.getOrNull() == month }
        val base = money("base_salary", 18300.0)
        val hourly = money("ot_rate", 179.0)
        val fullDay = money("full_day_ot", 1600.0)
        val nightRate = money("night_allowance", 50.0)
        val hours = records.sumOf { it.hours }
        val fullCount = records.count { it.note.startsWith("[FULL_DAY_OT]") }
        val nightCount = records.count { it.night }
        val otPay = hours * hourly
        val fullPay = fullCount * fullDay
        val nightPay = nightCount * nightRate
        val pf = base * money("pf_rate", 12.0) / 100
        val esi = base * money("esi_rate", 0.0) / 100
        val other = money("other_deductions", 0.0)
        val gross = base + otPay + fullPay + nightPay
        val net = (gross - pf - esi - other).coerceAtLeast(0.0)

        body.addView(text("Monthly payroll", 23f, white, true))
        body.addView(text("Calculated from records saved for the selected month.", 12f, secondary)); body.addView(space(12))
        val monthSelect = horizontal()
        monthSelect.addView(action("‹").apply { setOnClickListener { month = month.minusMonths(1); render() } })
        monthSelect.addView(text(month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.year, 15f, white, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f))
        monthSelect.addView(action("›").apply { setOnClickListener { month = month.plusMonths(1); render() } })
        body.addView(monthSelect); body.addView(space(10))
        val summary = panel()
        summary.addView(text("ESTIMATED TAKE-HOME", 11f, cyan, true))
        summary.addView(text(rupees(net), 34f, white, true))
        summary.addView(text("Gross earnings: ${rupees(gross)}", 12f, secondary))
        summary.addView(space(8)); body.addView(summary); body.addView(space(10))
        val breakdown = panel()
        breakdown.addView(text("EARNINGS", 11f, violet, true))
        line(breakdown, "Monthly base", rupees(base))
        line(breakdown, "Hourly overtime • ${"%.2f".format(hours)} h", rupees(otPay))
        line(breakdown, "Full-day overtime • $fullCount", rupees(fullPay))
        line(breakdown, "Night shift allowance • $nightCount", rupees(nightPay))
        breakdown.addView(space(5))
        breakdown.addView(text("DEDUCTIONS", 11f, amber, true)); breakdown.addView(space(7))
        line(breakdown, "PF • ${money("pf_rate", 12.0)}% of base", "- ${rupees(pf)}")
        line(breakdown, "ESI • ${money("esi_rate", 0.0)}% of base", "- ${rupees(esi)}")
        line(breakdown, "Other deductions", "- ${rupees(other)}")
        breakdown.addView(space(8))
        line(breakdown, "Net estimated salary", rupees(net))
        body.addView(breakdown); body.addView(space(10))
        body.addView(action("Edit payroll rates", true).apply { setOnClickListener { page = Page.SETTINGS; render() } })
        body.addView(space(8))
        body.addView(text("Note: This is a personal estimate. Confirm company-specific wage, attendance and deduction rules against your payslip.", 11f, secondary))
    }

    private fun settings() {
        body.addView(text("Profile & payroll settings", 23f, white, true))
        body.addView(text("Your details and calculation rules stay on this device.", 12f, secondary)); body.addView(space(12))
        val profile = panel()
        profile.addView(text("EMPLOYEE PROFILE", 11f, violet, true)); profile.addView(space(8))
        line(profile, "Employee name", profileName())
        line(profile, "Employee ID", store.getString("employee_id", "Not set") ?: "Not set")
        profile.addView(action("Edit profile", true).apply { setOnClickListener { showProfileDialog(false) } })
        body.addView(profile); body.addView(space(10))
        val payroll = panel()
        payroll.addView(text("PAYROLL PARAMETERS", 11f, violet, true))
        payroll.addView(text("Rates are editable. PF and ESI default to a percentage of monthly base salary.", 11f, secondary)); payroll.addView(space(8))
        val fields = listOf(
            Triple("Monthly base salary (₹)", "base_salary", 18300.0),
            Triple("Hourly overtime rate (₹)", "ot_rate", 179.0),
            Triple("Full-day overtime amount (₹)", "full_day_ot", 1600.0),
            Triple("Night shift allowance per shift (₹)", "night_allowance", 50.0),
            Triple("PF rate (%)", "pf_rate", 12.0),
            Triple("ESI rate (%)", "esi_rate", 0.0),
            Triple("Other monthly deductions (₹)", "other_deductions", 0.0)
        )
        val editors = mutableMapOf<String, EditText>()
        fields.forEach { (label, key, fallback) ->
            payroll.addView(text(label, 11f, secondary, true)); payroll.addView(space(4))
            val edit = field(label, money(key, fallback).toString(), InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
            editors[key] = edit; payroll.addView(edit); payroll.addView(space(8))
        }
        payroll.addView(action("Save payroll settings", true).apply {
            setOnClickListener {
                val edit = store.edit()
                for ((key, input) in editors) {
                    val value = input.text.toString().toDoubleOrNull()
                    if (value == null || value < 0) {
                        Toast.makeText(this@MainActivity, "Check each rate. Values must be zero or higher.", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    edit.putString(key, value.toString())
                }
                edit.apply(); Toast.makeText(this@MainActivity, "Payroll rates saved locally.", Toast.LENGTH_SHORT).show()
                page = Page.PAYROLL; render()
            }
        })
        body.addView(payroll); body.addView(space(10))
        body.addView(action("Export attendance backup (JSON)").apply { setOnClickListener { exportBackup() } })
        body.addView(space(7))
        body.addView(action("Clear all attendance records").apply {
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity).setTitle("Delete attendance records?")
                    .setMessage("This removes all saved shift entries from this device. Payroll settings and your profile remain.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                        saveEntries(emptyList()); render()
                    }.show()
            }
        })
        body.addView(space(8))
        body.addView(text("Local-first storage • No account sign-in • No cloud sync", 11f, secondary))
    }

    private fun showProfileDialog(firstRun: Boolean) {
        val name = field("Your name", store.getString("employee_name", "") ?: "")
        val id = field("Employee ID", store.getString("employee_id", "") ?: "")
        val form = vertical().apply { setPadding(dp(20), dp(8), dp(20), dp(4)); addView(text("IDENTITY", 10f, secondary, true)); addView(name); addView(space(7)); addView(text("EMPLOYEE NUMBER", 10f, secondary, true)); addView(id) }
        val dialog = android.app.AlertDialog.Builder(this).setTitle("Set up your profile").setMessage("Enter the name and employee ID you use at work. These details are stored locally.")
            .setView(form).setPositiveButton("Save") { _, _ ->
                store.edit().putString("employee_name", name.text.toString().trim())
                    .putString("employee_id", id.text.toString().trim()).apply()
                render()
            }
        if (!firstRun) dialog.setNegativeButton("Cancel", null)
        else dialog.setCancelable(false)
        dialog.show()
    }

    private fun exportBackup() {
        val backup = JSONObject()
            .put("profile", JSONObject().put("employee_name", store.getString("employee_name", "")).put("employee_id", store.getString("employee_id", "")))
            .put("payroll", JSONObject().apply {
                listOf("base_salary", "ot_rate", "full_day_ot", "night_allowance", "pf_rate", "esi_rate", "other_deductions")
                    .forEach { put(it, store.getString(it, null)) }
            })
            .put("attendance_entries", JSONArray(store.getString("attendance_entries", "[]")))
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"; putExtra(android.content.Intent.EXTRA_SUBJECT, "Boltt Shifts attendance backup")
            putExtra(android.content.Intent.EXTRA_TEXT, backup.toString(2))
        }
        startActivity(android.content.Intent.createChooser(intent, "Export local backup"))
    }
}
