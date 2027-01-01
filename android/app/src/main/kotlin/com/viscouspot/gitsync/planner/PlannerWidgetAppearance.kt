package com.viscouspot.gitsync.planner

import android.content.Context
import android.graphics.Color
import com.viscouspot.gitsync.R

//////////////////////////////////////////////////////////////////////////////
// Widget appearance
//
// Each widget stores its own palette and background opacity. Text colors stay
// opaque so changing the wallpaper does not fade the planner text.
//////////////////////////////////////////////////////////////////////////////

enum class PlannerWidgetTheme(val label: String, val background: Int, val edge: Int,
                              val ink: Int, val muted: Int, val accent: Int, private val backgrounds: IntArray,
                              val heading: Int = ink) {
    AMBER("Amber", 0xFF1B1308.toInt(), 0xFF51412C.toInt(), 0xFFF6F3EA.toInt(), 0xFFC2AA82.toInt(), 0xFFFFB51F.toInt(),
        intArrayOf(R.drawable.planner_amber_60, R.drawable.planner_amber_70, R.drawable.planner_amber_80, R.drawable.planner_amber_90, R.drawable.planner_amber_100)),
    TEAL("Teal", 0xFF10191A.toInt(), 0xFF34504C.toInt(), 0xFFF0F8F5.toInt(), 0xFFA1C4BE.toInt(), 0xFF5DD6C0.toInt(),
        intArrayOf(R.drawable.planner_teal_60, R.drawable.planner_teal_70, R.drawable.planner_teal_80, R.drawable.planner_teal_90, R.drawable.planner_teal_100)),
    VIOLET("Violet", 0xFF17131C.toInt(), 0xFF493954.toInt(), 0xFFF8F1FC.toInt(), 0xFFC3AED0.toInt(), 0xFFD7A5FF.toInt(),
        intArrayOf(R.drawable.planner_violet_60, R.drawable.planner_violet_70, R.drawable.planner_violet_80, R.drawable.planner_violet_90, R.drawable.planner_violet_100)),
    RED("Red", 0xFF2D0610.toInt(), 0xFF76223B.toInt(), 0xFFFFF1F4.toInt(), 0xFFEBA6B5.toInt(), 0xFFFF5C76.toInt(),
        intArrayOf(R.drawable.planner_red_60, R.drawable.planner_red_70, R.drawable.planner_red_80, R.drawable.planner_red_90, R.drawable.planner_red_100)),
    BLACK("Black", 0xFF000000.toInt(), 0xFF353B48.toInt(), 0xFFF4F6FC.toInt(), 0xFFB4C0D3.toInt(), 0xFFB8D2FF.toInt(),
        intArrayOf(R.drawable.planner_black_60, R.drawable.planner_black_70, R.drawable.planner_black_80, R.drawable.planner_black_90, R.drawable.planner_black_100)),
    BLACK_RED("Black / Red", 0xFF000000.toInt(), 0xFF5E2631.toInt(), 0xFFF6F2F4.toInt(), 0xFFC7ACB4.toInt(), 0xFFFF526C.toInt(),
        intArrayOf(R.drawable.planner_black_red_60, R.drawable.planner_black_red_70, R.drawable.planner_black_red_80, R.drawable.planner_black_red_90, R.drawable.planner_black_red_100),
        heading = 0xFFFF526C.toInt()),
    GRAPHITE("Graphite", 0xFF151719.toInt(), 0xFF393D40.toInt(), 0xFFF2F3F4.toInt(), 0xFFB0B7BE.toInt(), 0xFFB3D5FF.toInt(),
        intArrayOf(R.drawable.planner_graphite_60, R.drawable.planner_graphite_70, R.drawable.planner_graphite_80, R.drawable.planner_graphite_90, R.drawable.planner_graphite_100));

    fun drawable(opacity: Int): Int = backgrounds[PlannerWidgetAppearance.opacityIndex(opacity)]

    fun translucentBackground(opacity: Int): Int =
        (background and 0x00FFFFFF) or (Color.alpha(background) * PlannerWidgetAppearance.clampOpacity(opacity) / 100 shl 24)
}

data class PlannerWidgetAppearance(val theme: PlannerWidgetTheme = PlannerWidgetTheme.AMBER, val opacity: Int = 100) {
    companion object {
        private const val PREFS = "planner_widget_appearance"
        val levels = listOf(60, 70, 80, 90, 100)
        fun opacityIndex(value: Int): Int = levels.indices.minByOrNull { kotlin.math.abs(levels[it] - value) } ?: 4
        fun clampOpacity(value: Int): Int = levels[opacityIndex(value)]

        fun load(context: Context, id: Int): PlannerWidgetAppearance {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val theme = PlannerWidgetTheme.values().firstOrNull { it.name == prefs.getString("theme_$id", null) }
                ?: PlannerWidgetTheme.AMBER
            return PlannerWidgetAppearance(theme, clampOpacity(prefs.getInt("opacity_$id", 100)))
        }

        fun save(context: Context, id: Int, appearance: PlannerWidgetAppearance) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("theme_$id", appearance.theme.name)
                .putInt("opacity_$id", clampOpacity(appearance.opacity)).apply()
        }

        fun remove(context: Context, id: Int) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove("theme_$id").remove("opacity_$id").apply()
        }
    }
}
