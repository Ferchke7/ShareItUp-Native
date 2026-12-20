package uz.duda.shareitup.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import uz.duda.shareitup.aps.ApsEngine
import uz.duda.shareitup.i18n.AppLocale
import uz.duda.shareitup.i18n.AppStrings
import uz.duda.shareitup.i18n.stringsFor
import uz.duda.shareitup.model.CalendarSettings
import uz.duda.shareitup.model.FocusItem
import uz.duda.shareitup.model.LocalWorkspaceData
import uz.duda.shareitup.model.Note
import uz.duda.shareitup.model.PlanTemplate
import uz.duda.shareitup.model.PlanTemplateChapter
import uz.duda.shareitup.model.QuickFix
import uz.duda.shareitup.model.ScheduleResult
import uz.duda.shareitup.model.Team
import uz.duda.shareitup.model.Track
import uz.duda.shareitup.model.TrackItem
import uz.duda.shareitup.model.User
import uz.duda.shareitup.network.AppJson
import uz.duda.shareitup.network.ShareItUpApi
import uz.duda.shareitup.platform.PlatformStore
import kotlin.math.roundToInt
import kotlin.random.Random

enum class NavSection {
    TODAY,
    PLAN,
    GOALS,
    NOTES,
    CAPACITY,
}

class WorkspaceController(private val scope: CoroutineScope) {
    companion object {
        private const val KEY_LOCALE = "locale"
        private const val KEY_THEME = "theme_mode" // "dark" | "light"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_WORKSPACE_MODE = "workspace_mode" // "cloud" | "local" | ""
        private const val KEY_LOCAL_DATA = "local_workspace_v1"
    }

    var locale by mutableStateOf(AppLocale.fromCode(PlatformStore.getString(KEY_LOCALE) ?: "ko"))
        private set

    var isDarkTheme by mutableStateOf((PlatformStore.getString(KEY_THEME) ?: "dark") != "light")
        private set

    val strings: AppStrings
        get() = stringsFor(locale)

    var serverUrl by mutableStateOf(PlatformStore.getString(KEY_SERVER_URL) ?: "https://progress.duda.uz")
        private set

    private val api = ShareItUpApi(
        baseUrl = serverUrl,
        sessionToken = PlatformStore.getString(KEY_SESSION_TOKEN),
    )

    var isBooting by mutableStateOf(true)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var statusBanner by mutableStateOf<String?>(null)
        private set
    var errorBanner by mutableStateOf<String?>(null)
        private set

    // Session state
    var isLocalMode by mutableStateOf(false)
        private set
    var currentUser by mutableStateOf<User?>(null)
        private set
    var pending2faToken by mutableStateOf<String?>(null)
        private set
    var showAuthScreen by mutableStateOf(false)

    // Navigation & active workspace
    var currentSection by mutableStateOf(NavSection.TODAY)
    var activeTeam by mutableStateOf<Team?>(null)
        private set
    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var selectedTrackId by mutableStateOf<String?>(null)
        private set
    var currentItems by mutableStateOf<List<TrackItem>>(emptyList())
        private set
    var currentSchedule by mutableStateOf<ScheduleResult?>(null)
        private set
    var templates by mutableStateOf<List<PlanTemplate>>(ApsEngine.builtinTemplates())
        private set
    var calendar by mutableStateOf(CalendarSettings())
        private set
    var notes by mutableStateOf<List<Note>>(emptyList())
        private set

    // Built-in Focus Timer (25 min default) + Active Note / Chapter Focus Companion
    var timerSecondsLeft by mutableStateOf(25 * 60)
        private set
    var isTimerRunning by mutableStateOf(false)
        private set
    var focusedNoteId by mutableStateOf<String?>(null)
    var focusedItemId by mutableStateOf<String?>(null)
    private var timerJob: Job? = null

    private var localItemsMap = mutableMapOf<String, List<TrackItem>>()

    val selectedTrack: Track?
        get() = tracks.find { it.id == selectedTrackId } ?: tracks.firstOrNull()

    val isReadyForWorkspace: Boolean
        get() = (currentUser != null || isLocalMode) && !showAuthScreen

    init {
        boot()
    }

    fun setAppLocale(newLocale: AppLocale) {
        locale = newLocale
        PlatformStore.putString(KEY_LOCALE, newLocale.code)
    }

    fun toggleTheme() {
        isDarkTheme = !isDarkTheme
        PlatformStore.putString(KEY_THEME, if (isDarkTheme) "dark" else "light")
    }

    fun updateServerUrl(newUrl: String) {
        val cleaned = newUrl.trim().trimEnd('/')
        if (cleaned.isNotBlank()) {
            serverUrl = cleaned
            api.baseUrl = cleaned
            PlatformStore.putString(KEY_SERVER_URL, cleaned)
        }
    }

    fun dismissBanners() {
        errorBanner = null
        statusBanner = null
    }

    private fun boot() {
        scope.launch {
            isBooting = true
            val savedToken = PlatformStore.getString(KEY_SESSION_TOKEN)
            val savedMode = PlatformStore.getString(KEY_WORKSPACE_MODE)
            if (!savedToken.isNullOrBlank()) {
                api.sessionToken = savedToken
                val ok = runCatching {
                    val u = api.me()
                    currentUser = u
                    isLocalMode = false
                    loadCloudWorkspace()
                    true
                }.getOrDefault(false)
                if (!ok) {
                    PlatformStore.putString(KEY_SESSION_TOKEN, null)
                    api.sessionToken = null
                }
            }
            if (currentUser == null && savedMode == "local") {
                enterLocalModeInternal()
            }
            isBooting = false
        }
    }

    fun startLocalMode() {
        showAuthScreen = false
        errorBanner = null
        enterLocalModeInternal()
    }

    private fun enterLocalModeInternal() {
        isLocalMode = true
        currentUser = null
        PlatformStore.putString(KEY_WORKSPACE_MODE, "local")
        val raw = PlatformStore.getString(KEY_LOCAL_DATA)
        val parsed = raw?.let {
            runCatching { AppJson.decodeFromString<LocalWorkspaceData>(it) }.getOrNull()
        }
        if (parsed != null && parsed.tracks.isNotEmpty()) {
            tracks = parsed.tracks
            localItemsMap = parsed.itemsByTrack.toMutableMap()
            notes = parsed.notes
            calendar = parsed.calendar
            val firstId = tracks.first().id
            selectedTrackId = firstId
            currentItems = localItemsMap[firstId].orEmpty()
            recomputeLocalSchedule()
        } else {
            // Seed a clean, minimalist starter book plan so APS works out of the box
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            val ddia = ApsEngine.localizeTemplate(ApsEngine.builtinTemplates().first(), locale.code)
            val starterId = "local-ddia"
            val starterItems = chaptersToLocalItems(starterId, ddia.chapters)
            val starterTrack = Track(
                id = starterId,
                teamId = "local",
                title = ddia.title,
                description = ddia.authorOrMeta,
                kind = "individual",
                planningUnit = ddia.planningUnit,
                dueDate = today.plus(ddia.suggestedDays, DateTimeUnit.DAY).toString(),
                itemCount = starterItems.size,
                myProgress = 0,
            )
            val starterNote = Note(
                id = "note-starter",
                teamId = "local",
                authorName = "Local",
                trackId = starterId,
                title = "Ch 1 · Reliable, Scalable & Maintainable Systems",
                markdown = "# Chapter 1 Takeaways\n\n- **Reliability**: continuing to work correctly even when faults occur.\n- **Scalability**: describing load parameters (RPS, read/write ratio, fan-out) and latency percentiles (`p50`, `p95`, `p99`).\n- **Maintainability**: operability, simplicity, and evolvability.",
                updatedAt = today.toString(),
            )
            tracks = listOf(starterTrack)
            localItemsMap = mutableMapOf(starterId to starterItems)
            notes = listOf(starterNote)
            calendar = CalendarSettings()
            selectedTrackId = starterId
            currentItems = starterItems
            persistLocalWorkspace()
            recomputeLocalSchedule()
        }
    }

    private fun persistLocalWorkspace() {
        if (!isLocalMode) return
        val snapshot = LocalWorkspaceData(
            tracks = tracks,
            itemsByTrack = localItemsMap,
            notes = notes,
            calendar = calendar,
        )
        runCatching {
            PlatformStore.putString(KEY_LOCAL_DATA, AppJson.encodeToString(LocalWorkspaceData.serializer(), snapshot))
        }
    }

    private fun recomputeLocalSchedule() {
        val tr = selectedTrack ?: run {
            currentSchedule = null
            return
        }
        val items = localItemsMap[tr.id].orEmpty()
        currentItems = items
        val avgPct = if (items.isEmpty()) 0 else items.sumOf { it.myPercent } / items.size
        tracks = tracks.map {
            if (it.id == tr.id) it.copy(itemCount = items.size, myProgress = avgPct) else it
        }
        currentSchedule = ApsEngine.computeSchedule(tr, items, calendar)
    }

    fun signIn(loginInput: String, passwordInput: String) {
        if (loginInput.isBlank() || passwordInput.isBlank()) return
        scope.launch {
            isBusy = true
            errorBanner = null
            runCatching {
                val res = api.login(loginInput, passwordInput)
                if (res.requires2fa && res.challengeToken.isNotBlank()) {
                    pending2faToken = res.challengeToken
                } else {
                    finishCloudAuth(res)
                }
            }.onFailure { err ->
                errorBanner = err.message ?: "Sign in failed"
            }
            isBusy = false
        }
    }

    fun verify2fa(code: String) {
        val tok = pending2faToken ?: return
        scope.launch {
            isBusy = true
            errorBanner = null
            runCatching {
                val res = api.login2fa(tok, code)
                pending2faToken = null
                finishCloudAuth(res)
            }.onFailure { err ->
                errorBanner = err.message ?: "Invalid 2FA code"
            }
            isBusy = false
        }
    }

    fun signUp(username: String, displayName: String, passwordInput: String) {
        if (username.isBlank() || passwordInput.isBlank()) return
        scope.launch {
            isBusy = true
            errorBanner = null
            runCatching {
                val res = api.signup(
                    username = username,
                    name = displayName.ifBlank { username },
                    password = passwordInput,
                    locale = locale.code,
                )
                finishCloudAuth(res)
            }.onFailure { err ->
                errorBanner = err.message ?: "Registration failed"
            }
            isBusy = false
        }
    }

    private suspend fun finishCloudAuth(user: User) {
        currentUser = user
        isLocalMode = false
        showAuthScreen = false
        api.sessionToken?.let { PlatformStore.putString(KEY_SESSION_TOKEN, it) }
        PlatformStore.putString(KEY_WORKSPACE_MODE, "cloud")
        loadCloudWorkspace()
    }

    fun logout() {
        scope.launch {
            if (!isLocalMode) {
                api.logout()
            }
            PlatformStore.putString(KEY_SESSION_TOKEN, null)
            PlatformStore.putString(KEY_WORKSPACE_MODE, "")
            currentUser = null
            isLocalMode = false
            pending2faToken = null
            showAuthScreen = true
        }
    }

    fun refreshWorkspace() {
        if (isLocalMode) {
            recomputeLocalSchedule()
            return
        }
        scope.launch {
            isBusy = true
            errorBanner = null
            runCatching { loadCloudWorkspace() }
                .onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    private suspend fun loadCloudWorkspace() {
        val tms = api.teams()
        val team = tms.firstOrNull()
        activeTeam = team
        runCatching {
            val remoteTemplates = api.templates()
            if (remoteTemplates.isNotEmpty()) templates = remoteTemplates
        }
        runCatching {
            calendar = api.calendar()
        }
        if (team != null) {
            tracks = api.tracks(team.id)
            notes = runCatching { api.notes(team.id) }.getOrDefault(emptyList())
            val targetId = selectedTrackId?.takeIf { id -> tracks.any { it.id == id } } ?: tracks.firstOrNull()?.id
            selectedTrackId = targetId
            if (targetId != null) {
                loadCloudTrackDetail(targetId)
            } else {
                currentItems = emptyList()
                currentSchedule = null
            }
        }
    }

    private suspend fun loadCloudTrackDetail(trackId: String) {
        val snap = api.snapshot(trackId)
        currentItems = snap.items
        val sched = runCatching { api.schedule(trackId) }
            .getOrElse { ApsEngine.computeSchedule(snap.track, snap.items, calendar) }
        currentSchedule = sched
    }

    fun selectTrack(trackId: String) {
        selectedTrackId = trackId
        if (isLocalMode) {
            recomputeLocalSchedule()
        } else {
            scope.launch {
                isBusy = true
                runCatching { loadCloudTrackDetail(trackId) }
                    .onFailure { errorBanner = it.message }
                isBusy = false
            }
        }
    }

    fun createProject(
        title: String,
        planningUnit: String,
        dueDaysFromNow: Int = 28,
        initialChapters: List<PlanTemplateChapter> = emptyList(),
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val dueDate = today.plus(dueDaysFromNow.coerceAtLeast(3), DateTimeUnit.DAY).toString()

        if (isLocalMode) {
            val newId = "local-${Random.nextInt(100000, 999999)}"
            val createdItems = chaptersToLocalItems(newId, initialChapters)
            val newTrack = Track(
                id = newId,
                teamId = "local",
                title = cleanTitle,
                kind = "individual",
                planningUnit = planningUnit,
                dueDate = dueDate,
                itemCount = createdItems.size,
                myProgress = 0,
            )
            tracks = listOf(newTrack) + tracks
            localItemsMap[newId] = createdItems
            selectedTrackId = newId
            recomputeLocalSchedule()
            persistLocalWorkspace()
            return
        }

        val teamId = activeTeam?.id ?: return
        scope.launch {
            isBusy = true
            errorBanner = null
            runCatching {
                val tr = api.createTrack(
                    teamId = teamId,
                    title = cleanTitle,
                    description = "",
                    planningUnit = planningUnit,
                    dueDate = dueDate,
                )
                if (initialChapters.isNotEmpty()) {
                    api.importChapters(tr.id, initialChapters)
                }
                tracks = api.tracks(teamId)
                selectedTrackId = tr.id
                loadCloudTrackDetail(tr.id)
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    fun importChaptersIntoSelected(chapters: List<PlanTemplateChapter>) {
        if (chapters.isEmpty()) return
        val tr = selectedTrack ?: return

        if (isLocalMode) {
            val existing = localItemsMap[tr.id].orEmpty()
            val added = chaptersToLocalItems(tr.id, chapters, previousTailId = existing.lastOrNull()?.id)
            localItemsMap[tr.id] = existing + added
            recomputeLocalSchedule()
            persistLocalWorkspace()
            return
        }

        scope.launch {
            isBusy = true
            errorBanner = null
            runCatching {
                api.importChapters(tr.id, chapters)
                tracks = activeTeam?.let { api.tracks(it.id) } ?: tracks
                loadCloudTrackDetail(tr.id)
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    fun addSingleChapter(groupName: String, title: String, unitSize: Double, normHours: Double, chainPrev: Boolean) {
        val tr = selectedTrack ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        importChaptersIntoSelected(
            listOf(
                PlanTemplateChapter(
                    groupName = groupName.trim(),
                    title = cleanTitle,
                    unitSize = unitSize.coerceAtLeast(1.0),
                    normHours = normHours.coerceAtLeast(0.5),
                    priority = 1,
                    sequentialPrev = chainPrev,
                )
            )
        )
    }

    fun completeFocusSlice(focus: FocusItem) {
        updateItemPercent(
            itemId = focus.itemId,
            newPercent = focus.targetPercent.coerceIn(1, 100),
            actualHours = focus.hoursToday.coerceAtLeast(0.25),
        )
    }

    fun updateItemPercent(itemId: String, newPercent: Int, actualHours: Double = 0.5) {
        val tr = selectedTrack ?: return
        val clamped = newPercent.coerceIn(0, 100)

        if (isLocalMode) {
            val updated = localItemsMap[tr.id].orEmpty().map {
                if (it.id == itemId) it.copy(myPercent = clamped) else it
            }
            localItemsMap[tr.id] = updated
            recomputeLocalSchedule()
            persistLocalWorkspace()
            return
        }

        scope.launch {
            isBusy = true
            runCatching {
                api.updateProgress(tr.id, itemId, clamped, actualHours)
                tracks = activeTeam?.let { api.tracks(it.id) } ?: tracks
                loadCloudTrackDetail(tr.id)
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    fun removeItem(itemId: String) {
        val tr = selectedTrack ?: return
        if (isLocalMode) {
            val updated = localItemsMap[tr.id].orEmpty()
                .filterNot { it.id == itemId }
                .map { it.copy(dependsOn = it.dependsOn.filterNot { d -> d == itemId }) }
            localItemsMap[tr.id] = updated
            recomputeLocalSchedule()
            persistLocalWorkspace()
            return
        }

        scope.launch {
            isBusy = true
            runCatching {
                api.deleteItem(tr.id, itemId)
                loadCloudTrackDetail(tr.id)
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    fun applyQuickFix(fix: QuickFix) {
        val tr = selectedTrack ?: return
        when (fix.kind) {
            "extend_deadline" -> {
                val newDue = fix.value.take(10)
                if (newDue.isBlank()) return
                if (isLocalMode) {
                    tracks = tracks.map { if (it.id == tr.id) it.copy(dueDate = newDue) else it }
                    recomputeLocalSchedule()
                    persistLocalWorkspace()
                } else {
                    scope.launch {
                        isBusy = true
                        runCatching {
                            api.updateTrackDueDate(tr.id, newDue)
                            tracks = activeTeam?.let { api.tracks(it.id) } ?: tracks
                            loadCloudTrackDetail(tr.id)
                        }.onFailure { errorBanner = it.message }
                        isBusy = false
                    }
                }
            }

            "add_hours" -> {
                val extra = fix.value.toDoubleOrNull() ?: 2.0
                val bumpPerDay = ApsEngine.round1((extra / 5.0).coerceAtLeast(0.5))
                val updatedMap = calendar.weeklyHours.toMutableMap()
                for (day in listOf("mon", "tue", "wed", "thu", "fri")) {
                    updatedMap[day] = ApsEngine.round1((updatedMap[day] ?: 2.0) + bumpPerDay)
                }
                saveCalendarSettings(calendar.copy(weeklyHours = updatedMap))
            }

            "defer_flexible" -> {
                val dueStr = (tr.dueDate.ifBlank { currentSchedule?.dueDate.orEmpty() }).take(10)
                val deferDate = runCatching {
                    if (dueStr.isNotBlank()) LocalDate.parse(dueStr).plus(1, DateTimeUnit.DAY).toString() else null
                }.getOrNull() ?: Clock.System.todayIn(TimeZone.currentSystemDefault()).plus(15, DateTimeUnit.DAY).toString()

                val items = if (isLocalMode) localItemsMap[tr.id].orEmpty() else currentItems
                val uncompleted = items.filter {
                    it.myPercent < 100 && (dueStr.isBlank() || it.plannedStart.isBlank() || it.plannedStart.take(10) <= dueStr)
                }
                val uncompletedIds = uncompleted.map { it.id }.toSet()
                val prereqIds = uncompleted.flatMap { it.dependsOn }.filter { it in uncompletedIds }.toSet()
                val leafPool = uncompleted.filter { it.id !in prereqIds }.ifEmpty { uncompleted }
                val idxMap = items.mapIndexed { idx, x -> x.id to idx }.toMap()
                val flexTarget = leafPool.sortedWith(
                    compareByDescending<TrackItem> { it.priority }
                        .thenByDescending { idxMap[it.id] ?: 0 }
                ).firstOrNull() ?: return

                if (isLocalMode) {
                    localItemsMap[tr.id] = items.map {
                        if (it.id == flexTarget.id) it.copy(priority = 3, plannedStart = deferDate) else it
                    }
                    recomputeLocalSchedule()
                    persistLocalWorkspace()
                } else {
                    scope.launch {
                        isBusy = true
                        runCatching {
                            api.patchItemPlan(tr.id, flexTarget.id, priority = 3, plannedStart = deferDate)
                            loadCloudTrackDetail(tr.id)
                        }.onFailure { errorBanner = it.message }
                        isBusy = false
                    }
                }
            }
        }
    }

    fun openChapterFocusNote(item: TrackItem, startTimer: Boolean = false) {
        val tr = selectedTrack ?: return
        focusedItemId = item.id
        val existing = notes.find {
            (it.itemId.isNotBlank() && it.itemId == item.id) ||
                (it.trackId == tr.id && it.title.equals(item.title, ignoreCase = true))
        }
        if (existing != null) {
            focusedNoteId = existing.id
        } else {
            val seedMd = "## ${item.title}\n\n${strings.starterNoteTemplate}\n"
            if (isLocalMode) {
                val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
                val created = Note(
                    id = "note-${Random.nextInt(100000, 999999)}",
                    teamId = "local",
                    authorName = "Local",
                    trackId = tr.id,
                    itemId = item.id,
                    title = item.title,
                    markdown = seedMd,
                    updatedAt = today,
                )
                notes = listOf(created) + notes
                focusedNoteId = created.id
                persistLocalWorkspace()
            } else {
                val teamId = activeTeam?.id
                if (teamId != null) {
                    scope.launch {
                        isBusy = true
                        runCatching {
                            val created = api.createNote(
                                teamId = teamId,
                                trackId = tr.id,
                                title = item.title,
                                markdown = seedMd,
                                itemId = item.id,
                                itemTitle = item.title,
                            )
                            notes = api.notes(teamId)
                            focusedNoteId = created.id
                        }.onFailure { errorBanner = it.message }
                        isBusy = false
                    }
                }
            }
        }
        if (startTimer && !isTimerRunning) {
            toggleTimer()
        }
        currentSection = NavSection.NOTES
    }

    fun appendQuickThought(thought: String) {
        val clean = thought.trim()
        if (clean.isBlank()) return
        val tr = selectedTrack
        val focusItem = currentSchedule?.todaysFocus?.firstOrNull()
        val targetNote = notes.find {
            (focusItem != null && (it.itemId == focusItem.itemId || it.title.equals(focusItem.title, ignoreCase = true))) ||
                (tr != null && it.trackId == tr.id)
        } ?: notes.firstOrNull()

        if (targetNote != null) {
            val nextBody = if (targetNote.markdown.isBlank()) "- $clean" else "${targetNote.markdown.trimEnd()}\n- $clean"
            saveNote(targetNote.id, targetNote.title, nextBody)
        } else {
            val noteTitle = focusItem?.title ?: tr?.title ?: "Quick Focus Note"
            saveNote(null, noteTitle, "## $noteTitle\n\n- $clean\n")
        }
    }

    fun saveCalendarSettings(updated: CalendarSettings) {
        calendar = updated
        if (isLocalMode) {
            recomputeLocalSchedule()
            persistLocalWorkspace()
            return
        }

        scope.launch {
            isBusy = true
            runCatching {
                calendar = api.saveCalendar(updated)
                selectedTrack?.let { loadCloudTrackDetail(it.id) }
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    fun saveNote(existingId: String?, title: String, markdown: String) {
        val cleanTitle = title.trim().ifBlank { "Untitled" }
        val trId = selectedTrack?.id.orEmpty()

        if (isLocalMode) {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
            notes = if (existingId != null && notes.any { it.id == existingId }) {
                notes.map {
                    if (it.id == existingId) {
                        it.copy(title = cleanTitle, markdown = markdown, latestRevNum = it.latestRevNum + 1, updatedAt = today)
                    } else {
                        it
                    }
                }
            } else {
                val created = Note(
                    id = "note-${Random.nextInt(100000, 999999)}",
                    teamId = "local",
                    authorName = "Local",
                    trackId = trId,
                    title = cleanTitle,
                    markdown = markdown,
                    updatedAt = today,
                )
                listOf(created) + notes
            }
            persistLocalWorkspace()
            return
        }

        val teamId = activeTeam?.id ?: return
        scope.launch {
            isBusy = true
            runCatching {
                if (existingId != null) {
                    api.updateNote(existingId, cleanTitle, markdown)
                } else {
                    api.createNote(teamId, trId, cleanTitle, markdown)
                }
                notes = api.notes(teamId)
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    fun deleteNote(noteId: String) {
        if (isLocalMode) {
            notes = notes.filterNot { it.id == noteId }
            persistLocalWorkspace()
            return
        }
        val teamId = activeTeam?.id ?: return
        scope.launch {
            isBusy = true
            runCatching {
                api.deleteNote(noteId)
                notes = api.notes(teamId)
            }.onFailure { errorBanner = it.message }
            isBusy = false
        }
    }

    // Focus timer controls
    fun toggleTimer() {
        if (isTimerRunning) {
            isTimerRunning = false
            timerJob?.cancel()
        } else {
            isTimerRunning = true
            timerJob?.cancel()
            timerJob = scope.launch {
                while (isTimerRunning && timerSecondsLeft > 0) {
                    delay(1000L)
                    timerSecondsLeft -= 1
                }
                if (timerSecondsLeft <= 0) {
                    isTimerRunning = false
                }
            }
        }
    }

    fun addTimerMinutes(extraMinutes: Int = 5) {
        timerSecondsLeft = (timerSecondsLeft + extraMinutes * 60).coerceIn(60, 180 * 60)
    }

    fun resetTimer(minutes: Int = 25) {
        isTimerRunning = false
        timerJob?.cancel()
        timerSecondsLeft = (minutes * 60).coerceAtLeast(60)
    }

    private fun chaptersToLocalItems(
        trackId: String,
        chapters: List<PlanTemplateChapter>,
        previousTailId: String? = null,
    ): List<TrackItem> {
        val out = mutableListOf<TrackItem>()
        var prevId = previousTailId
        val seed = Random.nextInt(1000, 9999)
        for ((index, ch) in chapters.withIndex()) {
            val id = "item-$seed-$index"
            val deps = if (ch.sequentialPrev && prevId != null) listOf(prevId) else emptyList()
            out += TrackItem(
                id = id,
                trackId = trackId,
                groupName = ch.groupName,
                title = ch.title,
                description = ch.description,
                unitSize = ch.unitSize,
                normHours = ch.normHours,
                priority = ch.priority.coerceIn(1, 3),
                dependsOn = deps,
                myPercent = ((0.0) * 100).roundToInt(),
            )
            prevId = id
        }
        return out
    }
}
