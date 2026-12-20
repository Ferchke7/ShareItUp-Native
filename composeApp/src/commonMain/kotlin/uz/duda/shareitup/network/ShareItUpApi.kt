package uz.duda.shareitup.network

import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import uz.duda.shareitup.model.CalendarSettings
import uz.duda.shareitup.model.Note
import uz.duda.shareitup.model.PlanTemplate
import uz.duda.shareitup.model.PlanTemplateChapter
import uz.duda.shareitup.model.ProgressChange
import uz.duda.shareitup.model.ScheduleResult
import uz.duda.shareitup.model.Team
import uz.duda.shareitup.model.Track
import uz.duda.shareitup.model.TrackItem
import uz.duda.shareitup.model.TrackSnapshot
import uz.duda.shareitup.model.User
import uz.duda.shareitup.platform.createPlatformHttpClient

val AppJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    encodeDefaults = true
}

@Serializable
private data class ErrorEnvelope(val error: String = "")

@Serializable
private data class LoginRequest(val login: String, val password: String)

@Serializable
private data class Login2faRequest(
    @SerialName("challenge_token") val challengeToken: String,
    val code: String,
    @SerialName("trust_device") val trustDevice: Boolean = true,
)

@Serializable
private data class SignupRequest(
    val username: String,
    val name: String,
    val password: String,
    val locale: String,
)

@Serializable
private data class CreateTrackRequest(
    @SerialName("team_id") val teamId: String,
    val title: String,
    val description: String = "",
    val kind: String = "individual",
    @SerialName("planning_unit") val planningUnit: String = "pages",
    @SerialName("due_date") val dueDate: String = "",
)

@Serializable
private data class PatchTrackDueRequest(
    @SerialName("due_date") val dueDate: String,
)

@Serializable
private data class CreateItemRequest(
    @SerialName("group_name") val groupName: String = "",
    val title: String,
    @SerialName("unit_size") val unitSize: Double = 10.0,
    @SerialName("norm_hours") val normHours: Double = 1.0,
    val priority: Int = 1,
    @SerialName("depends_on") val dependsOn: List<String> = emptyList(),
)

@Serializable
private data class ImportBlueprintRequest(
    val chapters: List<PlanTemplateChapter>,
)

@Serializable
private data class UpdateProgressRequest(
    val percent: Int,
    @SerialName("actual_hours") val actualHours: Double,
    val comment: String = "",
)

@Serializable
private data class PatchItemPlanRequest(
    val priority: Int,
    @SerialName("planned_start") val plannedStart: String,
)

@Serializable
private data class CreateNoteRequest(
    @SerialName("team_id") val teamId: String,
    @SerialName("track_id") val trackId: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("item_title") val itemTitle: String = "",
    val title: String,
    val markdown: String,
    val collection: String = "notes",
    val visibility: String = "team",
)

@Serializable
private data class UpdateNoteRequest(
    val title: String,
    val markdown: String,
    @SerialName("commit_message") val commitMessage: String = "Updated from ShareItUp Native",
)

class ShareItUpApi(
    var baseUrl: String = "https://progress.duda.uz",
    var sessionToken: String? = null,
) {
    private val client = createPlatformHttpClient {
        install(ContentNegotiation) {
            json(AppJson)
        }
    }

    private fun endpoint(path: String): String =
        baseUrl.trimEnd('/') + path

    private suspend inline fun <reified T> decodeOrThrow(resp: HttpResponse): T {
        val raw = resp.bodyAsText()
        if (!resp.status.isSuccess()) {
            val msg = runCatching { AppJson.decodeFromString<ErrorEnvelope>(raw).error }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "HTTP ${resp.status.value}"
            throw IllegalStateException(msg)
        }
        return AppJson.decodeFromString(raw)
    }

    private suspend inline fun <reified T> decodeListOrThrow(resp: HttpResponse): List<T> {
        val raw = resp.bodyAsText().trim()
        if (!resp.status.isSuccess()) {
            val msg = runCatching { AppJson.decodeFromString<ErrorEnvelope>(raw).error }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "HTTP ${resp.status.value}"
            throw IllegalStateException(msg)
        }
        if (raw.isEmpty() || raw == "null") return emptyList()
        return AppJson.decodeFromString(raw)
    }

    private fun captureSessionToken(resp: HttpResponse) {
        val headerTok = resp.headers["X-Session-Token"]
        if (!headerTok.isNullOrBlank()) {
            sessionToken = headerTok
            return
        }
        // Fallback: extract sid=... from Set-Cookie if server didn't attach X-Session-Token
        val setCookies = resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        for (cookie in setCookies) {
            val match = Regex("""(?:^|;\s*)sid=([^;\s]+)""").find(cookie)
            if (match != null) {
                sessionToken = match.groupValues[1]
                return
            }
        }
    }

    suspend fun login(login: String, password: String): User {
        val resp = client.post(endpoint("/api/v1/auth/login")) {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(login.trim(), password))
        }
        captureSessionToken(resp)
        return decodeOrThrow(resp)
    }

    suspend fun login2fa(challengeToken: String, code: String): User {
        val resp = client.post(endpoint("/api/v1/auth/login/2fa")) {
            contentType(ContentType.Application.Json)
            setBody(Login2faRequest(challengeToken, code.trim()))
        }
        captureSessionToken(resp)
        return decodeOrThrow(resp)
    }

    suspend fun signup(username: String, name: String, password: String, locale: String): User {
        val resp = client.post(endpoint("/api/v1/auth/signup")) {
            contentType(ContentType.Application.Json)
            setBody(SignupRequest(username.trim(), name.trim(), password, locale))
        }
        captureSessionToken(resp)
        return decodeOrThrow(resp)
    }

    suspend fun me(): User {
        val resp = client.get(endpoint("/api/v1/auth/me")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeOrThrow(resp)
    }

    suspend fun logout() {
        runCatching {
            client.post(endpoint("/api/v1/auth/logout")) {
                sessionToken?.let {
                    header(HttpHeaders.Authorization, "Bearer $it")
                    header("X-Session-Token", it)
                }
            }
        }
        sessionToken = null
    }

    suspend fun teams(): List<Team> {
        val resp = client.get(endpoint("/api/v1/teams")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeListOrThrow(resp)
    }

    suspend fun tracks(teamId: String): List<Track> {
        val resp = client.get(endpoint("/api/v1/tracks?team_id=$teamId")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeListOrThrow(resp)
    }

    suspend fun createTrack(
        teamId: String,
        title: String,
        description: String,
        planningUnit: String,
        dueDate: String,
    ): Track {
        val resp = client.post(endpoint("/api/v1/tracks")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(
                CreateTrackRequest(
                    teamId = teamId,
                    title = title,
                    description = description,
                    kind = "individual",
                    planningUnit = planningUnit,
                    dueDate = dueDate,
                )
            )
        }
        return decodeOrThrow(resp)
    }

    suspend fun updateTrackDueDate(trackId: String, dueDate: String): Track {
        val resp = client.patch(endpoint("/api/v1/tracks/$trackId")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(PatchTrackDueRequest(dueDate))
        }
        return decodeOrThrow(resp)
    }

    suspend fun snapshot(trackId: String): TrackSnapshot {
        val resp = client.get(endpoint("/api/v1/tracks/$trackId")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeOrThrow(resp)
    }

    suspend fun createItem(
        trackId: String,
        groupName: String,
        title: String,
        unitSize: Double,
        normHours: Double,
        priority: Int = 1,
        dependsOn: List<String> = emptyList(),
    ): TrackItem {
        val resp = client.post(endpoint("/api/v1/tracks/$trackId/items")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(CreateItemRequest(groupName, title, unitSize, normHours, priority, dependsOn))
        }
        return decodeOrThrow(resp)
    }

    suspend fun importChapters(trackId: String, chapters: List<PlanTemplateChapter>): List<TrackItem> {
        val resp = client.post(endpoint("/api/v1/tracks/$trackId/import")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(ImportBlueprintRequest(chapters))
        }
        return decodeListOrThrow(resp)
    }

    suspend fun patchItemPlan(trackId: String, itemId: String, priority: Int, plannedStart: String) {
        val resp = client.patch(endpoint("/api/v1/tracks/$trackId/items/$itemId")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(PatchItemPlanRequest(priority = priority, plannedStart = plannedStart))
        }
        if (!resp.status.isSuccess()) {
            throw IllegalStateException("HTTP ${resp.status.value}")
        }
    }

    suspend fun deleteItem(trackId: String, itemId: String) {
        client.delete(endpoint("/api/v1/tracks/$trackId/items/$itemId")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
    }

    suspend fun updateProgress(
        trackId: String,
        itemId: String,
        percent: Int,
        actualHours: Double,
        comment: String = "",
    ): ProgressChange {
        val resp = client.post(endpoint("/api/v1/tracks/$trackId/items/$itemId/progress")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(UpdateProgressRequest(percent.coerceIn(0, 100), actualHours, comment))
        }
        return decodeOrThrow(resp)
    }

    suspend fun schedule(trackId: String): ScheduleResult {
        val resp = client.get(endpoint("/api/v1/aps/tracks/$trackId/schedule")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeOrThrow(resp)
    }

    suspend fun templates(): List<PlanTemplate> {
        val resp = client.get(endpoint("/api/v1/aps/templates")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeListOrThrow(resp)
    }

    suspend fun calendar(): CalendarSettings {
        val resp = client.get(endpoint("/api/v1/aps/calendar")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeOrThrow(resp)
    }

    suspend fun saveCalendar(cal: CalendarSettings): CalendarSettings {
        val resp = client.put(endpoint("/api/v1/aps/calendar")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(cal)
        }
        return decodeOrThrow(resp)
    }

    suspend fun notes(teamId: String, query: String = ""): List<Note> {
        val qParam = if (query.isNotBlank()) "&q=${query.trim()}" else ""
        val resp = client.get(endpoint("/api/v1/notes?team_id=$teamId$qParam")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
        return decodeListOrThrow(resp)
    }

    suspend fun createNote(
        teamId: String,
        trackId: String,
        title: String,
        markdown: String,
        itemId: String = "",
        itemTitle: String = "",
    ): Note {
        val resp = client.post(endpoint("/api/v1/notes")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(
                CreateNoteRequest(
                    teamId = teamId,
                    trackId = trackId,
                    itemId = itemId,
                    itemTitle = itemTitle,
                    title = title,
                    markdown = markdown,
                )
            )
        }
        return decodeOrThrow(resp)
    }

    suspend fun updateNote(noteId: String, title: String, markdown: String): Note {
        val resp = client.put(endpoint("/api/v1/notes/$noteId")) {
            contentType(ContentType.Application.Json)
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
            setBody(UpdateNoteRequest(title = title, markdown = markdown))
        }
        return decodeOrThrow(resp)
    }

    suspend fun deleteNote(noteId: String) {
        client.delete(endpoint("/api/v1/notes/$noteId")) {
            sessionToken?.let {
                header(HttpHeaders.Authorization, "Bearer $it")
                header("X-Session-Token", it)
            }
        }
    }
}
