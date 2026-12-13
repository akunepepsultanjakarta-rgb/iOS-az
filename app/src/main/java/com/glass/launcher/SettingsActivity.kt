package com.glass.launcher

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    companion object { private const val PICK_WALLPAPER = 4201 }

    private val glasses = mutableListOf<GlassDrawable>()
    private var anim: ValueAnimator? = null
    private lateinit var col: LinearLayout
    private lateinit var heading: TextView
    private lateinit var statusA11y: TextView
    private lateinit var statusNotif: TextView
    private lateinit var statusWriteSettings: TextView
    private lateinit var wallpaperStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(0xFF08080D.toInt())
            isFillViewport = true
        }
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(18), dpi(40), dpi(18), dpi(40))
        }
        scroll.addView(col)
        setContentView(scroll)

        heading = TextView(this).apply {
            text = "Glass Launcher"
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        col.addView(heading)
        col.addView(label("Tampilan home bergaya iOS 26 · gratis · tanpa iklan", 14f, false, 0xAAFFFFFF.toInt()))
        col.addView(label("Atur tampilan dan fitur satu per satu. Beberapa fitur overlay membutuhkan izin Android.", 12f, false, 0x99FFFFFF.toInt()))

        val home = card("Layar utama", "Pilih wallpaper sendiri dan sesuaikan ikon, efek tombol, serta animasi launcher.")
        home.addView(glassButton("Pilih wallpaper dari galeri") { pickWallpaper() })
        home.addView(glassButton("Hapus wallpaper pilihan") {
            Prefs.setString(this, "wallpaper_uri", null)
            Prefs.set(this, "wallpaper_enabled", false)
            updateWallpaperStatus()
            Toast.makeText(this, "Wallpaper pilihan dihapus", Toast.LENGTH_SHORT).show()
        })
        wallpaperStatus = label("", 12f, true, Color.WHITE)
        home.addView(wallpaperStatus)
        home.addView(switchRow("Tampilkan wallpaper pilihan", "wallpaper_enabled") {})
        home.addView(switchRow("Ikon aplikasi gaya squircle", "icon_style") {
            Toast.makeText(this, "Kembali ke layar utama untuk memperbarui ikon", Toast.LENGTH_SHORT).show()
        })
        home.addView(switchRow("Efek tekan tombol dan ikon", "button_effect") {})
        home.addView(switchRow("Animasi buka/tutup aplikasi", "app_animation") {})

        val island = card("Dynamic Island", "Menampilkan notifikasi baru dan aktivitas yang sedang berjalan. Ketuk sekali untuk memperluas, lalu ketuk lagi untuk membuka aplikasi sumbernya.")
        island.addView(switchRow("Aktifkan Dynamic Island", "dynamic_island") {
            GlassAccessibilityService.instance?.applyPrefs()
        })
        island.addView(label("Memerlukan layanan aksesibilitas Glass Launcher. Notifikasi akan muncul di sini setelah akses diberikan.", 12f, false, 0xAAFFFFFF.toInt()))
        island.addView(glassButton("Tes Dynamic Island") {
            val service = GlassAccessibilityService.instance
            if (service == null) Toast.makeText(this, "Aktifkan layanan aksesibilitas dahulu", Toast.LENGTH_LONG).show()
            else service.showIslandNotification("Glass Launcher", "Dynamic Island aktif", "Ketuk untuk memperluas tampilan")
        })
        island.addView(glassButton("Buka pengaturan aksesibilitas") { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) })

        val cc = card("Control Center", "Usap turun dari bagian kanan atas layar utama. Panel berisi slider kecerahan dan volume, senter, Jangan Ganggu, kunci rotasi, serta pintasan Wi-Fi, Bluetooth, data, mode pesawat, dan penghemat baterai.")
        cc.addView(switchRow("Aktifkan Control Center", "control_center") {})
        cc.addView(label("Senter membutuhkan izin kamera. Jangan Ganggu membutuhkan izin akses kebijakan notifikasi. Kunci rotasi dan kecerahan membutuhkan izin ubah pengaturan. Radio Wi-Fi/Bluetooth tetap memakai panel resmi Android karena dibatasi sistem.", 12f, false, 0xAAFFFFFF.toInt()))
        statusWriteSettings = label("", 12f, true, Color.WHITE)
        cc.addView(statusWriteSettings)
        cc.addView(glassButton("Izinkan pengaturan kecerahan") {
            if (Settings.System.canWrite(this)) Toast.makeText(this, "Izin sudah aktif", Toast.LENGTH_SHORT).show()
            else open(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        })

        val status = card("Bar status bergaya iOS", "Menampilkan jam, sinyal, Wi-Fi, dan baterai di atas aplikasi. Tampilan ini menggantikan sebagian area status asli dengan overlay.")
        status.addView(switchRow("Tampilkan bar status iOS", "statusbar") {
            GlassAccessibilityService.instance?.applyPrefs()
        })
        statusA11y = label("", 13f, true, Color.WHITE)
        status.addView(statusA11y)
        status.addView(glassButton("Buka pengaturan aksesibilitas") { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) })

        val notif = card("Notifikasi bergaya iOS", "Notifikasi baru ditampilkan sebagai banner tambahan dan ringkasan di Dynamic Island. Notifikasi asli Android tetap dikelola sistem Android.")
        notif.addView(switchRow("Tampilkan banner notifikasi", "banner") {})
        statusNotif = label("", 13f, true, Color.WHITE)
        notif.addView(statusNotif)
        notif.addView(glassButton("Tes banner notifikasi") {
            val service = GlassAccessibilityService.instance
            if (service == null) Toast.makeText(this, "Aktifkan layanan aksesibilitas dahulu", Toast.LENGTH_LONG).show()
            else service.showBanner("Glass Launcher", null, "Notifikasi percobaan", "Banner bergaya iOS berhasil ditampilkan.")
        })
        notif.addView(glassButton("Beri akses notifikasi") { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) })

        val ccHome = card("Jadikan launcher utama", "Pilih Glass Launcher sebagai aplikasi layar utama agar tampilan ini muncul saat tombol Home ditekan.")
        ccHome.addView(glassButton("Pilih launcher utama") { open(Settings.ACTION_HOME_SETTINGS) })

        val effects = card("Efek visual", "Efek RGB adalah pilihan tambahan; nonaktifkan untuk tampilan kaca yang lebih sederhana.")
        effects.addView(switchRow("Aktifkan efek RGB", "rgb") { recreate() })
    }

    private fun pickWallpaper() {
        try {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(i, PICK_WALLPAPER)
        } catch (_: Exception) {
            Toast.makeText(this, "Galeri tidak dapat dibuka", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_WALLPAPER || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        try {
            val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
            // Some gallery providers do not issue persistable grants; retain the URI for this install.
        }
        Prefs.setString(this, "wallpaper_uri", uri.toString())
        Prefs.set(this, "wallpaper_enabled", true)
        updateWallpaperStatus()
        Toast.makeText(this, "Wallpaper disimpan", Toast.LENGTH_SHORT).show()
    }

    private fun label(t: String, size: Float, bold: Boolean, color: Int): TextView {
        val tv = TextView(this)
        tv.text = t
        tv.textSize = size
        tv.setTextColor(color)
        if (bold) tv.typeface = Typeface.DEFAULT_BOLD
        tv.setPadding(0, dpi(4), 0, dpi(4))
        return tv
    }

    private fun card(title: String, desc: String): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dpi(18), dpi(16), dpi(18), dpi(16))
        val g = GlassDrawable(dp(24f), 0x22FFFFFF, 0x0DFFFFFF, Prefs.get(this, "rgb"))
        glasses.add(g)
        c.background = g
        c.addView(label(title, 17f, true, Color.WHITE))
        c.addView(label(desc, 13f, false, 0xAAFFFFFF.toInt()))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dpi(16)
        col.addView(c, lp)
        return c
    }

    private fun switchRow(text: String, key: String, onChange: () -> Unit): Switch {
        val s = Switch(this)
        s.text = text
        s.setTextColor(Color.WHITE)
        s.isChecked = Prefs.get(this, key)
        s.setOnCheckedChangeListener { _, v ->
            Prefs.set(this, key, v)
            onChange()
        }
        s.setPadding(0, dpi(8), 0, dpi(8))
        return s
    }

    private fun glassButton(text: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.setTextColor(Color.WHITE)
        b.background = GlassDrawable(dp(18f), 0x40FFFFFF, 0x14FFFFFF)
        b.setOnClickListener { onClick() }
        return b
    }

    private fun open(action: String) {
        try {
            startActivity(Intent(action))
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak bisa membuka pengaturan", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        statusA11y.text = if (GlassAccessibilityService.instance != null) "● Layanan aksesibilitas aktif" else "○ Layanan aksesibilitas belum diaktifkan"
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
        statusNotif.text = if (enabled.contains(packageName)) "● Akses notifikasi aktif" else "○ Akses notifikasi belum diberikan"
        if (::statusWriteSettings.isInitialized) statusWriteSettings.text = if (Settings.System.canWrite(this)) "● Izin kecerahan aktif" else "○ Izin kecerahan belum diberikan"
        updateWallpaperStatus()

        anim?.cancel()
        if (Prefs.get(this, "rgb")) {
            anim = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 6000
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { a ->
                    val h = a.animatedValue as Float
                    glasses.forEach { it.setHue(h) }
                    paintHeading(h)
                }
                start()
            }
        }
    }

    private fun updateWallpaperStatus() {
        if (!::wallpaperStatus.isInitialized) return
        wallpaperStatus.text = if (Prefs.get(this, "wallpaper_enabled") && Prefs.getString(this, "wallpaper_uri") != null)
            "● Wallpaper pilihan aktif" else "○ Menggunakan latar bawaan"
    }

    override fun onPause() {
        anim?.cancel()
        super.onPause()
    }

    private fun paintHeading(h: Float) {
        val w = heading.paint.measureText(heading.text.toString())
        val colors = IntArray(4) { i -> Color.HSVToColor(floatArrayOf((h + i * 90f) % 360f, 0.75f, 1f)) }
        heading.paint.shader = LinearGradient(0f, 0f, w, 0f, colors, null, Shader.TileMode.MIRROR)
        heading.invalidate()
    }
}
