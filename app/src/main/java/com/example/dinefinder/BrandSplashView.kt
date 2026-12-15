package com.example.dinefinder

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import androidx.core.graphics.withSave
import kotlin.math.roundToInt

/** The launch icon lifts into place as the street and lettering appear. */
internal class BrandSplashView(context: Context) : View(context) {
    private val paper = context.getColor(R.color.brand_splash_background)
    private val logo = requireNotNull(context.getDrawable(R.drawable.dinefinder_logo))
    private val branch = requireNotNull(context.getDrawable(R.drawable.splash_branch))
    private val street = requireNotNull(context.getDrawable(R.drawable.home_restaurant_building)).apply {
        // Map the pencil drawing onto the same green ink and cream paper as the wordmark.
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 1.25f, 0f, 0f, -40f,
            0f, 0.92f, 0f, 0f, 31f,
            0f, 0.98f, 0f, 0f, 5f,
            0f, 0f, 0f, 1f, 0f
        )))
    }
    private val fade = Paint()
    private val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = 48f
    }
    private val subheading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        letterSpacing = 0.04f
        textSize = 16f
        textAlign = Paint.Align.CENTER
        color = 0xff496957.toInt()
    }
    private val tagline = context.getString(R.string.splash_tagline)
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val titleLeft = -heading.measureText("DineFinder") / 2
    private val titleJoin = titleLeft + heading.measureText("Dine")
    private var start: Long? = null
    private var frameTime = 0L

    init { setBackgroundColor(paper) }

    fun pause() { start = null }

    fun play(origin: Long) {
        start = origin
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val streetHeight = (w.toFloat() * street.intrinsicHeight / street.intrinsicWidth).roundToInt()
        // Keep the shopfront in frame on wide windows, where the pavement would fill the view.
        val bottom = maxOf(h, (h * .83f + streetHeight * .119f).roundToInt())
        street.setBounds(0, bottom - streetHeight, w, bottom)
        fade.shader = LinearGradient(0f, h * .65f, 0f, h * .97f,
            paper, paper and 0x00ffffff, Shader.TileMode.CLAMP)
        val size = minOf(w * .39f, h * .23f).roundToInt()
        branch.setBounds(0, 0, size, size)
    }

    override fun onDraw(canvas: Canvas) {
        start?.let { origin ->
            frameTime = SystemClock.uptimeMillis() - origin
            if (frameTime < REVEAL_MS) postInvalidateOnAnimation()
        }
        drawFrame(canvas, frameTime)
    }

    internal fun drawFrame(canvas: Canvas, ms: Long) {
        val w = width.toFloat()
        val h = height.toFloat()
        val unit = minOf(w / 390f, h / 660f, resources.displayMetrics.density * 1.35f)
        val lift = reveal(ms, 0, 610)
        val scenery = reveal(ms, 90, 950)
        street.alpha = (scenery * 225).toInt()
        street.draw(canvas)
        canvas.drawRect(0f, 0f, w, h, fade)
        branch.alpha = (scenery * 255).toInt()
        canvas.withSave {
            translate(0f, (scenery - 1) * branch.bounds.height() * .32f)
            branch.draw(this)
            translate(w, 0f)
            scale(-.72f, .72f)
            branch.draw(this)
        }

        val centre = h * .5f
        val pinY = centre - (minOf(h * .13f, 106f * unit) * lift)
        val radius = 64f * resources.displayMetrics.density
        val half = (radius + (82f * unit - radius) * lift).roundToInt()
        canvas.withSave {
            translate(w * .5f, pinY)
            scale(unit, unit)
            drawAccents(this, reveal(ms, 250, 880))
            val title = reveal(ms, 270, 820)
            val baseline = 151f + (1 - title) * 18f
            heading.color = 0xff103f32.toInt()
            heading.alpha = (title * 255).toInt()
            drawText("Dine", titleLeft, baseline, heading)
            heading.color = 0xff278548.toInt()
            heading.alpha = (title * 255).toInt()
            drawText("Finder", titleJoin, baseline, heading)
            val subtitle = reveal(ms, 475, REVEAL_MS)
            subheading.alpha = (255 * subtitle).toInt()
            drawText(tagline, 0f, 189f + 10 * (1 - subtitle), subheading)
        }
        canvas.withSave {
            translate(w * .5f, pinY)
            logo.setBounds(-half, -half, half, half)
            logo.draw(this)
        }
    }

    private fun drawAccents(canvas: Canvas, progress: Float) {
        mark.color = 0xff549965.toInt()
        mark.strokeWidth = 2f
        mark.alpha = (progress * 140).toInt()
        val r = 44f * progress
        canvas.drawOval(-r, 72f - 7 * progress, r, 72f + 7 * progress, mark)
        mark.alpha = (progress * 68).toInt()
        canvas.drawOval(-r * 1.43f, 72f - 12 * progress, r * 1.43f, 72f + 12 * progress, mark)
        mark.color = 0xffdc8c32.toInt()
        mark.alpha = (progress * 255).toInt()
        mark.strokeWidth = 3.5f
        canvas.withSave {
            repeat(2) {
                drawLine(71f, -28f, 71f + 13 * progress, -28f - 9 * progress, mark)
                drawLine(77f, -12f, 77f + 19 * progress, -12f - 2 * progress, mark)
                drawLine(74f, 4f, 74f + 11 * progress, 4f + 5 * progress, mark)
                scale(-1f, 1f)
            }
        }
    }

    private fun reveal(ms: Long, from: Long, until: Long): Float {
        val t = ((ms - from).toFloat() / (until - from)).coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t) * (1f - t)
    }

    private companion object { const val REVEAL_MS = 1100L }
}
