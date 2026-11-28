package com.applocker

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class LockActivity : FragmentActivity() {
    private val enteredPin = StringBuilder()
    private lateinit var pinDots: LinearLayout
    private lateinit var errorMessage: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = getColor(R.color.background)
        window.navigationBarColor = getColor(R.color.background)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(30), dp(28), dp(24))
            setBackgroundColor(getColor(R.color.background))
        }
        val appHeader = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val appIcon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_app_lock)
        }
        appHeader.addView(appIcon, LinearLayout.LayoutParams(dp(68), dp(68)))
        val (appName, appDrawable) = lockedApp()
        appIcon.setImageDrawable(appDrawable)
        appHeader.addView(text(appName, 21f, R.color.text_primary, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(6))
        })
        appHeader.addView(text("Enter your PIN to continue", 14f, R.color.text_muted).apply {
            gravity = Gravity.CENTER
        })
        content.addView(appHeader)

        pinDots = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val dots = Array(8) {
            View(this).apply {
                background = getDrawable(R.drawable.bg_pin_dot_empty)
            }
        }
        dots.forEach { dot ->
            pinDots.addView(dot, LinearLayout.LayoutParams(dp(12), dp(12)).apply {
                leftMargin = dp(7)
                rightMargin = dp(7)
            })
        }
        content.addView(pinDots, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(24)
        })

        errorMessage = text(" ", 13f, R.color.error).apply {
            gravity = Gravity.CENTER
        }
        content.addView(errorMessage, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(26)).apply {
            bottomMargin = dp(8)
        })

        val keypad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val digits = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        digits.forEach { rowDigits ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowDigits.forEach { digit -> row.addView(keyButton(digit) { appendDigit(digit) }) }
            keypad.addView(row)
        }
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        bottomRow.addView(View(this), LinearLayout.LayoutParams(dp(68), dp(56)).apply {
            leftMargin = dp(8)
            rightMargin = dp(8)
            topMargin = dp(5)
            bottomMargin = dp(5)
        })
        bottomRow.addView(keyButton("0") { appendDigit("0") })
        bottomRow.addView(keyButton("DEL") { deleteDigit() })
        keypad.addView(bottomRow)
        content.addView(keypad)

        val unlockButton = Button(this).apply {
            text = "Unlock"
            textSize = 16f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(getColor(R.color.text_primary))
            background = getDrawable(R.drawable.bg_button_primary)
            setOnClickListener { unlock() }
        }
        content.addView(unlockButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply {
            topMargin = dp(12)
        })

        val biometricButton = Button(this).apply {
            text = "Use fingerprint / face"
            textSize = 14f
            isAllCaps = false
            setTextColor(getColor(R.color.accent))
            background = getDrawable(R.drawable.bg_button_secondary)
            setOnClickListener { askBiometric() }
        }
        content.addView(biometricButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply {
            topMargin = dp(10)
        })
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(getColor(R.color.background))
            addView(content)
        })
        refreshDots(dots)
        askBiometric()
    }

    private fun keyButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        textSize = if (value.length > 1) 14f else 22f
        isAllCaps = false
        setTextColor(getColor(R.color.text_primary))
        background = getDrawable(R.drawable.bg_key)
        setOnClickListener(action)
        layoutParams = LinearLayout.LayoutParams(dp(68), dp(56)).apply {
            leftMargin = dp(8)
            rightMargin = dp(8)
            topMargin = dp(5)
            bottomMargin = dp(5)
        }
    }

    private fun appendDigit(digit: String) {
        if (enteredPin.length < 8) enteredPin.append(digit)
        errorMessage.visibility = View.INVISIBLE
        refreshDots()
    }

    private fun deleteDigit() {
        if (enteredPin.isNotEmpty()) enteredPin.deleteCharAt(enteredPin.lastIndex)
        errorMessage.visibility = View.INVISIBLE
        refreshDots()
    }

    private fun refreshDots(existingDots: Array<View>? = null) {
        val dots = existingDots ?: (0 until pinDots.childCount).map { pinDots.getChildAt(it) }.toTypedArray()
        dots.forEachIndexed { index, dot ->
            dot.background = getDrawable(
                if (index < enteredPin.length) R.drawable.bg_pin_dot_filled else R.drawable.bg_pin_dot_empty
            )
        }
    }

    private fun unlock() {
        if (enteredPin.length in 4..8 && Prefs.checkPin(this, enteredPin.toString())) {
            finish()
        } else {
            errorMessage.text = if (enteredPin.length < 4) "Enter at least 4 digits." else "Incorrect PIN. Try again."
            errorMessage.visibility = View.VISIBLE
            enteredPin.clear()
            refreshDots()
            val shake = TranslateAnimation(-dp(10).toFloat(), dp(10).toFloat(), 0f, 0f).apply {
                duration = 55
                repeatCount = 5
                repeatMode = Animation.REVERSE
            }
            pinDots.startAnimation(shake)
        }
    }

    private fun lockedApp(): Pair<String, android.graphics.drawable.Drawable> {
        val pkg = intent.getStringExtra("pkg") ?: return "App locked" to getDrawable(R.drawable.ic_app_lock)!!
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString() to packageManager.getApplicationIcon(info)
        } catch (_: PackageManager.NameNotFoundException) {
            "App locked" to getDrawable(R.drawable.ic_app_lock)!!
        }
    }

    private fun askBiometric() {
        val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) return
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { finish() }
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock app")
                .setNegativeButtonText("Use PIN")
                .setAllowedAuthenticators(auth)
                .build()
        )
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(getColor(color))
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
