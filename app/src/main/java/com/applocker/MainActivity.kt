package com.applocker

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private lateinit var appRows: LinearLayout
    private lateinit var search: EditText
    private lateinit var protectionButton: Button
    private val apps = mutableListOf<AppEntry>()

    private data class AppEntry(val packageName: String, val label: String, val icon: Drawable)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = getColor(R.color.background)
        window.navigationBarColor = getColor(R.color.background)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
            setBackgroundColor(getColor(R.color.background))
        }
        content.addView(label("App Locker", 30f, R.color.text_primary, true))
        content.addView(label("Keep your apps private.", 15f, R.color.text_muted).apply {
            setPadding(0, dp(4), 0, dp(22))
        })

        val setup = card()
        setup.addView(label("Setup", 20f, R.color.text_primary, true).apply {
            setPadding(0, 0, 0, dp(12))
        })

        setup.addView(label("01  Set PIN", 14f, R.color.accent, true))
        val pinEntry = EditText(this).apply {
            hint = "4-8 digit PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(android.text.InputFilter.LengthFilter(8))
            setSingleLine(true)
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_muted))
            background = getDrawable(R.drawable.bg_input)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val pinRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pinRow.addView(pinEntry, LinearLayout.LayoutParams(0, dp(52), 1f))
        pinRow.addView(button("Save PIN", R.drawable.bg_button_secondary).apply {
            setOnClickListener {
                if (pinEntry.text.length in 4..8) {
                    Prefs.setPin(this@MainActivity, pinEntry.text.toString())
                    pinEntry.text.clear()
                    toast("PIN saved")
                } else {
                    toast("PIN must be 4-8 digits")
                }
            }
        }, LinearLayout.LayoutParams(dp(112), dp(48)).apply { leftMargin = dp(10) })
        setup.addView(pinRow)

        setup.addView(label("02  Usage access", 14f, R.color.accent, true).apply {
            setPadding(0, dp(18), 0, dp(4))
        })
        setup.addView(label("Allow App Locker to see which app is open.", 13f, R.color.text_muted))
        setup.addView(button("Open usage access settings", R.drawable.bg_button_secondary).apply {
            setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(8)
        })

        setup.addView(label("03  Display over other apps", 14f, R.color.accent, true).apply {
            setPadding(0, dp(18), 0, dp(4))
        })
        setup.addView(label("Allow the lock screen to appear over protected apps.", 13f, R.color.text_muted))
        setup.addView(button("Open overlay settings", R.drawable.bg_button_secondary).apply {
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(8)
        })

        content.addView(setup, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        protectionButton = button("", R.drawable.bg_button_primary).apply {
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { toggleProtection() }
        }
        content.addView(protectionButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)).apply {
            topMargin = dp(18)
            bottomMargin = dp(26)
        })
        updateProtectionButton()

        content.addView(label("Your apps", 21f, R.color.text_primary, true))
        content.addView(label("Choose which apps require a PIN or biometric.", 13f, R.color.text_muted).apply {
            setPadding(0, dp(4), 0, dp(14))
        })
        search = EditText(this).apply {
            hint = "Search apps"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_muted))
            background = getDrawable(R.drawable.bg_input)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        content.addView(search, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)))
        appRows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        content.addView(appRows)
        loadApps()
        renderApps()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderApps()
            override fun afterTextChanged(s: Editable?) = Unit
        })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(getColor(R.color.background))
            addView(content)
        })
    }

    override fun onResume() {
        super.onResume()
        if (::protectionButton.isInitialized) updateProtectionButton()
    }

    private fun loadApps() {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps.clear()
        pm.queryIntentActivities(launcher, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .forEach { info ->
                apps.add(
                    AppEntry(
                        info.activityInfo.packageName,
                        info.loadLabel(pm).toString(),
                        info.loadIcon(pm)
                    )
                )
            }
        apps.sortBy { it.label.lowercase() }
    }

    private fun renderApps() {
        if (!::appRows.isInitialized || !::search.isInitialized) return
        appRows.removeAllViews()
        val query = search.text.toString().trim()
        val visibleApps = apps.filter { it.label.contains(query, ignoreCase = true) }
        if (visibleApps.isEmpty()) {
            appRows.addView(label("No apps found.", 14f, R.color.text_muted).apply {
                setPadding(dp(4), dp(18), dp(4), dp(18))
            })
        }
        visibleApps.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = getDrawable(R.drawable.bg_card)
                setPadding(dp(14), dp(10), dp(12), dp(10))
            }
            val icon = ImageView(this).apply {
                setImageDrawable(app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))
            row.addView(label(app.label, 15f, R.color.text_primary, true).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(12), 0, dp(8), 0)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val lockSwitch = Switch(this).apply {
                isChecked = app.packageName in Prefs.locked(this@MainActivity)
                thumbTintList = ColorStateList.valueOf(getColor(R.color.text_primary))
                trackTintList = ColorStateList.valueOf(
                    getColor(if (isChecked) R.color.accent else R.color.switch_track)
                )
                setOnCheckedChangeListener { _, checked ->
                    Prefs.setLocked(this@MainActivity, app.packageName, checked)
                    trackTintList = ColorStateList.valueOf(
                        getColor(if (checked) R.color.accent else R.color.switch_track)
                    )
                }
            }
            row.addView(lockSwitch)
            appRows.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(66)).apply {
                bottomMargin = dp(8)
            })
        }
    }

    private fun toggleProtection() {
        if (isServiceRunning()) {
            stopService(Intent(this, LockService::class.java))
        } else {
            startForegroundService(Intent(this, LockService::class.java))
        }
        updateProtectionButton()
    }

    private fun isServiceRunning(): Boolean =
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager)
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == LockService::class.java.name }

    private fun updateProtectionButton() {
        protectionButton.text = if (isServiceRunning()) "Stop protection" else "Start protection"
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.bg_card)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(getColor(color))
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun button(text: String, backgroundId: Int) = Button(this).apply {
        this.text = text
        textSize = 14f
        isAllCaps = false
        setTextColor(getColor(R.color.text_primary))
        background = getDrawable(backgroundId)
        minimumHeight = dp(46)
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
