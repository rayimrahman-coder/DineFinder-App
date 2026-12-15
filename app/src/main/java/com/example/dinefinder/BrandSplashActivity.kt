package com.example.dinefinder

import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class BrandSplashActivity : ComponentActivity() {
    private lateinit var splash: BrandSplashView
    private var elapsed = 0L
    private var originMs: Long? = null
    private val handler = Handler(Looper.getMainLooper())
    private val finishIntro = Runnable { openApp() }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_DineFinder)
        super.onCreate(savedInstanceState)
        elapsed = savedInstanceState?.getLong(POSITION) ?: 0L
        val lightBars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        splash = BrandSplashView(this)
        setContentView(splash)
    }

    override fun onResume() {
        super.onResume()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val origin = SystemClock.uptimeMillis() - elapsed
        originMs = origin
        if (!ValueAnimator.areAnimatorsEnabled() || elapsed >= DURATION_MS) {
            openApp()
            return
        }
        splash.play(origin)
        handler.postAtTime(finishIntro, origin + DURATION_MS)
    }

    private fun position() = originMs?.let { SystemClock.uptimeMillis() - it } ?: elapsed

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong(POSITION, position())
        super.onSaveInstanceState(outState)
    }

    override fun onPause() {
        elapsed = position()
        originMs = null
        handler.removeCallbacks(finishIntro)
        splash.pause()
        super.onPause()
    }

    private fun openApp() {
        if (originMs == null || isFinishing || isDestroyed) return
        elapsed = position()
        originMs = null
        handler.removeCallbacks(finishIntro)
        val transition = if (ValueAnimator.areAnimatorsEnabled()) {
            ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out).toBundle()
        } else null
        startActivity(Intent(this, MainActivity::class.java), transition)
        finish()
    }

    companion object {
        internal const val DURATION_MS = 1800L
        private const val POSITION = "splash_elapsed"
    }
}
