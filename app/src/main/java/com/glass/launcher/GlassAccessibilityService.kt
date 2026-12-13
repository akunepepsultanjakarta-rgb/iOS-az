package com.glass.launcher

import android.accessibilityservice.AccessibilityService
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Date
import java.util.Locale

/**
 * Menggambar bar status iOS dan banner notifikasi DI ATAS aplikasi apa pun.
 * Android hanya mengizinkan jendela di atas status bar lewat AccessibilityService
 * (TYPE_ACCESSIBILITY_OVERLAY). Layanan ini TIDAK membaca isi layar.
 */
class GlassAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: GlassAccessibilityService? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var bar: StatusBarView? = null
    private var banner: View? = null
    private var island: DynamicIslandView? = null
    private var receiverOn = false
    private var netCb: ConnectivityManager.NetworkCallback? = null
    private var islandNotificationKey: String? = null
    private val dismissRunnable = Runnable { dismissBanner() }
    private val islandResetRunnable = Runnable { island?.reset() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_BATTERY_CHANGED -> applyBattery(i)
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> updateNet()
                else -> updateClock()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        applyPrefs()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        instance = null
        super.onDestroy()
    }

    /** Dipanggil dari pengaturan saat saklar diubah. */
    fun applyPrefs() {
        handler.post {
            if (Prefs.get(this, "statusbar")) showBar() else hideBar()
            if (Prefs.get(this, "dynamic_island")) showIsland() else hideIsland()
        }
    }

    // ---------------- Bar status ----------------

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dpi(24)
    }

    private fun showBar() {
        if (bar != null) return
        val w = wm ?: return
        val v = StatusBarView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            statusBarHeight(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP
        try {
            w.addView(v, lp)
        } catch (e: Exception) {
            return
        }
        bar = v
        registerAll()
        updateClock()
        updateNet()
    }

    private fun hideBar() {
        bar?.let {
            try {
                wm?.removeView(it)
            } catch (e: Exception) {
            }
        }
        bar = null
        unregisterAll()
    }

    // ---------------- Dynamic Island ----------------

    private fun showIsland() {
        if (island != null) return
        val w = wm ?: return
        val v = DynamicIslandView(this)
        val lp = WindowManager.LayoutParams(
            dpi(280), dpi(72),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.y = dpi(2)
        try {
            w.addView(v, lp)
            island = v
        } catch (_: Exception) {
            island = null
        }
    }

    private fun hideIsland() {
        handler.removeCallbacks(islandResetRunnable)
        island?.let {
            try { wm?.removeView(it) } catch (_: Exception) {}
        }
        island = null
    }

    fun showIslandNotification(
        appName: String,
        title: String,
        message: String,
        action: PendingIntent? = null,
        icon: Drawable? = null,
        notificationKey: String? = null,
        keepAlive: Boolean = false
    ) {
        handler.post {
            if (!Prefs.get(this, "dynamic_island")) return@post
            if (island == null) showIsland()
            val current = island ?: return@post
            val line = if (message.isBlank()) title else "$title · $message"
            val onTap: (() -> Unit)? = action?.let { pending ->
                { try { pending.send() } catch (_: PendingIntent.CanceledException) {} }
            }
            islandNotificationKey = notificationKey
            current.showNotification(appName, line, onTap, icon)
            handler.removeCallbacks(islandResetRunnable)
            if (!keepAlive) handler.postDelayed(islandResetRunnable, 7000)
        }
    }

    fun clearIslandNotification(notificationKey: String?) {
        handler.post {
            if (notificationKey == null || notificationKey == islandNotificationKey) {
                handler.removeCallbacks(islandResetRunnable)
                islandNotificationKey = null
                island?.reset()
            }
        }
    }

    private fun registerAll() {
        if (receiverOn) return
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
        }
        val sticky = if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, f)
        }
        receiverOn = true
        sticky?.let { applyBattery(it) }

        try {
            val cm = getSystemService(ConnectivityManager::class.java)
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(n: Network, c: NetworkCapabilities) {
                    handler.post { updateNet() }
                }

                override fun onLost(n: Network) {
                    handler.post { updateNet() }
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            netCb = cb
        } catch (e: Exception) {
        }
    }

    private fun unregisterAll() {
        if (receiverOn) {
            try {
                unregisterReceiver(receiver)
            } catch (e: Exception) {
            }
            receiverOn = false
        }
        netCb?.let {
            try {
                getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it)
            } catch (e: Exception) {
            }
        }
        netCb = null
    }

    private fun teardown() {
        handler.removeCallbacksAndMessages(null)
        dismissBannerNow()
        hideIsland()
        hideBar()
    }

    private fun updateClock() {
        val pattern = if (DateFormat.is24HourFormat(this)) "H:mm" else "h:mm"
        bar?.setClock(java.text.SimpleDateFormat(pattern, Locale.getDefault()).format(Date()))
    }

    private fun applyBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (level >= 0 && scale > 0) bar?.setBattery(level * 100 / scale, plugged)
    }

    @Suppress("DEPRECATION")
    private fun updateNet() {
        try {
            val cm = getSystemService(ConnectivityManager::class.java)
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            var level = -1
            if (onWifi) {
                val wf = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val rssi = wf.connectionInfo.rssi
                level = when {
                    rssi >= -55 -> 3
                    rssi >= -67 -> 2
                    rssi >= -80 -> 1
                    else -> 0
                }
            }
            val airplane = Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
            val tm = getSystemService(TelephonyManager::class.java)
            val bars = if (airplane || tm.simState != TelephonyManager.SIM_STATE_READY) 0 else 4
            bar?.setNet(level, bars)
        } catch (e: Exception) {
        }
    }

    // ---------------- Banner notifikasi ----------------

    fun showBanner(appName: String, icon: Drawable?, title: String, text: String, action: PendingIntent? = null) {
        handler.post {
            val w = wm ?: return@post
            dismissBannerNow()
            val v = buildBanner(appName, icon, title, text, action)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = Gravity.TOP
            try {
                w.addView(v, lp)
            } catch (e: Exception) {
                return@post
            }
            banner = v
            v.translationY = -dp(140f)
            v.alpha = 0f
            v.animate().translationY(0f).alpha(1f).setDuration(420)
                .setInterpolator(OvershootInterpolator(0.9f)).start()
            handler.postDelayed(dismissRunnable, 4500)
        }
    }

    private fun buildBanner(appName: String, icon: Drawable?, title: String, text: String, action: PendingIntent?): View {
        val wrap = FrameLayout(this)
        wrap.setPadding(dpi(10), dpi(8), dpi(10), 0)

        val card = LinearLayout(this)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setPadding(dpi(14), dpi(12), dpi(14), dpi(12))
        card.background = GlassDrawable(dp(26f), 0xE62C2C2E.toInt(), 0xE61C1C1E.toInt())

        if (icon != null) {
            val iv = ImageView(this)
            iv.setImageDrawable(icon)
            card.addView(iv, LinearLayout.LayoutParams(dpi(40), dpi(40)).apply { rightMargin = dpi(12) })
        }

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        val t = TextView(this)
        t.text = title
        t.setTextColor(0xFFFFFFFF.toInt())
        t.textSize = 14.5f
        t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
        t.maxLines = 1
        t.ellipsize = android.text.TextUtils.TruncateAt.END
        head.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val now = TextView(this)
        now.text = appName
        now.setTextColor(0x99FFFFFF.toInt())
        now.textSize = 11f
        now.maxLines = 1
        head.addView(now)
        col.addView(head)

        val body = TextView(this)
        body.text = text
        body.setTextColor(0xE6FFFFFF.toInt())
        body.textSize = 13.5f
        body.maxLines = 2
        body.ellipsize = android.text.TextUtils.TruncateAt.END
        col.addView(body)

        card.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val width = minOf(resources.displayMetrics.widthPixels - dpi(20), dpi(420))
        wrap.addView(card, FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
        wrap.setOnClickListener {
            dismissBanner()
            try { action?.send() } catch (_: PendingIntent.CanceledException) {}
        }
        return wrap
    }

    private fun dismissBanner() {
        handler.removeCallbacks(dismissRunnable)
        val v = banner ?: return
        banner = null
        v.animate().translationY(-dp(140f)).alpha(0f).setDuration(220).withEndAction {
            try {
                wm?.removeView(v)
            } catch (e: Exception) {
            }
        }.start()
    }

    private fun dismissBannerNow() {
        handler.removeCallbacks(dismissRunnable)
        banner?.let {
            try {
                wm?.removeView(it)
            } catch (e: Exception) {
            }
        }
        banner = null
    }
}
