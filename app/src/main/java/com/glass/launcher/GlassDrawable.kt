package com.glass.launcher

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.drawable.Drawable

/**
 * Panel "kaca": isi tembus pandang, kilau di bagian atas, dan garis tepi terang.
 * Jika rgb = true, garis tepi berwarna pelangi dan berputar lewat setHue().
 */
class GlassDrawable(
    private val radius: Float,
    private val colorTop: Int,
    private val colorBottom: Int,
    private val rgb: Boolean = false
) : Drawable() {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private var hue = 0f

    fun setHue(h: Float) {
        hue = h
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()

        val sw = (radius * 0.07f).coerceIn(1.5f, 4f)
        rim.strokeWidth = sw
        rect.set(l + sw / 2f, t + sw / 2f, r - sw / 2f, bt - sw / 2f)

        fill.shader = LinearGradient(0f, t, 0f, bt, colorTop, colorBottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, fill)

        shine.shader = LinearGradient(
            0f, t, 0f, t + (bt - t) * 0.5f,
            0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, radius, radius, shine)

        rim.shader = if (rgb) {
            val colors = IntArray(7) { i ->
                Color.HSVToColor(0xE6, floatArrayOf((hue + i * 60f) % 360f, 0.85f, 1f))
            }
            SweepGradient(rect.centerX(), rect.centerY(), colors, null)
        } else {
            LinearGradient(
                l, t, r, bt,
                intArrayOf(0xCCFFFFFF.toInt(), 0x14FFFFFF, 0x66FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, rim)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
