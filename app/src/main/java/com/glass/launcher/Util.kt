package com.glass.launcher

import android.content.Context

fun Context.dp(v: Float): Float = v * resources.displayMetrics.density
fun Context.dpi(v: Int): Int = (v * resources.displayMetrics.density).toInt()

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("glass", Context.MODE_PRIVATE)

    fun get(c: Context, key: String, def: Boolean = true): Boolean = sp(c).getBoolean(key, def)

    fun set(c: Context, key: String, value: Boolean) {
        sp(c).edit().putBoolean(key, value).apply()
    }

    fun getString(c: Context, key: String, def: String? = null): String? = sp(c).getString(key, def)

    fun setString(c: Context, key: String, value: String?) {
        sp(c).edit().putString(key, value).apply()
    }
}
