package com

import io.ktor.server.application.Application
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalTime

val timetableDays = listOf("all", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday")

fun renderTimetablePage(lessons: List<Map<String, String>>, day: String): String {
    require(day in timetableDays) { "Choose a weekday or the whole week" }
    val template = requireNotNull(
        Application::class.java.classLoader.getResource("templates/index.html")
    ) { "Could not find the page template" }.readText(Charsets.UTF_8)

    val days = if (day == "all") timetableDays.drop(1) else listOf(day)
    val selected = lessons.filter { it["day"] in days }
    val modules = lessons.map { it["module_code"].orEmpty() }.distinct().sorted()
    val colours = modules.withIndex().associate { it.value to it.index % 6 }
    val labels = modules.associateWith { module ->
        lessons.first { it["module_code"].orEmpty() == module }["title"].orEmpty()
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString("") { it.take(1) }.take(4).uppercase()
    }
    // Keep the time scale and module colours unchanged when switching days.
    val startHour = minOf(9, lessons.minOfOrNull { minutes(it.getValue("start")) / 60 } ?: 9)
    val endHour = maxOf(17, lessons.maxOfOrNull { (minutes(it.getValue("end")) + 59) / 60 } ?: 17)
    val startMinute = startHour * 60
    val duration = (endHour - startHour) * 60

    val options = timetableDays.joinToString("\n") { value ->
        val checked = if (value == day) " selected" else ""
        val label = if (value == "all") "Whole week" else value
        """<option value="$value"$checked>$label</option>"""
    }
    val headings = days.joinToString("\n") { value ->
        """<div class="day-heading"><abbr title="$value">${value.take(3)}</abbr></div>"""
    }
    val times = (startHour..endHour).joinToString("\n") { hour ->
        val position = (hour - startHour) * 100.0 / (endHour - startHour)
        """<span style="top: $position%">${"%02d:00".format(hour)}</span>"""
    }
    var lessonIndex = 0
    val details = StringBuilder()
    val columns = days.joinToString("\n") { value ->
        val dayLessons = selected.filter { it["day"] == value }.sortedBy { it["start"] }
        val laneEnds = mutableListOf<Int>()
        val blocks = dayLessons.joinToString("\n") { lesson ->
            val start = minutes(lesson.getValue("start"))
            val end = minutes(lesson.getValue("end"))
            require(end > start) { "A class must end after it starts" }
            val lane = laneEnds.indexOfFirst { it <= start }.let { if (it < 0) laneEnds.size else it }
            if (lane == laneEnds.size) laneEnds.add(end) else laneEnds[lane] = end
            val id = "lesson-${lessonIndex++}"
            val title = escapeHtml(lesson["title"].orEmpty())
            val module = escapeHtml(lesson["module_code"].orEmpty())
            val time = "${escapeHtml(lesson.getValue("start"))}–${escapeHtml(lesson.getValue("end"))}"
            val location = escapeHtml(lesson["location"].orEmpty())
            val type = escapeHtml(lesson["type"].orEmpty())
            val staff = escapeHtml(lesson["staff"].orEmpty())
            val walkingUrl = roomDirectionsUrl(lesson["location"].orEmpty(), "walking")
            val transitUrl = roomDirectionsUrl(lesson["location"].orEmpty(), "transit")
            val directions = if (walkingUrl == null || transitUrl == null) {
                "<p>Directions unavailable: no room location has been provided.</p>"
            } else {
                """
                <p class="directions-actions">
                  <a class="room-directions" href="${escapeHtml(walkingUrl)}" target="_blank" rel="noopener noreferrer"
                    aria-label="Walking directions (Google Maps, opens in a new tab)">Walking</a>
                  <a class="room-directions" href="${escapeHtml(transitUrl)}" target="_blank" rel="noopener noreferrer"
                    aria-label="Public transport directions (Google Maps, opens in a new tab)">Public transport</a>
                </p>
                """.trimIndent()
            }
            details.append(
                """
                <dialog id="$id" aria-labelledby="$id-title">
                  <h2 id="$id-title">$title</h2>
                  <dl>
                    <dt>Module</dt><dd>$module</dd>
                    <dt>When</dt><dd>$value, $time</dd>
                    <dt>Location</dt><dd>$location</dd>
                    <dt>Type</dt><dd>$type</dd>
                    <dt>Staff</dt><dd>$staff</dd>
                  </dl>
                  $directions
                  <form method="dialog"><button>Close</button></form>
                </dialog>
                """.trimIndent()
            )
            """
              <button type="button" class="lesson colour-${colours.getValue(lesson["module_code"].orEmpty())}"
                style="grid-row: ${start - startMinute + 1} / ${end - startMinute + 1}; grid-column: ${lane + 1}"
                aria-haspopup="dialog" aria-controls="$id"
                aria-label="$title ($module), $value $time, $location, $type, $staff"
                title="$title — $time — $location">
                <span class="lesson-time">${escapeHtml(lesson.getValue("start"))}<span class="lesson-end"><wbr>–${escapeHtml(lesson.getValue("end"))}</span></span>
                <span class="lesson-title">$title</span>
                <span class="lesson-short" aria-hidden="true">${escapeHtml(labels.getValue(lesson["module_code"].orEmpty()))}</span>
              </button>
            """.trimIndent()
        }
        val content = if (dayLessons.isEmpty()) """<p class="empty-day">No classes</p>""" else blocks
        """<div class="day-column" role="group" aria-label="$value" style="grid-template-columns: repeat(${maxOf(1, laneEnds.size)}, minmax(0, 1fr))">$content</div>"""
    }


    val replacements = mapOf(
        "day-options" to options,
        "lesson-count" to "${selected.size} ${if (selected.size == 1) "class" else "classes"} · ${if (day == "all") "Whole week" else day}",
        "day-count" to days.size.toString(),
        "minute-count" to duration.toString(),
        "hour-count" to (endHour - startHour).toString(),
        "day-headings" to headings,
        "time-labels" to times,
        "day-columns" to columns,

        "lesson-details" to details.toString()
    )
    return Regex("""\{\{([a-z-]+)}}""").replace(template) { match ->
        replacements.getValue(match.groupValues[1])
    }
}

private val campusBuildings = mapOf(
    "William Bragg" to "Sir William Henry Bragg Building",
    "Clarendon Building" to "Clarendon Building",
    "Chemistry" to "Chemistry Building",
    "Baines Wing" to "Baines Wing",
    "Michael Sadler" to "Michael Sadler Building",
    "Civil Engineering" to "Civil Engineering Building",
    "Worsley" to "Worsley Building"
)

private fun roomDirectionsUrl(location: String, travelMode: String): String? {
    val room = location.trim().takeIf { it.isNotEmpty() } ?: return null
    // Route known rooms to their building rather than asking Maps to geocode an indoor room.
    val building = campusBuildings.entries.firstOrNull { room.startsWith(it.key, ignoreCase = true) }?.value ?: room
    val destination = URLEncoder.encode("$building, University of Leeds, Leeds, UK", StandardCharsets.UTF_8)
    // Omitting origin lets Google Maps use the user's location without collecting it in this app.
    return "https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=$travelMode"
}

private fun minutes(time: String): Int = LocalTime.parse(time).let { it.hour * 60 + it.minute }

private fun escapeHtml(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")
