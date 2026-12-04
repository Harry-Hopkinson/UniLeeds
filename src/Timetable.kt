package com

import java.io.File

private val timetableColumns = listOf(
    "day", "start", "end", "title", "module_code", "location", "type", "staff"
)

fun readTimetable(): List<Map<String, String>> {
    val rows = parseCsv(File("data/timetable.csv").readText(Charsets.UTF_8))
    require(rows.firstOrNull() == timetableColumns) { "Unexpected timetable CSV columns" }

    return rows.drop(1).map { values ->
        require(values.size == timetableColumns.size) { "Invalid timetable CSV row" }
        timetableColumns.zip(values).toMap()
    }
}

private fun parseCsv(csv: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var index = 0

    while (index < csv.length) {
        val character = csv[index]
        when {
            character == '"' -> {
                if (quoted && csv.getOrNull(index + 1) == '"') {
                    field.append('"')
                    index += 1
                } else {
                    quoted = !quoted
                }
            }
            !quoted && character in listOf(',', '\n', '\r') -> {
                row.add(field.toString())
                field.clear()
                if (character != ',') {
                    if (row.any { it.isNotEmpty() }) rows.add(row.toList())
                    row.clear()
                    if (character == '\r' && csv.getOrNull(index + 1) == '\n') index += 1
                }
            }
            else -> field.append(character)
        }
        index += 1
    }

    require(!quoted) { "Unclosed quoted field in timetable CSV" }
    if (field.isNotEmpty() || row.isNotEmpty()) {
        row.add(field.toString())
        rows.add(row.toList())
    }
    return rows
}
