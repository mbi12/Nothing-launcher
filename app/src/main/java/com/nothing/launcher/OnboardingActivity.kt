package com.nothing.launcher

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.ui.LauncherApplication
import com.nothing.launcher.ui.ThemeManager
import com.nothing.launcher.util.DefaultLauncherHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OnboardingActivity : AppCompatActivity() {
    private lateinit var app: LauncherApplication
    private var settings = LauncherSettings()
    private var rendered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as LauncherApplication
        lifecycleScope.launch {
            settings = app.settingsStore.settings.first()
            if (settings.onboardingComplete && DefaultLauncherHelper.isDefault(this@OnboardingActivity)) {
                openLauncher()
            } else {
                render()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (rendered && DefaultLauncherHelper.isDefault(this)) {
            lifecycleScope.launch {
                if (app.settingsStore.update { it.copy(onboardingComplete = true) }) openLauncher()
                else android.widget.Toast.makeText(this@OnboardingActivity, "Setup could not be saved", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun render() {
        if (rendered) return
        rendered = true
        val dark = settings.darkTheme
        val foreground = if (dark) Color.WHITE else Color.BLACK
        val secondary = if (dark) Color.rgb(158, 158, 158) else Color.rgb(80, 80, 80)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32), dp(48), dp(32), dp(32))
            setBackgroundColor(if (dark) Color.BLACK else Color.WHITE)
        }
        val typeface = ThemeManager.typeface(this, settings)
        layout.addView(TextView(this).apply {
            text = getString(R.string.onboarding_title); textSize = 32f; setTextColor(foreground)
            this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER; letterSpacing = 0.12f
            setPadding(0, dp(32), 0, dp(32))
        })
        layout.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(4)).apply {
                bottomMargin = dp(24)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(ThemeManager.accent(settings))
            }
        })
        layout.addView(TextView(this).apply {
            text = getString(R.string.onboarding_body); textSize = 15f; setTextColor(secondary)
            this.typeface = typeface; gravity = Gravity.CENTER; setLineSpacing(dp(8).toFloat(), 1f)
            setPadding(0, 0, 0, dp(28))
        })
        layout.addView(Button(this).apply {
            text = getString(R.string.onboarding_set_default); setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(ThemeManager.accent(settings))
            }
            this.typeface = typeface; minHeight = dp(52)
            setOnClickListener { DefaultLauncherHelper.request(this@OnboardingActivity) }
        })
        layout.addView(Button(this).apply {
            text = getString(R.string.onboarding_continue); setTextColor(foreground)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dp(1), secondary)
            }
            this.typeface = typeface; minHeight = dp(52)
            setOnClickListener {
                lifecycleScope.launch {
                    if (app.settingsStore.update { it.copy(onboardingComplete = true) }) openLauncher()
                    else android.widget.Toast.makeText(this@OnboardingActivity, "Setup could not be saved", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        })
        layout.addView(TextView(this).apply {
            text = getString(R.string.onboarding_note); textSize = 11f; setTextColor(secondary)
            this.typeface = typeface; gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0)
        })
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(if (dark) Color.BLACK else Color.WHITE)
        }
        scroll.addView(layout, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ))
        setContentView(scroll)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun openLauncher() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
