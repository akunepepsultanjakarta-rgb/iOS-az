package com.glass.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Compact, tappable Dynamic Island-style notification and activity surface. */
class DynamicIslandView(context: Context) : FrameLayout(context) {
    private val d = context.resources.displayMetrics.density
    private val pill = LinearLayout(context)
    private val appIcon = ImageView(context)
    private val textColumn = LinearLayout(context)
    private val title = TextView(context)
    private val detail = TextView(context)
    private var expanded = false
    private var defaultTitle = "Glass Launcher"
    private var defaultDetail = "Ketuk untuk melihat"
    private var notificationAction: (() -> Unit)? = null

    init {
        clipChildren = false
        clipToPadding = false
        pill.orientation = LinearLayout.HORIZONTAL
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.setPadding(dp(17), dp(6), dp(17), dp(6))
        pill.background = rounded(Color.BLACK, 28)

        appIcon.scaleType = ImageView.ScaleType.CENTER_CROP
        appIcon.visibility = View.GONE
        textColumn.orientation = LinearLayout.VERTICAL
        textColumn.gravity = Gravity.CENTER

        title.setTextColor(Color.WHITE)
        title.textSize = 11.5f
        title.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        title.gravity = Gravity.CENTER
        title.maxLines = 1
        title.ellipsize = android.text.TextUtils.TruncateAt.END

        detail.setTextColor(0xFFD8D8DC.toInt())
        detail.textSize = 10f
        detail.gravity = Gravity.CENTER
        detail.maxLines = 2
        detail.ellipsize = android.text.TextUtils.TruncateAt.END
        detail.visibility = View.GONE

        textColumn.addView(title, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        textColumn.addView(detail, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        pill.addView(appIcon, LinearLayout.LayoutParams(dp(27), dp(27)).apply {
            marginEnd = dp(9)
        })
        pill.addView(textColumn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(pill, LayoutParams(dp(122), dp(34), Gravity.TOP or Gravity.CENTER_HORIZONTAL))

        title.text = "●  $defaultTitle"
        pill.setOnClickListener {
            val action = notificationAction
            if (expanded && action != null) action.invoke() else setExpanded(!expanded)
        }
        pill.isClickable = true
        isClickable = false
        isFocusable = false
    }

    fun showNotification(
        app: String,
        message: String,
        onTap: (() -> Unit)? = null,
        icon: Drawable? = null
    ) {
        notificationAction = onTap
        defaultTitle = app.take(40)
        defaultDetail = message.take(120)
        title.text = defaultTitle
        detail.text = defaultDetail
        appIcon.setImageDrawable(icon)
        appIcon.visibility = if (icon == null) View.GONE else View.VISIBLE
        title.gravity = Gravity.START
        detail.gravity = Gravity.START
        textColumn.gravity = Gravity.CENTER_VERTICAL
        detail.visibility = View.VISIBLE
        setExpanded(true)
    }

    fun reset() {
        defaultTitle = "Glass Launcher"
        defaultDetail = "Ketuk untuk melihat"
        notificationAction = null
        appIcon.setImageDrawable(null)
        appIcon.visibility = View.GONE
        title.text = "●  $defaultTitle"
        title.gravity = Gravity.CENTER
        detail.text = defaultDetail
        detail.visibility = View.GONE
        textColumn.gravity = Gravity.CENTER
        setExpanded(false)
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        val p = pill.layoutParams as LayoutParams
        p.width = dp(if (value) 286 else 122)
        p.height = dp(if (value) 68 else 34)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        pill.layoutParams = p
        pill.setPadding(dp(if (value) 13 else 17), dp(if (value) 10 else 6),
            dp(if (value) 13 else 17), dp(if (value) 10 else 6))
        if (value) {
            if (defaultDetail.isNotBlank()) detail.visibility = View.VISIBLE
        } else {
            detail.visibility = View.GONE
            appIcon.visibility = View.GONE
            title.gravity = Gravity.CENTER
            textColumn.gravity = Gravity.CENTER
            title.text = "●  $defaultTitle"
        }
        pill.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), 0xFF29292D.toInt())
    }

    private fun dp(v: Int) = (v * d).toInt()
}
