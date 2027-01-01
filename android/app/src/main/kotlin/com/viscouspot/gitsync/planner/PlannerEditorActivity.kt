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
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Calendar
import kotlin.math.abs

//////////////////////////////////////////////////////////////////////////////
// Daily page editor
//
// Sections and checkboxes edit the same document as the plain-text view.
// The original file is checked again before saving to protect sync changes.
//////////////////////////////////////////////////////////////////////////////

class PlannerEditorActivity : Activity() {
    companion object {
        const val EXTRA_ADD_TASK = "planner_add_task"
        private const val SYNC_REQUEST = 41
    }

    private lateinit var colors: PlannerEditorColors
    private lateinit var plannerRoot: String
    private lateinit var selectedDate: Calendar
    private lateinit var page: File
    private lateinit var document: PlannerDocument
    private lateinit var root: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var body: LinearLayout
    private var rawEditor: EditText? = null
    private var original = ""
    private var rawMode = false
    private var pageError: String? = null
    private var touchX = 0f
    private var touchY = 0f
    private var touchTime = 0L
    private var swipe = false
    private var editingTouch = false
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var taskDialog: AlertDialog? = null
    private var taskInput: EditText? = null

    private fun dp(value: Int) = PlannerDesign.dp(this, value)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        colors = PlannerEditorColors(PlannerWidgetAppearance.load(this, widgetId).theme)
        plannerRoot = PlannerPages.root(this, widgetId)
        selectedDate = PlannerPages.dateFromKey(savedInstanceState?.getString("date"))
            ?: PlannerPages.dateFromKey(intent.getStringExtra(PlannerWidget.EXTRA_DATE))
            ?: PlannerPages.selectedDate(this, widgetId)
        page = PlannerPages.page(plannerRoot, selectedDate)
        if (savedInstanceState?.containsKey("original") == true) {
            original = savedInstanceState.getString("original").orEmpty()
            document = PlannerDocument.parse(savedInstanceState.getString("draft").orEmpty())
            rawMode = savedInstanceState.getBoolean("raw")
            pageError = savedInstanceState.getString("error")
        } else {
            loadPage()
        }

        // On Android 15 and later, content can extend behind the system bars.
        // Apply the bars and keyboard insets to the shell exactly once.
        window.statusBarColor = colors.page
        window.navigationBarColor = colors.page
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        buildShell()
        if (savedInstanceState?.getBoolean("taskDialog") == true) {
            showAddTask(savedInstanceState.getString("taskInput").orEmpty())
        } else if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_ADD_TASK, false)) {
            showAddTask()
        }
    }

    private fun loadPage() {
        page = PlannerPages.page(plannerRoot, selectedDate)
        pageError = null
        original = ""
        try {
            require(page.isFile) { "No planner page was found for this date. Check the folder or sync." }
            require(page.length() <= 512 * 1024) { "This page is too large to edit here." }
            original = page.readText()
        } catch (error: Exception) {
            pageError = error.message ?: "Could not read the planner page."
        }
        document = PlannerDocument.parse(original)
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

        val dates = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            PlannerDesign.padding(this@PlannerEditorActivity, this, 16, 4)
        }
        dates.addView(PlannerDesign.button(this, "‹", colors = colors) { requestDay(-1) }.apply {
            contentDescription = "Previous day"
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        dates.addView(PlannerDesign.button(this, "Today", colors = colors) { requestDate(Calendar.getInstance()) },
            LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8); marginEnd = dp(8) })
        dates.addView(PlannerDesign.button(this, "›", colors = colors) { requestDay(1) }.apply {
            contentDescription = "Next day"
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(dates)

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
        val actions = LinearLayout(this)
        if (pageError == null) {
            actions.addView(PlannerDesign.button(this, "+ Task", colors = colors) { showAddTask() },
                LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        for ((label, operation) in listOf("Push" to "push", "Pull" to "pull")) {
            actions.addView(PlannerDesign.button(this, label, colors = colors) { requestSync(operation) },
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(6) })
        }
        footer.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        if (pageError == null) {
            footer.addView(PlannerDesign.button(this, "Save changes", true, colors) { save() }, LinearLayout.LayoutParams(-1, -2))
        }
        root.addView(footer)
        root.requestFocus()
    }

    private fun pageDate(): String = PlannerPages.label(selectedDate)

    private fun renderBody(focus: PlannerDocument.Part? = null) {
        body.removeAllViews()
        rawEditor = null
        pageError?.let {
            body.addView(PlannerDesign.label(this, it, 16f, colors.muted))
            return
        }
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

    private fun showAddTask(initial: String = "") {
        if (pageError != null) {
            Toast.makeText(this, "Open an available planner page first", Toast.LENGTH_LONG).show()
            return
        }
        val field = EditText(this).apply {
            hint = "Task name"
            setSingleLine()
            setText(initial)
            setSelection(text.length)
        }
        taskInput = field
        val dialog = AlertDialog.Builder(this).setTitle("Add task").setView(field)
            .setNegativeButton("Cancel", null).setPositiveButton("Add", null).create()
        taskDialog = dialog
        dialog.setOnDismissListener { taskDialog = null; taskInput = null }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(colors.accent)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(colors.accent)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val label = field.text.toString().trim()
                if (label.isEmpty()) {
                    field.error = "Enter a task name"
                } else {
                    document = PlannerDocument.parse(currentDraft())
                    rawMode = false
                    val task = document.addTask(label)
                    dialog.dismiss()
                    buildShell()
                    renderBody(task)
                }
            }
        }
        dialog.show()
    }

    private fun requestSync(operation: String) {
        fun openSync() {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(root.windowToken, 0)
            startActivityForResult(PlannerSyncRequests.intent(this, widgetId, operation), SYNC_REQUEST)
        }
        if (currentDraft() == original) openSync()
        else AlertDialog.Builder(this).setTitle("Save changes before ${operation}?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save and continue") { _, _ -> save { openSync() } }.showWithPlannerColors()
    }

    @Deprecated("Uses the platform activity result for older Android versions")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SYNC_REQUEST && resultCode == RESULT_OK && currentDraft() == original) {
            loadPage()
            buildShell()
        }
    }

    private fun requestDay(amount: Int) = requestDate(PlannerPages.day(selectedDate, amount))

    private fun requestDate(date: Calendar) {
        if (PlannerPages.dateKey(date) == PlannerPages.dateKey(selectedDate)) return
        fun openDate() {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(root.windowToken, 0)
            selectedDate = date
            loadPage()
            buildShell()
        }
        if (currentDraft() == original) {
            openDate()
        } else {
            AlertDialog.Builder(this).setTitle("Save changes before changing days?")
                .setNegativeButton("Discard") { _, _ -> openDate() }
                .setNeutralButton("Cancel", null)
                .setPositiveButton("Save") { _, _ -> save { openDate() } }.showWithPlannerColors()
        }
    }

    // Horizontal swipes change dates. Leave vertical scrolling and gestures in
    // the focused text field to the editor, including long-press text selection.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchX = event.rawX
                touchY = event.rawY
                touchTime = event.eventTime
                swipe = false
                val focused = currentFocus as? EditText
                val location = IntArray(2)
                focused?.getLocationOnScreen(location)
                editingTouch = focused != null && touchX >= location[0] && touchX < location[0] + focused.width &&
                    touchY >= location[1] && touchY < location[1] + focused.height
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(event.rawX - touchX)
                val dy = abs(event.rawY - touchY)
                if (!swipe && !editingTouch && event.eventTime - touchTime < ViewConfiguration.getLongPressTimeout() &&
                    dx > dp(48) && dx > dy * 1.5f) {
                    swipe = true
                    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                }
                if (swipe) return true
            }
            MotionEvent.ACTION_UP -> if (swipe) {
                val dx = event.rawX - touchX
                swipe = false
                if (abs(dx) > dp(48)) requestDay(if (dx < 0) 1 else -1)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (swipe) {
                    swipe = false
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun switchMode() {
        val draft = currentDraft()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(root.windowToken, 0)
        document = PlannerDocument.parse(draft)
        rawMode = !rawMode
        root.removeAllViews()
        buildShell()
    }

    private fun save(onSaved: () -> Unit = {}) {
        try {
            val draft = currentDraft()
            if (!PlannerPageFile.saveIfUnchanged(page, original, draft)) {
                AlertDialog.Builder(this).setTitle("Page changed")
                    .setMessage("The file changed while you were editing. Your draft is still here. Copy any changes you need before loading the latest file.")
                    .setNegativeButton("Keep editing", null)
                    .setPositiveButton("Load latest") { _, _ ->
                        try {
                            loadPage()
                            buildShell()
                        } catch (_: Exception) {
                            Toast.makeText(this, "Could not read the page", Toast.LENGTH_LONG).show()
                        }
                    }.showWithPlannerColors()
                return
            }
            original = draft
            PlannerWidget.updateAll(this)
            Toast.makeText(this, "Planner page saved", Toast.LENGTH_SHORT).show()
            onSaved()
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
            outState.putString("date", PlannerPages.dateKey(selectedDate))
            outState.putString("error", pageError)
            outState.putString("original", original)
            outState.putString("draft", currentDraft())
            outState.putBoolean("raw", rawMode)
            outState.putBoolean("taskDialog", taskDialog?.isShowing == true)
            outState.putString("taskInput", taskInput?.text?.toString())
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
        if (::document.isInitialized && currentDraft() != original) {
            AlertDialog.Builder(this).setTitle("Discard changes?")
                .setNegativeButton("Keep editing", null)
                .setPositiveButton("Discard") { _, _ -> finish() }.showWithPlannerColors()
        } else super.onBackPressed()
    }
}
