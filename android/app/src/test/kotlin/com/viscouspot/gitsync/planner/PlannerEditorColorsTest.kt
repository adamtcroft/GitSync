package com.viscouspot.gitsync.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

//////////////////////////////////////////////////////////////////////////////
// Full-screen planner colors
//
// Every widget theme supplies the same page, text and accent colors to the
// editor. Cards and fields remain distinguishable from the page.
//////////////////////////////////////////////////////////////////////////////

class PlannerEditorColorsTest {
    @Test fun blackAndRedHasRedHeadingsOnBlack() {
        val colors = PlannerEditorColors(PlannerWidgetTheme.BLACK_RED)
        assertEquals(0xFF000000.toInt(), colors.page)
        assertEquals(colors.accent, colors.heading)
        assertNotEquals(colors.ink, colors.heading)
    }

    @Test fun editorUsesEachWidgetsColors() {
        for (theme in PlannerWidgetTheme.values()) {
            val colors = PlannerEditorColors(theme)
            assertEquals(theme.background, colors.page)
            assertEquals(theme.heading, colors.heading)
            assertEquals(theme.ink, colors.ink)
            assertEquals(theme.muted, colors.muted)
            assertEquals(theme.accent, colors.accent)
            assertEquals(theme.edge, colors.edge)
            assertNotEquals(colors.page, colors.surface)
            assertNotEquals(colors.surface, colors.field)
            assertEquals(255, colors.field ushr 24)
        }
    }
}
