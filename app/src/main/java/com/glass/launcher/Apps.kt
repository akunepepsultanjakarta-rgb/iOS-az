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
    private enum class Kind {
        PLAY, CHROME, GOOGLE, MAPS, GMAIL, YOUTUBE, PHOTOS, PHONE, MESSAGES,
        CAMERA, SETTINGS, CLOCK, CALCULATOR, CONTACTS, FILES, NOTES, CALENDAR, DRIVE
    }

    private data class Skin(
        val keys: List<String>,
        val kind: Kind,
        val top: Int,
        val bottom: Int = top
    )

    private val skins = listOf(
        Skin(listOf("com.android.vending", "vending"), Kind.PLAY, Color.WHITE),
        Skin(listOf("com.android.chrome", "chrome"), Kind.CHROME, Color.WHITE),
        Skin(listOf("com.google.android.googlequicksearchbox", "googlequicksearchbox"), Kind.GOOGLE, Color.WHITE),
        Skin(listOf("com.google.android.apps.maps", "com.google.android.maps"), Kind.MAPS, 0xFFF7F8FA.toInt()),
        Skin(listOf("com.google.android.gm"), Kind.GMAIL, Color.WHITE),
        Skin(listOf("com.google.android.youtube"), Kind.YOUTUBE, Color.WHITE),
        Skin(listOf("com.google.android.apps.photos", "photos"), Kind.PHOTOS, Color.WHITE),
        Skin(listOf("com.google.android.dialer", "dialer"), Kind.PHONE, 0xFF43D66F.toInt(), 0xFF11A94B.toInt()),
        Skin(listOf("com.google.android.apps.messaging", "messaging"), Kind.MESSAGES, 0xFF47D86F.toInt(), 0xFF11A94B.toInt()),
        Skin(listOf("com.android.camera", "com.coloros.camera", "camera"), Kind.CAMERA, 0xFF777A82.toInt(), 0xFF292B32.toInt()),
        Skin(listOf("com.android.settings", ".settings"), Kind.SETTINGS, 0xFFB7BBC3.toInt(), 0xFF777D89.toInt()),
        Skin(listOf("com.google.android.deskclock", "deskclock"), Kind.CLOCK, Color.WHITE),
        Skin(listOf("com.google.android.calculator", "calculator"), Kind.CALCULATOR, 0xFF35363A.toInt(), 0xFF111214.toInt()),
        Skin(listOf("com.google.android.contacts", "contacts"), Kind.CONTACTS, 0xFFF4F5F7.toInt()),
        Skin(listOf("com.google.android.documentsui", "documentsui"), Kind.FILES, 0xFF64B5F6.toInt(), 0xFF1976D2.toInt()),
        Skin(listOf("com.google.android.keep", "keep"), Kind.NOTES, 0xFFFFE58A.toInt(), 0xFFFFC83D.toInt()),
        Skin(listOf("com.google.android.calendar", "calendar"), Kind.CALENDAR, Color.WHITE),
        Skin(listOf("com.google.android.apps.docs", "drive"), Kind.DRIVE, Color.WHITE)
    )

    fun style(ctx: Context, pkg: String, label: String, icon: Drawable, size: Int): Pair<String, Drawable> {
        val p = pkg.lowercase()
        val skin = skins.firstOrNull { s -> s.keys.any { p == it || p.contains(it) } }
        val bitmap = if (skin == null) clip(icon, size) else drawSkin(skin, size)
        // Keep the real Android app name so Chrome does not become Safari and Play Store does not become App Store.
        return Pair(label, BitmapDrawable(ctx.resources, bitmap))
    }

    private fun drawSkin(s: Skin, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val f = size.toFloat()
        val radius = f * 0.224f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, f, f, s.top, s.bottom, Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, f, f, radius, radius, p)
        p.shader = null
        when (s.kind) {
            Kind.PLAY -> drawPlay(c, f)
            Kind.CHROME -> drawChrome(c, f)
            Kind.GOOGLE -> drawGoogle(c, f)
            Kind.MAPS -> drawMaps(c, f)
            Kind.GMAIL -> drawGmail(c, f)
            Kind.YOUTUBE -> drawYoutube(c, f)
            Kind.PHOTOS -> drawPhotos(c, f)
            Kind.PHONE -> drawPhone(c, f)
            Kind.MESSAGES -> drawMessages(c, f)
            Kind.CAMERA -> drawCamera(c, f)
            Kind.SETTINGS -> drawSettings(c, f)
            Kind.CLOCK -> drawClock(c, f)
            Kind.CALCULATOR -> drawCalculator(c, f)
            Kind.CONTACTS -> drawContacts(c, f)
            Kind.FILES -> drawFiles(c, f)
            Kind.NOTES -> drawNotes(c, f)
            Kind.CALENDAR -> drawCalendar(c, f)
            Kind.DRIVE -> drawDrive(c, f)
        }
        rim(c, f, radius)
        return bitmap
    }

    private fun fill(color: Int, style: Paint.Style = Paint.Style.FILL) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.style = style }

    private fun drawPlay(c: Canvas, f: Float) {
        val p = fill(0xFF34A853.toInt())
        val path = android.graphics.Path().apply {
            moveTo(f * 0.27f, f * 0.20f); lineTo(f * 0.79f, f * 0.50f)
            lineTo(f * 0.27f, f * 0.80f); close()
        }
        c.drawPath(path, p)
        p.color = 0xFF4285F4.toInt()
        val left = android.graphics.Path().apply {
            moveTo(f * 0.27f, f * 0.20f); lineTo(f * 0.51f, f * 0.43f)
            lineTo(f * 0.39f, f * 0.50f); lineTo(f * 0.27f, f * 0.80f); close()
        }
        c.drawPath(left, p)
        p.color = 0xFFFBBC04.toInt()
        val lower = android.graphics.Path().apply {
            moveTo(f * 0.39f, f * 0.50f); lineTo(f * 0.51f, f * 0.57f)
            lineTo(f * 0.27f, f * 0.80f); close()
        }
        c.drawPath(lower, p)
        p.color = 0xFFEA4335.toInt()
        val right = android.graphics.Path().apply {
            moveTo(f * 0.51f, f * 0.43f); lineTo(f * 0.79f, f * 0.50f)
            lineTo(f * 0.51f, f * 0.57f); lineTo(f * 0.39f, f * 0.50f); close()
        }
        c.drawPath(right, p)
    }

    private fun drawChrome(c: Canvas, f: Float) {
        val cx = f / 2f
        val cy = f / 2f
        val rect = android.graphics.RectF(f * 0.18f, f * 0.18f, f * 0.82f, f * 0.82f)
        val p = fill(Color.RED, Paint.Style.STROKE)
        p.strokeWidth = f * 0.19f
        p.strokeCap = Paint.Cap.BUTT
        p.color = 0xFFEA4335.toInt(); c.drawArc(rect, -90f, 120f, false, p)
        p.color = 0xFFFBBC05.toInt(); c.drawArc(rect, 30f, 120f, false, p)
        p.color = 0xFF34A853.toInt(); c.drawArc(rect, 150f, 120f, false, p)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE; c.drawCircle(cx, cy, f * 0.205f, p)
        p.color = 0xFF4285F4.toInt(); c.drawCircle(cx, cy, f * 0.155f, p)
    }

    private fun drawGoogle(c: Canvas, f: Float) {
        val rect = android.graphics.RectF(f * 0.24f, f * 0.24f, f * 0.76f, f * 0.76f)
        val p = fill(Color.RED, Paint.Style.STROKE)
        p.strokeWidth = f * 0.105f
        p.strokeCap = Paint.Cap.BUTT
        p.color = 0xFFEA4335.toInt(); c.drawArc(rect, -45f, 75f, false, p)
        p.color = 0xFF4285F4.toInt(); c.drawArc(rect, 30f, 90f, false, p)
        p.color = 0xFF34A853.toInt(); c.drawArc(rect, 120f, 95f, false, p)
        p.color = 0xFFFBBC05.toInt(); c.drawArc(rect, 215f, 100f, false, p)
        p.style = Paint.Style.FILL
        p.color = 0xFF4285F4.toInt()
        c.drawRect(f * 0.51f, f * 0.455f, f * 0.78f, f * 0.56f, p)
    }

    private fun drawMaps(c: Canvas, f: Float) {
        val p = fill(0xFFE8F2E5.toInt())
        c.drawRect(f * 0.08f, f * 0.08f, f * 0.92f, f * 0.92f, p)
        p.color = 0xFFB9DDF1.toInt()
        val water = android.graphics.Path().apply {
            moveTo(f * 0.62f, f * 0.08f); lineTo(f * 0.92f, f * 0.08f)
            lineTo(f * 0.92f, f * 0.50f); lineTo(f * 0.75f, f * 0.43f)
            lineTo(f * 0.67f, f * 0.25f); close()
        }
        c.drawPath(water, p)
        p.color = 0xFFA7D49A.toInt()
        c.drawOval(f * 0.08f, f * 0.48f, f * 0.48f, f * 0.91f, p)
        p.color = 0xFFFFD76A.toInt()
        p.style = Paint.Style.STROKE; p.strokeWidth = f * 0.075f; p.strokeCap = Paint.Cap.ROUND
        val road = android.graphics.Path().apply {
            moveTo(f * 0.18f, f * 0.78f); cubicTo(f * 0.38f, f * 0.65f, f * 0.46f, f * 0.42f, f * 0.76f, f * 0.25f)
        }
        c.drawPath(road, p)
        p.color = Color.WHITE; p.strokeWidth = f * 0.035f
        c.drawPath(road, p)
        p.style = Paint.Style.FILL
        p.color = 0xFF4285F4.toInt()
        c.drawCircle(f * 0.52f, f * 0.49f, f * 0.15f, p)
        p.color = Color.WHITE
        c.drawCircle(f * 0.52f, f * 0.49f, f * 0.055f, p)
    }

    private fun drawGmail(c: Canvas, f: Float) {
        val p = fill(Color.WHITE)
        c.drawRoundRect(f * 0.17f, f * 0.28f, f * 0.83f, f * 0.72f, f * 0.08f, f * 0.08f, p)
        p.color = 0xFFEA4335.toInt(); p.style = Paint.Style.STROKE
        p.strokeWidth = f * 0.085f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        val path = android.graphics.Path().apply {
            moveTo(f * 0.20f, f * 0.69f); lineTo(f * 0.20f, f * 0.33f)
            lineTo(f * 0.50f, f * 0.55f); lineTo(f * 0.80f, f * 0.33f)
            lineTo(f * 0.80f, f * 0.69f)
        }
        c.drawPath(path, p)
    }

    private fun drawYoutube(c: Canvas, f: Float) {
        val p = fill(0xFFFF0033.toInt())
        c.drawRoundRect(f * 0.14f, f * 0.29f, f * 0.86f, f * 0.71f, f * 0.15f, f * 0.15f, p)
        p.color = Color.WHITE
        val play = android.graphics.Path().apply {
            moveTo(f * 0.44f, f * 0.39f); lineTo(f * 0.44f, f * 0.61f)
            lineTo(f * 0.64f, f * 0.50f); close()
        }
        c.drawPath(play, p)
    }

    private fun drawPhotos(c: Canvas, f: Float) {
        val cx = f * 0.5f; val cy = f * 0.5f
        val p = fill(0xFF4285F4.toInt())
        fun petal(color: Int, startX: Float, startY: Float, c1x: Float, c1y: Float, c2x: Float, c2y: Float, endX: Float, endY: Float) {
            val path = android.graphics.Path().apply {
                moveTo(cx, cy); lineTo(startX, startY)
                cubicTo(c1x, c1y, c2x, c2y, endX, endY)
                close()
            }
            p.color = color; c.drawPath(path, p)
        }
        petal(0xFFEA4335.toInt(), cx, f * 0.14f, f * 0.32f, f * 0.10f, f * 0.32f, f * 0.34f, f * 0.49f, cy)
        petal(0xFFFBBC05.toInt(), f * 0.86f, cy, f * 0.92f, f * 0.32f, f * 0.66f, f * 0.32f, cx, f * 0.49f)
        petal(0xFF34A853.toInt(), cx, f * 0.86f, f * 0.68f, f * 0.92f, f * 0.68f, f * 0.66f, f * 0.51f, cy)
        petal(0xFF4285F4.toInt(), f * 0.14f, cy, f * 0.08f, f * 0.68f, f * 0.34f, f * 0.68f, cx, f * 0.51f)
        p.color = Color.WHITE; c.drawCircle(cx, cy, f * 0.075f, p)
    }

    private fun drawPhone(c: Canvas, f: Float) {
        val p = fill(Color.WHITE, Paint.Style.STROKE)
        p.strokeWidth = f * 0.105f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        val path = android.graphics.Path().apply {
            moveTo(f * 0.33f, f * 0.25f)
            cubicTo(f * 0.26f, f * 0.29f, f * 0.31f, f * 0.47f, f * 0.45f, f * 0.60f)
            cubicTo(f * 0.58f, f * 0.73f, f * 0.73f, f * 0.77f, f * 0.77f, f * 0.68f)
            lineTo(f * 0.67f, f * 0.56f)
            lineTo(f * 0.57f, f * 0.61f)
            cubicTo(f * 0.48f, f * 0.56f, f * 0.43f, f * 0.51f, f * 0.39f, f * 0.42f)
            lineTo(f * 0.44f, f * 0.32f); close()
        }
        c.drawPath(path, p)
    }

    private fun drawMessages(c: Canvas, f: Float) {
        val p = fill(Color.WHITE)
        c.drawRoundRect(f * 0.17f, f * 0.25f, f * 0.83f, f * 0.70f, f * 0.20f, f * 0.20f, p)
        val tail = android.graphics.Path().apply {
            moveTo(f * 0.31f, f * 0.65f); lineTo(f * 0.27f, f * 0.81f)
            lineTo(f * 0.48f, f * 0.68f); close()
        }
        c.drawPath(tail, p)
        p.color = 0xFFBDEBC8.toInt()
        c.drawCircle(f * 0.37f, f * 0.47f, f * 0.025f, p)
        c.drawCircle(f * 0.50f, f * 0.47f, f * 0.025f, p)
        c.drawCircle(f * 0.63f, f * 0.47f, f * 0.025f, p)
    }

    private fun drawCamera(c: Canvas, f: Float) {
        val p = fill(0xFF25272D.toInt())
        c.drawRoundRect(f * 0.16f, f * 0.28f, f * 0.84f, f * 0.73f, f * 0.13f, f * 0.13f, p)
        p.color = 0xFFD8DCE4.toInt()
        c.drawRoundRect(f * 0.34f, f * 0.20f, f * 0.58f, f * 0.32f, f * 0.04f, f * 0.04f, p)
        p.color = 0xFF8B929E.toInt(); c.drawCircle(f * 0.50f, f * 0.50f, f * 0.23f, p)
        p.color = 0xFF20242B.toInt(); c.drawCircle(f * 0.50f, f * 0.50f, f * 0.17f, p)
        p.color = 0xFF5AB7E8.toInt(); c.drawCircle(f * 0.50f, f * 0.50f, f * 0.09f, p)
        p.color = 0xFFFFFFFF.toInt(); c.drawCircle(f * 0.68f, f * 0.38f, f * 0.025f, p)
    }

    private fun drawSettings(c: Canvas, f: Float) {
        val cx = f / 2f; val cy = f / 2f
        val path = android.graphics.Path()
        for (i in 0 until 32) {
            val angle = -Math.PI / 2.0 + i * Math.PI / 16.0
            val radius = if (i % 4 == 0 || i % 4 == 1) f * 0.34f else f * 0.27f
            val x = cx + kotlin.math.cos(angle).toFloat() * radius
            val y = cy + kotlin.math.sin(angle).toFloat() * radius
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val p = fill(0xFFF1F2F4.toInt()); c.drawPath(path, p)
        p.color = 0xFF7C828D.toInt(); c.drawCircle(cx, cy, f * 0.13f, p)
        p.color = 0xFFAEB4BE.toInt(); c.drawCircle(cx, cy, f * 0.075f, p)
    }

    private fun drawClock(c: Canvas, f: Float) {
        val p = fill(0xFF24262A.toInt(), Paint.Style.STROKE); p.strokeWidth = f * 0.035f
        c.drawCircle(f / 2f, f / 2f, f * 0.34f, p)
        p.color = 0xFF17191D.toInt(); p.style = Paint.Style.FILL; c.drawCircle(f / 2f, f / 2f, f * 0.31f, p)
        p.color = Color.WHITE
        for (i in 0 until 12) {
            val a = i * Math.PI / 6.0
            val x1 = f / 2f + kotlin.math.cos(a).toFloat() * f * 0.25f
            val y1 = f / 2f + kotlin.math.sin(a).toFloat() * f * 0.25f
            val x2 = f / 2f + kotlin.math.cos(a).toFloat() * f * 0.28f
            val y2 = f / 2f + kotlin.math.sin(a).toFloat() * f * 0.28f
            p.strokeWidth = f * 0.018f; p.strokeCap = Paint.Cap.ROUND
            c.drawLine(x1, y1, x2, y2, p)
        }
        p.strokeWidth = f * 0.04f
        c.drawLine(f * 0.5f, f * 0.5f, f * 0.5f, f * 0.30f, p)
        c.drawLine(f * 0.5f, f * 0.5f, f * 0.66f, f * 0.55f, p)
        p.style = Paint.Style.FILL; c.drawCircle(f * 0.5f, f * 0.5f, f * 0.035f, p)
    }

    private fun drawCalculator(c: Canvas, f: Float) {
        val p = fill(0xFF9A9DA4.toInt()); c.drawRoundRect(f * 0.18f, f * 0.16f, f * 0.82f, f * 0.84f, f * 0.10f, f * 0.10f, p)
        p.color = 0xFF24262B.toInt(); c.drawRoundRect(f * 0.23f, f * 0.22f, f * 0.77f, f * 0.42f, f * 0.04f, f * 0.04f, p)
        for (row in 0..2) for (col in 0..2) {
            p.color = if (col == 2) 0xFFFF9F0A.toInt() else 0xFF3C3E44.toInt()
            c.drawCircle(f * (0.32f + col * 0.18f), f * (0.53f + row * 0.12f), f * 0.055f, p)
        }
    }

    private fun drawContacts(c: Canvas, f: Float) {
        val p = fill(0xFFC7CCD4.toInt())
        c.drawRoundRect(f * 0.22f, f * 0.16f, f * 0.78f, f * 0.84f, f * 0.13f, f * 0.13f, p)
        p.color = 0xFF8C96A5.toInt(); c.drawCircle(f * 0.50f, f * 0.40f, f * 0.13f, p)
        c.drawRoundRect(f * 0.32f, f * 0.54f, f * 0.68f, f * 0.75f, f * 0.16f, f * 0.16f, p)
    }

    private fun drawFiles(c: Canvas, f: Float) {
        val p = fill(0xFFE7F4FF.toInt())
        c.drawRoundRect(f * 0.13f, f * 0.31f, f * 0.87f, f * 0.74f, f * 0.12f, f * 0.12f, p)
        p.color = 0xFF4AA3F0.toInt()
        val folder = android.graphics.Path().apply {
            moveTo(f * 0.13f, f * 0.37f); lineTo(f * 0.42f, f * 0.37f)
            lineTo(f * 0.50f, f * 0.28f); lineTo(f * 0.82f, f * 0.28f)
            quadTo(f * 0.88f, f * 0.28f, f * 0.88f, f * 0.36f)
            lineTo(f * 0.88f, f * 0.70f); quadTo(f * 0.88f, f * 0.76f, f * 0.81f, f * 0.76f)
            lineTo(f * 0.18f, f * 0.76f); quadTo(f * 0.12f, f * 0.76f, f * 0.12f, f * 0.69f); close()
        }
        c.drawPath(folder, p)
    }

    private fun drawNotes(c: Canvas, f: Float) {
        val p = fill(0xFFFFD84D.toInt()); c.drawRect(f * 0.14f, f * 0.23f, f * 0.86f, f * 0.78f, p)
        p.color = Color.WHITE; c.drawRect(f * 0.14f, f * 0.37f, f * 0.86f, f * 0.78f, p)
        p.color = 0xFFB5B8BF.toInt(); p.strokeWidth = f * 0.018f
        for (i in 0..2) c.drawLine(f * 0.24f, f * (0.48f + i * 0.08f), f * 0.76f, f * (0.48f + i * 0.08f), p)
    }

    private fun drawCalendar(c: Canvas, f: Float) {
        val p = fill(Color.WHITE); c.drawRoundRect(f * 0.18f, f * 0.16f, f * 0.82f, f * 0.84f, f * 0.10f, f * 0.10f, p)
        p.color = 0xFFFF453A.toInt(); c.drawRoundRect(f * 0.18f, f * 0.16f, f * 0.82f, f * 0.40f, f * 0.10f, f * 0.10f, p)
        p.color = Color.WHITE; c.drawRect(f * 0.18f, f * 0.31f, f * 0.82f, f * 0.41f, p)
        p.color = 0xFF1F2024.toInt(); p.textSize = f * 0.34f; p.textAlign = Paint.Align.CENTER; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
        c.drawText("12", f * 0.50f, f * 0.70f, p)
    }

    private fun drawDrive(c: Canvas, f: Float) {
        val p = fill(0xFF0F9D58.toInt())
        val green = android.graphics.Path().apply { moveTo(f * 0.38f, f * 0.21f); lineTo(f * 0.52f, f * 0.21f); lineTo(f * 0.81f, f * 0.69f); lineTo(f * 0.67f, f * 0.69f); close() }
        c.drawPath(green, p)
        p.color = 0xFF4285F4.toInt()
        val blue = android.graphics.Path().apply { moveTo(f * 0.67f, f * 0.69f); lineTo(f * 0.81f, f * 0.69f); lineTo(f * 0.72f, f * 0.83f); lineTo(f * 0.20f, f * 0.83f); lineTo(f * 0.29f, f * 0.69f); close() }
        c.drawPath(blue, p)
        p.color = 0xFFFFBA00.toInt()
        val yellow = android.graphics.Path().apply { moveTo(f * 0.38f, f * 0.21f); lineTo(f * 0.52f, f * 0.21f); lineTo(f * 0.29f, f * 0.69f); lineTo(f * 0.20f, f * 0.83f); lineTo(f * 0.12f, f * 0.69f); close() }
        c.drawPath(yellow, p)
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
        val r = f * 0.224f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        Canvas(out).drawRoundRect(0f, 0f, f, f, r, r, p)
        rim(Canvas(out), f, r)
        return out
    }

    private fun rim(c: Canvas, f: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = f * 0.018f
            shader = LinearGradient(0f, 0f, 0f, f, 0x99FFFFFF.toInt(), 0x10FFFFFF, Shader.TileMode.CLAMP)
        }
        val o = p.strokeWidth / 2f
        c.drawRoundRect(o, o, f - o, f - o, r, r, p)
    }
}
