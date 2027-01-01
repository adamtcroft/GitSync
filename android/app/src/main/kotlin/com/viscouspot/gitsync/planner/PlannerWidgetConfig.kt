package com.viscouspot.gitsync.planner

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.WindowInsets
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.viscouspot.gitsync.R
import java.io.File

//////////////////////////////////////////////////////////////////////////////
// Planner folder settings
//
// Each widget remembers its own planner folder. The folder is shared storage
// so GitSync and the planner editor can read the same files.
//////////////////////////////////////////////////////////////////////////////

class PlannerWidgetConfig : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED)
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        setContentView(R.layout.planner_config)
        if (Build.VERSION.SDK_INT >= 30) {
            findViewById<View>(R.id.planner_config_root).setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                view.setPadding(bars.left + PlannerDesign.dp(this, 20), bars.top + PlannerDesign.dp(this, 20),
                    bars.right + PlannerDesign.dp(this, 20), bars.bottom + PlannerDesign.dp(this, 20))
                insets
            }
        }
        val root = findViewById<EditText>(R.id.planner_root)
        root.setText(PlannerPages.root(this, widgetId))
        val status = findViewById<TextView>(R.id.planner_config_status)
        val access = findViewById<Button>(R.id.planner_access)
        access.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        }
        findViewById<Button>(R.id.planner_config_save).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                status.text = "Allow file access first."
                return@setOnClickListener
            }
            val folder = File(root.text.toString().trim())
            if (!folder.isAbsolute || !folder.isDirectory) {
                status.text = "Enter an existing planner folder."
                return@setOnClickListener
            }
            PlannerPages.saveRoot(this, widgetId, folder.path)
            PlannerWidget.updateAll(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            findViewById<Button>(R.id.planner_access)?.isEnabled = !Environment.isExternalStorageManager()
        }
    }
}
