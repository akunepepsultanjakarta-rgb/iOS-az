package com.glass.launcher

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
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
import android.widget.Toast

/** iOS-inspired quick controls with working device controls where Android permits them. */
class ControlCenterPanel(
    private val host: LauncherActivity,
    private val onDismiss: () -> Unit
) : FrameLayout(host) {
    private val d = resources.displayMetrics.density
    private val audio = host.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var flashlightOn = false

    init {
        setBackgroundColor(0x99000000.toInt())
        isClickable = true
        setOnClickListener { onDismiss() }

        val sheet = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GlassDrawable(dp(30).toFloat(), 0xF02A2A30.toInt(), 0xF01B1B20.toInt())
            isClickable = true
            elevation = dp(12).toFloat()
        }
        sheet.setOnClickListener { /* keep taps inside the panel */ }

        val top = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        val heading = TextView(host).apply {
            text = "Control Center"
            textSize = 21f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        top.addView(heading, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val close = TextView(host).apply {
            text = "✕"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = circle(0x44FFFFFF.toInt())
            setOnClickListener { onDismiss() }
        }
        top.addView(close, LinearLayout.LayoutParams(dp(34), dp(34)))
        sheet.addView(top)
        sheet.addView(text("Kontrol cepat perangkat", 12f, 0xBFFFFFFF.toInt()).apply {
            setPadding(0, dp(3), 0, dp(10))
        })

        addRow(sheet,
            tile("Wi-Fi", "Pilih jaringan", "◔") { openPanel("wifi") },
            tile("Bluetooth", "Perangkat", "ᛒ") { openPanel("bluetooth") })
        addRow(sheet,
            tile("Pesawat", "Mode pesawat", "✈") { openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS) },
            tile("Internet", "Data seluler", "⇅") { openPanel("internet") })
        addRow(sheet,
            tile("Senter", "Nyala / mati", "ϟ") { toggleFlashlight() },
            tile("Jangan ganggu", "Fokus", "☾") { toggleDoNotDisturb() })
        addRow(sheet,
            tile("Kunci rotasi", "Layar otomatis", "↻") { toggleRotationLock() },
            tile("Penghemat baterai", "Mode daya", "▰") { openSettings("android.settings.POWER_USAGE_SUMMARY") })

        sheet.addView(text("Kecerahan", 13f, Color.WHITE).apply {
            setPadding(2, dp(9), 0, dp(2))
        })
        val brightValue = try {
            Settings.System.getInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        } catch (_: Exception) { 128 }
        val bright = SeekBar(host).apply {
            max = 254
            progress = (brightValue - 1).coerceIn(0, 254)
            styleSlider()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) setBrightness(value + 1)
                }
            })
        }
        sheet.addView(bright, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(30)))

        sheet.addView(text("Volume", 13f, Color.WHITE).apply {
            setPadding(2, dp(5), 0, dp(2))
        })
        val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val volume = SeekBar(host).apply {
            max = maxVolume
            progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            styleSlider()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
                }
            })
        }
        sheet.addView(volume, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(30)))
        sheet.addView(text("Wi-Fi, Bluetooth, dan mode pesawat dibuka lewat kontrol resmi Android.", 10.5f, 0x99FFFFFF.toInt()).apply {
            setPadding(0, dp(5), 0, 0)
        })

        val panelWidth = minOf(dp(360), resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(280))
        val params = LayoutParams(panelWidth, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        params.topMargin = dp(38)
        addView(sheet, params)
    }

    private fun addRow(parent: LinearLayout, first: View, second: View) {
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(first, weightParams())
        row.addView(second, weightParams())
        parent.addView(row)
    }

    private fun tile(title: String, subtitle: String, symbol: String, action: () -> Unit): View {
        val box = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(8), dp(8), dp(7))
            background = rounded(0xFF36363E.toInt(), 19)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        box.addView(text(symbol, 19f, Color.WHITE).apply { typeface = Typeface.DEFAULT_BOLD })
        box.addView(text(title, 12.5f, Color.WHITE).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(2), 0, 0)
            maxLines = 1
        })
        box.addView(text(subtitle, 9.5f, 0xBFFFFFFF.toInt()).apply { maxLines = 1 })
        return box
    }

    private fun toggleFlashlight() {
        if (Build.VERSION.SDK_INT >= 23 &&
            host.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            host.requestPermissions(arrayOf(Manifest.permission.CAMERA), 7101)
            Toast.makeText(host, "Izinkan kamera, lalu ketuk Senter lagi.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val manager = host.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (id == null) {
                Toast.makeText(host, "Lampu kilat tidak tersedia.", Toast.LENGTH_SHORT).show()
                return
            }
            flashlightOn = !flashlightOn
            manager.setTorchMode(id, flashlightOn)
            Toast.makeText(host, if (flashlightOn) "Senter aktif" else "Senter mati", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(host, "Senter tidak dapat diubah di perangkat ini.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleDoNotDisturb() {
        if (Build.VERSION.SDK_INT < 23) return
        val manager = host.getSystemService(NotificationManager::class.java)
        if (!manager.isNotificationPolicyAccessGranted) {
            openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            Toast.makeText(host, "Izinkan akses Jangan Ganggu, lalu coba lagi.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val next = if (manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE) {
                NotificationManager.INTERRUPTION_FILTER_ALL
            } else {
                NotificationManager.INTERRUPTION_FILTER_NONE
            }
            manager.setInterruptionFilter(next)
            Toast.makeText(host, if (next == NotificationManager.INTERRUPTION_FILTER_NONE) "Jangan Ganggu aktif" else "Jangan Ganggu mati", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(host, "Pengaturan Jangan Ganggu ditolak Android.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleRotationLock() {
        if (!Settings.System.canWrite(host)) {
            openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${host.packageName}"))
            Toast.makeText(host, "Izinkan ubah pengaturan, lalu coba lagi.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val autoRotate = Settings.System.getInt(host.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            Settings.System.putInt(host.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (autoRotate) 0 else 1)
            Toast.makeText(host, if (autoRotate) "Rotasi dikunci" else "Rotasi otomatis aktif", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(host, "Tidak dapat mengubah rotasi layar.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openPanel(which: String) {
        val action = when (which) {
            "wifi" -> if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            else -> if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS
        }
        openSettings(action)
    }

    private fun openSettings(action: String, data: Uri? = null) {
        try {
            val intent = Intent(action)
            if (data != null) intent.data = data
            host.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onDismiss()
        } catch (_: Exception) {
            Toast.makeText(host, "Panel pengaturan tidak tersedia.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setBrightness(value: Int) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(host)) {
                openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${host.packageName}"))
                return
            }
            Settings.System.putInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value.coerceIn(1, 255))
        } catch (_: Exception) {
            Toast.makeText(host, "Izinkan ubah pengaturan untuk mengatur kecerahan.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun SeekBar.styleSlider() {
        if (Build.VERSION.SDK_INT >= 21) {
            progressTintList = android.content.res.ColorStateList.valueOf(0xFF4EA1FF.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x55FFFFFF)
        }
    }

    private fun text(value: String, size: Float, color: Int) = TextView(host).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, dp(78), 1f).apply {
        val gap = dp(5)
        marginStart = gap
        marginEnd = gap
        bottomMargin = dp(8)
    }

    private fun circle(color: Int) = rounded(color, 50)
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun dp(v: Int) = (v * d).toInt()
}
