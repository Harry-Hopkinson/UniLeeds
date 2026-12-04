package com

import io.ktor.server.application.Application

val timetableDays = listOf("all", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday")

fun renderTimetablePage(lessons: List<Map<String, String>>, day: String): String {
    val template = requireNotNull(
        Application::class.java.classLoader.getResource("templates/index.html")
    ) { "Could not find the page template" }.readText(Charsets.UTF_8)

    val options = timetableDays.joinToString("\n") { value ->
        val selected = if (value == day) " selected" else ""
        val label = if (value == "all") "Whole week" else value
        """<option value="$value"$selected>$label</option>"""
    }
    val cards = if (lessons.isEmpty()) {
        "<li>No classes on this day.</li>"
    } else {
        lessons.joinToString("\n") { lesson ->
            val title = escapeHtml(lesson["title"].orEmpty())
            val module = escapeHtml(lesson["module_code"].orEmpty())
            val lessonDay = escapeHtml(lesson["day"].orEmpty())
            val start = escapeHtml(lesson["start"].orEmpty())
            val end = escapeHtml(lesson["end"].orEmpty())
            val location = escapeHtml(lesson["location"].orEmpty())
            val type = escapeHtml(lesson["type"].orEmpty())
            val staff = escapeHtml(lesson["staff"].orEmpty())
            """
                <li>
                  <h3>$title ($module)</h3>
                  <p>$lessonDay, $start–$end</p>
                  <p>$location</p>
                  <p>Type: $type</p>
                  <p>$staff</p>
                </li>
            """.trimIndent()
        }
    }

    return template
        .replace("{{day-options}}", options)
        .replace("{{lesson-count}}", "${lessons.size} classes shown.")
        .replace("{{lesson-cards}}", cards)
}

private fun escapeHtml(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")
