package com.viscouspot.gitsync.planner

//////////////////////////////////////////////////////////////////////////////
// Daily page sections
//
// Keep headings, line endings and blank lines as written. The editor changes
// only the text or checkbox the user touches, including for unfamiliar pages.
//////////////////////////////////////////////////////////////////////////////

class PlannerDocument private constructor(val sections: MutableList<Section>) {
    fun addTask(label: String): Task {
        val section = sections.firstOrNull { it.title == "Today at a glance" }
            ?: sections.firstOrNull { it.title == "Freeroam" }
            ?: run {
                val last = sections.lastOrNull()
                if (last != null && !last.render().endsWith("\n") && !last.render().endsWith("\r")) {
                    last.parts.add(Gap("\n"))
                }
                Section("Today at a glance:\n", "Today at a glance").also { sections.add(it) }
            }
        return section.addTask().also { it.label = label }
    }

    class Section(var heading: String, val title: String, val parts: MutableList<Part> = mutableListOf()) {
        fun addTask(): Task {
            val task = Task("", "", " ", "", "\n")
            val index = parts.indexOfLast { it !is Gap } + 1
            if (index == 0 && heading.isNotEmpty() && !heading.endsWith("\n") && !heading.endsWith("\r")) heading += "\n"
            if (index > 0 && !parts[index - 1].render().endsWith("\n") && !parts[index - 1].render().endsWith("\r")) {
                parts.add(index, Gap("\n"))
                parts.add(index + 1, task)
            } else {
                parts.add(index, task)
            }
            return task
        }

        fun addNote(): Text {
            val note = Text("", "\n")
            val index = parts.indexOfLast { it !is Gap } + 1
            if (index == 0 && heading.isNotEmpty() && !heading.endsWith("\n") && !heading.endsWith("\r")) heading += "\n"
            if (index > 0 && !parts[index - 1].render().endsWith("\n") && !parts[index - 1].render().endsWith("\r")) {
                parts.add(index, Gap("\n"))
                parts.add(index + 1, note)
            } else {
                parts.add(index, note)
            }
            return note
        }

        fun render(): String = heading + parts.joinToString("") { it.render() }
    }

    sealed class Part {
        abstract fun render(): String
    }

    class Gap(private val raw: String) : Part() {
        override fun render() = raw
    }

    class Text(var value: String, var ending: String) : Part() {
        override fun render() = value + ending
    }

    class Task(private val indent: String, private var mark: String, private val space: String,
               var label: String, private val ending: String) : Part() {
        var checked: Boolean
            get() = mark.equals("x", ignoreCase = true)
            set(value) { if (value != checked) mark = if (value) "X" else "" }

        override fun render() = indent + "[" + mark + "]" + space + label + ending
    }

    fun render(): String = sections.joinToString("") { it.render() }

    companion object {
        private val titles = mapOf(
            "Write 10 gratitudes:" to "Gratitude",
            "Do you have any prayers to pull from this week?" to "Prayer",
            "The most difficult thing to tackle emotionally today is:" to "Hardest thing today",
            "Today at a glance:" to "Today at a glance",
            "Freeroam:" to "Freeroam",
            "Rewards" to "Rewards",
            "Rewards:" to "Rewards",
            "How-to:" to "How to",
            "[Top 3 Results for the Week]" to "Weekly results"
        )
        private val taskPattern = Regex("""^(\s*)\[([ xX]?)\](\s*)(.*)$""")
        private val lines = Regex("""[^\r\n]*(?:\r\n|\n|\r|$)""")

        fun headingTitle(line: String): String? = titles[line.trim()]

        fun parse(raw: String): PlannerDocument {
            val sections = mutableListOf<Section>()
            var section: Section? = null
            for (match in lines.findAll(raw)) {
                val line = match.value
                if (line.isEmpty()) continue
                val text = line.trimEnd('\r', '\n')
                val ending = line.substring(text.length)
                val title = titles[text.trim()]
                if (title != null) {
                    section = Section(line, title)
                    sections.add(section)
                    continue
                }
                if (section == null) {
                    section = Section("", "Page notes")
                    sections.add(section)
                }
                val task = taskPattern.matchEntire(text)
                val parts = section.parts
                when {
                    text.isBlank() || text.trim().matches(Regex("-{3,}")) -> parts.add(Gap(line))
                    task != null -> {
                        val (indent, mark, space, label) = task.destructured
                        parts.add(Task(indent, mark, space, label, ending))
                    }
                    parts.lastOrNull() is Text -> {
                        val previous = parts.last() as Text
                        previous.value += previous.ending + text
                        previous.ending = ending
                    }
                    else -> parts.add(Text(text, ending))
                }
            }
            if (sections.isEmpty()) sections.add(Section("", "Page notes"))
            return PlannerDocument(sections)
        }
    }
}
