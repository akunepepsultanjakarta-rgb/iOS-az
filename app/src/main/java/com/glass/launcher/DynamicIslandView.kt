package com.glass.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Compact, tappable Dynamic-Island-inspired overlay. */
class DynamicIslandView(context: Context) : FrameLayout(context) {
    private val d = context.resources.displayMetrics.density
    private val pill = LinearLayout(context)
    private val title = TextView(context)
    private val detail = TextView(context)
    private var expanded = false
    private var defaultTitle = "Glass Launcher"
    private var defaultDetail = "Ketuk untuk melihat"
    private var notificationAction: (() -> Unit)? = null

    init {
        clipChildren = false
        clipToPadding = false
        pill.orientation = LinearLayout.VERTICAL
        pill.gravity = Gravity.CENTER
        pill.setPadding(dp(18), dp(7), dp(18), dp(7))
        pill.background = rounded(Color.BLACK, 28f)

        title.setTextColor(Color.WHITE)
        title.textSize = 11.5f
        title.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        title.gravity = Gravity.CENTER
        title.maxLines = 1
        detail.setTextColor(0xFFD8D8DC.toInt())
        detail.textSize = 10f
        detail.gravity = Gravity.CENTER
        detail.maxLines = 2
        detail.visibility = View.GONE

        pill.addView(title, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        pill.addView(detail, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(pill, LayoutParams(dp(122), dp(34), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        title.text = "●  ${defaultTitle}"
        pill.setOnClickListener {
            val action = notificationAction
            if (expanded && action != null) action.invoke() else setExpanded(!expanded)
        }
        pill.isClickable = true
        isClickable = false
        isFocusable = false
    }

    fun showNotification(app: String, message: String, onTap: (() -> Unit)? = null) {
        notificationAction = onTap
        defaultTitle = app.take(40)
        defaultDetail = message.take(100)
        title.text = defaultTitle
        detail.text = defaultDetail
        detail.visibility = View.VISIBLE
        setExpanded(true)
    }

    fun reset() {
        defaultTitle = "Glass Launcher"
        defaultDetail = "Ketuk untuk melihat"
        notificationAction = null
        title.text = "●  $defaultTitle"
        detail.text = defaultDetail
        detail.visibility = View.GONE
        setExpanded(false)
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        val p = pill.layoutParams as LayoutParams
        p.width = dp(if (value) 270 else 122)
        p.height = dp(if (value) 66 else 34)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        pill.layoutParams = p
        pill.setPadding(dp(18), dp(if (value) 10 else 7), dp(18), dp(if (value) 10 else 7))
        detail.visibility = if (value && defaultDetail.isNotBlank()) View.VISIBLE else View.GONE
        pill.animate().scaleX(if (value) 1f else 1f).scaleY(if (value) 1f else 1f)
            .setDuration(180).start()
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius.toInt()).toFloat()
        setStroke(dp(1), 0xFF29292D.toInt())
    }

    private fun dp(v: Int) = (v * d).toInt()
}
