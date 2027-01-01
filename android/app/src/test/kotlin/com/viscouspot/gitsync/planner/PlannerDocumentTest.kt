package com.viscouspot.gitsync.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

//////////////////////////////////////////////////////////////////////////////
// Section editing
//
// The structured editor must preserve unfamiliar text and line endings when
// nothing changes, and alter only the task the user checks.
//////////////////////////////////////////////////////////////////////////////

class PlannerDocumentTest {
    @Test fun preservesUnfamiliarTextAndWindowsLineEndings() {
        val page = "[Top 3 Results for the Week]\r\n1. A\r\n\r\nFreeroam:\r\n[] Read\r\n--------\r\nOther: text"
        assertEquals(page, PlannerDocument.parse(page).render())
    }

    @Test fun editingTaskLeavesOtherTextIntact() {
        val document = PlannerDocument.parse("Freeroam:\n[] Read\n[X] Walk\n\nRewards\nRest")
        val tasks = document.sections.first().parts.filterIsInstance<PlannerDocument.Task>()
        assertFalse(tasks[0].checked)
        assertTrue(tasks[1].checked)
        tasks[0].checked = true
        tasks[0].label = "Read a chapter"
        assertEquals("Freeroam:\n[X] Read a chapter\n[X] Walk\n\nRewards\nRest", document.render())
    }

    @Test fun addingTaskKeepsFollowingSection() {
        val document = PlannerDocument.parse("Freeroam:\n[] Read\n\nRewards\nRest")
        document.sections.first().addTask().label = "Walk"
        assertEquals("Freeroam:\n[] Read\n[] Walk\n\nRewards\nRest", document.render())
    }

    @Test fun quickTaskUsesDailyTasksAndPreservesTheRest() {
        val document = PlannerDocument.parse("Today at a glance:\n[] Read\n\nFreeroam:\n[] Walk\n")
        document.addTask("Call Sam")
        assertEquals("Today at a glance:\n[] Read\n[] Call Sam\n\nFreeroam:\n[] Walk\n", document.render())
    }

    @Test fun quickTaskAddsASectionWhenNoTaskSectionExists() {
        val document = PlannerDocument.parse("A note without a newline")
        document.addTask("Walk")
        assertEquals("A note without a newline\nToday at a glance:\n[] Walk\n", document.render())
    }
}
