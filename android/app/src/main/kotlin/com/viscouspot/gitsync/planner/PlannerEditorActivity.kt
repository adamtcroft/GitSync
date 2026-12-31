package com.viscouspot.gitsync.planner

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.text.InputType
import android.graphics.Typeface
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.viscouspot.gitsync.R
import java.io.File

//////////////////////////////////////////////////////////////////////////////
// Daily page editor
//
// The editor keeps the file it opened and its original contents. Before
// saving, it checks for changes made by a sync or another editor.
//////////////////////////////////////////////////////////////////////////////

class PlannerEditorActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var page: File
    private var original = ""
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        page = savedInstanceState?.getString("page")?.let(::File)
            ?: PlannerPages.page(PlannerPages.root(this, widgetId))
        setContentView(R.layout.planner_editor)
        findViewById<TextView>(R.id.planner_filename).text = page.name
        editor = findViewById(R.id.planner_text)
        editor.typeface = Typeface.MONOSPACE
        editor.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

        if (savedInstanceState != null && savedInstanceState.containsKey("original")) {
            original = savedInstanceState.getString("original").orEmpty()
            editor.setText(savedInstanceState.getString("draft").orEmpty())
        } else {
            try {
                require(page.isFile) { "Today's page was not found. Check the planner folder and sync." }
                require(page.length() <= 512 * 1024) { "This page is too large to edit here." }
                original = page.readText()
                editor.setText(original)
            } catch (error: Exception) {
                editor.isEnabled = false
                findViewById<Button>(R.id.planner_save).isEnabled = false
                AlertDialog.Builder(this).setMessage(error.message ?: "Could not read the page.")
                    .setPositiveButton("Close") { _, _ -> finish() }.show()
            }
        }
        findViewById<Button>(R.id.planner_save).setOnClickListener { save() }
        findViewById<Button>(R.id.planner_close).setOnClickListener { onBackPressed() }
    }

    private fun save() {
        try {
            val draft = editor.text.toString()
            if (!PlannerPageFile.saveIfUnchanged(page, original, draft)) {
                AlertDialog.Builder(this)
                    .setTitle("Page changed")
                    .setMessage("The file changed while you were editing. Your draft is still here. Copy any changes you need before loading the latest file.")
                    .setNegativeButton("Keep editing", null)
                    .setPositiveButton("Load latest") { _, _ ->
                        try {
                            original = page.readText()
                            editor.setText(original)
                        } catch (_: Exception) {
                            Toast.makeText(this, "Could not read the page", Toast.LENGTH_LONG).show()
                        }
                    }.show()
                return
            }
            PlannerWidget.updateAll(this)
            Toast.makeText(this, "Planner page saved", Toast.LENGTH_SHORT).show()
            finish()
        } catch (error: Exception) {
            AlertDialog.Builder(this).setTitle("Could not save")
                .setMessage(error.message ?: "Check storage access and try again.")
                .setPositiveButton("OK", null).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::page.isInitialized && ::editor.isInitialized) {
            outState.putString("page", page.path)
            outState.putString("original", original)
            outState.putString("draft", editor.text.toString())
        }
    }

    @Deprecated("Uses the platform back button for older Android versions")
    override fun onBackPressed() {
        if (::editor.isInitialized && editor.text.toString() != original) {
            AlertDialog.Builder(this).setTitle("Discard changes?")
                .setNegativeButton("Keep editing", null)
                .setPositiveButton("Discard") { _, _ -> finish() }.show()
        } else {
            super.onBackPressed()
        }
    }
}
