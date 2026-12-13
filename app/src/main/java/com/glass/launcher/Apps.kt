package com.glass.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable

class AppItem(val pkg: String, val name: String, val icon: Drawable, val intent: Intent)

object Apps {
    fun load(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val size = ctx.dpi(68)
        return pm.queryIntentActivities(query, 0).map { ri ->
            val pkg = ri.activityInfo.packageName
            val label = ri.loadLabel(pm).toString()
            val originalIcon = ri.loadIcon(pm)
            val styled = if (Prefs.get(ctx, "icon_style", true)) {
                IconStyler.style(ctx, pkg, label, originalIcon, size)
            } else {
                Pair(label, originalIcon)
            }
            val launch = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(pkg, ri.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            AppItem(pkg, styled.first, styled.second, launch)
        }.sortedBy { it.name.lowercase() }
    }
}

/**
 * Mengubah nama + ikon aplikasi menjadi gaya iOS.
 * Aplikasi yang dikenali (Play Store, Chrome, dll) dapat nama dan ikon baru.
 * Aplikasi lain: ikon aslinya dipotong ke bentuk squircle + garis tepi kaca.
 * Semua ikon digambar sendiri (bukan aset Apple).
 */
object IconStyler {
    private class Skin(
        val keys: List<String>,
        val name: String,
        val glyph: String,
        val c1: Int,
        val c2: Int
    )

    private val skins = listOf(
        Skin(listOf("vending"), "App Store", "A", 0xFF29B6FF.toInt(), 0xFF0A62F0.toInt()),
        Skin(listOf("chrome", "browser", "firefox", "brave", "opera", "vivaldi", "duckduckgo"),
            "Safari", "\uD83E\uDDED", 0xFF4FC3F7.toInt(), 0xFF1565C0.toInt()),
        Skin(listOf("dialer"), "Phone", "\uD83D\uDCDE", 0xFF67E27A.toInt(), 0xFF1EB941.toInt()),
        Skin(listOf("messaging", "mms", "messages"), "Messages", "\uD83D\uDCAC", 0xFF67E27A.toInt(), 0xFF1EB941.toInt()),
        Skin(listOf("camera"), "Camera", "\uD83D\uDCF7", 0xFF8E8E93.toInt(), 0xFF48484A.toInt()),
        Skin(listOf("gallery", "photos"), "Photos", "\uD83C\uDF38", 0xFFFFFFFF.toInt(), 0xFFE5E5EA.toInt()),
        Skin(listOf(".settings"), "Settings", "\u2699\uFE0F", 0xFFA1A1A6.toInt(), 0xFF636366.toInt()),
        Skin(listOf("deskclock", "clock"), "Clock", "\uD83D\uDD52", 0xFF3A3A3C.toInt(), 0xFF000000.toInt()),
        Skin(listOf("calculator"), "Calculator", "\uD83E\uDDEE", 0xFFFFB340.toInt(), 0xFFFF7A00.toInt()),
        Skin(listOf("contacts"), "Contacts", "\uD83D\uDC64", 0xFFB0B0B5.toInt(), 0xFF8E8E93.toInt()),
        Skin(listOf("maps"), "Maps", "\uD83D\uDDFA\uFE0F", 0xFF7BE495.toInt(), 0xFF2E86DE.toInt()),
        Skin(listOf("com.google.android.gm", "email"), "Mail", "\u2709\uFE0F", 0xFF4FC3F7.toInt(), 0xFF1E88E5.toInt()),
        Skin(listOf("documentsui", "filemanager", "files"), "Files", "\uD83D\uDCC1", 0xFF4FC3F7.toInt(), 0xFF1E88E5.toInt()),
        Skin(listOf("notes", "keep"), "Notes", "\uD83D\uDCDD", 0xFFFFE066.toInt(), 0xFFFFC107.toInt())
    )

    fun style(ctx: Context, pkg: String, label: String, icon: Drawable, size: Int): Pair<String, Drawable> {
        val p = pkg.lowercase()
        val skin = skins.firstOrNull { s ->
            s.keys.any { k -> if (k.startsWith(".")) p.endsWith(k) else p.contains(k) }
        }
        val bmp = if (skin != null) drawSkin(skin, size) else clip(icon, size)
        return Pair(skin?.name ?: label, BitmapDrawable(ctx.resources, bmp))
    }

    private fun drawSkin(s: Skin, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val f = size.toFloat()
        val r = f * 0.2237f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, f, s.c1, s.c2, Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, f, f, r, r, p)
        p.shader = null
        if (s.glyph == "A") {
            p.color = Color.WHITE
            p.style = Paint.Style.STROKE
            p.strokeWidth = f * 0.075f
            p.strokeCap = Paint.Cap.ROUND
            c.drawLine(f * 0.5f, f * 0.24f, f * 0.30f, f * 0.74f, p)
            c.drawLine(f * 0.5f, f * 0.24f, f * 0.70f, f * 0.74f, p)
            c.drawLine(f * 0.36f, f * 0.58f, f * 0.64f, f * 0.58f, p)
        } else {
            p.style = Paint.Style.FILL
            p.textSize = f * 0.5f
            p.textAlign = Paint.Align.CENTER
            val fm = p.fontMetrics
            c.drawText(s.glyph, f / 2f, f / 2f - (fm.ascent + fm.descent) / 2f, p)
        }
        rim(c, f, r)
        return bmp
    }

    private fun clip(d: Drawable, size: Int): Bitmap {
        val src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(src)
        sc.drawColor(0xFFF2F2F7.toInt())
        if (d is AdaptiveIconDrawable) {
            val o = (size * 0.25f).toInt()
            d.background?.let { it.setBounds(-o, -o, size + o, size + o); it.draw(sc) }
            d.foreground?.let { it.setBounds(-o, -o, size + o, size + o); it.draw(sc) }
        } else {
            val i = (size * 0.1f).toInt()
            d.setBounds(i, i, size - i, size - i)
            d.draw(sc)
        }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val f = size.toFloat()
        val r = f * 0.2237f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val oc = Canvas(out)
        oc.drawRoundRect(0f, 0f, f, f, r, r, p)
        rim(oc, f, r)
        return out
    }

    private fun rim(c: Canvas, f: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = f * 0.02f
        p.shader = LinearGradient(0f, 0f, 0f, f, 0x99FFFFFF.toInt(), 0x10FFFFFF, Shader.TileMode.CLAMP)
        val o = p.strokeWidth / 2f
        c.drawRoundRect(o, o, f - o, f - o, r, r, p)
    }
}
