package com.viscouspot.gitsync.planner

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

//////////////////////////////////////////////////////////////////////////////
// Planner colors and controls
//
// Shared shapes and controls keep the settings and editor consistent.
// The editor supplies colors from the widget that opened it.
//////////////////////////////////////////////////////////////////////////////

object PlannerDesign {
    val page = Color.parseColor("#1B1308")
    val surface = Color.parseColor("#2C2112")
    val field = Color.parseColor("#352A1B")
    val edge = Color.parseColor("#51412C")
    val ink = Color.parseColor("#F6F3EA")
    val muted = Color.parseColor("#C2AA82")
    val accent = Color.parseColor("#FFB51F")
    val onAccent = Color.parseColor("#211304")
    val success = Color.parseColor("#65C99B")

    fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun shape(context: Context, color: Int, radius: Int, border: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, radius).toFloat()
            if (border != null) setStroke(dp(context, 1), border)
        }

    fun column(context: Context) = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    fun label(context: Context, text: String, size: Float, color: Int, medium: Boolean = false) =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.START
            includeFontPadding = false
        }

    fun padding(context: Context, view: View, horizontal: Int, vertical: Int = horizontal) {
        val h = dp(context, horizontal)
        val v = dp(context, vertical)
        view.setPadding(h, v, h, v)
    }

    fun button(context: Context, text: String, primary: Boolean = false,
               colors: PlannerEditorColors? = null, action: () -> Unit): TextView =
        label(context, text, 15f, if (primary) colors?.onAccent ?: onAccent else colors?.ink ?: ink, true).apply {
            gravity = Gravity.CENTER
            background = shape(context, if (primary) colors?.accent ?: accent else colors?.surface ?: surface,
                14, if (primary) null else colors?.edge ?: edge)
            minHeight = dp(context, 48)
            padding(context, this, 18, 10)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

}
