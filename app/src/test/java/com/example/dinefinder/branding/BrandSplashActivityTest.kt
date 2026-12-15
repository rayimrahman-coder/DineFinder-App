package com.example.dinefinder.branding

import android.animation.ValueAnimator
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup
import com.example.dinefinder.BrandSplashActivity
import com.example.dinefinder.BrandSplashView
import com.example.dinefinder.MainActivity
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config


@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BrandSplashActivityTest {
    private val duration = BrandSplashActivity.DURATION_MS
    private fun advance(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }
    // Creating and showing a window advances Robolectric’s clock by several frames.
    private fun advanceTo(time: Long) = advance(time - SystemClock.uptimeMillis())

    private fun launch() = Robolectric.buildActivity(BrandSplashActivity::class.java).setup()
    private fun checkHandoff(activity: BrandSplashActivity) {
        assertEquals(MainActivity::class.java.name, shadowOf(activity).nextStartedActivity?.component?.className)
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test fun launcherShowsArtworkThenOpensMainOnce() {
        val context = RuntimeEnvironment.getApplication()
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        assertEquals(BrandSplashActivity::class.java.name, intent?.component?.className)
        val deadline = SystemClock.uptimeMillis() + duration
        val controller = launch()
        val activity = controller.get()
        assertTrue(activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) is BrandSplashView)
        advanceTo(deadline - 1)
        assertNull(shadowOf(activity).nextStartedActivity)
        advance(1)
        checkHandoff(activity)
        controller.pause().stop().destroy()
    }

    @Test fun repeatedTapsDoNotSkipOrRestartTheIntro() {
        val start = SystemClock.uptimeMillis()
        val controller = launch()
        val activity = controller.get()
        val splash = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        assertFalse(splash.isClickable)
        for (ms in listOf(300L, 900L, duration - 1)) {
            advanceTo(start + ms)
            assertFalse(splash.performClick())
            assertNull(shadowOf(activity).nextStartedActivity)
        }
        advance(1)
        checkHandoff(activity)
        controller.pause().stop().destroy()
    }

    @Test fun noNavigationInBackgroundAndOnlyRemainingTimeOnResume() {
        val start = SystemClock.uptimeMillis()
        val controller = launch()
        advanceTo(start + 600)
        controller.pause().stop()
        advance(20000)
        assertNull(shadowOf(controller.get()).nextStartedActivity)
        controller.restart().start().resume()
        advance(duration - 601)
        assertNull(shadowOf(controller.get()).nextStartedActivity)
        advance(1)
        checkHandoff(controller.get())
        controller.pause().stop().destroy()
    }

    @Test fun recreationPreservesElapsedTime() {
        val start = SystemClock.uptimeMillis()
        val original = launch()
        val saved = Bundle()
        advanceTo(start + 700)
        original.pause().saveInstanceState(saved).stop().destroy()
        val deadline = SystemClock.uptimeMillis() + duration - 700
        val restored = Robolectric.buildActivity(BrandSplashActivity::class.java)
            .create(saved).start().resume().visible()
        advanceTo(deadline - 1)
        assertNull(shadowOf(restored.get()).nextStartedActivity)
        advance(1)
        checkHandoff(restored.get())
        assertNull(shadowOf(original.get()).nextStartedActivity)
        restored.pause().stop().destroy()
    }

    @Test fun disablingAnimationsBypassesSplash() {
        val setScale = ValueAnimator::class.java.getDeclaredMethod("setDurationScale", Float::class.javaPrimitiveType)
        setScale.isAccessible = true
        setScale.invoke(null, 0f)
        try {
            val controller = launch()
            checkHandoff(controller.get())
            controller.pause().stop().destroy()
        } finally {
            setScale.invoke(null, 1f)
        }
    }
}
