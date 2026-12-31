package com.viscouspot.gitsync.planner

import android.content.Context
import android.os.Environment
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

//////////////////////////////////////////////////////////////////////////////
// Daily planner paths
//
// A week lives under the month and year of its Monday. Daily files use
// their own date in the filename, even when the week crosses a month.
//////////////////////////////////////////////////////////////////////////////

object PlannerPages {
    private const val PREFS = "planner_widget"

    fun defaultRoot(): String = File(Environment.getExternalStorageDirectory(), "Git/Documents/Planner").path

    fun root(context: Context, widgetId: Int): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("root_$widgetId", null) ?: defaultRoot()

    fun saveRoot(context: Context, widgetId: Int, root: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("root_$widgetId", root).apply()
    }

    fun removeRoot(context: Context, widgetId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("root_$widgetId").apply()
    }

    fun page(root: String, date: Calendar = Calendar.getInstance()): File {
        val monday = date.clone() as Calendar
        val daysSinceMonday = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7
        monday.add(Calendar.DAY_OF_MONTH, -daysSinceMonday)
        val year = format(monday, "yyyy")
        val month = format(monday, "MM_MMMM")
        val week = "WeekOf" + format(monday, "MMMMdd")
        val name = format(date, "MMMMdd_yyyy") + ".ap"
        return File(File(File(File(root, year), month), week), name)
    }

    fun label(date: Calendar = Calendar.getInstance()): String = format(date, "EEEE, MMMM d")

    private fun format(date: Calendar, pattern: String): String =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = date.timeZone }.format(date.time)
}
