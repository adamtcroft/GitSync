package com.viscouspot.gitsync.planner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.viscouspot.gitsync.R
import java.util.Calendar

//////////////////////////////////////////////////////////////////////////////
// Today's planner widget
//
// The widget and editor read the same daily file. Each widget keeps its own
// selected day until midnight. Android reserves horizontal home-screen swipes,
// so the widget uses date buttons for navigation.
//////////////////////////////////////////////////////////////////////////////

class PlannerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach {
            PlannerPages.removeRoot(context, it)
            PlannerWidgetAppearance.remove(context, it)
            PlannerSyncRequests.remove(context, it)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            PREVIOUS, NEXT, TODAY -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val today = Calendar.getInstance()
                val selected = PlannerPages.selectedDate(context, id, today)
                val date = when (intent.action) {
                    PREVIOUS -> PlannerPages.day(selected, -1)
                    NEXT -> PlannerPages.day(selected, 1)
                    else -> today
                }
                PlannerPages.selectDate(context, id, date, today)
                update(context, AppWidgetManager.getInstance(context), id)
            }
            REFRESH, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> updateAll(context)
        }
    }

    companion object {
        private const val REFRESH = "com.viscouspot.gitsync.planner.REFRESH"
        private const val PREVIOUS = "com.viscouspot.gitsync.planner.PREVIOUS"
        private const val NEXT = "com.viscouspot.gitsync.planner.NEXT"
        private const val TODAY = "com.viscouspot.gitsync.planner.TODAY"
        const val EXTRA_DATE = "planner_date"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlannerWidget::class.java))
            ids.forEach { update(context, manager, it) }
        }

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val root = PlannerPages.root(context, id)
            val date = PlannerPages.selectedDate(context, id)
            val page = PlannerPages.page(root, date)
            val appearance = PlannerWidgetAppearance.load(context, id)
            val theme = appearance.theme
            val views = RemoteViews(context.packageName, R.layout.planner_widget)
            views.setInt(R.id.planner_widget_root, "setBackgroundResource", theme.drawable(appearance.opacity))
            views.setTextColor(R.id.planner_widget_label, theme.muted)
            views.setTextColor(R.id.planner_date, theme.heading)
            views.setTextColor(R.id.planner_edit, theme.accent)
            views.setTextColor(R.id.planner_refresh, theme.muted)
            views.setTextColor(R.id.planner_settings, theme.muted)
            views.setTextColor(R.id.planner_status, theme.muted)
            views.setTextColor(R.id.planner_previous, theme.accent)
            views.setTextColor(R.id.planner_next, theme.accent)
            views.setTextColor(R.id.planner_today, theme.muted)
            views.setTextColor(R.id.planner_add_task, theme.accent)
            views.setTextColor(R.id.planner_push, theme.accent)
            views.setTextColor(R.id.planner_pull, theme.accent)
            views.setTextColor(R.id.planner_sync_status, theme.muted)
            val syncStatus = PlannerSyncRequests.status(context, id)
            views.setTextViewText(R.id.planner_sync_status, syncStatus)
            views.setViewVisibility(R.id.planner_sync_status, if (syncStatus.isEmpty()) View.GONE else View.VISIBLE)
            views.setTextViewText(R.id.planner_date, PlannerPages.label(date))
            views.setTextViewText(R.id.planner_status, if (page.isFile) "Page is empty or cannot be read." else "Page unavailable. Check the folder or sync.")
            val adapter = Intent(context, PlannerRowsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse("gitsync-planner://rows/$id")
            }
            views.setRemoteAdapter(R.id.planner_rows, adapter)
            views.setEmptyView(R.id.planner_rows, R.id.planner_status)
            val edit = Intent(context, PlannerEditorActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(EXTRA_DATE, PlannerPages.dateKey(date))
                data = Uri.parse("gitsync-planner://edit/$id/${PlannerPages.dateKey(date)}")
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            for ((view, action) in listOf(R.id.planner_previous to PREVIOUS, R.id.planner_next to NEXT, R.id.planner_today to TODAY)) {
                val navigate = Intent(context, PlannerWidget::class.java).apply {
                    this.action = action
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    data = Uri.parse("gitsync-planner://navigate/$id/$action")
                }
                views.setOnClickPendingIntent(view, PendingIntent.getBroadcast(context, id, navigate, flags))
            }
            views.setOnClickPendingIntent(R.id.planner_edit, PendingIntent.getActivity(context, id, edit, flags))
            val addTask = Intent(edit).apply {
                putExtra(PlannerEditorActivity.EXTRA_ADD_TASK, true)
                data = Uri.parse("gitsync-planner://add/$id/${PlannerPages.dateKey(date)}")
            }
            views.setOnClickPendingIntent(R.id.planner_add_task, PendingIntent.getActivity(context, id, addTask, flags))
            for ((view, operation) in listOf(R.id.planner_push to "push", R.id.planner_pull to "pull")) {
                val sync = PlannerSyncRequests.intent(context, id, operation)
                views.setOnClickPendingIntent(view, PendingIntent.getActivity(context, id, sync, flags))
            }
            val template = PendingIntent.getActivity(
                context, id, Intent(edit).apply { data = Uri.parse("gitsync-planner://row/$id/${PlannerPages.dateKey(date)}") },
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            )
            views.setPendingIntentTemplate(R.id.planner_rows, template)
            val refresh = Intent(context, PlannerWidget::class.java).apply {
                action = REFRESH
                data = Uri.parse("gitsync-planner://refresh/$id")
            }
            views.setOnClickPendingIntent(R.id.planner_refresh, PendingIntent.getBroadcast(context, id, refresh, flags))
            val settings = Intent(context, PlannerWidgetConfig::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse("gitsync-planner://settings/$id")
            }
            views.setOnClickPendingIntent(R.id.planner_settings, PendingIntent.getActivity(context, id, settings, flags))
            manager.updateAppWidget(id, views)
            manager.notifyAppWidgetViewDataChanged(id, R.id.planner_rows)
        }
    }
}
