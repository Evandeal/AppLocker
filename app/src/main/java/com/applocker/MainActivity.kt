package com.applocker

import android.app.Activity
import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.view.ViewCompat

class MainActivity : Activity() {
    private val apps = mutableListOf<AppEntry>()
    private lateinit var appRows: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var searchRow: LinearLayout
    private lateinit var unlockedTab: TextView
    private lateinit var lockedTab: TextView
    private lateinit var unlockedUnderline: View
    private lateinit var lockedUnderline: View
    private lateinit var protectionSwitch: Switch
    private lateinit var protectionTitle: TextView
    private lateinit var setupCard: LinearLayout
    private var activeTab = Tab.UNLOCKED

    private enum class Tab { UNLOCKED, LOCKED }
    private data class AppEntry(val packageName: String, val label: String, val icon: Drawable)

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        window.statusBarColor = getColor(R.color.primary_blue)
        window.navigationBarColor = getColor(R.color.white)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(getColor(R.color.white))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(28), dp(22), dp(80))
            background = getDrawable(R.drawable.bg_header_gradient)
        }
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(this).apply {
            text = "App Lock"
            textSize = 28f
            setTextColor(getColor(R.color.white))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_settings)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            background = getDrawable(R.drawable.bg_header_icon)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            contentDescription = "Settings"
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        header.addView(headerRow)
        root.addView(header, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(226)
        ))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundResource(android.R.color.transparent)
        }
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_sheet)
            setPadding(dp(18), dp(12), dp(18), dp(28))
        }

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(8))
        }
        unlockedTab = tabButton("Unlocked")
        lockedTab = tabButton("Locked")
        unlockedUnderline = View(this).apply { setBackgroundColor(getColor(R.color.accent_blue)) }
        lockedUnderline = View(this).apply { setBackgroundColor(getColor(R.color.accent_blue)); visibility = View.INVISIBLE }
        unlockedTab.setOnClickListener { activeTab = Tab.UNLOCKED; updateTabs(); renderApps() }
        lockedTab.setOnClickListener { activeTab = Tab.LOCKED; updateTabs(); renderApps() }
        val unlockedColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        unlockedColumn.addView(unlockedTab)
        unlockedColumn.addView(unlockedUnderline, LinearLayout.LayoutParams(dp(44), dp(3)).apply {
            topMargin = dp(7)
        })
        tabs.addView(unlockedColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val lockedColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        lockedColumn.addView(lockedTab)
        lockedColumn.addView(lockedUnderline, LinearLayout.LayoutParams(dp(44), dp(3)).apply {
            topMargin = dp(7)
        })
        tabs.addView(lockedColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val searchButton = ImageButton(this).apply {
            setImageResource(R.drawable.ic_search)
            background = getDrawable(R.drawable.bg_search_button)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener {
                searchRow.visibility = if (searchRow.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                if (searchRow.visibility == View.VISIBLE) searchBox.requestFocus()
            }
        }
        tabs.addView(searchButton, LinearLayout.LayoutParams(dp(42), dp(42)).apply { leftMargin = dp(8) })
        sheet.addView(tabs)

        searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(0, dp(8), 0, dp(8))
        }
        searchBox = EditText(this).apply {
            hint = "Search apps"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            setTextColor(getColor(R.color.navy_text))
            setHintTextColor(getColor(R.color.muted_text))
            background = getDrawable(R.drawable.bg_search_input)
            setPadding(dp(14), dp(11), dp(14), dp(11))
        }
        searchRow.addView(searchBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(48)
        ))
        sheet.addView(searchRow)

        sheet.addView(protectionCard())
        sheet.addView(buildSetupCard())

        appRows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        sheet.addView(appRows)

        scroll.addView(sheet)
        root.addView(scroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ).apply { topMargin = dp(154) })
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            val insetTop = windowInsets.systemWindowInsetTop
            val insetBottom = windowInsets.systemWindowInsetBottom
            val insetLeft = windowInsets.systemWindowInsetLeft
            val insetRight = windowInsets.systemWindowInsetRight
            header.setPadding(dp(22) + insetLeft, dp(28) + insetTop, dp(22) + insetRight, dp(80))
            (header.layoutParams as FrameLayout.LayoutParams).height = dp(226) + insetTop
            (scroll.layoutParams as FrameLayout.LayoutParams).apply {
                topMargin = dp(154) + insetTop
                leftMargin = insetLeft
                rightMargin = insetRight
            }
            scroll.setPadding(0, 0, 0, insetBottom)
            header.requestLayout()
            scroll.requestLayout()
            windowInsets
        }
        ViewCompat.requestApplyInsets(root)

        loadApps()
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderApps()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        renderApps()
        refreshSetupChecks()
    }

    override fun onResume() {
        super.onResume()
        if (::protectionSwitch.isInitialized) {
            updateProtectionCard()
        }
        if (::setupCard.isInitialized) refreshSetupChecks()
    }

    private fun tabButton(text: String) = TextView(this).apply {
        this.text = text
        textSize = 18f
        setTextColor(getColor(R.color.navy_text))
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER
    }

    private fun updateTabs() {
        unlockedTab.setTextColor(getColor(
            if (activeTab == Tab.UNLOCKED) R.color.accent_blue else R.color.muted_text
        ))
        lockedTab.setTextColor(getColor(
            if (activeTab == Tab.LOCKED) R.color.accent_blue else R.color.muted_text
        ))
        unlockedUnderline.visibility = if (activeTab == Tab.UNLOCKED) View.VISIBLE else View.INVISIBLE
        lockedUnderline.visibility = if (activeTab == Tab.LOCKED) View.VISIBLE else View.INVISIBLE
    }

    private fun protectionCard(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.bg_light_card)
            setPadding(dp(16), dp(14), dp(14), dp(14))
        }
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        protectionTitle = TextView(this).apply {
            textSize = 16f
            setTextColor(getColor(R.color.navy_text))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        textColumn.addView(protectionTitle)
        textColumn.addView(TextView(this).apply {
            text = "Monitor selected apps"
            textSize = 12f
            setTextColor(getColor(R.color.muted_text))
            setPadding(0, dp(3), 0, 0)
        })
        card.addView(textColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        protectionSwitch = Switch(this).apply {
            thumbTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.white))
            setOnCheckedChangeListener { _, checked ->
                if (checked) startForegroundService(Intent(this@MainActivity, LockService::class.java))
                else stopService(Intent(this@MainActivity, LockService::class.java))
                updateProtectionCard()
            }
        }
        card.addView(protectionSwitch)
        updateProtectionCard()
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(10))
        }
        wrapper.addView(card)
        return wrapper
    }

    private fun updateProtectionCard() {
        val running = isServiceRunning()
        protectionTitle.text = if (running) "Protection is ON" else "Protection is OFF"
        protectionSwitch.isChecked = running
        protectionSwitch.trackTintList = android.content.res.ColorStateList.valueOf(
            getColor(if (running) R.color.accent_blue else R.color.muted_track)
        )
    }

    private fun buildSetupCard(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_light_card)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        card.addView(TextView(this).apply {
            text = "Setup"
            textSize = 18f
            setTextColor(getColor(R.color.navy_text))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, 0, 0, dp(8))
        })

        val pin = EditText(this).apply {
            hint = "Set PIN (4-8 digits)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(android.text.InputFilter.LengthFilter(8))
            setSingleLine(true)
            setTextColor(getColor(R.color.navy_text))
            setHintTextColor(getColor(R.color.muted_text))
            background = getDrawable(R.drawable.bg_search_input)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val pinRow = stepRow("1. Set PIN", "Save PIN", R.drawable.ic_pin)
        val pinInputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pinInputRow.addView(pin, LinearLayout.LayoutParams(0, dp(44), 1f))
        pinInputRow.addView(Button(this).apply {
            text = "Save"
            isAllCaps = false
            setTextColor(getColor(R.color.white))
            background = getDrawable(R.drawable.bg_accent_button)
            setOnClickListener {
                if (pin.text.length in 4..8) {
                    Prefs.setPin(this@MainActivity, pin.text.toString())
                    pin.text.clear()
                    Toast.makeText(this@MainActivity, "PIN saved", Toast.LENGTH_SHORT).show()
                    refreshSetupChecks()
                } else {
                    Toast.makeText(this@MainActivity, "PIN must be 4-8 digits", Toast.LENGTH_SHORT).show()
                }
            }
        }, LinearLayout.LayoutParams(dp(72), dp(44)).apply { leftMargin = dp(8) })
        pinRow.addView(pinInputRow)
        pinRow.setOnClickListener {
            pin.requestFocus()
        }
        card.addView(pinRow)

        val usageRow = stepRow("2. Usage access", "Open", R.drawable.ic_usage)
        usageRow.setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        card.addView(usageRow)
        val overlayRow = stepRow("3. Display over other apps", "Open", R.drawable.ic_overlay)
        overlayRow.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        card.addView(overlayRow)

        setupCard = card
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(4))
        }
        wrapper.addView(card)
        return wrapper
    }

    private fun stepRow(title: String, action: String, iconId: Int): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_setup_step)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(ImageView(this).apply {
            setImageResource(iconId)
            setPadding(dp(4), dp(4), dp(4), dp(4)
            )
            background = getDrawable(R.drawable.bg_step_icon)
        }, LinearLayout.LayoutParams(dp(40), dp(40)))
        head.addView(TextView(this).apply {
            text = title
            textSize = 14f
            setTextColor(getColor(R.color.navy_text))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(10), 0, dp(8), 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val check = ImageView(this).apply {
            setImageResource(R.drawable.ic_check)
            visibility = View.GONE
        }
        head.addView(check, LinearLayout.LayoutParams(dp(24), dp(24)))
        head.addView(TextView(this).apply {
            text = action
            textSize = 12f
            setTextColor(getColor(R.color.accent_blue))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(8), 0, 0, 0)
        })
        row.addView(head)
        row.tag = check
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(8)
        row.layoutParams = params
        return row
    }

    private fun refreshSetupChecks() {
        if (!::setupCard.isInitialized) return
        val pinSet = getSharedPreferences("locker", Context.MODE_PRIVATE).contains("pin")
        val usageEnabled = isUsageAccessEnabled()
        val overlayEnabled = Settings.canDrawOverlays(this)
        val steps = listOf(pinSet, usageEnabled, overlayEnabled)
        var stepIndex = 0
        for (i in 0 until setupCard.childCount) {
            val child = setupCard.getChildAt(i)
            if (child is LinearLayout && child.tag is ImageView) {
                val check = child.tag as ImageView
                check.visibility = if (steps[stepIndex]) View.VISIBLE else View.GONE
                stepIndex++
            }
        }
    }

    private fun isUsageAccessEnabled(): Boolean {
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun loadApps() {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps.clear()
        pm.queryIntentActivities(launcher, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .forEach {
                apps.add(AppEntry(
                    it.activityInfo.packageName,
                    it.loadLabel(pm).toString(),
                    it.loadIcon(pm)
                ))
            }
        apps.sortBy { it.label.lowercase() }
    }

    private fun renderApps() {
        appRows.removeAllViews()
        val query = searchBox.text.toString().trim()
        if (activeTab == Tab.UNLOCKED) {
            appRows.addView(recommendedSection())
        }
        val locked = Prefs.locked(this)
        val visible = apps.filter { app ->
            app.label.contains(query, ignoreCase = true) &&
                if (activeTab == Tab.UNLOCKED) app.packageName !in locked else app.packageName in locked
        }
        if (visible.isEmpty()) {
            appRows.addView(TextView(this).apply {
                text = "No apps found"
                textSize = 14f
                setTextColor(getColor(R.color.muted_text))
                gravity = Gravity.CENTER
                setPadding(0, dp(24), 0, dp(24))
            })
        }
        visible.forEach { appRows.addView(appRow(it)) }
    }

    private fun recommendedSection(): LinearLayout {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(10))
        }
        section.addView(TextView(this).apply {
            text = "Recommended"
            textSize = 16f
            setTextColor(getColor(R.color.navy_text))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, 0, 0, dp(8))
        })
        val names = mapOf(
            "com.whatsapp" to "WhatsApp",
            "com.android.chrome" to "Chrome",
            "com.google.android.apps.photos" to "Photos",
            "com.facebook.orca" to "Messenger",
            "com.google.android.gm" to "Gmail"
        )
        val pm = packageManager
        names.forEach { (pkg, fallback) ->
            val app = apps.firstOrNull { it.packageName == pkg }
            if (app != null) section.addView(recommendedRow(app))
            else if (isInstalled(pkg)) {
                try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    section.addView(recommendedRow(AppEntry(pkg, fallback, pm.getApplicationIcon(info))))
                } catch (_: Exception) {
                }
            }
        }
        return section
    }

    private fun isInstalled(pkg: String): Boolean = try {
        packageManager.getApplicationInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun recommendedRow(app: AppEntry): LinearLayout {
        val row = appRow(app)
        row.setPadding(dp(12), dp(8), dp(12), dp(8))
        return row
    }

    private fun appRow(app: AppEntry): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.bg_app_row)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            isClickable = true
            isFocusable = true
        }
        row.addView(ImageView(this).apply {
            setImageDrawable(app.icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        row.addView(TextView(this).apply {
            text = app.label
            textSize = 15f
            setTextColor(getColor(R.color.navy_text))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), 0, dp(8), 0)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val locked = app.packageName in Prefs.locked(this)
        val lock = ImageView(this).apply {
            setImageResource(if (locked) R.drawable.ic_lock_closed else R.drawable.ic_lock_open)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        row.addView(lock, LinearLayout.LayoutParams(dp(36), dp(36)))
        row.setOnClickListener {
            Prefs.setLocked(this, app.packageName, !locked)
            renderApps()
        }
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(8)
        row.layoutParams = params
        return row
    }

    private fun isServiceRunning(): Boolean =
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager)
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == LockService::class.java.name }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
