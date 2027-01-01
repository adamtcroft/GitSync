package com.viscouspot.gitsync.planner

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

//////////////////////////////////////////////////////////////////////////////
// Daily page editor
//
// Sections and checkboxes edit the same document as the plain-text view.
// The original file is checked again before saving to protect sync changes.
//////////////////////////////////////////////////////////////////////////////

class PlannerEditorActivity : Activity() {
    private lateinit var colors: PlannerEditorColors
    private lateinit var page: File
    private lateinit var document: PlannerDocument
    private lateinit var root: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var body: LinearLayout
    private var rawEditor: EditText? = null
    private var original = ""
    private var rawMode = false
    private var failed = false

    private fun dp(value: Int) = PlannerDesign.dp(this, value)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        colors = PlannerEditorColors(PlannerWidgetAppearance.load(this, widgetId).theme)
        page = savedInstanceState?.getString("page")?.let(::File)
            ?: PlannerPages.page(PlannerPages.root(this, widgetId))
        try {
            if (savedInstanceState?.containsKey("original") == true) {
                original = savedInstanceState.getString("original").orEmpty()
                document = PlannerDocument.parse(savedInstanceState.getString("draft").orEmpty())
                rawMode = savedInstanceState.getBoolean("raw")
            } else {
                require(page.isFile) { "Today's page was not found. Check the planner folder and sync." }
                require(page.length() <= 512 * 1024) { "This page is too large to edit here." }
                original = page.readText()
                document = PlannerDocument.parse(original)
            }
        } catch (error: Exception) {
            failed = true
            AlertDialog.Builder(this).setTitle("Page unavailable")
                .setMessage(error.message ?: "Could not read the planner page.")
                .setPositiveButton("Close") { _, _ -> finish() }
                .setOnCancelListener { finish() }.showWithPlannerColors()
            return
        }

        // On Android 15 and later, content can extend behind the system bars.
        // Apply the bars and keyboard insets to the shell exactly once.
        window.statusBarColor = colors.page
        window.navigationBarColor = colors.page
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        buildShell()
    }

    private fun buildShell() {
        root = PlannerDesign.column(this).apply {
            setBackgroundColor(colors.page)
            isFocusableInTouchMode = true
            if (Build.VERSION.SDK_INT >= 30) {
                setOnApplyWindowInsetsListener { view, insets ->
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                    insets
                }
            }
        }
        setContentView(root)
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            PlannerDesign.padding(this@PlannerEditorActivity, this, 16, 12)
        }
        val heading = PlannerDesign.column(this)
        heading.addView(PlannerDesign.label(this, "Daily planner", 24f, colors.heading, true))
        heading.addView(PlannerDesign.label(this, pageDate(), 14f, colors.muted).apply {
            setPadding(0, dp(4), 0, 0)
        })
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        val mode = PlannerDesign.button(this, if (rawMode) "Sections" else "Text", colors = colors) { switchMode() }
        mode.contentDescription = if (rawMode) "Show sections" else "Edit plain text"
        header.addView(mode, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        val close = PlannerDesign.button(this, "×", colors = colors) { onBackPressed() }
        close.textSize = 24f
        close.contentDescription = "Close editor"
        header.addView(close, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(header)

        scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
        }
        body = PlannerDesign.column(this).apply { PlannerDesign.padding(this@PlannerEditorActivity, this, 16, 8) }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        renderBody()

        val footer = PlannerDesign.column(this).apply {
            setBackgroundColor(colors.page)
            PlannerDesign.padding(this@PlannerEditorActivity, this, 16, 10)
        }
        footer.addView(PlannerDesign.button(this, "Save changes", true, colors) { save() }, LinearLayout.LayoutParams(-1, -2))
        root.addView(footer)
        root.requestFocus()
    }

    private fun pageDate(): String = try {
        val input = SimpleDateFormat("MMMMdd_yyyy", Locale.US).apply { isLenient = false }
        val date = input.parse(page.nameWithoutExtension) ?: throw IllegalArgumentException("Invalid date")
        SimpleDateFormat("EEEE, MMMM d", Locale.US).format(date)
    } catch (_: Exception) {
        page.name
    }

    private fun renderBody(focus: PlannerDocument.Part? = null) {
        body.removeAllViews()
        rawEditor = null
        if (rawMode) {
            val field = editField(document.render(), "Page text", true) { }
            rawEditor = field
            body.addView(field, LinearLayout.LayoutParams(-1, -2))
            return
        }
        for (section in document.sections) {
            val card = PlannerDesign.column(this).apply {
                background = PlannerDesign.shape(this@PlannerEditorActivity, colors.surface, 18, colors.edge)
                PlannerDesign.padding(this@PlannerEditorActivity, this, 14, 14)
            }
            val titleRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            val marker = View(this).apply { background = PlannerDesign.shape(this@PlannerEditorActivity, colors.accent, 3) }
            titleRow.addView(marker, LinearLayout.LayoutParams(dp(4), dp(20)).apply { marginEnd = dp(10) })
            titleRow.addView(PlannerDesign.label(this, section.title, 18f, colors.heading, true),
                LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(titleRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

            for (part in section.parts) {
                when (part) {
                    is PlannerDocument.Gap -> Unit
                    is PlannerDocument.Text -> {
                        val field = editField(part.value, "Add a note", false) { part.value = it }
                        card.addView(field, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
                        if (part === focus) requestFieldFocus(field)
                    }
                    is PlannerDocument.Task -> {
                        val row = LinearLayout(this).apply { gravity = Gravity.TOP }
                        val field = editField(part.label, "Task", false) { part.label = it }
                        val check = CheckBox(this).apply {
                            buttonTintList = ColorStateList.valueOf(colors.accent)
                            isChecked = part.checked
                            contentDescription = "Complete ${part.label}"
                            minWidth = dp(44)
                            minHeight = dp(48)
                        }
                        fun updateTaskStyle() {
                            field.setTextColor(if (part.checked) colors.muted else colors.ink)
                            field.paintFlags = if (part.checked) field.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                                else field.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                        }
                        updateTaskStyle()
                        check.setOnCheckedChangeListener { _, checked ->
                            part.checked = checked
                            updateTaskStyle()
                        }
                        row.addView(check, LinearLayout.LayoutParams(dp(44), dp(48)))
                        row.addView(field, LinearLayout.LayoutParams(0, -2, 1f))
                        card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
                        if (part === focus) requestFieldFocus(field)
                    }
                }
            }
            val isTaskSection = section.title == "Today at a glance" || section.title == "Freeroam"
            val add = PlannerDesign.label(this, if (isTaskSection) "+ Add task" else "+ Add note", 15f, colors.accent, true).apply {
                gravity = Gravity.CENTER_VERTICAL
                minHeight = dp(44)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    val added = if (isTaskSection) section.addTask() else section.addNote()
                    val position = scroll.scrollY
                    renderBody(added)
                    scroll.post { scroll.scrollTo(0, position) }
                }
            }
            card.addView(add)
            body.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
    }

    private fun editField(value: String, hint: String, raw: Boolean, changed: (String) -> Unit): EditText =
        EditText(this).apply {
            textSize = 16f
            setTextColor(colors.ink)
            setHintTextColor(colors.muted)
            highlightColor = (colors.accent and 0x00FFFFFF) or 0x55000000
            if (Build.VERSION.SDK_INT >= 29) {
                textCursorDrawable = PlannerDesign.shape(this@PlannerEditorActivity, colors.accent, 2).apply {
                    setSize(dp(2), dp(20))
                }
            }
            this.hint = hint
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            if (raw) typeface = Typeface.MONOSPACE
            minHeight = dp(44)
            PlannerDesign.padding(this@PlannerEditorActivity, this, 10, 10)
            background = PlannerDesign.shape(this@PlannerEditorActivity, colors.field, 10)
            setText(value)
            setSelection(0)
            onFocusChangeListener = View.OnFocusChangeListener { _, focused ->
                background = PlannerDesign.shape(this@PlannerEditorActivity, colors.field, 10,
                    if (focused) colors.accent else null)
                PlannerDesign.padding(this@PlannerEditorActivity, this, 10, 10)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed(s.toString()) }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }

    private fun requestFieldFocus(field: EditText) {
        field.post {
            field.requestFocus()
            field.setSelection(field.text.length)
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun currentDraft(): String = if (rawMode) rawEditor?.text?.toString() ?: document.render() else document.render()

    private fun switchMode() {
        val draft = currentDraft()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(root.windowToken, 0)
        document = PlannerDocument.parse(draft)
        rawMode = !rawMode
        root.removeAllViews()
        buildShell()
    }

    private fun save() {
        try {
            if (!PlannerPageFile.saveIfUnchanged(page, original, currentDraft())) {
                AlertDialog.Builder(this).setTitle("Page changed")
                    .setMessage("The file changed while you were editing. Your draft is still here. Copy any changes you need before loading the latest file.")
                    .setNegativeButton("Keep editing", null)
                    .setPositiveButton("Load latest") { _, _ ->
                        try {
                            original = page.readText()
                            document = PlannerDocument.parse(original)
                            root.removeAllViews()
                            buildShell()
                        } catch (_: Exception) {
                            Toast.makeText(this, "Could not read the page", Toast.LENGTH_LONG).show()
                        }
                    }.showWithPlannerColors()
                return
            }
            PlannerWidget.updateAll(this)
            Toast.makeText(this, "Planner page saved", Toast.LENGTH_SHORT).show()
            finish()
        } catch (error: Exception) {
            AlertDialog.Builder(this).setTitle("Could not save")
                .setMessage(error.message ?: "Check storage access and try again.")
                .setPositiveButton("OK", null).showWithPlannerColors()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::page.isInitialized && ::document.isInitialized) {
            outState.putString("page", page.path)
            outState.putString("original", original)
            outState.putString("draft", currentDraft())
            outState.putBoolean("raw", rawMode)
        }
    }

    private fun AlertDialog.Builder.showWithPlannerColors(): AlertDialog =
        create().apply {
            setOnShowListener {
                for (button in listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)) {
                    getButton(button)?.setTextColor(colors.accent)
                }
            }
            show()
        }

    @Deprecated("Uses the platform back button for older Android versions")
    override fun onBackPressed() {
        if (!failed && ::document.isInitialized && currentDraft() != original) {
            AlertDialog.Builder(this).setTitle("Discard changes?")
                .setNegativeButton("Keep editing", null)
                .setPositiveButton("Discard") { _, _ -> finish() }.showWithPlannerColors()
        } else super.onBackPressed()
    }
}
