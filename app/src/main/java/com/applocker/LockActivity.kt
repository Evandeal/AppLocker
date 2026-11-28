package com.applocker

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.core.view.ViewCompat
import androidx.fragment.app.FragmentActivity

class LockActivity : FragmentActivity() {
    private val enteredPin = StringBuilder()
    private lateinit var pinDots: LinearLayout
    private lateinit var errorMessage: TextView
    private val unlockHandler = Handler(Looper.getMainLooper())
    private val unlockAfterPause = Runnable {
        if (enteredPin.length in 4..8) unlock()
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        window.statusBarColor = getColor(R.color.lock_top)
        window.navigationBarColor = getColor(R.color.lock_bottom)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(34), dp(24), dp(18))
            background = getDrawable(R.drawable.bg_lock_gradient)
        }

        val appHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val (appName, appIcon) = lockedApp()
        appHeader.addView(ImageView(this).apply {
            setImageDrawable(appIcon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        appHeader.addView(TextView(this).apply {
            text = appName
            textSize = 17f
            setTextColor(getColor(R.color.white))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), 0, 0, 0)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(appHeader)

        root.addView(TextView(this).apply {
            text = "Enter your PIN"
            textSize = 24f
            setTextColor(getColor(R.color.white))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(16))
        })

        pinDots = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        repeat(4) {
            pinDots.addView(View(this).apply {
                background = getDrawable(R.drawable.bg_pin_dot_empty)
            }, LinearLayout.LayoutParams(dp(13), dp(13)).apply {
                leftMargin = dp(9)
                rightMargin = dp(9)
            })
        }
        root.addView(pinDots)

        errorMessage = TextView(this).apply {
            text = ""
            textSize = 13f
            setTextColor(getColor(R.color.error_red))
            gravity = Gravity.CENTER
        }
        root.addView(errorMessage, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(34)
        ).apply { topMargin = dp(8) })

        val keypad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        ).forEach { rowValues ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowValues.forEach { value ->
                row.addView(roundKey(value) { appendDigit(value) })
            }
            keypad.addView(row)
        }
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        bottom.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_fingerprint)
            background = getDrawable(R.drawable.bg_lock_key)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { askBiometric() }
            contentDescription = "Fingerprint"
        }, LinearLayout.LayoutParams(dp(72), dp(72)).apply {
            rightMargin = dp(26)
        })
        bottom.addView(roundKey("0") { appendDigit("0") })
        bottom.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_delete)
            background = getDrawable(R.drawable.bg_lock_key)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { deleteDigit() }
            contentDescription = "Delete"
        }, LinearLayout.LayoutParams(dp(72), dp(72)).apply {
            leftMargin = dp(26)
        })
        keypad.addView(bottom)
        root.addView(keypad)

        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, windowInsets ->
            view.setPadding(
                dp(24) + windowInsets.systemWindowInsetLeft,
                dp(34) + windowInsets.systemWindowInsetTop,
                dp(24) + windowInsets.systemWindowInsetRight,
                dp(18) + windowInsets.systemWindowInsetBottom
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(root)
        askBiometric()
    }

    private fun roundKey(value: String, action: () -> Unit): Button =
        Button(this).apply {
            text = value
            textSize = 22f
            isAllCaps = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(getColor(R.color.white))
            background = getDrawable(R.drawable.bg_lock_key)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                leftMargin = dp(12)
                rightMargin = dp(12)
                topMargin = dp(7)
                bottomMargin = dp(7)
            }
        }

    private fun appendDigit(digit: String) {
        if (enteredPin.length < 8) enteredPin.append(digit)
        errorMessage.text = ""
        refreshDots()
        unlockHandler.removeCallbacks(unlockAfterPause)
        unlockHandler.postDelayed(unlockAfterPause, 500)
    }

    private fun deleteDigit() {
        if (enteredPin.isNotEmpty()) enteredPin.deleteCharAt(enteredPin.lastIndex)
        errorMessage.text = ""
        refreshDots()
        unlockHandler.removeCallbacks(unlockAfterPause)
    }

    private fun refreshDots() {
        for (i in 0 until pinDots.childCount) {
            val filled = i < enteredPin.length.coerceAtMost(4)
            pinDots.getChildAt(i).background = getDrawable(
                if (filled) R.drawable.bg_pin_dot_filled else R.drawable.bg_pin_dot_empty
            )
        }
    }

    private fun unlock() {
        if (enteredPin.length in 4..8 && Prefs.checkPin(this, enteredPin.toString())) {
            finish()
            return
        }
        errorMessage.text = "Incorrect PIN"
        enteredPin.clear()
        refreshDots()
        val shake = TranslateAnimation(-dp(10).toFloat(), dp(10).toFloat(), 0f, 0f).apply {
            duration = 55
            repeatCount = 5
            repeatMode = Animation.REVERSE
        }
        pinDots.startAnimation(shake)
    }

    private fun lockedApp(): Pair<String, Drawable> {
        val pkg = intent.getStringExtra("pkg")
        if (pkg == null) return "App locked" to getDrawable(R.drawable.ic_app_lock)!!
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
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    finish()
                }
            }
        )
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
