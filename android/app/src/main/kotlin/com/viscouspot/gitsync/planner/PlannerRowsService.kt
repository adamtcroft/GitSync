package com.viscouspot.gitsync.planner

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.viscouspot.gitsync.R

//////////////////////////////////////////////////////////////////////////////
// Planner widget rows
//
// Hide empty lines and separators in the preview. Tapping a row still opens
// the complete page, including its original spacing and separators.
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
    override fun getViewTypeCount(): Int = 2
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
    override fun getLoadingView(): RemoteViews? = null

    private fun load() {
        val page = PlannerPages.page(PlannerPages.root(context, id), PlannerPages.selectedDate(context, id))
        lines = try {
            if (page.isFile) page.readLines().filter { it.isNotBlank() && !it.trim().matches(Regex("-{3,}")) }
            else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun getViewAt(position: Int): RemoteViews {
        val line = lines.getOrNull(position).orEmpty()
        val title = PlannerDocument.headingTitle(line)
        val display = title ?: line.trimStart().replaceFirst(Regex("^\\[([xX])\\]"), "☑")
            .replaceFirst(Regex("^\\[ ?\\]"), "☐")
        val theme = PlannerWidgetAppearance.load(context, id).theme
        return RemoteViews(context.packageName, if (title == null) R.layout.planner_widget_row else R.layout.planner_widget_heading).apply {
            setTextViewText(R.id.planner_line, display)
            setTextColor(R.id.planner_line, when {
                title != null -> theme.accent
                line.trimStart().startsWith("[X]", ignoreCase = true) -> theme.muted
                else -> theme.ink
            })
            setOnClickFillInIntent(R.id.planner_line, Intent())
        }
    }
}
