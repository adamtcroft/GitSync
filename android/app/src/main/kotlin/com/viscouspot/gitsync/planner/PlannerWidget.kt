package com.viscouspot.gitsync.planner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.viscouspot.gitsync.R
import java.io.File

//////////////////////////////////////////////////////////////////////////////
// Today's planner widget
//
// The widget reads the same shared file as the editor. Android refreshes the
// list periodically, on date changes, and when the user taps Refresh.
//////////////////////////////////////////////////////////////////////////////

class PlannerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach {
            PlannerPages.removeRoot(context, it)
            PlannerWidgetAppearance.remove(context, it)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            REFRESH, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> updateAll(context)
        }
    }

    companion object {
        private const val REFRESH = "com.viscouspot.gitsync.planner.REFRESH"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlannerWidget::class.java))
            ids.forEach { update(context, manager, it) }
        }

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val root = PlannerPages.root(context, id)
            val page = PlannerPages.page(root)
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
            views.setTextViewText(R.id.planner_date, PlannerPages.label())
            views.setTextViewText(R.id.planner_status, if (page.isFile) "Page is empty or cannot be read." else "Page unavailable. Check the folder or sync.")
            val adapter = Intent(context, PlannerRowsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse("gitsync-planner://rows/$id")
            }
            views.setRemoteAdapter(R.id.planner_rows, adapter)
            views.setEmptyView(R.id.planner_rows, R.id.planner_status)
            val edit = Intent(context, PlannerEditorActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse("gitsync-planner://edit/$id")
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            views.setOnClickPendingIntent(R.id.planner_edit, PendingIntent.getActivity(context, id, edit, flags))
            val template = PendingIntent.getActivity(
                context, id, edit,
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
