package com.viscouspot.gitsync.planner

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import es.antonborri.home_widget.HomeWidgetBackgroundIntent
import java.io.File
import java.util.UUID

//////////////////////////////////////////////////////////////////////////////
// Planner pull and push
//
// Only the private widget receiver and successful editor saves issue requests.
// Each request has a token and page path so uploads stay scoped while later
// saves wait behind an active sync.
//////////////////////////////////////////////////////////////////////////////

class PlannerSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) PlannerSyncRequests.enqueue(context, id)
    }
}

object PlannerSyncRequests {
    private fun prefs(context: Context) = context.getSharedPreferences("HomeWidgetPreferences", Context.MODE_PRIVATE)

    fun status(context: Context, id: Int): String {
        val storage = prefs(context)
        val token = storage.getString("planner_sync_request_$id", null) ?: return ""
        val result = storage.getString("planner_sync_result_$token", null)
        if (result != null) return result
        val elapsed = System.currentTimeMillis() - storage.getLong("planner_sync_started_$id", 0)
        return if (elapsed in 0..300_000) "Syncing…" else "Sync unconfirmed. Tap Pull/Push to retry."
    }

    fun enqueue(
        context: Context,
        id: Int,
        page: File = PlannerPages.page(PlannerPages.root(context, id), PlannerPages.selectedDate(context, id)),
    ) {
        val token = UUID.randomUUID().toString()
        val storage = prefs(context)
        val previous = storage.getString("planner_sync_request_$id", null)
        storage.edit().remove("planner_sync_result_$previous")
            .putString("planner_sync_request_$id", token)
            .putLong("planner_sync_started_$id", System.currentTimeMillis()).apply()
        val uri = Uri.Builder().scheme("planner-sync").authority("run")
            .appendQueryParameter("homeWidget", "")
            .appendQueryParameter("root", PlannerPages.root(context, id))
            .appendQueryParameter("page", page.absolutePath)
            .appendQueryParameter("widget", id.toString())
            .appendQueryParameter("request", token).build()
        try {
            HomeWidgetBackgroundIntent.getBroadcast(context, uri).send()
        } catch (_: Exception) {
            storage.edit().putString("planner_sync_result_$token", "Could not start GitSync").apply()
        }
        PlannerWidget.updateAll(context)
    }

    fun remove(context: Context, id: Int) {
        val storage = prefs(context)
        val token = storage.getString("planner_sync_request_$id", null)
        storage.edit().remove("planner_sync_request_$id").remove("planner_sync_result_$token")
            .remove("planner_sync_started_$id").apply()
    }
}
