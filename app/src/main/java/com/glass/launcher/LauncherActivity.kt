package com.glass.launcher

import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView

class LauncherActivity : Activity() {

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var root: FrameLayout
    private lateinit var wallpaper: ImageView
    private lateinit var pager: RecyclerView
    private lateinit var dock: LinearLayout
    private var controlCenter: ControlCenterPanel? = null
    private var trackingControlSwipe = false
    private var controlSwipeX = 0f
    private var controlSwipeY = 0f

    private var apps: List<AppItem> = emptyList()
    private var dockItems: List<AppItem> = emptyList()
    private var dockGlass: GlassDrawable? = null
    private var rgbAnim: ValueAnimator? = null
    private var iconDp = 60
    private var fromIcon = false
    private var insetTop = 0
    private var insetBottom = 0
    private var insetLeft = 0
    private var insetRight = 0
    private var lastIconStyle = true

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            reload()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        lastIconStyle = Prefs.get(this, "icon_style", true)
        root = FrameLayout(this)
        wallpaper = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackground(GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF151A2B.toInt(), 0xFF302B45.toInt(), 0xFF080A12.toInt())))
        }
        pager = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@LauncherActivity, RecyclerView.HORIZONTAL, false)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        PagerSnapHelper().attachToRecyclerView(pager)
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        root.addView(wallpaper, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(pager, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(dock, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)

        root.setOnApplyWindowInsetsListener { _, ins ->
            insetTop = ins.systemWindowInsetTop
            insetBottom = ins.systemWindowInsetBottom
            insetLeft = ins.systemWindowInsetLeft
            insetRight = ins.systemWindowInsetRight
            applyInsets()
            ins
        }
        applyInsets()

        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(pkgReceiver, f, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(pkgReceiver, f)
        }

        reload()
    }

    private fun applyInsets() {
        pager.setPadding(dpi(8) + insetLeft, insetTop + dpi(8), dpi(8) + insetRight, insetBottom + dpi(120))
        (dock.layoutParams as FrameLayout.LayoutParams).bottomMargin = insetBottom + dpi(12)
        dock.requestLayout()
    }

    private fun reload() {
        Thread {
            val list = Apps.load(this)
            runOnUiThread {
                apps = list
                rebuild()
            }
        }.start()
    }

    private fun rebuild() {
        val cfg = resources.configuration
        iconDp = if (cfg.smallestScreenWidthDp >= 600) 68 else 60
        val cols = (cfg.screenWidthDp / 88).coerceIn(4, 8)
        val rows = ((cfg.screenHeightDp - 210) / 96).coerceIn(3, 7)
        val dockCount = cols.coerceAtMost(6)

        val preferred = listOf("Phone", "Messages", "Safari", "Camera", "Mail", "Photos")
        val picked = preferred.mapNotNull { n -> apps.firstOrNull { it.name == n } }.take(dockCount).toMutableList()
        for (a in apps) {
            if (picked.size >= dockCount) break
            if (a !in picked) picked.add(a)
        }
        dockItems = picked

        val grid = apps.filterNot { it in picked }
        var pages = grid.chunked(cols * rows)
        if (pages.isEmpty()) pages = listOf(emptyList())
        pager.adapter = PagesAdapter(pages, cols, rows)
        buildDock()
    }

    private fun buildDock() {
        val rgb = Prefs.get(this, "rgb")
        val g = GlassDrawable(dp(34f), 0x59FFFFFF, 0x26FFFFFF, rgb)
        dockGlass = g
        dock.background = g
        dock.setPadding(dpi(16), dpi(12), dpi(16), dpi(12))
        dock.removeAllViews()
        dockItems.forEach { a ->
            dock.addView(cell(a, false), LinearLayout.LayoutParams(dpi(iconDp + 14), WRAP))
        }
        startRgb()
    }

    private fun startRgb() {
        rgbAnim?.cancel()
        rgbAnim = null
        val g = dockGlass ?: return
        if (!Prefs.get(this, "rgb")) return
        rgbAnim = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 6000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { g.setHue(it.animatedValue as Float) }
            start()
        }
    }

    private fun cell(a: AppItem, showLabel: Boolean = true): View {
        val ll = LinearLayout(this)
        ll.orientation = LinearLayout.VERTICAL
        ll.gravity = Gravity.CENTER
        val iv = ImageView(this)
        iv.setImageDrawable(a.icon)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        ll.addView(iv, LinearLayout.LayoutParams(dpi(iconDp), dpi(iconDp)))
        if (showLabel) {
            val tv = TextView(this)
            tv.text = a.name
            tv.setTextColor(Color.WHITE)
            tv.textSize = 11f
            tv.maxLines = 1
            tv.ellipsize = android.text.TextUtils.TruncateAt.END
            tv.gravity = Gravity.CENTER
            tv.setShadowLayer(4f, 0f, 1f, 0x99000000.toInt())
            ll.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(5) })
        }
        ll.setOnClickListener { launch(a, iv) }
        ll.setOnTouchListener { v, e ->
            if (Prefs.get(this, "button_effect")) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(90).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                }
            }
            false
        }
        return ll
    }

    /** Animasi buka: aplikasi membesar dari ikon, layar utama ikut zoom keluar. */
    private fun launch(a: AppItem, v: View) {
        try {
            if (Prefs.get(this, "app_animation")) {
                val opts = ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.width, v.height)
                fromIcon = true
                startActivity(a.intent, opts.toBundle())
                root.pivotX = v.x + v.width / 2f
                root.pivotY = v.y + v.height / 2f
                root.animate().scaleX(2.0f).scaleY(2.0f).alpha(0f).setDuration(260)
                    .setInterpolator(AccelerateInterpolator(1.1f)).start()
            } else {
                fromIcon = false
                startActivity(a.intent)
            }
        } catch (e: Exception) {
            fromIcon = false
            Toast.makeText(this, "Tidak bisa membuka ${a.name}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val iconStyleNow = Prefs.get(this, "icon_style", true)
        if (iconStyleNow != lastIconStyle) {
            lastIconStyle = iconStyleNow
            reload()
        }
        root.animate().cancel()
        if (Prefs.get(this, "app_animation")) {
            if (!fromIcon) {
                root.pivotX = root.width / 2f
                root.pivotY = root.height / 2f
            }
            root.scaleX = 1.14f
            root.scaleY = 1.14f
            root.alpha = 0f
            root.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(280)
                .setInterpolator(DecelerateInterpolator(1.5f)).start()
        } else {
            root.scaleX = 1f
            root.scaleY = 1f
            root.alpha = 1f
        }
        fromIcon = false
        loadWallpaper()
        if (dockItems.isNotEmpty()) buildDock()
        GlassAccessibilityService.instance?.applyPrefs()
    }

    override fun onPause() {
        rgbAnim?.cancel()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        pager.smoothScrollToPosition(0)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (apps.isNotEmpty()) rebuild()
    }

    override fun onBackPressed() {
        controlCenter?.let {
            root.removeView(it)
            controlCenter = null
            return
        }
        // Launcher tidak punya halaman sebelumnya.
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (controlCenter != null) return super.dispatchTouchEvent(ev)
        if (!Prefs.get(this, "control_center")) return super.dispatchTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                trackingControlSwipe = ev.y <= dpi(105) && ev.x >= widthForGesture() * 0.48f
                controlSwipeX = ev.x
                controlSwipeY = ev.y
            }
            MotionEvent.ACTION_MOVE -> {
                if (trackingControlSwipe && ev.y - controlSwipeY >= dpi(46) &&
                    kotlin.math.abs(ev.x - controlSwipeX) < dpi(190)) {
                    trackingControlSwipe = false
                    showControlCenter()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> trackingControlSwipe = false
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun widthForGesture(): Float = if (::root.isInitialized && root.width > 0) root.width.toFloat()
        else resources.displayMetrics.widthPixels.toFloat()

    private fun showControlCenter() {
        if (controlCenter != null) return
        val panel = ControlCenterPanel(this) {
            controlCenter?.let { root.removeView(it) }
            controlCenter = null
        }
        controlCenter = panel
        root.addView(panel, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun loadWallpaper() {
        val uriText = Prefs.getString(this, "wallpaper_uri")
        val enabled = Prefs.get(this, "wallpaper_enabled")
        if (!enabled || uriText.isNullOrBlank()) {
            wallpaper.setImageDrawable(null)
            return
        }
        val uri = try { Uri.parse(uriText) } catch (_: Exception) { null } ?: return
        Thread {
            val bitmap = decodeWallpaper(uri)
            runOnUiThread {
                if (!isFinishing && bitmap != null && Prefs.get(this, "wallpaper_enabled") &&
                    Prefs.getString(this, "wallpaper_uri") == uriText) {
                    wallpaper.setImageBitmap(bitmap)
                }
            }
        }.start()
    }

    private fun decodeWallpaper(uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val targetW = resources.displayMetrics.widthPixels * 2
            val targetH = resources.displayMetrics.heightPixels * 2
            var sample = 1
            while (bounds.outWidth / sample > targetW || bounds.outHeight / sample > targetH) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: Exception) {
            null
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(pkgReceiver)
        } catch (e: Exception) {
        }
        super.onDestroy()
    }

    private inner class PagesAdapter(
        val pages: List<List<AppItem>>,
        val cols: Int,
        val rows: Int
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemCount() = pages.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val g = GridLayout(parent.context)
            g.columnCount = cols
            g.rowCount = rows
            g.layoutParams = RecyclerView.LayoutParams(MATCH, MATCH)
            return object : RecyclerView.ViewHolder(g) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val g = holder.itemView as GridLayout
            g.removeAllViews()
            val items = pages[position]
            for (i in 0 until cols * rows) {
                val lp = GridLayout.LayoutParams(
                    GridLayout.spec(i / cols, 1f),
                    GridLayout.spec(i % cols, 1f)
                )
                lp.width = 0
                lp.height = 0
                val v: View = if (i < items.size) cell(items[i]) else View(g.context)
                g.addView(v, lp)
            }
        }
    }
}
