package com.glass.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/** Bar status bergaya iPhone: jam di kiri; sinyal, Wi-Fi, baterai di kanan. */
class StatusBarView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private var clock = ""
    private var wifiLevel = -1
    private var cellBars = 4
    private var pct = 100
    private var charging = false

    private val white = Color.WHITE
    private val dim = 0x59FFFFFF
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = bold }
    private val pctTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = bold }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val r = RectF()

    init {
        setBackgroundColor(Color.BLACK)
    }

    fun setClock(t: String) {
        clock = t
        invalidate()
    }

    fun setNet(wifi: Int, bars: Int) {
        wifiLevel = wifi
        cellBars = bars
        invalidate()
    }

    fun setBattery(p: Int, chg: Boolean) {
        pct = p.coerceIn(0, 100)
        charging = chg
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat()
        val h = height.toFloat()
        val cy = h / 2f

        // Jam
        txt.textSize = minOf(15f * d, h * 0.56f)
        val fm = txt.fontMetrics
        c.drawText(clock, 24f * d, cy - (fm.ascent + fm.descent) / 2f, txt)

        var x = w - 20f * d

        // Baterai
        val bw = 25f * d
        val bh = 12f * d
        x -= 2.2f * d
        fill.color = dim
        r.set(x, cy - 2.2f * d, x + 1.6f * d, cy + 2.2f * d)
        c.drawRoundRect(r, d, d, fill)
        x -= bw
        line.strokeWidth = 1.1f * d
        line.color = dim
        r.set(x, cy - bh / 2f, x + bw, cy + bh / 2f)
        c.drawRoundRect(r, 4f * d, 4f * d, line)
        val inner = 1.8f * d
        val fw = (bw - 2f * inner) * pct / 100f
        fill.color = when {
            charging -> 0xFF30D158.toInt()
            pct <= 20 -> 0xFFFF453A.toInt()
            else -> white
        }
        r.set(x + inner, cy - bh / 2f + inner, x + inner + fw, cy + bh / 2f - inner)
        c.drawRoundRect(r, 2.6f * d, 2.6f * d, fill)
        pctTxt.textSize = 8.5f * d
        pctTxt.color = if (pct >= 50) Color.BLACK else Color.WHITE
        val pf = pctTxt.fontMetrics
        c.drawText(pct.toString(), x + bw / 2f, cy - (pf.ascent + pf.descent) / 2f, pctTxt)
        x -= 7f * d

        // Wi-Fi
        if (wifiLevel >= 0) {
            val ww = 16f * d
            val cx = x - ww / 2f
            val by = cy + 5.5f * d
            line.strokeWidth = 2.1f * d
            val radii = floatArrayOf(3.8f * d, 7.6f * d, 11.3f * d)
            for (i in 0..2) {
                line.color = if (wifiLevel > i) white else dim
                r.set(cx - radii[i], by - radii[i], cx + radii[i], by + radii[i])
                c.drawArc(r, 225f, 90f, false, line)
            }
            fill.color = white
            c.drawCircle(cx, by - 0.2f * d, 1.7f * d, fill)
            x -= ww + 7f * d
        }

        // Sinyal seluler
        val barW = 3.2f * d
        val gap = 1.6f * d
        x -= 4f * barW + 3f * gap
        val hs = floatArrayOf(4.5f * d, 7f * d, 9.5f * d, 12f * d)
        val bottom = cy + 6f * d
        for (i in 0..3) {
            fill.color = if (i < cellBars) white else dim
            val left = x + i * (barW + gap)
            r.set(left, bottom - hs[i], left + barW, bottom)
            c.drawRoundRect(r, d, d, fill)
        }
    }
}
