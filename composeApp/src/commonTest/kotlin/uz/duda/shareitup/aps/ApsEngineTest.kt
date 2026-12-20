package uz.duda.shareitup.aps

import kotlinx.datetime.LocalDate
import uz.duda.shareitup.model.CalendarSettings
import uz.duda.shareitup.model.Track
import uz.duda.shareitup.model.TrackItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApsEngineTest {

    @Test
    fun parseSyllabusLinesExtractsGroupsUnitsAndSequentialLinks() {
        val raw = """
            Part I: Storage Foundations
            1. LSM-Trees & SSTables - 42p
            2. B-Trees & Crash Recovery (36 pages, 3h)
            # Part II: Distributed Systems
            3. Replication & Leaderless Quorum - 48 стр
            4. Raft Consensus 60쪽
        """.trimIndent()

        val chapters = ApsEngine.parseSyllabusLines(raw, planningUnit = "pages", unitsPerHourOverride = 15.0)
        assertEquals(4, chapters.size)

        assertEquals("Part I: Storage Foundations", chapters[0].groupName)
        assertEquals("1. LSM-Trees & SSTables", chapters[0].title)
        assertEquals(42.0, chapters[0].unitSize)
        assertFalse(chapters[0].sequentialPrev)

        assertEquals(36.0, chapters[1].unitSize)
        assertEquals(3.0, chapters[1].normHours)
        assertTrue(chapters[1].sequentialPrev)

        assertEquals("Part II: Distributed Systems", chapters[2].groupName)
        assertEquals(48.0, chapters[2].unitSize)

        assertEquals(60.0, chapters[3].unitSize)
        assertEquals(4.0, chapters[3].normHours)

        // Page-range & dotted-abbreviation edge cases across RU / EN / KO
        val rangedRaw = """
            Глава 2. Модели данных — стр. 39–68
            Chapter 7: Transactions (p. 101-140)
            2장. 데이터 모델 — 39–68쪽
            1. Chapter 1 — 30 p.
        """.trimIndent()
        val ranged = ApsEngine.parseSyllabusLines(rangedRaw, planningUnit = "pages", unitsPerHourOverride = 15.0, localeCode = "ru")
        assertEquals(4, ranged.size)
        assertEquals("Глава 2. Модели данных", ranged[0].title)
        assertEquals(30.0, ranged[0].unitSize)
        assertEquals("Chapter 7: Transactions", ranged[1].title)
        assertEquals(40.0, ranged[1].unitSize)
        assertEquals("2장. 데이터 모델", ranged[2].title)
        assertEquals(30.0, ranged[2].unitSize)
        assertEquals("1. Chapter 1", ranged[3].title)
        assertEquals(30.0, ranged[3].unitSize)
    }

    @Test
    fun generateAutoSplitChaptersPreservesTotalUnitsExactly() {
        val split = ApsEngine.generateAutoSplitChapters(
            baseTitle = "DDIA",
            totalUnits = 560.0,
            chapterCount = 12,
            planningUnit = "pages",
            unitsPerHour = 14.0,
        )
        assertEquals(12, split.size)
        assertEquals(560.0, split.sumOf { it.unitSize })
        assertFalse(split.first().sequentialPrev)
        assertTrue(split.drop(1).all { it.sequentialPrev })
        assertTrue(split.first().title.contains("1–47"))
    }

    @Test
    fun computeScheduleProducesConcreteUnitSlicesAndOverloadFixes() {
        val today = LocalDate(2026, 12, 21) // Monday
        val track = Track(
            id = "t1",
            title = "DDIA Study",
            planningUnit = "pages",
            dueDate = "2026-12-24", // Tight 3-day deadline -> overloaded
        )
        val items = listOf(
            TrackItem(id = "c1", trackId = "t1", groupName = "Part I", title = "Ch 1", unitSize = 30.0, normHours = 2.0, priority = 1),
            TrackItem(id = "c2", trackId = "t1", groupName = "Part I", title = "Ch 2", unitSize = 60.0, normHours = 4.5, priority = 1, dependsOn = listOf("c1")),
            TrackItem(id = "c3", trackId = "t1", groupName = "Part II", title = "Ch 3", unitSize = 90.0, normHours = 6.5, priority = 3, dependsOn = listOf("c2")),
        )
        val calendar = CalendarSettings(
            weeklyHours = mapOf("mon" to 2.0, "tue" to 2.0, "wed" to 2.0, "thu" to 2.0, "fri" to 2.0, "sat" to 0.0, "sun" to 0.0),
            wipLimit = 1,
            safetyBufferPct = 0,
            paceFactor = 1.0,
        )

        val sched = ApsEngine.computeSchedule(track, items, calendar, todayOverride = today)
        assertEquals(180.0, sched.totalUnits)
        assertEquals(0.0, sched.completedUnits)
        assertTrue(sched.isOverloaded)
        assertTrue(sched.quickFixes.any { it.kind == "extend_deadline" })
        assertTrue(sched.quickFixes.any { it.kind == "add_hours" })
        assertTrue(sched.todaysFocus.isNotEmpty())

        val firstFocus = sched.todaysFocus.first()
        assertEquals("c1", firstFocus.itemId)
        assertEquals(30.0, firstFocus.targetUnit)
        assertEquals(1.0, firstFocus.bookFromUnit)
        assertEquals(30.0, firstFocus.bookTargetUnit)
        assertEquals(100, firstFocus.targetPercent)
        assertTrue(sched.items.first().daySlices.isNotEmpty())
        assertEquals(31.0, sched.items[1].bookStartUnit)
        assertEquals(90.0, sched.items[1].bookEndUnit)
    }

    @Test
    fun formatDurationHumanFormatsMinutesAndHoursAcrossLocales() {
        assertEquals("45m", ApsEngine.formatDurationHuman(0.75, "en"))
        assertEquals("1 ч 15 мин", ApsEngine.formatDurationHuman(1.25, "ru"))
        assertEquals("2시간", ApsEngine.formatDurationHuman(2.0, "ko"))
        assertEquals("0 мин", ApsEngine.formatDurationHuman(0.0, "ru"))
    }

    @Test
    fun builtinTemplatesCoverBooksExamsAndGoals() {
        val templates = ApsEngine.builtinTemplates()
        assertTrue(templates.size >= 6)
        assertTrue(templates.all { it.chapters.isNotEmpty() && it.totalUnits > 0.0 && it.totalHours > 0.0 })
        val koDdia = ApsEngine.localizeTemplate(templates.first { it.id == "book-ddia" }, "ko")
        assertTrue(koDdia.title.contains("데이터 중심"))
        assertTrue(koDdia.chapters.first().title.contains("1장."))
    }

    @Test
    fun computeScheduleDisjointSlicesSameDayChainAndDeferRelief() {
        val monday = LocalDate(2026, 12, 21)
        val cal105 = CalendarSettings(
            weeklyHours = mapOf("mon" to 1.05, "tue" to 1.05, "wed" to 0.90, "thu" to 2.5, "fri" to 2.0, "sat" to 0.0, "sun" to 0.0),
            wipLimit = 2,
            safetyBufferPct = 0,
            paceFactor = 1.0,
        )
        val track30 = Track(id = "disjoint", title = "30p", planningUnit = "pages", dueDate = "2026-12-23")
        val item30 = listOf(TrackItem(id = "c1", trackId = "disjoint", title = "Ch 1", unitSize = 30.0, normHours = 3.0, priority = 1))
        val res30 = ApsEngine.computeSchedule(track30, item30, cal105, todayOverride = monday)
        val slices = res30.items.first().daySlices
        assertEquals(3, slices.size)
        assertEquals(1.0, slices[0].fromUnit)
        assertEquals(11.0, slices[0].toUnit)
        assertEquals(12.0, slices[1].fromUnit)
        assertEquals(21.0, slices[1].toUnit)
        assertEquals(22.0, slices[2].fromUnit)
        assertEquals(30.0, slices[2].toUnit)

        // Same-day sequential chain on 2.5h Thursday + deferring optional chapter past due date
        val thursday = LocalDate(2026, 12, 24)
        val chainTrack = Track(id = "chain", title = "Chain", planningUnit = "pages", dueDate = "2026-12-24")
        val chainItems = listOf(
            TrackItem(id = "s1", trackId = "chain", title = "Step 1", unitSize = 15.0, normHours = 1.0, priority = 1),
            TrackItem(id = "s2", trackId = "chain", title = "Step 2", unitSize = 20.0, normHours = 1.0, priority = 1, dependsOn = listOf("s1")),
            TrackItem(id = "s3", trackId = "chain", title = "Optional", unitSize = 30.0, normHours = 2.0, priority = 3, dependsOn = listOf("s2")),
        )
        val overRes = ApsEngine.computeSchedule(chainTrack, chainItems, cal105, todayOverride = thursday)
        assertTrue(overRes.isOverloaded)
        assertTrue(overRes.todaysFocus.size >= 2)
        assertEquals("s1", overRes.todaysFocus[0].itemId)
        assertEquals("s2", overRes.todaysFocus[1].itemId)

        val deferredItems = chainItems.map { if (it.id == "s3") it.copy(plannedStart = "2026-12-25") else it }
        val relieved = ApsEngine.computeSchedule(chainTrack, deferredItems, cal105, todayOverride = thursday)
        assertFalse(relieved.isOverloaded)
        assertEquals(0.0, relieved.deficitHours)
    }
}
