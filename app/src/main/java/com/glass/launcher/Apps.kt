package com.glass.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
        return pm.queryIntentActivities(query, 0).mapNotNull { ri ->
            val info = ri.activityInfo ?: return@mapNotNull null
            val pkg = info.packageName
            val label = ri.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            val originalIcon = ri.loadIcon(pm)
            val icon = if (Prefs.get(ctx, "icon_style", true)) {
                IconStyler.style(ctx, originalIcon, size)
            } else originalIcon
            val launch = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(pkg, info.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            AppItem(pkg, label, icon, launch)
        }.distinctBy { it.pkg + "/" + it.intent.component?.className }
            .sortedBy { it.name.lowercase() }
    }
}

/** Uses the genuine launcher icon supplied by each installed Android app. */
object IconStyler {
    fun style(ctx: Context, source: Drawable, size: Int): Drawable {
        val side = size.coerceAtLeast(1)
        val original = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val sourceCanvas = Canvas(original)
        val drawable = source.constantState?.newDrawable(ctx.resources)?.mutate() ?: source.mutate()
        if (drawable is AdaptiveIconDrawable) {
            drawable.setBounds(0, 0, side, side)
        } else {
            val inset = (side * 0.04f).toInt()
            drawable.setBounds(inset, inset, side - inset, side - inset)
        }
        drawable.draw(sourceCanvas)

        val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val radius = side * 0.225f
        val shape = Path().apply {
            addRoundRect(0f, 0f, side.toFloat(), side.toFloat(), radius, radius, Path.Direction.CW)
        }
        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(original, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(shape, iconPaint)
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, side * 0.62f,
                0x38FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(shape, gloss)
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = side * 0.018f
            shader = LinearGradient(0f, 0f, 0f, side.toFloat(),
                0x88FFFFFF.toInt(), 0x18FFFFFF, Shader.TileMode.CLAMP)
        }
        val half = rim.strokeWidth / 2f
        canvas.drawRoundRect(half, half, side - half, side - half, radius, radius, rim)
        original.recycle()
        return BitmapDrawable(ctx.resources, output)
    }
}
