package uz.duda.shareitup.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import uz.duda.shareitup.aps.ApsEngine
import uz.duda.shareitup.i18n.AppStrings
import uz.duda.shareitup.model.PlanTemplate
import uz.duda.shareitup.model.PlanTemplateChapter

@Composable
fun BlueprintDialog(
    strings: AppStrings,
    templates: List<PlanTemplate>,
    defaultUnit: String,
    createNewTrackMode: Boolean,
    onDismiss: () -> Unit,
    onApplyToExisting: (List<PlanTemplateChapter>) -> Unit,
    onCreateTrackFromBlueprint: (title: String, unit: String, days: Int, chapters: List<PlanTemplateChapter>) -> Unit,
) {
    var activeTab by remember { mutableStateOf(0) } // 0=curated, 1=paste TOC, 2=auto-split
    var selectedTemplateId by remember { mutableStateOf(templates.firstOrNull()?.id ?: "book-ddia") }

    // Paste TOC state
    var unitChoice by remember { mutableStateOf(defaultUnit.ifBlank { "pages" }) }
    var rawToc by remember {
        mutableStateOf(
            "Part I: Core Concepts\n1. Storage Engines & B-Trees - 42p\n2. Replication & Consensus - 48p\nPart II: Practice\n3. Partitioning & Transactions - 50p"
        )
    }
    var customPlanTitle by remember { mutableStateOf("") }

    // Auto-split state
    var splitTitle by remember { mutableStateOf("Clean Architecture") }
    var splitTotalText by remember { mutableStateOf("360") }
    var splitChaptersText by remember { mutableStateOf("12") }
    var splitSpeedText by remember { mutableStateOf("15") }

    val parsedChapters = remember(rawToc, unitChoice) {
        ApsEngine.parseSyllabusLines(rawToc, planningUnit = unitChoice)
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(16.dp),
            color = ObsidianPalette.BgSidebar,
            border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.blueprintModalTitle,
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    GhostActionBtn(text = strings.cancel, onClick = onDismiss)
                }

                // Segmented 3-mode switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianPalette.BgCard)
                        .border(1.dp, ObsidianPalette.BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val tabs = listOf(strings.tabCuratedBooks, strings.tabPasteToc, strings.tabAutoSplit)
                    tabs.forEachIndexed { idx, label ->
                        val active = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) ObsidianPalette.AccentViolet else Color.Transparent)
                                .clickable { activeTab = idx }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else ObsidianPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                            )
                        }
                    }
                }

                when (activeTab) {
                    0 -> {
                        val chosen = templates.find { it.id == selectedTemplateId } ?: templates.firstOrNull()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            templates.forEach { tpl ->
                                val isSel = tpl.id == chosen?.id
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedTemplateId = tpl.id },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                                    ),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = tpl.title,
                                                color = ObsidianPalette.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            PillBadge(
                                                text = "${fmtNum(tpl.totalUnits)} ${strings.unitLabel(tpl.planningUnit)} · ${fmtNum(tpl.totalHours)}h",
                                            )
                                        }
                                        Text(
                                            text = tpl.authorOrMeta,
                                            color = ObsidianPalette.TextSecondary,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }

                        if (chosen != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PrimaryActionBtn(
                                    text = if (createNewTrackMode) strings.createWithBlueprint else strings.applyBlueprint,
                                    onClick = {
                                        if (createNewTrackMode) {
                                            onCreateTrackFromBlueprint(
                                                chosen.title,
                                                chosen.planningUnit,
                                                chosen.suggestedDays,
                                                chosen.chapters,
                                            )
                                        } else {
                                            onApplyToExisting(chosen.chapters)
                                        }
                                        onDismiss()
                                    },
                                )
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
                                .height(150.dp),
                        )

                        val sumU = parsedChapters.sumOf { it.unitSize }
                        val sumH = parsedChapters.sumOf { it.normHours }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillBadge(
                                text = "${parsedChapters.size} · ${fmtNum(sumU)} ${strings.unitLabel(unitChoice)} · ~${fmtNum(sumH)}h",
                            )
                            PrimaryActionBtn(
                                text = if (createNewTrackMode) strings.createWithBlueprint else strings.applyBlueprint,
                                enabled = parsedChapters.isNotEmpty(),
                                onClick = {
                                    if (createNewTrackMode) {
                                        onCreateTrackFromBlueprint(
                                            customPlanTitle.ifBlank { parsedChapters.first().title },
                                            unitChoice,
                                            28,
                                            parsedChapters,
                                        )
                                    } else {
                                        onApplyToExisting(parsedChapters)
                                    }
                                    onDismiss()
                                },
                            )
                        }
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

                        // Compact preview of first 3 generated slices
                        MinimalCard(padding = 10.dp, backgroundColor = ObsidianPalette.BgCard) {
                            splitChapters.take(3).forEach { ch ->
                                Text(
                                    text = "${ch.title}  ·  ${fmtNum(ch.unitSize)} ${strings.unitLabel(unitChoice)} (~${fmtNum(ch.normHours)}h)",
                                    color = ObsidianPalette.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            if (splitChapters.size > 3) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "+ ${splitChapters.size - 3} ...",
                                    color = ObsidianPalette.TextMuted,
                                    fontSize = 11.sp,
                                )
                            }
                        }

                        val sumH = splitChapters.sumOf { it.normHours }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillBadge(text = "${splitChapters.size} · ~${fmtNum(sumH)}h")
                            PrimaryActionBtn(
                                text = if (createNewTrackMode) strings.createWithBlueprint else strings.applyBlueprint,
                                enabled = splitChapters.isNotEmpty(),
                                onClick = {
                                    if (createNewTrackMode) {
                                        onCreateTrackFromBlueprint(
                                            splitTitle.ifBlank { "Book Plan" },
                                            unitChoice,
                                            28,
                                            splitChapters,
                                        )
                                    } else {
                                        onApplyToExisting(splitChapters)
                                    }
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }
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
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (sel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard)
                    .border(
                        1.dp,
                        if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                        RoundedCornerShape(7.dp),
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
