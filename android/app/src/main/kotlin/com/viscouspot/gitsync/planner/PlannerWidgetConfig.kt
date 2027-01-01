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
import android.widget.LinearLayout
import android.widget.SeekBar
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
    private var appearance = PlannerWidgetAppearance()
    private val themeButtons = mutableMapOf<PlannerWidgetTheme, TextView>()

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
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        appearance = if (savedInstanceState == null) PlannerWidgetAppearance.load(this, widgetId)
            else PlannerWidgetAppearance(
                PlannerWidgetTheme.values().firstOrNull { it.name == savedInstanceState.getString("theme") }
                    ?: PlannerWidgetTheme.AMBER, savedInstanceState.getInt("opacity", 100))
        setupAppearance()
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
            PlannerWidgetAppearance.save(this, widgetId, appearance)
            PlannerWidget.updateAll(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }

    private fun setupAppearance() {
        val options = findViewById<LinearLayout>(R.id.planner_theme_options)
        val themes = PlannerWidgetTheme.values().toList()
        for (pair in themes.chunked(2)) {
            val row = LinearLayout(this)
            for (theme in pair) {
                val button = PlannerDesign.button(this, theme.label) {
                    appearance = appearance.copy(theme = theme)
                    showAppearance()
                }
                themeButtons[theme] = button
                row.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginEnd = PlannerDesign.dp(this@PlannerWidgetConfig, 6)
                    bottomMargin = PlannerDesign.dp(this@PlannerWidgetConfig, 6)
                })
            }
            options.addView(row)
        }
        val slider = findViewById<SeekBar>(R.id.planner_opacity)
        slider.progress = PlannerWidgetAppearance.opacityIndex(appearance.opacity)
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    appearance = appearance.copy(opacity = PlannerWidgetAppearance.levels[progress])
                    showAppearance()
                }
            }
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
        showAppearance()
    }

    private fun showAppearance() {
        val theme = appearance.theme
        for ((option, button) in themeButtons) {
            val selected = option == theme
            button.isSelected = selected
            button.background = PlannerDesign.shape(this, if (selected) option.background else PlannerDesign.surface,
                14, if (selected) option.accent else PlannerDesign.edge)
            button.setTextColor(if (selected) option.accent else PlannerDesign.ink)
        }
        findViewById<TextView>(R.id.planner_opacity_label).text = "Background opacity  ${appearance.opacity}%"
        val preview = findViewById<LinearLayout>(R.id.planner_preview)
        preview.background = PlannerDesign.shape(this, theme.translucentBackground(appearance.opacity), 22, theme.edge)
        findViewById<TextView>(R.id.planner_preview_label).setTextColor(theme.muted)
        findViewById<TextView>(R.id.planner_preview_title).setTextColor(theme.accent)
        findViewById<TextView>(R.id.planner_preview_text).setTextColor(theme.ink)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("theme", appearance.theme.name)
        outState.putInt("opacity", appearance.opacity)
    }

    override fun onResume() {
        super.onResume()
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            findViewById<Button>(R.id.planner_access)?.isEnabled = !Environment.isExternalStorageManager()
        }
    }
}
