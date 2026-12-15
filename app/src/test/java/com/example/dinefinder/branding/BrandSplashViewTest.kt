package com.example.dinefinder.branding

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.example.dinefinder.BrandSplashView
import com.example.dinefinder.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BrandSplashViewTest {
    @Test fun revealFitsPortraitAndLandscapeAndKeepsTheTitleCentred() {
        val context = RuntimeEnvironment.getApplication()
        val view = BrandSplashView(context)
        for ((w, h) in listOf(390 to 844, 844 to 390, 320 to 480)) {
            view.layout(0, 0, w, h)
            val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frame)
            view.background.setBounds(0, 0, w, h)
            view.background.draw(canvas)
            view.drawFrame(canvas, 1200)
            assertEquals(context.getColor(R.color.brand_splash_background), frame.getPixel(w / 2, 0))

            // Both halves of the green wordmark should have clear margins.
            val ink = (0 until w).filter { x ->
                (h / 2 until h * 63 / 100).any { y ->
                    val pixel = frame.getPixel(x, y)
                    Color.red(pixel) < 85 && Color.green(pixel) > Color.red(pixel)
                }
            }
            assertTrue(ink.isNotEmpty())
            assertTrue(ink.first() > w / 12 && ink.last() < w * 11 / 12)
            assertTrue(ink.first() < w / 2 && ink.last() > w / 2)
            assertEquals(w / 2f, (ink.first() + ink.last()) / 2f, w * .03f)
        }
    }
}
