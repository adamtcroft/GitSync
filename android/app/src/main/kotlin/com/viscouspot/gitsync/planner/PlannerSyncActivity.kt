package com.viscouspot.gitsync.planner

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import es.antonborri.home_widget.HomeWidgetBackgroundIntent
import java.util.UUID

//////////////////////////////////////////////////////////////////////////////
// Planner repository actions
//
// The widget and editor use the same confirmation and GitSync background
// callback. The request ID keeps an older result from replacing a newer one.
//////////////////////////////////////////////////////////////////////////////

object PlannerSyncRequests {
    private const val PREFS = "HomeWidgetPreferences"
    const val RUNNING = "Working..."
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun intent(context: Context, id: Int, operation: String) = Intent(context, PlannerSyncActivity::class.java).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        putExtra("operation", operation)
        data = Uri.parse("gitsync-planner://sync/$id/$operation")
    }

    fun status(context: Context, id: Int): String = prefs(context).getString("planner_sync_status_$id", "").orEmpty()

    fun isRunning(context: Context, id: Int): Boolean {
        val started = prefs(context).getLong("planner_sync_started_$id", 0)
        return status(context, id) == RUNNING && System.currentTimeMillis() - started in 0..300_000
    }

    fun begin(context: Context, id: Int, token: String) {
        prefs(context).edit().putString("planner_sync_request_$id", token)
            .putString("planner_sync_status_$id", RUNNING)
            .putLong("planner_sync_started_$id", System.currentTimeMillis()).commit()
    }

    fun remove(context: Context, id: Int) {
        prefs(context).edit().remove("planner_sync_request_$id").remove("planner_sync_status_$id")
            .remove("planner_sync_started_$id").apply()
    }
}

class PlannerSyncActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var dialog: AlertDialog? = null
    private var token: String? = null
    private var started = 0L
    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    private var operation = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        operation = intent.getStringExtra("operation").orEmpty()
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || operation !in listOf("push", "pull")) {
            finish()
            return
        }
        token = savedInstanceState?.getString("token")
        started = savedInstanceState?.getLong("started") ?: 0L
        if (token != null) showProgress() else confirm()
    }

    private fun confirm() {
        if (PlannerSyncRequests.isRunning(this, id)) {
            showResult("GitSync is already working on this planner repository.")
            return
        }
        val title = if (operation == "push") "Push planner repository?" else "Pull planner repository?"
        val message = if (operation == "push") {
            "GitSync will commit and push all pending changes in the repository containing this planner folder."
        } else {
            "GitSync will pull remote changes into the repository containing this planner folder."
        }
        dialog = AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setPositiveButton(if (operation == "push") "Push" else "Pull") { _, _ -> startSync() }
            .setOnCancelListener { finish() }.show()
    }

    private fun startSync() {
        token = UUID.randomUUID().toString()
        started = SystemClock.elapsedRealtime()
        PlannerSyncRequests.begin(this, id, token!!)
        PlannerWidget.updateAll(this)
        val uri = Uri.Builder().scheme("planner-sync").authority("run")
            .appendQueryParameter("homeWidget", "")
            .appendQueryParameter("operation", operation)
            .appendQueryParameter("root", PlannerPages.root(this, id))
            .appendQueryParameter("widget", id.toString())
            .appendQueryParameter("request", token).build()
        try {
            HomeWidgetBackgroundIntent.getBroadcast(this, uri).send()
            showProgress()
        } catch (_: Exception) {
            getSharedPreferences("HomeWidgetPreferences", Context.MODE_PRIVATE).edit()
                .putString("planner_sync_status_$id", "Could not start GitSync").apply()
            PlannerWidget.updateAll(this)
            showResult("Could not start GitSync. Open the app and try again.")
        }
    }

    private val checkStatus = object : Runnable {
        override fun run() {
            val status = PlannerSyncRequests.status(this@PlannerSyncActivity, id)
            when {
                status != PlannerSyncRequests.RUNNING -> showResult(status.ifEmpty { "GitSync did not report a result." })
                SystemClock.elapsedRealtime() - started > 120_000 ->
                    showResult("GitSync is still working. Check the widget or GitSync for the result.")
                else -> handler.postDelayed(this, 500)
            }
        }
    }

    private fun showProgress() {
        dialog?.dismiss()
        dialog = AlertDialog.Builder(this).setTitle(if (operation == "push") "Pushing" else "Pulling")
            .setMessage("Waiting for GitSync...").setCancelable(false).show()
        handler.post(checkStatus)
    }

    private fun showResult(message: String) {
        dialog?.dismiss()
        dialog = AlertDialog.Builder(this).setTitle("Planner sync").setMessage(message)
            .setPositiveButton("Close") { _, _ -> setResult(RESULT_OK); finish() }
            .setOnCancelListener { setResult(RESULT_OK); finish() }.show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("token", token)
        outState.putLong("started", started)
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkStatus)
        dialog?.dismiss()
        super.onDestroy()
    }
}
