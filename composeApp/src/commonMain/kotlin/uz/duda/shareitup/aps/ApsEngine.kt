package uz.duda.shareitup.aps

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import uz.duda.shareitup.model.CalendarSettings
import uz.duda.shareitup.model.DaySlice
import uz.duda.shareitup.model.FocusItem
import uz.duda.shareitup.model.PlanTemplate
import uz.duda.shareitup.model.PlanTemplateChapter
import uz.duda.shareitup.model.QuickFix
import uz.duda.shareitup.model.ScheduleResult
import uz.duda.shareitup.model.ScheduledItem
import uz.duda.shareitup.model.Track
import uz.duda.shareitup.model.TrackItem
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

object ApsEngine {

    fun defaultUnitsPerHour(planningUnit: String): Double = when (planningUnit.lowercase()) {
        "pages" -> 15.0
        "problems" -> 1.5
        "lectures" -> 0.8
        else -> 1.0
    }

    fun round1(value: Double): Double = round(value * 10.0) / 10.0

    fun formatDurationHuman(hours: Double, localeCode: String = "en"): String {
        val totalMins = max(0, (hours * 60.0).roundToInt())
        val lang = localeCode.lowercase()
        if (totalMins <= 0) {
            return when (lang) {
                "ru" -> "0 мин"
                "ko" -> "0분"
                else -> "0m"
            }
        }
        val h = totalMins / 60
        val m = totalMins % 60
        return when {
            h == 0 -> when (lang) {
                "ru" -> "$m мин"
                "ko" -> "${m}분"
                else -> "${m}m"
            }
            m == 0 -> when (lang) {
                "ru" -> "$h ч"
                "ko" -> "${h}시간"
                else -> "${h}h"
            }
            else -> when (lang) {
                "ru" -> "$h ч $m мин"
                "ko" -> "${h}시간 ${m}분"
                else -> "${h}h ${m}m"
            }
        }
    }

    /**
     * Parses raw pasted table-of-contents / syllabus lines into structured chapters.
     * Supports group headings ("Part I: Foundations", "# Section 1") and lines with unit counts
     * ("1. Storage Engines - 42p", "Ch 2. Replication (48 pages, 3.5h)", "3. Raft 66쪽", "4. Trees 40 стр").
     */
    fun parseSyllabusLines(
        rawText: String,
        planningUnit: String = "pages",
        unitsPerHourOverride: Double? = null,
        chainSequential: Boolean = true,
    ): List<PlanTemplateChapter> {
        val uph = (unitsPerHourOverride ?: defaultUnitsPerHour(planningUnit)).coerceAtLeast(0.1)
        val result = mutableListOf<PlanTemplateChapter>()
        var currentGroup = ""

        val headerRegex = Regex(
            """^(?:#+\s*|part\s+[ivx0-9]+[:.\-·\s]*|section\s+[0-9]+[:.\-·\s]*|раздел\s+[0-9]+[:.\-·\s]*|파트\s*[0-9]+[:.\-·\s]*|제\s*[0-9]+\s*부[:.\-·\s]*)(.+)$""",
            RegexOption.IGNORE_CASE,
        )
        val explicitHoursRegex = Regex(
            """(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hours|ч|час|시간)(?=$|[\s,.)\]\-·:;])""",
            RegexOption.IGNORE_CASE,
        )
        val explicitUnitsRegex = Regex(
            """(\d+(?:\.\d+)?)\s*(?:p|pp|pages?|стр|쪽|페이지|prob|problems?|задач|문제|lec|lectures?|лекц|강)(?=$|[\s,.)\]\-·:;])""",
            RegexOption.IGNORE_CASE,
        )
        val trailingNumberRegex = Regex("""(?:[-–—·:|]\s*|\()(\d+(?:\.\d+)?)\)?\s*$""")

        for (rawLine in rawText.lines()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue

            // Check if line is a section/part header without unit metrics
            val headerMatch = headerRegex.find(line)
            val hasExplicitMetric = explicitHoursRegex.containsMatchIn(line) || explicitUnitsRegex.containsMatchIn(line)
            if ((line.startsWith("#") || headerMatch != null) && !hasExplicitMetric) {
                currentGroup = line.trimStart('#').trim().trimEnd(':')
                continue
            }

            val hoursMatch = explicitHoursRegex.find(line)
            val unitsMatch = explicitUnitsRegex.find(line)
            val trailingMatch = if (unitsMatch == null && hoursMatch == null) trailingNumberRegex.find(line) else null

            val parsedUnits: Double = when {
                unitsMatch != null -> unitsMatch.groupValues[1].toDoubleOrNull() ?: 10.0
                trailingMatch != null -> trailingMatch.groupValues[1].toDoubleOrNull() ?: 10.0
                hoursMatch != null && planningUnit == "hours" -> hoursMatch.groupValues[1].toDoubleOrNull() ?: 1.0
                else -> if (planningUnit == "pages") 25.0 else if (planningUnit == "problems") 5.0 else 2.0
            }

            val parsedHours: Double = when {
                hoursMatch != null -> hoursMatch.groupValues[1].toDoubleOrNull() ?: round1(parsedUnits / uph)
                planningUnit == "hours" -> parsedUnits
                else -> max(0.5, round1(parsedUnits / uph))
            }

            var cleanTitle = line
                .replace(explicitHoursRegex, "")
                .replace(explicitUnitsRegex, "")
                .replace(Regex("""\(\s*[,·\-]?\s*\)"""), "")
                .replace(Regex("""[-–—·:|]\s*\d+(?:\.\d+)?\s*$"""), "")
                .replace(Regex("""[-–—·:|,\s]+$"""), "")
                .trim()

            if (cleanTitle.isBlank()) {
                cleanTitle = "Chapter ${result.size + 1}"
            }

            result += PlanTemplateChapter(
                groupName = currentGroup,
                title = cleanTitle,
                unitSize = round1(parsedUnits),
                normHours = max(0.5, round1(parsedHours)),
                priority = 1,
                sequentialPrev = chainSequential && result.isNotEmpty(),
            )
        }
        return result
    }

    /**
     * Automatically splits a book, problem set, or course into N sequential chapters/milestones
     * with concrete unit ranges (e.g. "Ch 1 · 1–35", "Ch 2 · 36–70").
     */
    fun generateAutoSplitChapters(
        baseTitle: String,
        totalUnits: Double,
        chapterCount: Int,
        planningUnit: String = "pages",
        unitsPerHour: Double = defaultUnitsPerHour(planningUnit),
        chainSequential: Boolean = true,
    ): List<PlanTemplateChapter> {
        val safeCount = chapterCount.coerceIn(1, 60)
        val safeTotal = max(safeCount.toDouble(), totalUnits)
        val safeUph = unitsPerHour.coerceAtLeast(0.1)
        val totalInt = safeTotal.roundToInt()
        val baseSlice = totalInt / safeCount
        val remainder = totalInt % safeCount

        val chapters = mutableListOf<PlanTemplateChapter>()
        var cursor = 1
        for (idx in 0 until safeCount) {
            val size = baseSlice + if (idx < remainder) 1 else 0
            val end = cursor + size - 1
            val prefix = if (baseTitle.isNotBlank()) "${idx + 1}. $baseTitle" else "Chapter ${idx + 1}"
            val rangeSuffix = if (size > 1) " ($cursor–$end)" else " (#$cursor)"
            val hours = if (planningUnit == "hours") size.toDouble() else max(0.5, round1(size / safeUph))

            chapters += PlanTemplateChapter(
                groupName = if (safeCount >= 6) "Part ${(idx / max(1, (safeCount + 2) / 3)) + 1}" else "",
                title = "$prefix$rangeSuffix",
                unitSize = size.toDouble(),
                normHours = hours,
                priority = 1,
                sequentialPrev = chainSequential && idx > 0,
            )
            cursor = end + 1
        }
        return chapters
    }

    /**
     * Computes deterministic CPM + capacity-constrained daily schedule and concrete Today's Focus slices.
     */
    fun computeSchedule(
        track: Track,
        items: List<TrackItem>,
        calendar: CalendarSettings,
        todayOverride: LocalDate? = null,
    ): ScheduleResult {
        val today = todayOverride ?: Clock.System.todayIn(TimeZone.currentSystemDefault())
        val planningUnit = track.planningUnit.ifBlank { "pages" }
        val paceFactor = calendar.paceFactor.coerceIn(0.3, 3.0)
        val bufferMultiplier = 1.0 + (calendar.safetyBufferPct.coerceIn(0, 100) / 100.0)
        val wipLimit = calendar.wipLimit.coerceIn(1, 6)

        val dayOffMap = calendar.daysOff.associate { it.date to it.availableHours.coerceAtLeast(0.0) }

        fun availableHoursOn(date: LocalDate): Double {
            val iso = date.toString()
            dayOffMap[iso]?.let { return it }
            val key = when (date.dayOfWeek) {
                DayOfWeek.MONDAY -> "mon"
                DayOfWeek.TUESDAY -> "tue"
                DayOfWeek.WEDNESDAY -> "wed"
                DayOfWeek.THURSDAY -> "thu"
                DayOfWeek.FRIDAY -> "fri"
                DayOfWeek.SATURDAY -> "sat"
                DayOfWeek.SUNDAY -> "sun"
                else -> "mon"
            }
            return (calendar.weeklyHours[key] ?: 0.0).coerceAtLeast(0.0)
        }

        val weeklyHours = round1(
            listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
                .sumOf { (calendar.weeklyHours[it] ?: 0.0).coerceAtLeast(0.0) }
        )
        val todayAvail = round1(availableHoursOn(today))

        // Cumulative book page / unit offsets in natural input chapter order
        val unitSizes = mutableMapOf<String, Double>()
        val bookStartById = mutableMapOf<String, Double>()
        val bookEndById = mutableMapOf<String, Double>()
        val chapterIdxById = mutableMapOf<String, Int>()
        var cumCursor = 0.0
        items.forEachIndexed { idx, it ->
            val u = if (it.unitSize > 0.0) it.unitSize else max(0.5, it.normHours)
            unitSizes[it.id] = u
            chapterIdxById[it.id] = idx + 1
            bookStartById[it.id] = if (u >= 1.0) round1(cumCursor + 1.0) else round1(cumCursor)
            cumCursor += u
            bookEndById[it.id] = round1(cumCursor)
        }

        // Topological sort respecting dependsOn + priority
        val ordered = topologicalOrder(items)

        var totalUnits = 0.0
        var completedUnits = 0.0
        var totalRemainingEffHours = 0.0

        val effectiveRemById = mutableMapOf<String, Double>()
        for (it in ordered) {
            val u = unitSizes[it.id] ?: if (it.unitSize > 0.0) it.unitSize else it.normHours
            totalUnits += u
            completedUnits += u * (it.myPercent.coerceIn(0, 100) / 100.0)
            val rawRem = max(0.0, it.normHours * (1.0 - it.myPercent.coerceIn(0, 100) / 100.0))
            val effRem = if (rawRem <= 0.001) 0.0 else round1((rawRem / paceFactor) * bufferMultiplier)
            effectiveRemById[it.id] = effRem
            totalRemainingEffHours += effRem
        }
        totalRemainingEffHours = round1(totalRemainingEffHours)

        // Forward pass simulation across calendar days + daily slice tracking
        val startDayById = mutableMapOf<String, Int>()
        val endDayById = mutableMapOf<String, Int>()
        val slicesById = mutableMapOf<String, MutableList<DaySlice>>()
        val spentHrsById = mutableMapOf<String, Double>()
        val remWork = effectiveRemById.toMutableMap()
        val doneSet = ordered.filter { (remWork[it.id] ?: 0.0) <= 0.001 }.map { it.id }.toMutableSet()
        for (doneId in doneSet) {
            startDayById[doneId] = 0
            endDayById[doneId] = 0
        }

        val todaysAllocHours = linkedMapOf<String, Double>()
        var dayIdx = 0
        val maxHorizonDays = 365

        while (doneSet.size < ordered.size && dayIdx < maxHorizonDays) {
            val currentDate = today.plus(dayIdx, DateTimeUnit.DAY)
            var cap = availableHoursOn(currentDate)
            if (cap <= 0.01 && dayIdx > 60 && weeklyHours <= 0.01) {
                // Prevent infinite stall if user zeroed out all weekly hours
                cap = 1.0
            }

            if (cap > 0.01) {
                val ready = ordered.filter { item ->
                    item.id !in doneSet && item.dependsOn.all { dep -> dep in doneSet || ordered.none { o -> o.id == dep } }
                }.take(wipLimit)

                if (ready.isNotEmpty()) {
                    var remainingDayCap = cap
                    for ((idx, item) in ready.withIndex()) {
                        if (remainingDayCap <= 0.01) break
                        val slotsLeft = (ready.size - idx).coerceAtLeast(1)
                        val fairShare = remainingDayCap / slotsLeft
                        val need = remWork[item.id] ?: 0.0
                        val totalItemEff = max(0.1, effectiveRemById[item.id] ?: need)
                        val spend = min(need, max(fairShare, min(need, remainingDayCap)))
                        if (spend > 0.001) {
                            if (item.id !in startDayById) {
                                startDayById[item.id] = dayIdx
                            }
                            if (dayIdx == 0) {
                                todaysAllocHours[item.id] = (todaysAllocHours[item.id] ?: 0.0) + spend
                            }
                            val us = unitSizes[item.id] ?: max(1.0, item.unitSize)
                            val bEnd = bookEndById[item.id] ?: us
                            val bStart = bookStartById[item.id] ?: 1.0
                            val bOffset = bEnd - us
                            val doneU = us * (item.myPercent.coerceIn(0, 100) / 100.0)
                            val remU = max(0.0, us - doneU)
                            val prevSpent = spentHrsById[item.id] ?: 0.0
                            val nextSpent = prevSpent + spend
                            spentHrsById[item.id] = nextSpent

                            val prevSliceU = remU * (prevSpent / totalItemEff)
                            val nextSliceU = remU * (nextSpent / totalItemEff)
                            val sliceFrom = min(bEnd, max(bStart, kotlin.math.floor(bOffset + doneU + prevSliceU) + 1.0))
                            val sliceTo = min(bEnd, max(sliceFrom, round(bOffset + doneU + nextSliceU)))
                            slicesById.getOrPut(item.id) { mutableListOf() }.add(
                                DaySlice(
                                    date = currentDate.toString(),
                                    dayIndex = dayIdx,
                                    hours = round1(spend),
                                    fromUnit = round1(sliceFrom),
                                    toUnit = round1(sliceTo),
                                )
                            )

                            val left = need - spend
                            remWork[item.id] = left
                            remainingDayCap -= spend
                            if (left <= 0.01) {
                                remWork[item.id] = 0.0
                                endDayById[item.id] = dayIdx
                                doneSet += item.id
                            }
                        }
                    }
                }
            }
            dayIdx++
        }

        val projectEndDayIdx = max(0, (endDayById.values.maxOrNull() ?: 0))
        val projectedFinishDate = today.plus(projectEndDayIdx, DateTimeUnit.DAY)

        val dueLocalDate = runCatching {
            if (track.dueDate.isNotBlank()) LocalDate.parse(track.dueDate.take(10)) else null
        }.getOrNull() ?: today.plus(max(14, projectEndDayIdx), DateTimeUnit.DAY)

        val daysUntilDue = max(1, today.daysUntil(dueLocalDate))

        // Capacity available until due date
        var availUntilDue = 0.0
        for (d in 0..daysUntilDue) {
            availUntilDue += availableHoursOn(today.plus(d, DateTimeUnit.DAY))
        }
        val loadPct = if (availUntilDue > 0.1) {
            ((totalRemainingEffHours / availUntilDue) * 100.0).roundToInt()
        } else if (totalRemainingEffHours > 0.0) {
            200
        } else {
            0
        }
        val deficitHours = round1(max(0.0, totalRemainingEffHours - availUntilDue))
        val isOverloaded = deficitHours > 0.2 || projectedFinishDate > dueLocalDate
        val requiredWeeklyHours = round1((totalRemainingEffHours / daysUntilDue.toDouble()) * 7.0)

        // Backward pass for slack / critical path
        val childrenMap = mutableMapOf<String, MutableList<String>>()
        for (it in ordered) {
            for (dep in it.dependsOn) {
                childrenMap.getOrPut(dep) { mutableListOf() }.add(it.id)
            }
        }
        val latestFinishDay = mutableMapOf<String, Int>()
        val slackDays = mutableMapOf<String, Double>()
        val deadlineIdx = max(projectEndDayIdx, today.daysUntil(dueLocalDate))

        for (it in ordered.asReversed()) {
            val sIdx = startDayById[it.id] ?: projectEndDayIdx
            val eIdx = endDayById[it.id] ?: projectEndDayIdx
            val dur = max(0, eIdx - sIdx)
            val succs = childrenMap[it.id].orEmpty()
            val lf = if (succs.isEmpty()) {
                deadlineIdx
            } else {
                succs.minOf { childId ->
                    val childLf = latestFinishDay[childId] ?: deadlineIdx
                    val childDur = max(0, (endDayById[childId] ?: 0) - (startDayById[childId] ?: 0))
                    (childLf - childDur - 1).coerceAtLeast(0)
                }
            }
            latestFinishDay[it.id] = lf
            val ls = lf - dur
            slackDays[it.id] = (ls - sIdx).toDouble()
        }

        val scheduledItems = ordered.map { it ->
            val sIdx = startDayById[it.id] ?: 0
            val eIdx = endDayById[it.id] ?: sIdx
            val buffer = slackDays[it.id] ?: 0.0
            val isCrit = it.myPercent < 100 && buffer <= 1.0
            val mustStart = today.plus(max(0, (sIdx + buffer.roundToInt())), DateTimeUnit.DAY)
            ScheduledItem(
                itemId = it.id,
                title = it.title,
                groupName = it.groupName,
                chapterIndex = chapterIdxById[it.id] ?: 1,
                totalChapters = items.size,
                unitSize = it.unitSize,
                bookStartUnit = bookStartById[it.id] ?: 1.0,
                bookEndUnit = bookEndById[it.id] ?: it.unitSize,
                normHours = it.normHours,
                priority = it.priority,
                remainingHours = effectiveRemById[it.id] ?: 0.0,
                myPercent = it.myPercent,
                dependsOn = it.dependsOn,
                plannedStart = today.plus(sIdx, DateTimeUnit.DAY).toString(),
                plannedEnd = today.plus(eIdx, DateTimeUnit.DAY).toString(),
                mustStartBy = mustStart.toString(),
                bufferDays = round1(max(0.0, buffer)),
                isCritical = isCrit,
                startDayIndex = sIdx,
                endDayIndex = eIdx,
                daySlices = slicesById[it.id].orEmpty(),
            )
        }

        // Build Today's Focus with concrete unit slices (e.g. p. 0 -> 28 / 42)
        val focusSource: List<Pair<TrackItem, Double>> = if (todaysAllocHours.isNotEmpty()) {
            todaysAllocHours.entries.mapNotNull { (id, hrs) ->
                ordered.find { it.id == id }?.let { it to hrs }
            }
        } else {
            // Even on rest days, show next actionable slice preview (~1.5h) so user can read ahead
            ordered.filter { it.myPercent < 100 && it.dependsOn.all { d -> (ordered.find { o -> o.id == d }?.myPercent ?: 100) >= 100 } }
                .take(wipLimit)
                .map { it to min(effectiveRemById[it.id] ?: 1.0, 1.5) }
        }

        val focusItems = focusSource.map { (it, hrsToday) ->
            val totalEffForItem = max(0.2, (it.normHours / paceFactor) * bufferMultiplier)
            val pctGain = ((hrsToday / totalEffForItem) * 100.0).roundToInt().coerceAtLeast(5)
            val targetPct = (it.myPercent + pctGain).coerceAtMost(100)
            val effectiveUnitSize = unitSizes[it.id] ?: if (it.unitSize > 0.0) it.unitSize else it.normHours
            val fromU = round1(effectiveUnitSize * (it.myPercent / 100.0))
            val targetU = round1(effectiveUnitSize * (targetPct / 100.0))
            val bEnd = bookEndById[it.id] ?: effectiveUnitSize
            val bStart = bookStartById[it.id] ?: 1.0
            val bOffset = bEnd - effectiveUnitSize
            val bookFrom = min(bEnd, max(bStart, kotlin.math.floor(bOffset + fromU) + 1.0))
            val bookTarget = min(bEnd, max(bookFrom, round(bOffset + targetU)))
            val crit = (slackDays[it.id] ?: 0.0) <= 1.0
            FocusItem(
                itemId = it.id,
                title = it.title,
                groupName = it.groupName,
                chapterIndex = chapterIdxById[it.id] ?: 1,
                totalChapters = items.size,
                fromPercent = it.myPercent,
                targetPercent = targetPct,
                fromUnit = fromU,
                targetUnit = targetU,
                bookFromUnit = round1(bookFrom),
                bookTargetUnit = round1(bookTarget),
                bookEndUnit = round1(bEnd),
                unitSize = effectiveUnitSize,
                unitName = planningUnit,
                hoursToday = round1(hrsToday),
                isCritical = crit,
            )
        }

        val quickFixes = mutableListOf<QuickFix>()
        if (isOverloaded) {
            val realisticFinish = projectedFinishDate.plus(2, DateTimeUnit.DAY).toString()
            quickFixes += QuickFix(
                kind = "extend_deadline",
                label = "Move deadline to $realisticFinish",
                value = realisticFinish,
            )
            val extraPerWeek = max(1.0, ceil(requiredWeeklyHours - weeklyHours))
            quickFixes += QuickFix(
                kind = "add_hours",
                label = "+${round1(extraPerWeek)}h / week capacity",
                value = round1(extraPerWeek).toString(),
            )
            if (ordered.any { it.priority >= 3 && it.myPercent < 100 }) {
                quickFixes += QuickFix(
                    kind = "defer_flexible",
                    label = "Defer low-priority chapters",
                    value = "p3",
                )
            }
        }

        return ScheduleResult(
            trackId = track.id,
            planningUnit = planningUnit,
            today = today.toString(),
            dueDate = dueLocalDate.toString(),
            projectedFinish = projectedFinishDate.toString(),
            weeklyHours = weeklyHours,
            requiredWeeklyHours = requiredWeeklyHours,
            totalUnits = round1(totalUnits),
            completedUnits = round1(completedUnits),
            todayAvailable = todayAvail,
            remainingHours = totalRemainingEffHours,
            loadPercent = loadPct,
            deficitHours = deficitHours,
            isOverloaded = isOverloaded,
            paceFactor = paceFactor,
            wipLimit = wipLimit,
            safetyBufferPct = calendar.safetyBufferPct,
            quickFixes = quickFixes,
            items = scheduledItems,
            todaysFocus = focusItems,
        )
    }

    private fun topologicalOrder(items: List<TrackItem>): List<TrackItem> {
        if (items.size <= 1) return items
        val byId = items.associateBy { it.id }
        val inDegree = items.associate { it.id to 0 }.toMutableMap()
        val outgoing = mutableMapOf<String, MutableList<String>>()

        for (item in items) {
            for (dep in item.dependsOn) {
                if (dep in byId && dep != item.id) {
                    inDegree[item.id] = (inDegree[item.id] ?: 0) + 1
                    outgoing.getOrPut(dep) { mutableListOf() }.add(item.id)
                }
            }
        }

        val ready = items.filter { (inDegree[it.id] ?: 0) == 0 }
            .sortedBy { it.priority }
            .toMutableList()
        val sorted = mutableListOf<TrackItem>()

        while (ready.isNotEmpty()) {
            val current = ready.removeAt(0)
            sorted += current
            for (nextId in outgoing[current.id].orEmpty()) {
                val deg = (inDegree[nextId] ?: 1) - 1
                inDegree[nextId] = deg
                if (deg == 0) {
                    byId[nextId]?.let { nextItem ->
                        ready += nextItem
                        ready.sortBy { it.priority }
                    }
                }
            }
        }

        // Append any cyclic leftovers deterministically
        if (sorted.size < items.size) {
            val visited = sorted.map { it.id }.toSet()
            sorted += items.filter { it.id !in visited }
        }
        return sorted
    }

    fun builtinTemplates(): List<PlanTemplate> = listOf(
        PlanTemplate(
            id = "book-ddia",
            category = "book",
            title = "Designing Data-Intensive Applications",
            authorOrMeta = "Martin Kleppmann · 560p · 12 Chapters",
            description = "Foundations of reliable, scalable, and maintainable distributed data systems.",
            planningUnit = "pages",
            totalUnits = 560.0,
            totalHours = 40.0,
            suggestedDays = 28,
            chapters = listOf(
                PlanTemplateChapter("Part I · Foundations", "1. Reliable, Scalable & Maintainable Apps", "", 26.0, 2.0, 1, false),
                PlanTemplateChapter("Part I · Foundations", "2. Data Models and Query Languages", "", 42.0, 3.0, 1, true),
                PlanTemplateChapter("Part I · Foundations", "3. Storage and Retrieval (LSM & B-Trees)", "", 42.0, 3.5, 1, true),
                PlanTemplateChapter("Part I · Foundations", "4. Encoding and Evolution", "", 40.0, 2.5, 2, true),
                PlanTemplateChapter("Part II · Distributed Data", "5. Replication", "", 48.0, 3.5, 1, true),
                PlanTemplateChapter("Part II · Distributed Data", "6. Partitioning", "", 26.0, 2.0, 1, true),
                PlanTemplateChapter("Part II · Distributed Data", "7. Transactions & Isolation Levels", "", 52.0, 4.0, 1, true),
                PlanTemplateChapter("Part II · Distributed Data", "8. The Trouble with Distributed Systems", "", 46.0, 3.5, 1, true),
                PlanTemplateChapter("Part II · Distributed Data", "9. Consistency and Consensus (Raft/Paxos)", "", 66.0, 5.0, 1, true),
                PlanTemplateChapter("Part III · Derived Data", "10. Batch Processing", "", 50.0, 3.5, 2, true),
                PlanTemplateChapter("Part III · Derived Data", "11. Stream Processing", "", 54.0, 3.5, 2, true),
                PlanTemplateChapter("Part III · Derived Data", "12. The Future of Data Systems", "", 68.0, 4.0, 3, true),
            ),
        ),
        PlanTemplate(
            id = "book-ostep",
            category = "book",
            title = "Operating Systems: Three Easy Pieces (OSTEP)",
            authorOrMeta = "Arpaci-Dusseau · 480p · Core Systems",
            description = "Virtualization, concurrency, and persistence broken into clear daily readings.",
            planningUnit = "pages",
            totalUnits = 480.0,
            totalHours = 32.0,
            suggestedDays = 24,
            chapters = listOf(
                PlanTemplateChapter("1 · Virtualization", "Processes, CPU API & Direct Execution", "", 65.0, 4.5, 1, false),
                PlanTemplateChapter("1 · Virtualization", "CPU Scheduling & MLFQ", "", 55.0, 4.0, 1, true),
                PlanTemplateChapter("1 · Virtualization", "Address Spaces, Paging & TLBs", "", 95.0, 6.5, 1, true),
                PlanTemplateChapter("2 · Concurrency", "Threads, Locks & Condition Variables", "", 80.0, 5.5, 1, true),
                PlanTemplateChapter("2 · Concurrency", "Semaphores & Common Concurrency Bugs", "", 65.0, 4.5, 2, true),
                PlanTemplateChapter("3 · Persistence", "I/O Devices, Filesystems & Crash Consistency", "", 120.0, 7.0, 1, true),
            ),
        ),
        PlanTemplate(
            id = "book-gopl",
            category = "book",
            title = "Concurrency & Systems in Go",
            authorOrMeta = "Donovan & Kernighan · 360p · 8 Modules",
            description = "Idiomatic Go architecture, goroutines, channels, sync primitives, and profiling.",
            planningUnit = "pages",
            totalUnits = 360.0,
            totalHours = 24.0,
            suggestedDays = 18,
            chapters = listOf(
                PlanTemplateChapter("Core Language", "1. Program Structure, Types & Slices", "", 55.0, 3.5, 1, false),
                PlanTemplateChapter("Core Language", "2. Functions, Methods & Interfaces", "", 65.0, 4.5, 1, true),
                PlanTemplateChapter("Concurrency", "3. Goroutines & Unbuffered/Buffered Channels", "", 50.0, 3.5, 1, true),
                PlanTemplateChapter("Concurrency", "4. Multiplexing with select & Cancellation", "", 40.0, 3.0, 1, true),
                PlanTemplateChapter("Concurrency", "5. Shared-Variable Concurrency & Race Detector", "", 45.0, 3.0, 1, true),
                PlanTemplateChapter("Production", "6. Packages, Modules & Clean Architecture", "", 35.0, 2.0, 2, true),
                PlanTemplateChapter("Production", "7. Testing, Benchmarks & pprof Profiling", "", 40.0, 2.5, 2, true),
                PlanTemplateChapter("Production", "8. HTTP/2, Context & Graceful Shutdown", "", 30.0, 2.0, 2, true),
            ),
        ),
        PlanTemplate(
            id = "exam-blind75",
            category = "exam",
            title = "Algorithms & Coding Patterns (75 Problems)",
            authorOrMeta = "75 Curated Problems · 9 Core Patterns",
            description = "Structured problem-solving roadmap from Arrays & Two Pointers to Graphs & DP.",
            planningUnit = "problems",
            totalUnits = 75.0,
            totalHours = 50.0,
            suggestedDays = 30,
            chapters = listOf(
                PlanTemplateChapter("Foundations", "Arrays, Hashing & Prefix Sums", "", 9.0, 5.0, 1, false),
                PlanTemplateChapter("Foundations", "Two Pointers & Sliding Window", "", 9.0, 5.5, 1, true),
                PlanTemplateChapter("Data Structures", "Stack, Monotonic Queue & Binary Search", "", 8.0, 5.0, 1, true),
                PlanTemplateChapter("Data Structures", "Linked Lists & Trees (DFS / BFS)", "", 14.0, 9.0, 1, true),
                PlanTemplateChapter("Data Structures", "Tries & Priority Queues (Heaps)", "", 6.0, 4.5, 2, true),
                PlanTemplateChapter("Advanced", "Backtracking & Combinatorics", "", 5.0, 4.0, 2, true),
                PlanTemplateChapter("Advanced", "Graphs, Topological Sort & Shortest Path", "", 9.0, 6.5, 1, true),
                PlanTemplateChapter("Advanced", "1D & 2D Dynamic Programming", "", 11.0, 8.0, 1, true),
                PlanTemplateChapter("Advanced", "Intervals & Greedy Optimization", "", 4.0, 2.5, 2, true),
            ),
        ),
        PlanTemplate(
            id = "exam-topik",
            category = "exam",
            title = "TOPIK II (한국어능력시험) 4주 완성 플랜",
            authorOrMeta = "읽기 · 듣기 · 쓰기 54번 · 실전 모의고사",
            description = "기출 유형 분석부터 쓰기 53·54번 논술, 실전 시간 배분까지 4주 완성 계획표.",
            planningUnit = "lectures",
            totalUnits = 24.0,
            totalHours = 30.0,
            suggestedDays = 28,
            chapters = listOf(
                PlanTemplateChapter("1주차 · 어휘·문법", "중·고급 핵심 문법 및 연결어미 정리", "", 4.0, 4.5, 1, false),
                PlanTemplateChapter("1주차 · 읽기", "읽기 유형별 풀이 전략 (중심 생각·빈칸 추론)", "", 5.0, 6.0, 1, true),
                PlanTemplateChapter("2주차 · 듣기", "듣기 담화 유형 및 뉴스·대담 집중 훈련", "", 5.0, 5.5, 1, true),
                PlanTemplateChapter("3주차 · 쓰기", "쓰기 51·52번 빈칸 완성 및 53번 도표 분석", "", 4.0, 5.0, 1, true),
                PlanTemplateChapter("3주차 · 쓰기", "쓰기 54번 장문 논술 구조화 및 첨삭 연습", "", 3.0, 5.0, 1, true),
                PlanTemplateChapter("4주차 · 실전", "기출 실전 모의고사 3회분 & 오답 복습", "", 3.0, 4.0, 1, true),
            ),
        ),
        PlanTemplate(
            id = "goal-mvp-ship",
            category = "goal",
            title = "Ship Open-Source Product / Capstone MVP",
            authorOrMeta = "6 Milestones · End-to-End Delivery",
            description = "Minimalist milestone execution plan: schema, core engine, clean UI, tests, CI/CD, and docs.",
            planningUnit = "hours",
            totalUnits = 28.0,
            totalHours = 28.0,
            suggestedDays = 14,
            chapters = listOf(
                PlanTemplateChapter("1 · Architecture", "Problem scope, PostgreSQL schema & API contract", "", 4.0, 4.0, 1, false),
                PlanTemplateChapter("2 · Core Engine", "Domain logic, algorithms & unit tests", "", 7.0, 7.0, 1, true),
                PlanTemplateChapter("3 · Interface", "Minimalist frontend / native UI flows", "", 7.0, 7.0, 1, true),
                PlanTemplateChapter("4 · Integration", "Auth, real-time sync & edge-case polish", "", 4.0, 4.0, 1, true),
                PlanTemplateChapter("5 · Release", "Docker / CI-CD pipeline & live deployment", "", 3.0, 3.0, 2, true),
                PlanTemplateChapter("6 · Documentation", "README, architecture diagrams & final demo", "", 3.0, 3.0, 2, true),
            ),
        ),
    )
}
