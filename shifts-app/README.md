# Boltt Shifts

A dedicated Android attendance and salary tracker, separate from the existing Boltt Updates alarm/island app.

## Features
- Glassmorphism-inspired dark translucent interface.
- Employee name and ID profile.
- Month navigation and attendance calendar.
- Create, edit and delete attendance records for B shift, C shift, week off, leave and holiday.
- Per-date overtime hours and night shift allowance eligibility.
- Monthly payroll estimate with editable base salary, hourly OT rate, full-day OT amount, night allowance, PF, ESI and other deductions.
- Local-first persistence through Android SharedPreferences. No login or cloud service is required.
- JSON backup export through Android share sheet.

## Default calculation assumptions
- Base salary: ₹18,300
- Hourly OT rate: ₹179
- Full-day OT: ₹1,600
- Night allowance: ₹50 per eligible shift
- PF: 12% of base salary
- ESI: 0% by default
- Other deductions: ₹0 by default

All defaults are editable in Settings. Verify wage and deduction treatment against the employer's payslip.

## Build
Open this repository in Android Studio and select the `shifts-app` run configuration/module. The original `:app` module remains unchanged.

- Android Gradle Plugin: 8.7.3
- Kotlin plugin: 2.0.21
- JDK: 17
- compileSdk: 35
- minSdk: 26
