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

    fun formatHoursShort(hours: Double, localeCode: String = "en"): String {
        val v = round1(max(0.0, hours))
        val numStr = if (kotlin.math.abs(v - v.roundToInt()) < 0.05) "${v.roundToInt()}" else "$v"
        return when (localeCode.lowercase()) {
            "ru" -> "$numStr ч"
            "ko" -> "${numStr}시간"
            else -> "${numStr}h"
        }
    }

    /**
     * Parses raw pasted table-of-contents / syllabus lines into structured chapters.
     * Supports group headings ("Part I: Foundations", "# Section 1"), page ranges ("стр. 39–68", "p. 101-140", "39–68쪽"),
     * and unit/hour counts ("1. Storage Engines - 42p", "Ch 2. Replication (3.5h)", "3. Raft 66쪽", "4. Trees 40 стр.").
     */
    fun parseSyllabusLines(
        rawText: String,
        planningUnit: String = "pages",
        unitsPerHourOverride: Double? = null,
        chainSequential: Boolean = true,
        localeCode: String = "en",
    ): List<PlanTemplateChapter> {
        val uph = (unitsPerHourOverride ?: defaultUnitsPerHour(planningUnit)).coerceAtLeast(0.1)
        val result = mutableListOf<PlanTemplateChapter>()
        var currentGroup = when (localeCode.lowercase()) {
            "ru" -> "Часть 1"
            "ko" -> "파트 1"
            else -> "Part 1"
        }

        val headerRegex = Regex(
            """^(?:#+\s*|part\s+[ivx0-9]+[:.\-·\s]*|section\s+[0-9]+[:.\-·\s]*|часть\s+[ivx0-9]+[:.\-·\s]*|раздел\s+[0-9]+[:.\-·\s]*|파트\s*[0-9]+[:.\-·\s]*|단원\s*[0-9]+[:.\-·\s]*|제\s*[0-9]+\s*부[:.\-·\s]*)(.*)$""",
            RegexOption.IGNORE_CASE,
        )
        val prefixRangeRegex = Regex(
            """(?:[-—–:|·(\s])\s*(?:p\.?|pp\.?|pg\.?|pages?|стр\.?)\s*(\d+)\s*[-–—~]\s*(\d+)\)?\s*$""",
            RegexOption.IGNORE_CASE,
        )
        val suffixRangeRegex = Regex(
            """(?:[-—–:|·(])\s*(\d+)\s*[-–~]\s*(\d+)\s*(?:p\.?|pp\.?|pg\.?|pages?|стр\.?|страниц[аы]?|쪽|페이지)\)?\s*$""",
            RegexOption.IGNORE_CASE,
        )
        val explicitHoursRegex = Regex(
            """(\d+(?:[.,]\d+)?)\s*(?:h\.?|hr\.?|hrs\.?|hours?|ч\.?|час|часа|часов|시간)(?=$|[\s,.)\]\-·:;])""",
            RegexOption.IGNORE_CASE,
        )
        val explicitUnitsRegex = Regex(
            """(\d+(?:[.,]\d+)?)\s*(?:p\.?|pp\.?|pg\.?|pages?|стр\.?|страниц[аы]?|쪽|페이지|prob\.?|problems?|задач[аи]?|문항|문제|lec\.?|lectures?|лекц\.?|зан\.?|강)(?=$|[\s,.)\]\-·:;])""",
            RegexOption.IGNORE_CASE,
        )
        val trailingNumberRegex = Regex("""(?:[-–—·:|]\s*|\()(\d+(?:[.,]\d+)?)\)?\s*$""")

        for (rawLine in rawText.lines()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue

            val headerMatch = headerRegex.find(line)
            val hasExplicitMetric =
                prefixRangeRegex.containsMatchIn(line) ||
                    suffixRangeRegex.containsMatchIn(line) ||
                    explicitHoursRegex.containsMatchIn(line) ||
                    explicitUnitsRegex.containsMatchIn(line) ||
                    trailingNumberRegex.containsMatchIn(line)
            if ((line.startsWith("#") || headerMatch != null) && !hasExplicitMetric) {
                currentGroup = line.trimStart('#').trim().trimEnd(':', '·', '-', '–', '—').ifBlank { currentGroup }
                continue
            }

            val clean = line.replace(Regex("""^[-*•]\s*"""), "").trim()
            if (clean.isBlank()) continue

            val rangeMatch = prefixRangeRegex.find(clean) ?: suffixRangeRegex.find(clean)
            if (rangeMatch != null) {
                val startP = rangeMatch.groupValues[1].toIntOrNull() ?: 1
                val endP = rangeMatch.groupValues[2].toIntOrNull() ?: startP
                val delta = if (endP >= startP) max(1, endP - startP + 1).toDouble() else max(1, endP).toDouble()
                val hrs = if (planningUnit == "hours") delta else max(0.5, round1(delta / uph))
                val titlePart = clean.substring(0, rangeMatch.range.first)
                    .replace(Regex("""[-–—·:|(\s]+$"""), "")
                    .trim()
                    .ifBlank { "Chapter ${result.size + 1}" }
                result += PlanTemplateChapter(
                    groupName = currentGroup,
                    title = titlePart,
                    unitSize = round1(delta),
                    normHours = hrs,
                    priority = 1,
                    sequentialPrev = chainSequential && result.isNotEmpty(),
                )
                continue
            }

            val hoursMatch = explicitHoursRegex.find(clean)
            val unitsMatch = explicitUnitsRegex.find(clean)
            val trailingMatch = if (unitsMatch == null && hoursMatch == null) trailingNumberRegex.find(clean) else null

            val parsedHoursVal = hoursMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
            val parsedUnitsVal = unitsMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
            val trailingVal = trailingMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()

            val parsedUnits: Double = when {
                parsedUnitsVal != null -> max(1.0, parsedUnitsVal)
                trailingVal != null -> max(1.0, trailingVal)
                parsedHoursVal != null && planningUnit == "hours" -> max(0.5, parsedHoursVal)
                parsedHoursVal != null -> max(1.0, round1(parsedHoursVal * uph))
                else -> if (planningUnit == "pages") 25.0 else if (planningUnit == "problems") 5.0 else 2.0
            }

            val parsedHours: Double = when {
                parsedHoursVal != null -> max(0.5, parsedHoursVal)
                planningUnit == "hours" -> max(0.5, parsedUnits)
                else -> max(0.5, round1(parsedUnits / uph))
            }

            var cleanTitle = clean
                .replace(explicitHoursRegex, "")
                .replace(explicitUnitsRegex, "")
                .replace(Regex("""\(\s*[,·\-]?\s*\)"""), "")
                .replace(Regex("""[-–—·:|]\s*\d+(?:[.,]\d+)?\s*$"""), "")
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
        val discreteUnits = planningUnit.lowercase() != "hours"

        val pinnedStartDayById = mutableMapOf<String, Int>()
        for (it in ordered) {
            if (it.plannedStart.isNotBlank()) {
                runCatching { LocalDate.parse(it.plannedStart.take(10)) }.getOrNull()?.let { ps ->
                    val diff = today.daysUntil(ps)
                    if (diff > 0) pinnedStartDayById[it.id] = diff
                }
            }
        }

        var totalUnits = 0.0
        var completedUnits = 0.0
        var totalRemainingEffHours = 0.0

        val effectiveRemById = mutableMapOf<String, Double>()
        for (it in ordered) {
            val u = unitSizes[it.id] ?: if (it.unitSize > 0.0) it.unitSize else it.normHours
            totalUnits += u
            completedUnits += if (discreteUnits && u >= 1.0) {
                round(u * (it.myPercent.coerceIn(0, 100) / 100.0))
            } else {
                u * (it.myPercent.coerceIn(0, 100) / 100.0)
            }
            val rawRem = max(0.0, it.normHours * (1.0 - it.myPercent.coerceIn(0, 100) / 100.0))
            val effRem = if (rawRem <= 0.001) 0.0 else round1((rawRem / paceFactor) * bufferMultiplier)
            effectiveRemById[it.id] = effRem
            totalRemainingEffHours += effRem
        }
        totalRemainingEffHours = round1(totalRemainingEffHours)

        // Forward pass simulation across calendar days + disjoint daily slice tracking + same-day sequential chaining
        val startDayById = mutableMapOf<String, Int>()
        val endDayById = mutableMapOf<String, Int>()
        val slicesById = mutableMapOf<String, MutableList<DaySlice>>()
        val spentHrsById = mutableMapOf<String, Double>()
        val sliceCursorById = mutableMapOf<String, Double>()
        for (it in ordered) {
            val us = unitSizes[it.id] ?: max(1.0, it.unitSize)
            val bEnd = bookEndById[it.id] ?: us
            val bOffset = bEnd - us
            val doneU = if (discreteUnits && us >= 1.0) {
                round(us * (it.myPercent.coerceIn(0, 100) / 100.0))
            } else {
                us * (it.myPercent.coerceIn(0, 100) / 100.0)
            }
            sliceCursorById[it.id] = bOffset + doneU
        }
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
                cap = 1.0
            }

            if (cap > 0.01) {
                var remainingDayCap = cap
                var innerGuard = 0
                while (remainingDayCap > 0.02 && innerGuard < ordered.size + 2) {
                    innerGuard++
                    val ready = ordered.filter { item ->
                        item.id !in doneSet &&
                            (pinnedStartDayById[item.id] ?: 0) <= dayIdx &&
                            item.dependsOn.all { dep -> dep in doneSet || ordered.none { o -> o.id == dep } }
                    }.take(wipLimit)

                    if (ready.isEmpty()) break

                    var progressed = false
                    for ((idx, item) in ready.withIndex()) {
                        if (remainingDayCap <= 0.02) break
                        val slotsLeft = (ready.size - idx).coerceAtLeast(1)
                        val fairShare = remainingDayCap / slotsLeft
                        val need = remWork[item.id] ?: 0.0
                        val totalItemEff = max(0.1, effectiveRemById[item.id] ?: need)
                        val spend = min(need, max(fairShare, min(need, remainingDayCap)))
                        if (spend > 0.001) {
                            progressed = true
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
                            val doneU = if (discreteUnits && us >= 1.0) {
                                round(us * (item.myPercent.coerceIn(0, 100) / 100.0))
                            } else {
                                us * (item.myPercent.coerceIn(0, 100) / 100.0)
                            }
                            val remU = max(0.0, us - doneU)
                            val prevSpent = spentHrsById[item.id] ?: 0.0
                            val nextSpent = prevSpent + spend
                            spentHrsById[item.id] = nextSpent

                            val nextSliceU = remU * (nextSpent / totalItemEff)
                            val prevCursor = sliceCursorById[item.id] ?: (bOffset + doneU)
                            val sliceFrom: Double
                            val sliceTo: Double
                            if (discreteUnits && us >= 1.0) {
                                sliceFrom = min(bEnd, max(bStart, round(prevCursor) + 1.0))
                                sliceTo = min(bEnd, max(sliceFrom, round(bOffset + doneU + nextSliceU)))
                            } else {
                                sliceFrom = round1(min(bEnd, prevCursor))
                                sliceTo = round1(min(bEnd, max(sliceFrom, bOffset + doneU + nextSliceU)))
                            }
                            sliceCursorById[item.id] = sliceTo

                            val itemSlices = slicesById.getOrPut(item.id) { mutableListOf() }
                            val existingToday = itemSlices.lastOrNull()?.takeIf { it.dayIndex == dayIdx }
                            if (existingToday != null) {
                                itemSlices[itemSlices.lastIndex] = existingToday.copy(
                                    hours = round1(existingToday.hours + spend),
                                    toUnit = round1(sliceTo),
                                )
                            } else {
                                itemSlices.add(
                                    DaySlice(
                                        date = currentDate.toString(),
                                        dayIndex = dayIdx,
                                        hours = round1(spend),
                                        fromUnit = round1(sliceFrom),
                                        toUnit = round1(sliceTo),
                                    )
                                )
                            }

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
                    if (!progressed) break
                }
            }
            dayIdx++
        }

        val dueLocalDate = runCatching {
            if (track.dueDate.isNotBlank()) LocalDate.parse(track.dueDate.take(10)) else null
        }.getOrNull() ?: today.plus(max(14, (endDayById.values.maxOrNull() ?: 0)), DateTimeUnit.DAY)

        // Exclude items explicitly deferred strictly after dueLocalDate from pre-deadline overload check
        val undeferredIds = ordered.filter { it ->
            val ps = if (it.plannedStart.isNotBlank()) {
                runCatching { LocalDate.parse(it.plannedStart.take(10)) }.getOrNull()
            } else null
            ps == null || ps <= dueLocalDate
        }.map { it.id }.toSet()

        val projectEndDayIdx = max(
            0,
            endDayById.filterKeys { it in undeferredIds }.values.maxOrNull()
                ?: (endDayById.values.maxOrNull() ?: 0)
        )
        val projectedFinishDate = today.plus(projectEndDayIdx, DateTimeUnit.DAY)

        val daysUntilDue = max(1, today.daysUntil(dueLocalDate))

        var demandUntilDue = 0.0
        var undeferredUncompletedCount = 0
        for (it in ordered) {
            val eff = effectiveRemById[it.id] ?: 0.0
            if (eff > 0.001 && it.id in undeferredIds) {
                demandUntilDue += eff
                undeferredUncompletedCount++
            }
        }
        demandUntilDue = round1(demandUntilDue)

        // Capacity available until due date
        var availUntilDue = 0.0
        for (d in 0..daysUntilDue) {
            availUntilDue += availableHoursOn(today.plus(d, DateTimeUnit.DAY))
        }
        val loadPct = if (availUntilDue > 0.1) {
            ((demandUntilDue / availUntilDue) * 100.0).roundToInt()
        } else if (demandUntilDue > 0.0) {
            200
        } else {
            0
        }
        val deficitHours = round1(max(0.0, demandUntilDue - availUntilDue))
        val isOverloaded = demandUntilDue > 0.0 && (deficitHours > 0.2 || projectedFinishDate > dueLocalDate)
        val requiredWeeklyHours = round1((demandUntilDue / daysUntilDue.toDouble()) * 7.0)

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
            val remEffForItem = max(0.1, effectiveRemById[it.id] ?: hrsToday)
            val totalEffForItem = max(0.2, (it.normHours / paceFactor) * bufferMultiplier)
            val pctGain = ((hrsToday / totalEffForItem) * 100.0).roundToInt().coerceAtLeast(5)
            val targetPct = if (remEffForItem - hrsToday <= 0.02) 100 else (it.myPercent + pctGain).coerceAtMost(100)
            val effectiveUnitSize = unitSizes[it.id] ?: if (it.unitSize > 0.0) it.unitSize else it.normHours
            val fromU = if (discreteUnits && effectiveUnitSize >= 1.0) {
                round(effectiveUnitSize * (it.myPercent / 100.0))
            } else {
                round1(effectiveUnitSize * (it.myPercent / 100.0))
            }
            val targetU = if (discreteUnits && effectiveUnitSize >= 1.0) {
                round(effectiveUnitSize * (targetPct / 100.0))
            } else {
                round1(effectiveUnitSize * (targetPct / 100.0))
            }
            val bEnd = bookEndById[it.id] ?: effectiveUnitSize
            val bStart = bookStartById[it.id] ?: 1.0
            val bOffset = bEnd - effectiveUnitSize
            val bookFrom = if (discreteUnits && effectiveUnitSize >= 1.0) {
                min(bEnd, max(bStart, round(bOffset + fromU) + 1.0))
            } else {
                round1(min(bEnd, bOffset + fromU))
            }
            val bookTarget = if (discreteUnits && effectiveUnitSize >= 1.0) {
                min(bEnd, max(bookFrom, round(bOffset + targetU)))
            } else {
                round1(min(bEnd, max(bookFrom, bOffset + targetU)))
            }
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
            if (undeferredUncompletedCount > 1) {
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

    fun localizeTemplate(tpl: PlanTemplate, localeCode: String): PlanTemplate {
        val lang = localeCode.lowercase()
        if (lang == "en") {
            if (tpl.id == "exam-topik") {
                val enCh = listOf(
                    "Week 1 · Grammar" to "Core Intermediate/Advanced Grammar & Connectors",
                    "Week 1 · Reading" to "Reading Strategies (Main Idea & Inference)",
                    "Week 2 · Listening" to "Listening Dialogues, News & Interviews",
                    "Week 3 · Writing" to "Writing Q51–52 Fill-in & Q53 Chart Summary",
                    "Week 3 · Writing" to "Writing Q54 Long Essay Structure & Practice",
                    "Week 4 · Mock Exams" to "3 Full Timed Past Papers & Error Review",
                )
                return tpl.copy(
                    title = "TOPIK II · 4-Week Study Plan",
                    authorOrMeta = "24 sessions · Reading, Listening & Essay 54",
                    description = "Step-by-step preparation roadmap including chart summary (Q53) and essay structure (Q54).",
                    chapters = tpl.chapters.mapIndexed { i, c ->
                        enCh.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c
                    },
                )
            }
            return tpl
        }

        if (lang == "ko") {
            return when (tpl.id) {
                "book-ddia" -> {
                    val chs = listOf(
                        "제1부 · 데이터 시스템의 기초" to "1장. 신뢰할 수 있고 확장 가능하며 유지보수하기 쉬운 애플리케이션",
                        "제1부 · 데이터 시스템의 기초" to "2장. 데이터 모델과 질의 언어",
                        "제1부 · 데이터 시스템의 기초" to "3장. 저장소와 검색 (LSM-Tree와 B-Tree)",
                        "제1부 · 데이터 시스템의 기초" to "4장. 부호화와 발전 (스키마 진화)",
                        "제2부 · 분산 데이터" to "5장. 복제 (Replication)",
                        "제2부 · 분산 데이터" to "6장. 파티셔닝 (Sharding)",
                        "제2부 · 분산 데이터" to "7장. 트랜잭션과 격리 수준",
                        "제2부 · 분산 데이터" to "8장. 분산 시스템의 문제점",
                        "제2부 · 분산 데이터" to "9장. 일관성과 합의 (Raft / Paxos)",
                        "제3부 · 파생 데이터" to "10장. 일괄 처리 (Batch Processing)",
                        "제3부 · 파생 데이터" to "11장. 스트림 처리 (Stream Processing)",
                        "제3부 · 파생 데이터" to "12장. 데이터 시스템의 미래",
                    )
                    tpl.copy(
                        title = "데이터 중심 애플리케이션 설계 (DDIA)",
                        authorOrMeta = "마틴 클레프만 · 560쪽 · 12개 장",
                        description = "저장소 엔진(LSM·B-Tree), 복제, 파티셔닝, 트랜잭션, 분산 합의(Raft) 완독 플랜.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "book-ostep" -> {
                    val chs = listOf(
                        "1부 · 가상화" to "프로세스, CPU API 및 제한적 직접 실행",
                        "1부 · 가상화" to "CPU 스케줄링과 다단계 피드백 큐(MLFQ)",
                        "1부 · 가상화" to "주소 공간, 페이징 및 TLB 구조",
                        "2부 · 병행성" to "스레드, 락(Lock) 및 조건 변수",
                        "2부 · 병행성" to "세마포어와 대표적인 동시성 버그 분석",
                        "3부 · 영속성" to "I/O 장치, 파일 시스템 및 크래시 일관성",
                    )
                    tpl.copy(
                        title = "운영체제: 아주 쉬운 세 가지 이야기 (OSTEP)",
                        authorOrMeta = "Arpaci-Dusseau · 480쪽 · 6개 핵심 모듈",
                        description = "CPU·메모리 가상화, 병행성 제어, 파일 시스템 및 복구 구조를 단계별로 학습.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "book-gopl" -> {
                    val chs = listOf(
                        "핵심 문법" to "1장. 프로그램 구조, 기본 타입과 슬라이스",
                        "핵심 문법" to "2장. 함수, 메서드 및 인터페이스 설계",
                        "동시성 모델" to "3장. 고루틴과 버퍼/비버퍼 채널",
                        "동시성 모델" to "4장. select 다중화와 취소 제어",
                        "동시성 모델" to "5장. 공유 메모리 동기화와 레이스 디텍터",
                        "실전 서버" to "6장. 패키지, 모듈 및 클린 아키텍처",
                        "실전 서버" to "7장. 단위 테스트, 벤치마크 및 pprof 분석",
                        "실전 서버" to "8장. HTTP/2, Context 및 무중단 종료",
                    )
                    tpl.copy(
                        title = "Go 동시성 & 백엔드 시스템 프로그래밍",
                        authorOrMeta = "Donovan & Kernighan · 360쪽 · 8개 모듈",
                        description = "고루틴, 채널, 동기화 프리미티브, 클린 아키텍처 및 pprof 성능 프로파일링.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "exam-blind75" -> {
                    val chs = listOf(
                        "기초 핵심" to "배열, 해시맵 및 누적 합(Prefix Sum)",
                        "기초 핵심" to "투 포인터 & 슬라이딩 윈도우",
                        "자료구조" to "스택, 단조 큐 및 이진 탐색",
                        "자료구조" to "연결 리스트 및 트리 탐색 (DFS / BFS)",
                        "자료구조" to "트라이(Trie) 및 우선순위 큐(Heap)",
                        "심화 알고리즘" to "백트래킹 & 조합 탐색",
                        "심화 알고리즘" to "그래프, 위상 정렬 및 최단 경로",
                        "심화 알고리즘" to "1차원 및 2차원 동적 계획법 (DP)",
                        "심화 알고리즘" to "구간 병합 및 그리디 최적화",
                    )
                    tpl.copy(
                        title = "알고리즘 & 코딩 테스트 핵심 75선 (Blind 75)",
                        authorOrMeta = "핵심 75문제 · 9가지 필수 패턴",
                        description = "배열·투 포인터부터 트리, 그래프 위상 정렬, 동적 계획법(DP)까지 체계적 정복.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "goal-mvp-ship" -> {
                    val chs = listOf(
                        "1단계 · 아키텍처" to "요구사항 정의, PostgreSQL 스키마 및 API 설계",
                        "2단계 · 핵심 엔진" to "도메인 로직, 스케줄링 알고리즘 및 단위 테스트",
                        "3단계 · 인터페이스" to "미니멀 웹 및 네이티브 앱 화면 구현",
                        "4단계 · 통합 검증" to "인증, 실시간 동기화 및 예외 케이스 보완",
                        "5단계 · 배포 자동화" to "Docker / CI-CD 파이프라인 및 실서버 배포",
                        "6단계 · 최종 정리" to "README, 아키텍처 다이어그램 및 시연 준비",
                    )
                    tpl.copy(
                        title = "오픈소스 프로덕트 / 캡스톤 MVP 완주 플랜",
                        authorOrMeta = "6단계 마일스톤 · 설계부터 배포까지",
                        description = "DB 스키마 설계, 핵심 도메인 엔진, 미니멀 UI, 테스트, Docker 배포 및 최종 보고서.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                else -> tpl
            }
        }

        if (lang == "ru") {
            return when (tpl.id) {
                "book-ddia" -> {
                    val chs = listOf(
                        "Часть I · Основы систем" to "1. Надёжные, масштабируемые и удобные приложения",
                        "Часть I · Основы систем" to "2. Модели данных и языки запросов",
                        "Часть I · Основы систем" to "3. Хранение и извлечение (LSM и B-деревья)",
                        "Часть I · Основы систем" to "4. Кодирование и эволюция схем",
                        "Часть II · Распределённые данные" to "5. Репликация",
                        "Часть II · Распределённые данные" to "6. Партиционирование (шардирование)",
                        "Часть II · Распределённые данные" to "7. Транзакции и уровни изоляции",
                        "Часть II · Распределённые данные" to "8. Проблемы распределённых систем",
                        "Часть II · Распределённые данные" to "9. Согласованность и консенсус (Raft / Paxos)",
                        "Часть III · Производные данные" to "10. Пакетная обработка",
                        "Часть III · Производные данные" to "11. Потоковая обработка",
                        "Часть III · Производные данные" to "12. Будущее систем данных",
                    )
                    tpl.copy(
                        title = "Высоконагруженные приложения (DDIA)",
                        authorOrMeta = "Мартин Клеппман · 560 стр · 12 глав",
                        description = "Хранилища, индексы, репликация, шардирование, транзакции и консенсус Raft.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "book-ostep" -> {
                    val chs = listOf(
                        "1 · Виртуализация" to "Процессы, API процессора и прямое выполнение",
                        "1 · Виртуализация" to "Планирование CPU и очереди MLFQ",
                        "1 · Виртуализация" to "Адресные пространства, страницы и TLB",
                        "2 · Конкурентность" to "Потоки, мьютексы и условные переменные",
                        "2 · Конкурентность" to "Семафоры и типовые ошибки синхронизации",
                        "3 · Надёжное хранение" to "Устройства ввода-вывода, ФС и журналирование",
                    )
                    tpl.copy(
                        title = "Операционные системы: Три простые части (OSTEP)",
                        authorOrMeta = "Arpaci-Dusseau · 480 стр · 6 модулей",
                        description = "Виртуализация CPU и памяти, многопоточность и надёжные файловые системы.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "book-gopl" -> {
                    val chs = listOf(
                        "Основы языка" to "1. Структура программы, типы и срезы",
                        "Основы языка" to "2. Функции, методы и интерфейсы",
                        "Конкурентность" to "3. Горутины и буферизованные каналы",
                        "Конкурентность" to "4. Мультиплексирование select и отмена контекста",
                        "Конкурентность" to "5. Пакет sync, мьютексы и детектор гонок",
                        "Продакшен" to "6. Пакеты, модули и чистая архитектура",
                        "Продакшен" to "7. Тестирование, бенчмарки и pprof",
                        "Продакшен" to "8. HTTP/2, Context и плавная остановка сервера",
                    )
                    tpl.copy(
                        title = "Конкурентность и системы на Go",
                        authorOrMeta = "Донован и Керниган · 360 стр · 8 модулей",
                        description = "Горутины, каналы, select, примитивы sync, чистая архитектура и профилирование pprof.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "exam-blind75" -> {
                    val chs = listOf(
                        "Базовые паттерны" to "Массивы, хеш-таблицы и префиксные суммы",
                        "Базовые паттерны" to "Два указателя и скользящее окно",
                        "Структуры данных" to "Стек, монотонная очередь и бинарный поиск",
                        "Структуры данных" to "Связные списки и деревья (DFS / BFS)",
                        "Структуры данных" to "Префиксные деревья (Trie) и кучи (Heap)",
                        "Продвинутые темы" to "Перебор с возвратом (Backtracking)",
                        "Продвинутые темы" to "Графы, топосорт и кратчайшие пути",
                        "Продвинутые темы" to "Одномерное и двумерное ДП",
                        "Продвинутые темы" to "Интервалы и жадные алгоритмы",
                    )
                    tpl.copy(
                        title = "Алгоритмы и паттерны (Blind 75 / NeetCode)",
                        authorOrMeta = "75 ключевых задач · 9 разделов",
                        description = "От массивов и двух указателей до деревьев, графов и динамического программирования.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "exam-topik" -> {
                    val chs = listOf(
                        "Неделя 1 · Грамматика" to "Ключевая грамматика и связки среднего/высокого уровня",
                        "Неделя 1 · Чтение" to "Стратегии чтения (главная мысль и пропуски)",
                        "Неделя 2 · Аудирование" to "Аудирование: новости, интервью и лекции",
                        "Неделя 3 · Письмо" to "Письмо 51–52 и описание графиков (задание 53)",
                        "Неделя 3 · Письмо" to "Структура и аргументация эссе (задание 54)",
                        "Неделя 4 · Практика" to "3 полных пробных теста на время и разбор ошибок",
                    )
                    tpl.copy(
                        title = "TOPIK II · План подготовки на 4 недели",
                        authorOrMeta = "24 занятия · Грамматика, Чтение, Эссе 54",
                        description = "Пошаговый график подготовки с разбором структуры письменной части (53–54).",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                "goal-mvp-ship" -> {
                    val chs = listOf(
                        "1 · Архитектура" to "Постановка задачи, схема PostgreSQL и API-контракт",
                        "2 · Ядро системы" to "Доменная логика, алгоритмы и модульные тесты",
                        "3 · Интерфейс" to "Минималистичный веб и нативный клиент",
                        "4 · Интеграция" to "Авторизация, live-синхронизация и крайние случаи",
                        "5 · Релиз" to "Docker / CI-CD конвейер и деплой на сервер",
                        "6 · Защита" to "Документация, схемы архитектуры и финальное демо",
                    )
                    tpl.copy(
                        title = "Запуск продукта / Дипломный MVP до релиза",
                        authorOrMeta = "6 этапов · Полный цикл разработки",
                        description = "Схема БД, ядро и тесты, чистый интерфейс, авторизация, Docker CI/CD и документация.",
                        chapters = tpl.chapters.mapIndexed { i, c -> chs.getOrNull(i)?.let { (g, t) -> c.copy(groupName = g, title = t) } ?: c },
                    )
                }
                else -> tpl
            }
        }
        return tpl
    }
}
