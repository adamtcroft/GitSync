package com.viscouspot.gitsync.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

//////////////////////////////////////////////////////////////////////////////
// Widget appearance choices
//
// Stored opacity values map to the available background resources, including
// when an older or invalid preference is read.
//////////////////////////////////////////////////////////////////////////////

class PlannerWidgetAppearanceTest {
    @Test fun opacityUsesNearestSupportedLevel() {
        assertEquals(60, PlannerWidgetAppearance.clampOpacity(0))
        assertEquals(80, PlannerWidgetAppearance.clampOpacity(82))
        assertEquals(100, PlannerWidgetAppearance.clampOpacity(200))
        assertEquals(100, PlannerWidgetAppearance().opacity)
    }

    @Test fun themesHaveDistinctBackgroundsAtEachOpacity() {
        for (opacity in PlannerWidgetAppearance.levels) {
            val backgrounds = PlannerWidgetTheme.values().map { it.drawable(opacity) }
            assertEquals(PlannerWidgetTheme.values().size, backgrounds.distinct().size)
        }
        for (theme in PlannerWidgetTheme.values()) {
            assertNotEquals(theme.drawable(60), theme.drawable(100))
        }
    }
}
