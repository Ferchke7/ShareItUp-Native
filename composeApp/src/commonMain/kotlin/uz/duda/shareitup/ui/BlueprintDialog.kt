package uz.duda.shareitup.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import uz.duda.shareitup.aps.ApsEngine
import uz.duda.shareitup.i18n.AppStrings
import uz.duda.shareitup.model.CalendarSettings
import uz.duda.shareitup.model.PlanTemplate
import uz.duda.shareitup.model.PlanTemplateChapter
import uz.duda.shareitup.model.Track
import uz.duda.shareitup.model.TrackItem

@Composable
fun BlueprintDialog(
    strings: AppStrings,
    localeCode: String = "ko",
    templates: List<PlanTemplate>,
    calendar: CalendarSettings = CalendarSettings(),
    defaultUnit: String,
    createNewTrackMode: Boolean,
    onDismiss: () -> Unit,
    onApplyToExisting: (List<PlanTemplateChapter>) -> Unit,
    onCreateTrackFromBlueprint: (title: String, unit: String, days: Int, chapters: List<PlanTemplateChapter>) -> Unit,
) {
    val localizedTemplates = remember(templates, localeCode) {
        templates.map { ApsEngine.localizeTemplate(it, localeCode) }
    }
    var activeTab by remember { mutableStateOf(0) } // 0=curated, 1=paste TOC, 2=auto-split
    var selectedTemplateId by remember { mutableStateOf(localizedTemplates.firstOrNull()?.id ?: "book-ddia") }

    // Paste TOC state
    var unitChoice by remember { mutableStateOf(defaultUnit.ifBlank { "pages" }) }
    var rawToc by remember(localeCode) {
        mutableStateOf(
            when (localeCode.lowercase()) {
                "ru" -> "# Часть 1 · Основы систем\n1. Движки хранения и B-деревья — 42 стр\n2. Репликация и кворумы — 48 стр\n# Часть 2 · Практика\n3. Шардирование и транзакции — 50 стр"
                "ko" -> "# 파트 1 · 핵심 구조\n1. 저장소 엔진과 B-Tree - 42쪽\n2. 복제와 합의 알고리즘 - 48쪽\n# 파트 2 · 실전 응용\n3. 파티셔닝과 트랜잭션 - 50쪽"
                else -> "# Part I · Core Concepts\n1. Storage Engines & B-Trees - 42p\n2. Replication & Consensus - 48p\n# Part II · Practice\n3. Partitioning & Transactions - 50p"
            }
        )
    }
    var customPlanTitle by remember { mutableStateOf("") }

    // Auto-split state
    var splitTitle by remember(localeCode) {
        mutableStateOf(
            when (localeCode.lowercase()) {
                "ru" -> "Чистая архитектура"
                "ko" -> "클린 아키텍처"
                else -> "Clean Architecture"
            }
        )
    }
    var splitTotalText by remember { mutableStateOf("360") }
    var splitChaptersText by remember { mutableStateOf("12") }
    var splitSpeedText by remember { mutableStateOf("18") }
    var targetDaysText by remember { mutableStateOf("28") }

    val chosenTemplate = localizedTemplates.find { it.id == selectedTemplateId } ?: localizedTemplates.firstOrNull()

    val parsedChapters = remember(rawToc, unitChoice, localeCode) {
        ApsEngine.parseSyllabusLines(rawToc, planningUnit = unitChoice, localeCode = localeCode)
    }

    val splitChapters = remember(splitTitle, splitTotalText, splitChaptersText, splitSpeedText, unitChoice) {
        val total = splitTotalText.toDoubleOrNull() ?: 300.0
        val count = splitChaptersText.toIntOrNull() ?: 10
        val speed = splitSpeedText.toDoubleOrNull() ?: ApsEngine.defaultUnitsPerHour(unitChoice)
        ApsEngine.generateAutoSplitChapters(
            baseTitle = splitTitle.ifBlank { "Chapter" },
            totalUnits = total,
            chapterCount = count,
            planningUnit = unitChoice,
            unitsPerHour = speed,
        )
    }

    val activeChapters: List<PlanTemplateChapter> = when (activeTab) {
        0 -> chosenTemplate?.chapters.orEmpty()
        1 -> parsedChapters
        else -> splitChapters
    }

    val effectiveUnit = when (activeTab) {
        0 -> chosenTemplate?.planningUnit ?: unitChoice
        else -> unitChoice
    }

    val effectiveDays = when (activeTab) {
        0 -> chosenTemplate?.suggestedDays ?: 28
        else -> (targetDaysText.toIntOrNull() ?: 28).coerceIn(3, 180)
    }

    // Live APS Schedule Forecast before creating!
    val liveForecast = remember(activeChapters, calendar, effectiveUnit, effectiveDays) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val mockTrack = Track(
            id = "preview",
            title = "Preview",
            planningUnit = effectiveUnit,
            dueDate = today.plus(effectiveDays, DateTimeUnit.DAY).toString(),
        )
        val mockItems = activeChapters.mapIndexed { idx, ch ->
            TrackItem(
                id = "pv-$idx",
                trackId = "preview",
                groupName = ch.groupName,
                title = ch.title,
                unitSize = ch.unitSize,
                normHours = ch.normHours,
                priority = ch.priority,
                dependsOn = if (ch.sequentialPrev && idx > 0) listOf("pv-${idx - 1}") else emptyList(),
            )
        }
        ApsEngine.computeSchedule(mockTrack, mockItems, calendar, todayOverride = today)
    }

    val commitAction = {
        if (activeChapters.isNotEmpty()) {
            if (createNewTrackMode) {
                val resolvedTitle = when (activeTab) {
                    0 -> chosenTemplate?.title ?: "Book Plan"
                    1 -> customPlanTitle.ifBlank { activeChapters.first().title }
                    else -> splitTitle.ifBlank { "Book Plan" }
                }
                onCreateTrackFromBlueprint(resolvedTitle, effectiveUnit, effectiveDays, activeChapters)
            } else {
                onApplyToExisting(activeChapters)
            }
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 920.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(20.dp),
            color = ObsidianPalette.BgCard,
            border = BorderStroke(1.dp, ObsidianPalette.BorderStrong),
        ) {
            BoxWithConstraints {
                val isTwoCol = maxWidth >= 660.dp

                Column(
                    modifier = Modifier
                        .padding(22.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Modal Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.blueprintModalTitle,
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        GhostActionBtn(text = strings.cancel, onClick = onDismiss)
                    }

                    // 3-Mode Segmented Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(ObsidianPalette.BgSidebar)
                            .border(1.dp, ObsidianPalette.BorderSubtle, RoundedCornerShape(11.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val tabs = listOf(strings.tabCuratedBooks, strings.tabPasteToc, strings.tabAutoSplit)
                        tabs.forEachIndexed { idx, label ->
                            val active = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) ObsidianPalette.BgCard else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (active) ObsidianPalette.BorderSubtle else Color.Transparent,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable { activeTab = idx }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    val leftBuilder: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            when (activeTab) {
                                0 -> {
                                    localizedTemplates.forEach { tpl ->
                                        val isSel = tpl.id == chosenTemplate?.id
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedTemplateId = tpl.id },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCanvas,
                                            border = BorderStroke(
                                                if (isSel) 1.5.dp else 1.dp,
                                                if (isSel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                                            ),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(13.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = tpl.title,
                                                        color = if (isSel) ObsidianPalette.AccentLavender else ObsidianPalette.TextPrimary,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    PillBadge(
                                                        text = "${fmtNum(tpl.totalUnits)} ${strings.unitLabel(tpl.planningUnit)} · ${ApsEngine.formatHoursShort(tpl.totalHours, localeCode)}",
                                                    )
                                                }
                                                Text(
                                                    text = tpl.authorOrMeta,
                                                    color = ObsidianPalette.TextSecondary,
                                                    fontSize = 11.sp,
                                                )
                                                Text(
                                                    text = tpl.description,
                                                    color = ObsidianPalette.TextSecondary,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    if (createNewTrackMode) {
                                        OutlinedTextField(
                                            value = customPlanTitle,
                                            onValueChange = { customPlanTitle = it },
                                            label = { Text(strings.projectTitlePlaceholder, fontSize = 12.sp) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    UnitChoiceRow(strings = strings, current = unitChoice, onSelect = { unitChoice = it })
                                    Text(
                                        text = strings.pasteTocHint,
                                        color = ObsidianPalette.TextSecondary,
                                        fontSize = 12.sp,
                                    )
                                    OutlinedTextField(
                                        value = rawToc,
                                        onValueChange = { rawToc = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(165.dp),
                                    )
                                }

                                2 -> {
                                    UnitChoiceRow(strings = strings, current = unitChoice, onSelect = { unitChoice = it })
                                    OutlinedTextField(
                                        value = splitTitle,
                                        onValueChange = { splitTitle = it },
                                        label = { Text(strings.autoSplitBookTitle, fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = splitTotalText,
                                            onValueChange = { splitTotalText = it },
                                            label = { Text(strings.totalUnitsLabel, fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = splitChaptersText,
                                            onValueChange = { splitChaptersText = it },
                                            label = { Text(strings.chapterCountLabel, fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = splitSpeedText,
                                            onValueChange = { splitSpeedText = it },
                                            label = { Text(strings.readingSpeedLabel, fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    OutlinedTextField(
                                        value = targetDaysText,
                                        onValueChange = { targetDaysText = it },
                                        label = { Text("${strings.dueDate} (${strings.daysUnitWord})", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    val rightForecastPanel: @Composable () -> Unit = {
                        MinimalCard(
                            modifier = Modifier.fillMaxWidth(),
                            padding = 16.dp,
                            backgroundColor = ObsidianPalette.BgSidebar,
                        ) {
                            Text(
                                text = strings.liveForecastHeader,
                                color = ObsidianPalette.AccentLavender,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(10.dp))

                            ForecastKvRow(strings.projectedFinish, liveForecast.projectedFinish.ifBlank { "—" })
                            Spacer(Modifier.height(6.dp))
                            ForecastKvRow(strings.weeklyBudget, ApsEngine.formatHoursShort(liveForecast.weeklyHours, localeCode))
                            Spacer(Modifier.height(6.dp))
                            ForecastKvRow(
                                strings.totalUnitsLabel,
                                "${fmtNum(liveForecast.totalUnits)} ${strings.unitLabel(effectiveUnit)} (~${ApsEngine.formatHoursShort(liveForecast.remainingHours, localeCode)})",
                            )

                            Spacer(Modifier.height(10.dp))

                            // Green / Amber Verdict Card (matches Figma 5:190 & 9:57)
                            val ok = !liveForecast.isOverloaded
                            MinimalCard(
                                modifier = Modifier.fillMaxWidth(),
                                padding = 12.dp,
                                backgroundColor = if (ok) ObsidianPalette.EmeraldSoft else ObsidianPalette.AmberSoft,
                                borderColor = if (ok) ObsidianPalette.Emerald else ObsidianPalette.Amber,
                            ) {
                                Text(
                                    text = if (ok) {
                                        "✓ ${strings.projectedFinish}: ${liveForecast.projectedFinish}"
                                    } else {
                                        "⚠ ${strings.projectedFinish}: ${liveForecast.projectedFinish}"
                                    },
                                    color = if (ok) ObsidianPalette.Emerald else ObsidianPalette.Amber,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                liveForecast.todaysFocus.firstOrNull()?.let { f ->
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${strings.navToday}: ${fmtNum(f.bookFromUnit)}–${fmtNum(f.bookTargetUnit)} ${strings.unitLabel(effectiveUnit)}",
                                        color = ObsidianPalette.TextPrimary,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }

                            val firstDaySlices = remember(liveForecast) {
                                liveForecast.items
                                    .flatMap { si -> si.daySlices.map { sl -> si.title to sl } }
                                    .groupBy { it.second.date }
                                    .entries
                                    .sortedBy { it.key }
                                    .take(3)
                            }
                            if (firstDaySlices.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                firstDaySlices.forEach { (dateIso, entries) ->
                                    val firstTitle = entries.first().first
                                    val fromU = entries.first().second.fromUnit
                                    val toU = entries.last().second.toUnit
                                    Text(
                                        text = "${dateIso.takeLast(5)} · ${firstTitle.take(22)} (${fmtNum(fromU)}–${fmtNum(toU)} ${strings.unitLabel(effectiveUnit)})",
                                        color = ObsidianPalette.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            PrimaryActionBtn(
                                text = if (createNewTrackMode) strings.createWithBlueprint else strings.applyBlueprint,
                                enabled = activeChapters.isNotEmpty(),
                                onClick = commitAction,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (isTwoCol) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(modifier = Modifier.weight(1.35f)) {
                                leftBuilder()
                            }
                            Box(modifier = Modifier.width(305.dp)) {
                                rightForecastPanel()
                            }
                        }
                    } else {
                        leftBuilder()
                        rightForecastPanel()
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastKvRow(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = ObsidianPalette.BgCard,
        border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, color = ObsidianPalette.TextSecondary, fontSize = 11.5.sp)
            Text(text = value, color = ObsidianPalette.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun UnitChoiceRow(
    strings: AppStrings,
    current: String,
    onSelect: (String) -> Unit,
) {
    val units = listOf(
        "pages" to strings.unitPages,
        "problems" to strings.unitProblems,
        "lectures" to strings.unitLectures,
        "hours" to strings.unitHours,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        units.forEach { (key, label) ->
            val sel = current == key
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCanvas)
                    .border(
                        1.dp,
                        if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                        RoundedCornerShape(8.dp),
                    )
                    .clickable { onSelect(key) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = label,
                    color = if (sel) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
