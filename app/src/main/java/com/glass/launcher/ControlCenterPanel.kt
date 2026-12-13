package com.glass.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** iOS-inspired quick controls. Protected radios open Android's own system panels. */
class ControlCenterPanel(
    private val host: LauncherActivity,
    private val onDismiss: () -> Unit
) : FrameLayout(host) {
    private val d = resources.displayMetrics.density
    private val audio = host.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var permissionPrompted = false

    init {
        setBackgroundColor(0x99000000.toInt())
        isClickable = true
        setOnClickListener { onDismiss() }

        val sheet = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GlassDrawable(dp(30).toFloat(), 0xF02A2A30.toInt(), 0xF01B1B20.toInt())
            isClickable = true
            elevation = dp(12).toFloat()
        }
        sheet.setOnClickListener { /* keep taps inside the panel */ }
        val top = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        val heading = TextView(host).apply {
            text = "Control Center"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        top.addView(heading, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val close = TextView(host).apply {
            text = "✕"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = circle(0x44FFFFFF.toInt())
            setOnClickListener { onDismiss() }
        }
        top.addView(close, LinearLayout.LayoutParams(dp(34), dp(34)))
        sheet.addView(top)
        sheet.addView(text("Koneksi dan kontrol perangkat", 12f, 0xBFFFFFFF.toInt()).apply {
            setPadding(0, dp(4), 0, dp(12))
        })

        val row1 = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(tile("Wi-Fi", "Pengaturan jaringan", "◔") { openPanel("wifi") }, weightParams())
        row1.addView(tile("Bluetooth", "Perangkat sekitar", "ᛒ") { openPanel("bluetooth") }, weightParams())
        sheet.addView(row1)

        val row2 = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(tile("Pesawat", "Mode pesawat", "✈") { openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS) }, weightParams())
        row2.addView(tile("Internet", "Data seluler", "⇅") { openPanel("internet") }, weightParams())
        sheet.addView(row2)

        sheet.addView(text("Kecerahan", 13f, Color.WHITE).apply { setPadding(2, dp(14), 0, dp(2)) })
        val bright = SeekBar(host).apply {
            max = 254
            progress = try { Settings.System.getInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) - 1 } catch (_: Exception) { 127 }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) setBrightness(value + 1)
                }
            })
        }
        sheet.addView(bright, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)))

        sheet.addView(text("Volume", 13f, Color.WHITE).apply { setPadding(2, dp(8), 0, dp(2)) })
        val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val volume = SeekBar(host).apply {
            max = maxVolume
            progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
                }
            })
        }
        sheet.addView(volume, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)))

        sheet.addView(text("Kontrol jaringan tertentu dibuka melalui panel resmi Android.", 11f, 0x99FFFFFF.toInt()).apply {
            setPadding(0, dp(10), 0, 0)
        })
        val panelWidth = minOf(dp(340), resources.displayMetrics.widthPixels - dp(28)).coerceAtLeast(dp(280))
        val params = LayoutParams(panelWidth, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        params.topMargin = dp(42)
        addView(sheet, params)
    }

    private fun tile(title: String, subtitle: String, symbol: String, action: () -> Unit): View {
        val box = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(10), dp(11))
            background = rounded(0xFF35353C.toInt(), 20)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        box.addView(text(symbol, 21f, Color.WHITE).apply { typeface = Typeface.DEFAULT_BOLD })
        box.addView(text(title, 14f, Color.WHITE).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(4), 0, 0) })
        box.addView(text(subtitle, 10f, 0xBFFFFFFF.toInt()))
        return box
    }

    private fun openPanel(which: String) {
        if (Build.VERSION.SDK_INT >= 29) {
            val action = when (which) {
                "wifi" -> Settings.Panel.ACTION_WIFI
                "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                else -> Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            }
            openSettings(action)
        } else {
            openSettings(when (which) {
                "wifi" -> Settings.ACTION_WIFI_SETTINGS
                "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                else -> Settings.ACTION_WIRELESS_SETTINGS
            })
        }
    }

    private fun openSettings(action: String) {
        try {
            host.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onDismiss()
        } catch (_: Exception) {
        }
    }

    private fun setBrightness(value: Int) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(host)) {
                if (!permissionPrompted) {
                    permissionPrompted = true
                    host.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:${host.packageName}")))
                    onDismiss()
                }
                return
            }
            Settings.System.putInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value.coerceIn(1, 255))
        } catch (_: Exception) {
        }
    }

    private fun text(value: String, size: Float, color: Int) = TextView(host).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, dp(106), 1f).apply {
        val gap = dp(6)
        marginStart = gap
        marginEnd = gap
        bottomMargin = dp(10)
    }

    private fun circle(color: Int) = rounded(color, 50)
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun dp(v: Int) = (v * d).toInt()
}
