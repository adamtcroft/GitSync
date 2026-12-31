package com.viscouspot.gitsync.planner

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.viscouspot.gitsync.R

//////////////////////////////////////////////////////////////////////////////
// Planner widget rows
//
// Each line is a row so the launcher can scroll through the whole page.
// The row tap opens the full editor without changing the file.
//////////////////////////////////////////////////////////////////////////////

class PlannerRowsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return PlannerRowsFactory(applicationContext, id)
    }
}

private class PlannerRowsFactory(private val context: android.content.Context, private val id: Int) :
    RemoteViewsService.RemoteViewsFactory {
    private var lines: List<String> = emptyList()

    override fun onCreate() = load()
    override fun onDataSetChanged() = load()
    override fun onDestroy() { lines = emptyList() }
    override fun getCount(): Int = lines.size
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
    override fun getLoadingView(): RemoteViews? = null

    private fun load() {
        val page = PlannerPages.page(PlannerPages.root(context, id))
        lines = try {
            if (page.isFile) page.readLines() else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun getViewAt(position: Int): RemoteViews {
        val line = lines.getOrNull(position).orEmpty()
        return RemoteViews(context.packageName, R.layout.planner_widget_row).apply {
            setTextViewText(R.id.planner_line, if (line.isBlank()) " " else line)
            setOnClickFillInIntent(R.id.planner_line, Intent())
        }
    }
}
