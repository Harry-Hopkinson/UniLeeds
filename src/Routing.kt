package com

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.http.content.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Application.configureRouting() {
    install(ContentNegotiation) {
        json()
    }

    routing {
        get("/") {
            call.response.header(HttpHeaders.CacheControl, "no-store")
            val day = call.request.queryParameters["day"] ?: "all"
            if (day !in timetableDays) {
                call.respondText(
                    "Choose a weekday or the whole week. Return to / to try again.",
                    status = HttpStatusCode.BadRequest
                )
                return@get
            }

            val page = try {
                withContext(Dispatchers.IO) {
                    val lessons = readTimetable()
                    val selected = if (day == "all") lessons else lessons.filter { it["day"] == day }
                    renderTimetablePage(selected, day)
                }
            } catch (error: Exception) {
                call.application.log.error("Could not render the timetable page", error)
                call.respondText(
                    "Could not load the timetable. Please try again.",
                    status = HttpStatusCode.InternalServerError
                )
                return@get
            }
            call.respondText(page, ContentType.Text.Html)
        }

        get("/index.html") {
            call.respondRedirect("/")
        }

        route("/api/timetable") {
            get {
                call.response.header(HttpHeaders.CacheControl, "no-store")
                val day = call.request.queryParameters["day"] ?: "all"
                if (day !in timetableDays) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Choose a weekday or the whole week.")
                    )
                    return@get
                }

                val lessons = try {
                    withContext(Dispatchers.IO) { readTimetable() }
                } catch (error: Exception) {
                    call.application.log.error("Could not read the timetable CSV", error)
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        mapOf("error" to "Could not load the timetable. Please try again.")
                    )
                    return@get
                }
                call.respond(if (day == "all") lessons else lessons.filter { it["day"] == day })
            }

            handle {
                call.response.header(HttpHeaders.Allow, "GET")
                call.respond(HttpStatusCode.MethodNotAllowed, mapOf("error" to "Method not allowed"))
            }
        }

        route("/api/{path...}") {
            handle {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Route not found"))
            }
        }

        staticResources("/", "public", index = null)
    }
}
