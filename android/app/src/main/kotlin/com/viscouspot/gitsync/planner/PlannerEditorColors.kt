package com.viscouspot.gitsync.planner

//////////////////////////////////////////////////////////////////////////////
// Full-screen planner colors
//
// The editor uses the opening widget's palette. Cards and fields blend the
// widget background with its border color to separate them from the page.
// The full-screen page stays opaque so text remains readable over other apps.
//////////////////////////////////////////////////////////////////////////////

data class PlannerEditorColors(val theme: PlannerWidgetTheme) {
    val page = theme.background
    val surface = blend(page, theme.edge, 1, 2)
    val field = blend(page, theme.edge, 3, 4)
    val edge = theme.edge
    val heading = theme.heading
    val ink = theme.ink
    val muted = theme.muted
    val accent = theme.accent
    val onAccent = 0xFF101014.toInt()

    private fun blend(from: Int, to: Int, amount: Int, total: Int): Int {
        fun channel(shift: Int): Int {
            val start = (from ushr shift) and 255
            val end = (to ushr shift) and 255
            return start + (end - start) * amount / total
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
