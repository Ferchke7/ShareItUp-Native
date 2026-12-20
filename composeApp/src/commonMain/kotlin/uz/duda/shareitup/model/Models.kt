package uz.duda.shareitup.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: String = "",
    val username: String = "",
    val email: String = "",
    val name: String = "",
    val locale: String = "ko",
    @SerialName("totp_enabled") val totpEnabled: Boolean = false,
    @SerialName("requires_2fa") val requires2fa: Boolean = false,
    @SerialName("challenge_token") val challengeToken: String = "",
)

@Serializable
data class Team(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    @SerialName("member_count") val memberCount: Int = 1,
    @SerialName("my_role") val myRole: String = "owner",
)

@Serializable
data class Track(
    val id: String = "",
    @SerialName("team_id") val teamId: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    val title: String = "",
    val description: String = "",
    val kind: String = "individual",
    @SerialName("planning_unit") val planningUnit: String = "pages",
    @SerialName("due_date") val dueDate: String = "",
    val status: String = "active",
    @SerialName("participant_count") val participantCount: Int = 1,
    @SerialName("item_count") val itemCount: Int = 0,
    @SerialName("my_progress") val myProgress: Int = 0,
)

@Serializable
data class BundleStep(
    val label: String = "",
    val weight: Int = 1,
    val done: Boolean = false,
)

@Serializable
data class TrackItem(
    val id: String = "",
    @SerialName("track_id") val trackId: String = "",
    @SerialName("group_name") val groupName: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("item_mode") val itemMode: String = "shared_progress",
    @SerialName("unit_size") val unitSize: Double = 0.0,
    @SerialName("norm_hours") val normHours: Double = 1.0,
    val priority: Int = 2,
    val difficulty: String = "normal",
    @SerialName("task_status") val taskStatus: String = "todo",
    @SerialName("depends_on") val dependsOn: List<String> = emptyList(),
    @SerialName("planned_start") val plannedStart: String = "",
    @SerialName("due_date") val dueDate: String = "",
    @SerialName("study_bundle") val studyBundle: List<BundleStep> = emptyList(),
    @SerialName("my_percent") val myPercent: Int = 0,
)

@Serializable
data class ProgressChange(
    val id: String = "",
    @SerialName("track_id") val trackId: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("item_title") val itemTitle: String = "",
    @SerialName("from_percent") val fromPercent: Int = 0,
    @SerialName("to_percent") val toPercent: Int = 0,
    @SerialName("actual_hours") val actualHours: Double = 0.0,
    val comment: String = "",
)

@Serializable
data class TrackSnapshot(
    val track: Track = Track(),
    @SerialName("my_role") val myRole: String = "owner",
    val items: List<TrackItem> = emptyList(),
    val history: List<ProgressChange> = emptyList(),
)

@Serializable
data class PlanTemplateChapter(
    @SerialName("group_name") val groupName: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("unit_size") val unitSize: Double = 1.0,
    @SerialName("norm_hours") val normHours: Double = 1.0,
    val priority: Int = 1,
    @SerialName("sequential_prev") val sequentialPrev: Boolean = false,
)

@Serializable
data class PlanTemplate(
    val id: String = "",
    val category: String = "book",
    val title: String = "",
    @SerialName("author_or_meta") val authorOrMeta: String = "",
    val description: String = "",
    @SerialName("planning_unit") val planningUnit: String = "pages",
    @SerialName("total_units") val totalUnits: Double = 0.0,
    @SerialName("total_hours") val totalHours: Double = 0.0,
    @SerialName("suggested_days") val suggestedDays: Int = 14,
    val chapters: List<PlanTemplateChapter> = emptyList(),
)

@Serializable
data class QuickFix(
    val kind: String = "",
    val label: String = "",
    val value: String = "",
)

@Serializable
data class DaySlice(
    val date: String = "",
    @SerialName("day_index") val dayIndex: Int = 0,
    val hours: Double = 0.0,
    @SerialName("from_unit") val fromUnit: Double = 0.0,
    @SerialName("to_unit") val toUnit: Double = 0.0,
)

@Serializable
data class ScheduledItem(
    @SerialName("item_id") val itemId: String = "",
    val title: String = "",
    @SerialName("group_name") val groupName: String = "",
    @SerialName("chapter_index") val chapterIndex: Int = 0,
    @SerialName("total_chapters") val totalChapters: Int = 0,
    @SerialName("unit_size") val unitSize: Double = 0.0,
    @SerialName("book_start_unit") val bookStartUnit: Double = 0.0,
    @SerialName("book_end_unit") val bookEndUnit: Double = 0.0,
    @SerialName("norm_hours") val normHours: Double = 0.0,
    val priority: Int = 2,
    @SerialName("remaining_hours") val remainingHours: Double = 0.0,
    @SerialName("my_percent") val myPercent: Int = 0,
    @SerialName("depends_on") val dependsOn: List<String> = emptyList(),
    @SerialName("planned_start") val plannedStart: String = "",
    @SerialName("planned_end") val plannedEnd: String = "",
    @SerialName("must_start_by") val mustStartBy: String = "",
    @SerialName("buffer_days") val bufferDays: Double = 0.0,
    @SerialName("is_critical") val isCritical: Boolean = false,
    @SerialName("start_day_index") val startDayIndex: Int = 0,
    @SerialName("end_day_index") val endDayIndex: Int = 0,
    @SerialName("day_slices") val daySlices: List<DaySlice> = emptyList(),
)

@Serializable
data class FocusItem(
    @SerialName("item_id") val itemId: String = "",
    val title: String = "",
    @SerialName("group_name") val groupName: String = "",
    @SerialName("chapter_index") val chapterIndex: Int = 0,
    @SerialName("total_chapters") val totalChapters: Int = 0,
    @SerialName("from_percent") val fromPercent: Int = 0,
    @SerialName("target_percent") val targetPercent: Int = 100,
    @SerialName("from_unit") val fromUnit: Double = 0.0,
    @SerialName("target_unit") val targetUnit: Double = 0.0,
    @SerialName("book_from_unit") val bookFromUnit: Double = 0.0,
    @SerialName("book_target_unit") val bookTargetUnit: Double = 0.0,
    @SerialName("book_end_unit") val bookEndUnit: Double = 0.0,
    @SerialName("unit_size") val unitSize: Double = 0.0,
    @SerialName("unit_name") val unitName: String = "",
    @SerialName("hours_today") val hoursToday: Double = 0.0,
    @SerialName("is_critical") val isCritical: Boolean = false,
)

@Serializable
data class ScheduleResult(
    @SerialName("track_id") val trackId: String = "",
    @SerialName("planning_unit") val planningUnit: String = "pages",
    val today: String = "",
    @SerialName("due_date") val dueDate: String = "",
    @SerialName("projected_finish") val projectedFinish: String = "",
    @SerialName("weekly_hours") val weeklyHours: Double = 14.0,
    @SerialName("required_weekly_hours") val requiredWeeklyHours: Double = 0.0,
    @SerialName("total_units") val totalUnits: Double = 0.0,
    @SerialName("completed_units") val completedUnits: Double = 0.0,
    @SerialName("today_available") val todayAvailable: Double = 2.0,
    @SerialName("remaining_hours") val remainingHours: Double = 0.0,
    @SerialName("load_percent") val loadPercent: Int = 0,
    @SerialName("deficit_hours") val deficitHours: Double = 0.0,
    @SerialName("is_overloaded") val isOverloaded: Boolean = false,
    @SerialName("pace_factor") val paceFactor: Double = 1.0,
    @SerialName("wip_limit") val wipLimit: Int = 2,
    @SerialName("safety_buffer_pct") val safetyBufferPct: Int = 15,
    @SerialName("quick_fixes") val quickFixes: List<QuickFix> = emptyList(),
    val items: List<ScheduledItem> = emptyList(),
    @SerialName("todays_focus") val todaysFocus: List<FocusItem> = emptyList(),
)

@Serializable
data class DayOff(
    val date: String = "",
    @SerialName("available_hours") val availableHours: Double = 0.0,
    val reason: String = "",
)

@Serializable
data class CalendarSettings(
    @SerialName("weekly_hours") val weeklyHours: Map<String, Double> = defaultWeeklyHours(),
    @SerialName("wip_limit") val wipLimit: Int = 2,
    @SerialName("safety_buffer_pct") val safetyBufferPct: Int = 15,
    @SerialName("pace_factor") val paceFactor: Double = 1.0,
    @SerialName("auto_replan") val autoReplan: Boolean = true,
    @SerialName("days_off") val daysOff: List<DayOff> = emptyList(),
) {
    companion object {
        fun defaultWeeklyHours(): Map<String, Double> = mapOf(
            "mon" to 2.0,
            "tue" to 2.0,
            "wed" to 2.0,
            "thu" to 2.0,
            "fri" to 2.0,
            "sat" to 4.0,
            "sun" to 0.0,
        )
    }
}

@Serializable
data class Note(
    val id: String = "",
    @SerialName("team_id") val teamId: String = "",
    @SerialName("author_name") val authorName: String = "",
    val collection: String = "notes",
    @SerialName("track_id") val trackId: String = "",
    @SerialName("item_id") val itemId: String = "",
    val title: String = "",
    val markdown: String = "",
    val visibility: String = "team",
    @SerialName("latest_rev_num") val latestRevNum: Int = 1,
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class LocalWorkspaceData(
    val tracks: List<Track> = emptyList(),
    val itemsByTrack: Map<String, List<TrackItem>> = emptyMap(),
    val notes: List<Note> = emptyList(),
    val calendar: CalendarSettings = CalendarSettings(),
)
