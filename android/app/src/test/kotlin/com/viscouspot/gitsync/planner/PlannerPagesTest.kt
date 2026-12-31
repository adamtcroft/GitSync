package com.viscouspot.gitsync.planner

import java.io.File
import java.util.GregorianCalendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

//////////////////////////////////////////////////////////////////////////////
// Planner paths and saves
//
// Check the year boundary and protect edits made by another process between
// opening and saving a daily page.
//////////////////////////////////////////////////////////////////////////////

class PlannerPagesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun weekUsesMondaysYearAndMonth() {
        val date = GregorianCalendar(TimeZone.getTimeZone("America/Los_Angeles")).apply {
            clear()
            set(2027, 0, 1, 0, 15)
        }
        assertEquals(
            File("/planner/2026/12_December/WeekOfDecember28/January01_2027.ap"),
            PlannerPages.page("/planner", date)
        )
        date.set(2027, 0, 4)
        assertEquals(
            File("/planner/2027/01_January/WeekOfJanuary04/January04_2027.ap"),
            PlannerPages.page("/planner", date)
        )
    }

    @Test fun savePreservesChangesFromAnotherEditor() {
        val page = folder.newFile("day.ap")
        page.writeText("[] First\n")
        assertTrue(PlannerPageFile.saveIfUnchanged(page, "[] First\n", "[X] First\n"))
        page.writeText("Changed by sync\n")
        assertFalse(PlannerPageFile.saveIfUnchanged(page, "[X] First\n", "My draft\n"))
        assertEquals("Changed by sync\n", page.readText())
        assertEquals(listOf("day.ap"), folder.root.list()!!.toList())
    }
}
