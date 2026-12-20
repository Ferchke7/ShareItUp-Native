package uz.duda.shareitup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import uz.duda.shareitup.aps.ApsEngine
import uz.duda.shareitup.i18n.AppStrings
import uz.duda.shareitup.model.FocusItem
import uz.duda.shareitup.model.Note
import uz.duda.shareitup.model.ScheduledItem
import uz.duda.shareitup.model.TrackItem
import uz.duda.shareitup.platform.currentPlatformLabel
import uz.duda.shareitup.state.NavSection
import uz.duda.shareitup.state.WorkspaceController
import uz.duda.shareitup.ui.BlueprintDialog
import uz.duda.shareitup.ui.GhostActionBtn
import uz.duda.shareitup.ui.LanguageSelectorPill
import uz.duda.shareitup.ui.MinimalCard
import uz.duda.shareitup.ui.ObsidianPalette
import uz.duda.shareitup.ui.PillBadge
import uz.duda.shareitup.ui.PrimaryActionBtn
import uz.duda.shareitup.ui.ShareItUpTheme
import uz.duda.shareitup.ui.fmtNum
import uz.duda.shareitup.ui.fmtTimer
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ShareItUpApp(
    externalController: WorkspaceController? = null,
    onToggleMiniWidget: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val controller = externalController ?: remember { WorkspaceController(scope) }

    ShareItUpTheme(isDark = controller.isDarkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ObsidianPalette.BgCanvas,
        ) {
            when {
                controller.isBooting -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ObsidianPalette.AccentViolet)
                    }
                }

                !controller.isReadyForWorkspace -> {
                    AuthWelcomeScreen(controller)
                }

                else -> {
                    AdaptiveWorkspaceShell(
                        controller = controller,
                        onToggleMiniWidget = onToggleMiniWidget,
                    )
                }
            }
        }
    }
}

/**
 * Floating Menu-Bar / System Tray Focus Companion Widget (matches Figma 8:165).
 * Always on top over PDF readers or IDEs on macOS, Windows, and Linux.
 */
@Composable
fun MiniFocusWidgetSurface(
    controller: WorkspaceController,
    onOpenMainWindow: () -> Unit,
) {
    ShareItUpTheme(isDark = controller.isDarkTheme) {
        val s = controller.strings
        val track = controller.selectedTrack
        val topFocus = controller.currentSchedule?.todaysFocus?.firstOrNull()
        val uLabel = s.unitLabel(track?.planningUnit ?: "pages")
        var thoughtText by remember { mutableStateOf("") }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ObsidianPalette.BgSidebar,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, ObsidianPalette.AccentViolet),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.miniWidgetTitle.uppercase(),
                            color = ObsidianPalette.AccentLavender,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        PillBadge(
                            text = "⌘⇧Space",
                            textColor = ObsidianPalette.TextSecondary,
                            bgColor = ObsidianPalette.BgElevated,
                            modifier = Modifier.clickable { onOpenMainWindow() },
                        )
                    }

                    // Active Book Slice + Countdown Row
                    MinimalCard(
                        modifier = Modifier.fillMaxWidth(),
                        padding = 12.dp,
                        backgroundColor = ObsidianPalette.BgCard,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topFocus?.title ?: track?.title ?: s.appTitle,
                                    color = ObsidianPalette.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (topFocus != null) {
                                        "${fmtNum(topFocus.bookFromUnit)} → ${fmtNum(topFocus.bookTargetUnit)} $uLabel"
                                    } else {
                                        s.nothingLeftToday
                                    },
                                    color = ObsidianPalette.Emerald,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = fmtTimer(controller.timerSecondsLeft),
                                color = ObsidianPalette.AccentLavender,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { controller.toggleTimer() },
                            )
                        }
                    }

                    // Quick Markdown Thought Capture
                    OutlinedTextField(
                        value = thoughtText,
                        onValueChange = { thoughtText = it },
                        placeholder = { Text(s.quickThoughtPlaceholder, fontSize = 11.5.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (thoughtText.isNotBlank()) {
                        GhostActionBtn(
                            text = "+ ${s.saveQuickThoughtBtn}",
                            onClick = {
                                controller.appendQuickThought(thoughtText)
                                thoughtText = ""
                            },
                        )
                    }
                    PrimaryActionBtn(
                        text = if (topFocus != null) {
                            "✓ ${fmtNum(topFocus.bookTargetUnit)} $uLabel"
                        } else if (controller.isTimerRunning) {
                            s.pauseTimer
                        } else {
                            s.startTimer
                        },
                        onClick = {
                            if (thoughtText.isNotBlank()) {
                                controller.appendQuickThought(thoughtText)
                                thoughtText = ""
                            }
                            if (topFocus != null) {
                                controller.completeFocusSlice(topFocus)
                            } else {
                                controller.toggleTimer()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthWelcomeScreen(controller: WorkspaceController) {
    val s = controller.strings
    var isSignUp by remember { mutableStateOf(false) }
    var loginInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var showServerField by remember { mutableStateOf(false) }
    var serverField by remember(controller.serverUrl) { mutableStateOf(controller.serverUrl) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        MinimalCard(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            padding = 24.dp,
            backgroundColor = ObsidianPalette.BgSidebar,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianPalette.AccentViolet),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("S", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Text(
                        text = s.appTitle,
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(ObsidianPalette.BgElevated)
                            .clickable { controller.toggleTheme() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (controller.isDarkTheme) "☀" else "☾",
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 12.sp,
                        )
                    }
                    LanguageSelectorPill(current = controller.locale, onSelect = controller::setAppLocale)
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = s.subtitleMinimal,
                color = ObsidianPalette.TextSecondary,
                fontSize = 13.sp,
            )

            Spacer(Modifier.height(18.dp))

            PrimaryActionBtn(
                text = s.startLocalMode,
                onClick = controller::startLocalMode,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.localModeHint,
                color = ObsidianPalette.TextMuted,
                fontSize = 11.sp,
            )

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = ObsidianPalette.BorderSubtle)
            Spacer(Modifier.height(14.dp))

            if (controller.pending2faToken != null) {
                OutlinedTextField(
                    value = otpInput,
                    onValueChange = { otpInput = it },
                    label = { Text(s.otpCode, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                PrimaryActionBtn(
                    text = s.signIn,
                    enabled = !controller.isBusy && otpInput.length >= 6,
                    onClick = { controller.verify2fa(otpInput) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GhostActionBtn(
                        text = s.signIn,
                        onClick = { isSignUp = false },
                        modifier = Modifier.weight(1f),
                    )
                    GhostActionBtn(
                        text = s.signUp,
                        onClick = { isSignUp = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = loginInput,
                    onValueChange = { loginInput = it },
                    label = { Text(s.usernameOrEmail, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isSignUp) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(s.displayName, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text(s.password, fontSize = 12.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (showServerField) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = serverField,
                        onValueChange = {
                            serverField = it
                            controller.updateServerUrl(it)
                        },
                        label = { Text(s.serverUrl, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                controller.errorBanner?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(text = err, color = ObsidianPalette.Danger, fontSize = 12.sp)
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = serverField.removePrefix("https://"),
                        color = ObsidianPalette.TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { showServerField = !showServerField },
                    )
                    GhostActionBtn(
                        text = if (isSignUp) s.signUp else s.signIn,
                        enabled = !controller.isBusy && loginInput.isNotBlank() && passwordInput.isNotBlank(),
                        onClick = {
                            if (isSignUp) {
                                controller.signUp(loginInput, nameInput, passwordInput)
                            } else {
                                controller.signIn(loginInput, passwordInput)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AdaptiveWorkspaceShell(
    controller: WorkspaceController,
    onToggleMiniWidget: (() -> Unit)?,
) {
    val s = controller.strings
    var showCreateBlueprintModal by remember { mutableStateOf(false) }
    var showImportBlueprintModal by remember { mutableStateOf(false) }

    if (showCreateBlueprintModal) {
        BlueprintDialog(
            strings = s,
            localeCode = controller.locale.code,
            templates = controller.templates,
            calendar = controller.calendar,
            defaultUnit = "pages",
            createNewTrackMode = true,
            onDismiss = { showCreateBlueprintModal = false },
            onApplyToExisting = {},
            onCreateTrackFromBlueprint = { title, unit, days, chapters ->
                controller.createProject(title, unit, days, chapters)
                controller.currentSection = NavSection.TODAY
            },
        )
    }

    if (showImportBlueprintModal) {
        BlueprintDialog(
            strings = s,
            localeCode = controller.locale.code,
            templates = controller.templates,
            calendar = controller.calendar,
            defaultUnit = controller.selectedTrack?.planningUnit ?: "pages",
            createNewTrackMode = false,
            onDismiss = { showImportBlueprintModal = false },
            onApplyToExisting = { chapters ->
                controller.importChaptersIntoSelected(chapters)
            },
            onCreateTrackFromBlueprint = { title, unit, days, chapters ->
                controller.createProject(title, unit, days, chapters)
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isDesktopWide = maxWidth >= 760.dp

        if (isDesktopWide) {
            Row(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                UnifiedDesktopSidebar(
                    controller = controller,
                    onOpenNewPlanModal = { showCreateBlueprintModal = true },
                    onToggleMiniWidget = onToggleMiniWidget,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(ObsidianPalette.BgCanvas)
                        .padding(horizontal = 32.dp, vertical = 26.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val maxContentWidth = if (controller.currentSection == NavSection.NOTES) 1140.dp else 940.dp
                    Box(modifier = Modifier.widthIn(max = maxContentWidth).fillMaxSize()) {
                        MainSectionContent(
                            controller = controller,
                            isDesktopWide = true,
                            onOpenCreateModal = { showCreateBlueprintModal = true },
                            onOpenImportModal = { showImportBlueprintModal = true },
                        )
                    }
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize().systemBarsPadding(),
                containerColor = ObsidianPalette.BgCanvas,
                topBar = {
                    MobileTopHeader(
                        controller = controller,
                        onOpenCreateModal = { showCreateBlueprintModal = true },
                    )
                },
                bottomBar = {
                    MobileBottomNav(controller)
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    MainSectionContent(
                        controller = controller,
                        isDesktopWide = false,
                        onOpenCreateModal = { showCreateBlueprintModal = true },
                        onOpenImportModal = { showImportBlueprintModal = true },
                    )
                }
            }
        }
    }
}

/**
 * Unified 264dp Sidebar (matches Figma 5:11, 8:11, and 8:165).
 */
@Composable
private fun UnifiedDesktopSidebar(
    controller: WorkspaceController,
    onOpenNewPlanModal: () -> Unit,
    onToggleMiniWidget: (() -> Unit)?,
) {
    val s = controller.strings
    val activeTrack = controller.selectedTrack
    val sched = controller.currentSchedule
    val uLbl = s.unitLabel(activeTrack?.planningUnit ?: "pages")

    Column(
        modifier = Modifier
            .width(264.dp)
            .fillMaxHeight()
            .background(ObsidianPalette.BgSidebar)
            .border(BorderStroke(1.dp, ObsidianPalette.BorderSubtle))
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Active Book / Goal Switcher Card + Theme Toggle
            MinimalCard(
                modifier = Modifier.fillMaxWidth(),
                padding = 10.dp,
                backgroundColor = ObsidianPalette.BgCard,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (controller.tracks.size > 1) {
                                    val idx = controller.tracks.indexOfFirst { it.id == activeTrack?.id }
                                    val next = controller.tracks[(idx + 1) % controller.tracks.size]
                                    controller.selectTrack(next.id)
                                } else {
                                    controller.currentSection = NavSection.GOALS
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianPalette.AccentSoftBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("📘", fontSize = 13.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTrack?.title ?: s.appTitle,
                                color = ObsidianPalette.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (sched != null && sched.totalUnits > 0.0) {
                                    "${fmtNum(sched.completedUnits)} / ${fmtNum(sched.totalUnits)} $uLbl · ${activeTrack?.myProgress ?: 0}%"
                                } else {
                                    "${activeTrack?.myProgress ?: 0}%"
                                },
                                color = ObsidianPalette.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable { controller.toggleTheme() }
                                .padding(6.dp),
                        ) {
                            Text(
                                text = if (controller.isDarkTheme) "☀" else "☾",
                                color = ObsidianPalette.TextSecondary,
                                fontSize = 13.sp,
                            )
                        }
                        IconButton(onClick = controller::refreshWorkspace, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = s.syncNow,
                                tint = ObsidianPalette.TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // 2. Primary 3-Screen Navigation (Today, Plan & Time, All Books & Goals)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val todayHrs = sched?.todayAvailable ?: 2.0
                SidebarNavRow(
                    icon = Icons.Default.CheckCircle,
                    label = s.navToday,
                    meta = ApsEngine.formatDurationHuman(todayHrs, controller.locale.code),
                    selected = controller.currentSection == NavSection.TODAY,
                ) {
                    controller.currentSection = NavSection.TODAY
                }
                SidebarNavRow(
                    icon = Icons.AutoMirrored.Filled.List,
                    label = s.navPlan,
                    meta = sched?.projectedFinish?.takeLast(5).orEmpty(),
                    selected = controller.currentSection == NavSection.PLAN,
                ) {
                    controller.currentSection = NavSection.PLAN
                }
                SidebarNavRow(
                    icon = Icons.Default.Settings,
                    label = s.navGoals,
                    meta = "${controller.tracks.size}",
                    selected = controller.currentSection == NavSection.GOALS || controller.currentSection == NavSection.CAPACITY,
                ) {
                    controller.currentSection = NavSection.GOALS
                }
            }

            // Optional Desktop Floating Widget button (matches Figma 8:165)
            if (onToggleMiniWidget != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianPalette.BgElevated)
                        .clickable { onToggleMiniWidget() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "📌 ${s.miniWidgetTitle}",
                            color = ObsidianPalette.TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "⌘⇧Space",
                            color = ObsidianPalette.TextMuted,
                            fontSize = 10.sp,
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianPalette.BorderSubtle)

            // 3. Book Chapters & Notes Tree
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = s.bookNotesHeader,
                    color = ObsidianPalette.TextMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "+ ${s.newNote}",
                    color = ObsidianPalette.AccentLavender,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        controller.focusedItemId = null
                        controller.focusedNoteId = null
                        controller.currentSection = NavSection.NOTES
                    },
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                controller.currentItems.forEach { item ->
                    val done = item.myPercent >= 100
                    val inFocus = !done && (item.myPercent > 0 || sched?.todaysFocus?.firstOrNull()?.itemId == item.id)
                    val selected = controller.currentSection == NavSection.NOTES && controller.focusedItemId == item.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) ObsidianPalette.AccentSoftBg else Color.Transparent)
                            .clickable { controller.openChapterFocusNote(item, startTimer = false) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            text = if (done) "✓" else if (inFocus) "●" else "○",
                            color = when {
                                done -> ObsidianPalette.Emerald
                                inFocus -> ObsidianPalette.AccentLavender
                                else -> ObsidianPalette.TextMuted
                            },
                            fontSize = 11.sp,
                        )
                        Text(
                            text = item.title,
                            color = if (selected) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 4. Bottom CTA + Sync Status + Language Pill
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(ObsidianPalette.AccentSoftBg)
                    .clickable { onOpenNewPlanModal() }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+ ${s.newProject}",
                    color = ObsidianPalette.AccentLavender,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (controller.isLocalMode) controller.showAuthScreen = true else controller.logout()
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (controller.isLocalMode) ObsidianPalette.Amber else ObsidianPalette.Emerald),
                    )
                    Text(
                        text = controller.currentUser?.username ?: s.offlineLocalMode,
                        color = ObsidianPalette.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LanguageSelectorPill(current = controller.locale, onSelect = controller::setAppLocale)
            }
        }
    }
}

@Composable
private fun SidebarNavRow(
    icon: ImageVector,
    label: String,
    meta: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) ObsidianPalette.AccentSoftBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                color = if (selected) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                color = if (selected) ObsidianPalette.AccentLavender else ObsidianPalette.TextMuted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun MobileTopHeader(
    controller: WorkspaceController,
    onOpenCreateModal: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianPalette.BgSidebar)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillBadge(
                text = "📘 ${controller.selectedTrack?.title?.take(18) ?: controller.strings.appTitle} · ${controller.selectedTrack?.myProgress ?: 0}%",
                textColor = ObsidianPalette.TextPrimary,
                bgColor = ObsidianPalette.BgElevated,
                modifier = Modifier.clickable { controller.currentSection = NavSection.GOALS },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PillBadge(
                    text = "▶ ${fmtTimer(controller.timerSecondsLeft)}",
                    textColor = ObsidianPalette.AccentLavender,
                    bgColor = ObsidianPalette.AccentSoftBg,
                    modifier = Modifier.clickable { controller.toggleTimer() },
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ObsidianPalette.BgElevated)
                        .clickable { controller.toggleTheme() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (controller.isDarkTheme) "☀" else "☾",
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 11.5.sp,
                    )
                }
                LanguageSelectorPill(current = controller.locale, onSelect = controller::setAppLocale)
            }
        }

        // Quick horizontal book pills + New Plan
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            controller.tracks.forEach { tr ->
                val sel = tr.id == controller.selectedTrack?.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard)
                        .border(
                            1.dp,
                            if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { controller.selectTrack(tr.id) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = tr.title.take(22),
                        color = if (sel) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(ObsidianPalette.BgElevated)
                    .clickable { onOpenCreateModal() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("+ ${controller.strings.newProject}", color = ObsidianPalette.AccentLavender, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MobileBottomNav(controller: WorkspaceController) {
    val s = controller.strings
    NavigationBar(
        containerColor = ObsidianPalette.BgSidebar,
        tonalElevation = 0.dp,
    ) {
        val items = listOf(
            Triple(NavSection.TODAY, Icons.Default.CheckCircle, s.navToday),
            Triple(NavSection.PLAN, Icons.AutoMirrored.Filled.List, s.navPlan),
            Triple(NavSection.NOTES, Icons.Default.Create, s.navNotes),
            Triple(NavSection.GOALS, Icons.Default.Settings, s.navCapacity),
        )
        items.forEach { (sec, icon, label) ->
            val active = controller.currentSection == sec ||
                (sec == NavSection.GOALS && controller.currentSection == NavSection.CAPACITY)
            NavigationBarItem(
                selected = active,
                onClick = { controller.currentSection = sec },
                icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(19.dp)) },
                label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ObsidianPalette.AccentLavender,
                    selectedTextColor = ObsidianPalette.TextPrimary,
                    indicatorColor = ObsidianPalette.AccentSoftBg,
                    unselectedIconColor = ObsidianPalette.TextMuted,
                    unselectedTextColor = ObsidianPalette.TextMuted,
                ),
            )
        }
    }
}

@Composable
private fun MainSectionContent(
    controller: WorkspaceController,
    isDesktopWide: Boolean,
    onOpenCreateModal: () -> Unit,
    onOpenImportModal: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        controller.errorBanner?.let { err ->
            MinimalCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                padding = 10.dp,
                backgroundColor = ObsidianPalette.DangerSoft,
                borderColor = ObsidianPalette.Danger,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(err, color = ObsidianPalette.Danger, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = "×",
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 15.sp,
                        modifier = Modifier.clickable { controller.dismissBanners() }.padding(horizontal = 6.dp),
                    )
                }
            }
        }

        when (controller.currentSection) {
            NavSection.TODAY -> TodayCockpitScreen(
                controller = controller,
                isDesktopWide = isDesktopWide,
                onOpenImportModal = onOpenImportModal,
                onOpenCreateModal = onOpenCreateModal,
            )

            NavSection.PLAN -> PlanMatrixAndChaptersScreen(
                controller = controller,
                isDesktopWide = isDesktopWide,
                onOpenCreateModal = onOpenCreateModal,
                onOpenImportModal = onOpenImportModal,
            )

            NavSection.NOTES -> SplitFocusNotesScreen(
                controller = controller,
                isDesktopWide = isDesktopWide,
            )

            NavSection.GOALS, NavSection.CAPACITY -> GoalsAndRhythmScreen(
                controller = controller,
                onOpenCreateModal = onOpenCreateModal,
            )
        }
    }
}

/**
 * Screen 01 · Calm Today Cockpit with 3-Zone Book Page Progress Bar (matches Figma 5:10, 8:10, 9:10).
 */
@Composable
private fun TodayCockpitScreen(
    controller: WorkspaceController,
    isDesktopWide: Boolean,
    onOpenImportModal: () -> Unit,
    onOpenCreateModal: () -> Unit,
) {
    val s = controller.strings
    val track = controller.selectedTrack
    val sched = controller.currentSchedule
    val locCode = controller.locale.code

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (track == null) {
            MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 24.dp) {
                Text(s.nothingLeftToday, color = ObsidianPalette.TextSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryActionBtn(text = "+ ${s.newProject}", onClick = onOpenCreateModal)
            }
            return@Column
        }

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${sched?.today ?: ""}  ·  ${ApsEngine.formatDurationHuman(sched?.todayAvailable ?: 2.0, locCode)}",
                    color = ObsidianPalette.TextMuted,
                    fontSize = 12.5.sp,
                )
                Text(
                    text = s.todayFocusTitle,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (sched != null) {
                PillBadge(
                    text = if (sched.isOverloaded) "⚠ ${sched.projectedFinish}" else "✓ ${sched.projectedFinish}",
                    textColor = if (sched.isOverloaded) ObsidianPalette.Amber else ObsidianPalette.Emerald,
                    bgColor = if (sched.isOverloaded) ObsidianPalette.AmberSoft else ObsidianPalette.EmeraldSoft,
                )
            }
        }

        val heroFocus = sched?.todaysFocus?.firstOrNull()
        val heroItem = heroFocus?.let { f -> controller.currentItems.find { it.id == f.itemId } }

        if (heroFocus != null) {
            HeroFocusCard(
                focus = heroFocus,
                totalBookUnits = max(heroFocus.bookEndUnit, sched.totalUnits),
                strings = s,
                localeCode = locCode,
                isDesktopWide = isDesktopWide,
                fallbackUnit = track.planningUnit,
                onStartFocusNote = {
                    if (heroItem != null) {
                        controller.openChapterFocusNote(heroItem, startTimer = true)
                    } else {
                        controller.toggleTimer()
                    }
                },
                onCompleteSlice = { controller.completeFocusSlice(heroFocus) },
            )
        } else {
            MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 22.dp) {
                Text(s.nothingLeftToday, color = ObsidianPalette.TextSecondary, fontSize = 13.5.sp)
                Spacer(Modifier.height(12.dp))
                GhostActionBtn(text = s.importBookBlueprint, onClick = onOpenImportModal)
            }
        }

        // Numbered Daily Queue
        val queue = sched?.todaysFocus.orEmpty()
        if (queue.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.dailyQueueHeader,
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${s.navPlan} →",
                        color = ObsidianPalette.AccentLavender,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { controller.currentSection = NavSection.PLAN },
                    )
                }

                queue.forEachIndexed { idx, f ->
                    val uLbl = s.unitLabel(f.unitName.ifBlank { track.planningUnit })
                    MinimalCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { controller.completeFocusSlice(f) },
                        padding = 14.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = (idx + 1).toString().padStart(2, '0'),
                                    color = ObsidianPalette.TextMuted,
                                    fontSize = 12.sp,
                                )
                                Text(
                                    text = "${f.title} (${fmtNum(f.bookFromUnit)}–${fmtNum(f.bookTargetUnit)} $uLbl)",
                                    color = ObsidianPalette.TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            PillBadge(
                                text = ApsEngine.formatDurationHuman(f.hoursToday, locCode),
                                textColor = if (idx == 0) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                                bgColor = if (idx == 0) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgElevated,
                            )
                        }
                    }
                }

                Text(
                    text = s.calmApsHint,
                    color = ObsidianPalette.TextMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun HeroFocusCard(
    focus: FocusItem,
    totalBookUnits: Double,
    strings: AppStrings,
    localeCode: String,
    isDesktopWide: Boolean,
    fallbackUnit: String,
    onStartFocusNote: () -> Unit,
    onCompleteSlice: () -> Unit,
) {
    val uLabel = strings.unitLabel(focus.unitName.ifBlank { fallbackUnit })
    val bFrom = if (focus.bookFromUnit > 0.0) focus.bookFromUnit else max(1.0, focus.fromUnit + 1.0)
    val bTarget = max(bFrom, if (focus.bookTargetUnit > 0.0) focus.bookTargetUnit else focus.targetUnit)
    val deltaU = max(1.0, bTarget - bFrom + 1.0)
    val refTotal = max(bTarget, totalBookUnits)
    val readFraction = ((bFrom - 1.0) / refTotal).toFloat().coerceIn(0f, 0.8f)
    val todayFraction = (deltaU / refTotal).toFloat().coerceIn(0.12f, 1f - readFraction)
    val remFraction = (1f - readFraction - todayFraction).coerceAtLeast(0f)

    MinimalCard(
        modifier = Modifier.fillMaxWidth(),
        padding = if (isDesktopWide) 24.dp else 18.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PillBadge(
                    text = if (focus.chapterIndex > 0) "${focus.chapterIndex} / ${focus.totalChapters}" else strings.criticalBadge,
                )
                if (focus.groupName.isNotBlank()) {
                    Text(
                        text = focus.groupName,
                        color = ObsidianPalette.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            PillBadge(
                text = "~${ApsEngine.formatDurationHuman(focus.hoursToday, localeCode)}",
                textColor = ObsidianPalette.TextPrimary,
                bgColor = ObsidianPalette.BgElevated,
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "${fmtNum(bFrom)}–${fmtNum(bTarget)} $uLabel: ${focus.title}",
            color = ObsidianPalette.TextPrimary,
            fontSize = if (isDesktopWide) 20.sp else 17.5.sp,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(14.dp))

        // 3-Zone Visual Page Progress Box
        MinimalCard(
            modifier = Modifier.fillMaxWidth(),
            padding = 14.dp,
            backgroundColor = ObsidianPalette.BgSidebar,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "+${fmtNum(deltaU)} $uLabel (${fmtNum(bFrom)} → ${fmtNum(bTarget)})",
                    color = ObsidianPalette.AccentLavender,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${focus.targetPercent}%",
                    color = ObsidianPalette.Emerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(999.dp)),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (readFraction > 0.02f) {
                    Box(
                        modifier = Modifier
                            .weight(readFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(ObsidianPalette.Emerald),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(todayFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(ObsidianPalette.AccentViolet),
                )
                if (remFraction > 0.02f) {
                    Box(
                        modifier = Modifier
                            .weight(remFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(ObsidianPalette.BorderStrong),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("■ ${strings.alreadyReadLabel}", color = ObsidianPalette.Emerald, fontSize = 11.sp)
                Text("■ ${strings.plannedTodayLabel}", color = ObsidianPalette.AccentLavender, fontSize = 11.sp)
                Text("■ ${strings.remainingNextLabel}", color = ObsidianPalette.TextMuted, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        if (isDesktopWide) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryActionBtn(text = strings.startFocusWithNote, onClick = onStartFocusNote)
                GhostActionBtn(text = "${strings.completeTarget} (${fmtNum(bTarget)} $uLabel)", onClick = onCompleteSlice)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryActionBtn(
                    text = "${strings.completeTarget} (${fmtNum(bTarget)} $uLabel)",
                    onClick = onCompleteSlice,
                    modifier = Modifier.fillMaxWidth(),
                )
                GhostActionBtn(
                    text = strings.openChapterNote,
                    onClick = onStartFocusNote,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Screen 04 · Plan & Time: Overload Resolution + 7-Day Matrix (Desktop) / 7-Day Date Strip (Mobile) + Chapters Checklist.
 */
@Composable
private fun PlanMatrixAndChaptersScreen(
    controller: WorkspaceController,
    isDesktopWide: Boolean,
    onOpenCreateModal: () -> Unit,
    onOpenImportModal: () -> Unit,
) {
    val s = controller.strings
    val track = controller.selectedTrack
    val sched = controller.currentSchedule
    val locCode = controller.locale.code
    var subTab by remember { mutableStateOf(0) } // 0 = Daily Schedule, 1 = All Chapters
    var weekOffset by remember { mutableStateOf(0) }
    var selectedDayOffset by remember { mutableStateOf(0) }
    var quickTitle by remember { mutableStateOf("") }
    var quickUnits by remember { mutableStateOf("30") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (sched != null && track != null) {
                    Text(
                        text = "${fmtNum(sched.completedUnits)} / ${fmtNum(sched.totalUnits)} ${s.unitLabel(track.planningUnit)} · ${s.dueDate}: ${track.dueDate}",
                        color = ObsidianPalette.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                Text(
                    text = track?.title ?: s.projectsHeader,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GhostActionBtn(text = s.importBookBlueprint, onClick = onOpenImportModal)
            }
        }

        if (track == null || sched == null) return@Column

        // Sub-Tabs: Daily Schedule vs All Chapters
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tabs = listOf(s.viewTimeline, "${s.viewChapters} (${controller.currentItems.size})")
            tabs.forEachIndexed { idx, lbl ->
                val active = subTab == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard)
                        .border(
                            1.dp,
                            if (active) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                            RoundedCornerShape(9.dp),
                        )
                        .clickable { subTab = idx }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = lbl,
                        color = if (active) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }

        // Human Overload Resolution Card (matches Figma 6:86 & 9:97)
        if (sched.isOverloaded && sched.quickFixes.isNotEmpty()) {
            MinimalCard(
                modifier = Modifier.fillMaxWidth(),
                padding = 16.dp,
                backgroundColor = ObsidianPalette.AmberSoft,
                borderColor = ObsidianPalette.Amber,
            ) {
                Text(
                    text = "${s.overloadedAlert} (~${ApsEngine.formatDurationHuman(sched.deficitHours, locCode)})",
                    color = ObsidianPalette.Amber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.overloadCalmDesc,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sched.quickFixes.forEachIndexed { idx, fix ->
                        val humanFixLabel = when (fix.kind) {
                            "extend_deadline" -> "${s.qfExtendPrefix} ${fix.value.take(10)}"
                            "add_hours" -> "+${ApsEngine.formatHoursShort(fix.value.toDoubleOrNull() ?: 1.0, locCode)} ${s.qfAddHoursSuffix}"
                            "defer_flexible" -> s.qfDeferFlexible
                            else -> fix.label
                        }
                        if (idx == 0) {
                            PrimaryActionBtn(text = "✓ $humanFixLabel", onClick = { controller.applyQuickFix(fix) })
                        } else {
                            GhostActionBtn(text = humanFixLabel, onClick = { controller.applyQuickFix(fix) })
                        }
                    }
                }
            }
        }

        if (subTab == 0) {
            val todayBase = runCatching { LocalDate.parse(sched.today.take(10)) }
                .getOrElse { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
            val baseDate = todayBase.plus(weekOffset * 7, DateTimeUnit.DAY)
            val weekDates = (0 until 7).map { offset -> baseDate.plus(offset, DateTimeUnit.DAY) }
            val weekIsoSet = weekDates.map { it.toString() }.toSet()
            val dayOffLookup = controller.calendar.daysOff.associate { it.date to it.availableHours }
            val dayKeyFor = { d: LocalDate ->
                when (d.dayOfWeek) {
                    DayOfWeek.MONDAY -> "mon"
                    DayOfWeek.TUESDAY -> "tue"
                    DayOfWeek.WEDNESDAY -> "wed"
                    DayOfWeek.THURSDAY -> "thu"
                    DayOfWeek.FRIDAY -> "fri"
                    DayOfWeek.SATURDAY -> "sat"
                    else -> "sun"
                }
            }
            val shortWd = { d: LocalDate ->
                val idx = when (d.dayOfWeek) {
                    DayOfWeek.MONDAY -> 0
                    DayOfWeek.TUESDAY -> 1
                    DayOfWeek.WEDNESDAY -> 2
                    DayOfWeek.THURSDAY -> 3
                    DayOfWeek.FRIDAY -> 4
                    DayOfWeek.SATURDAY -> 5
                    else -> 6
                }
                s.daysShort.getOrElse(idx) { "" }
            }

            // Week Navigation Row (< Current week >)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${weekDates.first().toString().takeLast(5)} – ${weekDates.last().toString().takeLast(5)}",
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GhostActionBtn(text = "‹", onClick = { weekOffset -= 1 })
                    GhostActionBtn(text = s.currentWeekLabel, onClick = { weekOffset = 0 })
                    GhostActionBtn(text = "›", onClick = { weekOffset += 1 })
                }
            }

            if (isDesktopWide) {
                // Desktop 7-Day Schedule Matrix (matches Figma 6:10)
                val activeWeekItems = sched.items.filter { si -> si.daySlices.any { it.date in weekIsoSet } }
                val rowsToRender = activeWeekItems.ifEmpty { sched.items.take(8) }
                MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianPalette.BgSidebar)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.viewChapters,
                            color = ObsidianPalette.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1.9f),
                        )
                        weekDates.forEach { d ->
                            Text(
                                text = "${shortWd(d)} ${d.dayOfMonth}",
                                color = ObsidianPalette.TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    val uLbl = s.unitLabel(track.planningUnit)
                    rowsToRender.forEach { si ->
                        HorizontalDivider(color = ObsidianPalette.BorderSubtle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1.9f).padding(end = 8.dp)) {
                                Text(
                                    text = si.title,
                                    color = ObsidianPalette.TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${fmtNum(si.bookStartUnit)}–${fmtNum(si.bookEndUnit)} $uLbl · ${si.myPercent}%",
                                    color = ObsidianPalette.TextMuted,
                                    fontSize = 10.5.sp,
                                )
                            }
                            weekDates.forEach { d ->
                                val iso = d.toString()
                                val sl = si.daySlices.find { it.date == iso }
                                Box(modifier = Modifier.weight(1f).padding(horizontal = 2.dp)) {
                                    if (sl != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(ObsidianPalette.AccentSoftBg)
                                                .clickable {
                                                    controller.updateItemPercent(si.itemId, (si.myPercent + 35).coerceAtMost(100), sl.hours)
                                                }
                                                .padding(vertical = 5.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "${fmtNum(sl.fromUnit)}–${fmtNum(sl.toUnit)}",
                                                    color = ObsidianPalette.AccentLavender,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = ApsEngine.formatDurationHuman(sl.hours, locCode),
                                                    color = ObsidianPalette.TextSecondary,
                                                    fontSize = 9.5.sp,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "—",
                                            color = ObsidianPalette.TextMuted,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Clickable Daily Free Hours Footer Row
                    HorizontalDivider(color = ObsidianPalette.BorderSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianPalette.BgSidebar)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.freePerDayRow,
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1.9f),
                        )
                        weekDates.forEach { d ->
                            val iso = d.toString()
                            val k = dayKeyFor(d)
                            val hrs = dayOffLookup[iso] ?: (controller.calendar.weeklyHours[k] ?: 0.0)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        val next = if (hrs >= 3.5) 0.0 else hrs + 0.5
                                        val m = controller.calendar.weeklyHours.toMutableMap().apply { put(k, next) }
                                        val cleanedOff = controller.calendar.daysOff.filterNot { it.date == iso }
                                        controller.saveCalendarSettings(controller.calendar.copy(weeklyHours = m, daysOff = cleanedOff))
                                    }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                            ) {
                                Text(
                                    text = if (hrs > 0.0) ApsEngine.formatHoursShort(hrs, locCode) else s.dayOffWord,
                                    color = if (hrs > 0.0) ObsidianPalette.AccentLavender else ObsidianPalette.TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            } else {
                // Mobile 7-Day Horizontal Date Strip + Vertical Day Cards (matches Figma 9:97)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    weekDates.forEachIndexed { idx, d ->
                        val sel = selectedDayOffset == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BgCard)
                                .border(
                                    1.dp,
                                    if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                                    RoundedCornerShape(11.dp),
                                )
                                .clickable { selectedDayOffset = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = shortWd(d),
                                    color = if (sel) Color.White else ObsidianPalette.TextMuted,
                                    fontSize = 10.sp,
                                )
                                Text(
                                    text = "${d.dayOfMonth}",
                                    color = if (sel) Color.White else ObsidianPalette.TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                val chosenDate = weekDates.getOrElse(selectedDayOffset) { weekDates.first() }
                val chosenIso = chosenDate.toString()
                val dayHits = sched.items.mapNotNull { si ->
                    si.daySlices.find { it.date == chosenIso }?.let { sl -> si to sl }
                }
                val uLbl = s.unitLabel(track.planningUnit)

                if (dayHits.isEmpty()) {
                    MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                        Text(s.dayOffWord, color = ObsidianPalette.TextSecondary, fontSize = 13.sp)
                    }
                } else {
                    dayHits.forEach { (si, sl) ->
                        MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                            Text(si.title, color = ObsidianPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PillBadge(text = "${fmtNum(sl.fromUnit)} – ${fmtNum(sl.toUnit)} $uLbl")
                                Text(
                                    text = ApsEngine.formatDurationHuman(sl.hours, locCode),
                                    color = ObsidianPalette.TextSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Sub-tab 1: All Chapters & Checklist
            MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        placeholder = { Text(s.addChapter, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = quickUnits,
                        onValueChange = { quickUnits = it },
                        placeholder = { Text(s.unitLabel(track.planningUnit), fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.width(84.dp),
                    )
                    IconButton(
                        onClick = {
                            val u = quickUnits.toDoubleOrNull() ?: 25.0
                            val h = ApsEngine.round1(max(0.5, u / ApsEngine.defaultUnitsPerHour(track.planningUnit)))
                            controller.addSingleChapter("", quickTitle, u, h, chainPrev = true)
                            quickTitle = ""
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = s.addChapter, tint = ObsidianPalette.AccentLavender)
                    }
                }
            }

            val schedById = sched.items.associateBy { it.itemId }
            controller.currentItems.forEach { item ->
                ChapterItemRow(
                    item = item,
                    schedItem = schedById[item.id],
                    unitLabel = s.unitLabel(track.planningUnit),
                    onOpenNote = { controller.openChapterFocusNote(item, startTimer = false) },
                    onStepProgress = { nextPct -> controller.updateItemPercent(item.id, nextPct) },
                    onDelete = { controller.removeItem(item.id) },
                )
            }
        }
    }
}

@Composable
private fun ChapterItemRow(
    item: TrackItem,
    schedItem: ScheduledItem?,
    unitLabel: String,
    onOpenNote: () -> Unit,
    onStepProgress: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val done = item.myPercent >= 100
    MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 13.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).clickable { onOpenNote() }) {
                Text(
                    text = item.title,
                    color = if (done) ObsidianPalette.TextMuted else ObsidianPalette.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val rangeStr = if (schedItem != null && schedItem.bookEndUnit > 0.0) {
                    "${fmtNum(schedItem.bookStartUnit)}–${fmtNum(schedItem.bookEndUnit)} $unitLabel"
                } else {
                    "${fmtNum(item.unitSize)} $unitLabel"
                }
                Text(
                    text = "$rangeStr · ~${fmtNum(item.normHours)}h · ${item.myPercent}%",
                    color = ObsidianPalette.TextSecondary,
                    fontSize = 11.5.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!done) {
                    GhostActionBtn(
                        text = "+25%",
                        onClick = { onStepProgress((item.myPercent + 25).coerceAtMost(100)) },
                    )
                    IconButton(onClick = { onStepProgress(100) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Check, contentDescription = "Done", tint = ObsidianPalette.Emerald, modifier = Modifier.size(17.dp))
                    }
                } else {
                    PillBadge(text = "✓ 100%", textColor = ObsidianPalette.Emerald, bgColor = ObsidianPalette.EmeraldSoft)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ObsidianPalette.TextMuted, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

/**
 * Screen 05 · Split Focus Mode (Desktop 6:223 / 8:95) + Mobile Sticky Page Tracker (9:158).
 */
@Composable
private fun SplitFocusNotesScreen(
    controller: WorkspaceController,
    isDesktopWide: Boolean,
) {
    val s = controller.strings
    val track = controller.selectedTrack
    val sched = controller.currentSchedule
    val uLbl = s.unitLabel(track?.planningUnit ?: "pages")

    var editingNoteId by remember(controller.focusedNoteId) {
        mutableStateOf(controller.focusedNoteId ?: controller.notes.firstOrNull()?.id)
    }
    val selectedNote: Note? = controller.notes.find { it.id == editingNoteId }

    val linkedItem: TrackItem? = remember(controller.focusedItemId, selectedNote, controller.currentItems) {
        controller.currentItems.find { it.id == controller.focusedItemId }
            ?: selectedNote?.let { n -> controller.currentItems.find { it.id == n.itemId || it.title.equals(n.title, ignoreCase = true) } }
            ?: controller.currentItems.firstOrNull { it.myPercent < 100 }
    }
    val linkedSched = linkedItem?.let { li -> sched?.items?.find { it.itemId == li.id } }
    val linkedFocus = linkedItem?.let { li -> sched?.todaysFocus?.find { it.itemId == li.id } }

    val itemSize = max(1.0, linkedItem?.unitSize ?: 30.0)
    val bookEnd = linkedSched?.bookEndUnit?.takeIf { it > 0.0 } ?: itemSize
    val bookOffset = max(0.0, bookEnd - itemSize)
    val initialPage = (bookOffset + itemSize * ((linkedItem?.myPercent ?: 0) / 100.0)).roundToInt()
    var pageCursor by remember(linkedItem?.id, linkedItem?.myPercent) { mutableStateOf(initialPage) }

    var draftTitle by remember(editingNoteId, selectedNote?.title) {
        mutableStateOf(selectedNote?.title ?: linkedItem?.title ?: "")
    }
    var draftBody by remember(editingNoteId, selectedNote?.markdown) {
        mutableStateOf(selectedNote?.markdown ?: "")
    }

    val saveBothProgressAndNote = { targetPage: Int ->
        val clampedP = targetPage.coerceIn(bookOffset.roundToInt(), bookEnd.roundToInt())
        pageCursor = clampedP
        if (draftTitle.isNotBlank() || draftBody.isNotBlank()) {
            controller.saveNote(editingNoteId, draftTitle, draftBody)
        }
        if (linkedItem != null) {
            val pct = (((clampedP - bookOffset) / itemSize) * 100.0).roundToInt().coerceIn(0, 100)
            controller.updateItemPercent(linkedItem.id, pct)
        }
    }

    val editorColumn: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.notesHeader, color = ObsidianPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                GhostActionBtn(
                    text = "+ ${s.newNote}",
                    onClick = {
                        editingNoteId = null
                        draftTitle = ""
                        draftBody = ""
                    },
                )
            }

            if (controller.notes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    controller.notes.forEach { n ->
                        val sel = n.id == editingNoteId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard)
                                .border(
                                    1.dp,
                                    if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable {
                                    editingNoteId = n.id
                                    draftTitle = n.title
                                    draftBody = n.markdown
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = n.title.take(26),
                                color = if (sel) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                }
            }

            MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                if (linkedItem != null) {
                    PillBadge(
                        text = "${linkedItem.title.take(30)} (${fmtNum(bookOffset + 1)}–${fmtNum(bookEnd)} $uLbl)",
                    )
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    placeholder = { Text(s.noteTitlePlaceholder, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftBody,
                    onValueChange = { draftBody = it },
                    placeholder = { Text(s.noteBodyPlaceholder, fontSize = 13.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isDesktopWide) 320.dp else 210.dp),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (editingNoteId != null) {
                        GhostActionBtn(
                            text = s.delete,
                            onClick = {
                                editingNoteId?.let { controller.deleteNote(it) }
                                editingNoteId = null
                                draftTitle = ""
                                draftBody = ""
                            },
                        )
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    PrimaryActionBtn(
                        text = s.save,
                        enabled = draftTitle.isNotBlank() || draftBody.isNotBlank(),
                        onClick = { controller.saveNote(editingNoteId, draftTitle, draftBody) },
                    )
                }
            }

            // Mobile Sticky Page Progress Card (< 760dp, matches Figma 9:158)
            if (!isDesktopWide && linkedItem != null) {
                MinimalCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 14.dp,
                    borderColor = ObsidianPalette.AccentViolet,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${s.stoppedAtPageLabel} $pageCursor / ${bookEnd.roundToInt()} $uLbl",
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        PillBadge(
                            text = "${fmtTimer(controller.timerSecondsLeft)} ▶",
                            modifier = Modifier.clickable { controller.toggleTimer() },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GhostActionBtn(
                            text = "−5",
                            onClick = { pageCursor = (pageCursor - 5).coerceAtLeast(bookOffset.roundToInt()) },
                        )
                        val normTarget = (linkedFocus?.bookTargetUnit ?: bookEnd).roundToInt()
                        GhostActionBtn(
                            text = "$normTarget (${s.normReachedShort})",
                            onClick = { pageCursor = normTarget },
                        )
                        PrimaryActionBtn(
                            text = "${s.save} ✓",
                            onClick = { saveBothProgressAndNote(pageCursor) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (isDesktopWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            editorColumn(Modifier.weight(1f))

            // Right Companion Drawer: Pomodoro + Tactile Page Tracker (matches Figma 6:315 & 8:95)
            Column(
                modifier = Modifier
                    .width(296.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MinimalCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 18.dp,
                    backgroundColor = ObsidianPalette.BgSidebar,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PillBadge(text = s.focusTimer)
                        Text(
                            text = fmtTimer(controller.timerSecondsLeft),
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GhostActionBtn(
                                text = if (controller.isTimerRunning) s.pauseTimer else s.startTimer,
                                onClick = controller::toggleTimer,
                            )
                            GhostActionBtn(
                                text = "+5m",
                                onClick = { controller.addTimerMinutes(5) },
                            )
                        }
                    }
                }

                if (linkedItem != null) {
                    MinimalCard(
                        modifier = Modifier.fillMaxWidth(),
                        padding = 16.dp,
                        backgroundColor = ObsidianPalette.BgSidebar,
                    ) {
                        Text(
                            text = s.stoppedAtPageLabel,
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianPalette.BgCard,
                            border = BorderStroke(1.5.dp, ObsidianPalette.AccentViolet),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$pageCursor $uLbl",
                                    color = ObsidianPalette.AccentLavender,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "/ ${bookEnd.roundToInt()}",
                                    color = ObsidianPalette.Emerald,
                                    fontSize = 12.sp,
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GhostActionBtn(
                                text = "−5",
                                onClick = { pageCursor = (pageCursor - 5).coerceAtLeast(bookOffset.roundToInt()) },
                            )
                            GhostActionBtn(
                                text = "+5",
                                onClick = { pageCursor = (pageCursor + 5).coerceAtMost(bookEnd.roundToInt()) },
                            )
                            val normTarget = (linkedFocus?.bookTargetUnit ?: bookEnd).roundToInt()
                            GhostActionBtn(
                                text = "$normTarget ✓",
                                onClick = { pageCursor = normTarget },
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        PrimaryActionBtn(
                            text = "${s.save} ($pageCursor $uLbl) ✓",
                            onClick = { saveBothProgressAndNote(pageCursor) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    } else {
        editorColumn(Modifier.fillMaxSize())
    }
}

/**
 * Screen 06 · All Books, Courses & Goals + Interactive 7-Day Free Time Bar Editor (matches Figma 7:10).
 */
@Composable
private fun GoalsAndRhythmScreen(
    controller: WorkspaceController,
    onOpenCreateModal: () -> Unit,
) {
    val s = controller.strings
    val cal = controller.calendar
    val dayKeys = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
    val totalWeekly = dayKeys.sumOf { cal.weeklyHours[it] ?: 0.0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${s.weeklyBudget}: ${ApsEngine.formatHoursShort(totalWeekly, controller.locale.code)}",
                    color = ObsidianPalette.TextMuted,
                    fontSize = 12.sp,
                )
                Text(
                    text = s.projectsHeader,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            PrimaryActionBtn(text = "+ ${s.newProject}", onClick = onOpenCreateModal)
        }

        // Active Goal Cards
        controller.tracks.forEach { tr ->
            val sel = tr.id == controller.selectedTrack?.id
            MinimalCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        controller.selectTrack(tr.id)
                        controller.currentSection = NavSection.PLAN
                    },
                padding = 18.dp,
                borderColor = if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillBadge(text = s.unitLabel(tr.planningUnit).uppercase())
                    PillBadge(
                        text = if (tr.dueDate.isNotBlank()) "✓ ${tr.dueDate}" else "${tr.myProgress}%",
                        textColor = ObsidianPalette.Emerald,
                        bgColor = ObsidianPalette.EmeraldSoft,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr.title,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (tr.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tr.description,
                        color = ObsidianPalette.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (tr.myProgress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                    color = ObsidianPalette.AccentViolet,
                    trackColor = ObsidianPalette.BgElevated,
                )
            }
        }

        // Interactive 7-Day Free Time Bar Editor Card (matches Figma 7:105)
        MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.capacityHeader, color = ObsidianPalette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                PillBadge(text = "${ApsEngine.formatHoursShort(totalWeekly, controller.locale.code)} ${s.qfAddHoursSuffix}")
            }
            Spacer(Modifier.height(4.dp))
            Text(s.weeklyScheduleSubtitle, color = ObsidianPalette.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                dayKeys.forEachIndexed { idx, key ->
                    val hrs = cal.weeklyHours[key] ?: 0.0
                    val dayLabel = s.daysShort.getOrElse(idx) { key.uppercase() }
                    val barFraction = (hrs / 5.0).toFloat().coerceIn(0.12f, 1f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianPalette.BgSidebar)
                            .clickable {
                                val next = if (hrs >= 3.5) 0.0 else hrs + 0.5
                                val m = cal.weeklyHours.toMutableMap().apply { put(key, next) }
                                controller.saveCalendarSettings(cal.copy(weeklyHours = m))
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .height(64.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height((64f * barFraction).dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (hrs > 0.0) ObsidianPalette.AccentViolet else ObsidianPalette.BorderStrong),
                            )
                        }
                        Text(
                            text = if (hrs > 0.0) ApsEngine.formatHoursShort(hrs, controller.locale.code) else s.dayOffWord,
                            color = if (hrs > 0.0) ObsidianPalette.AccentLavender else ObsidianPalette.TextMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = dayLabel,
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Account & Platform Info
        MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (controller.isLocalMode) s.offlineLocalMode else s.cloudConnected,
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${currentPlatformLabel()} · v2.0.1 · ${controller.serverUrl}",
                        color = ObsidianPalette.TextMuted,
                        fontSize = 11.sp,
                    )
                }
                GhostActionBtn(
                    text = if (controller.isLocalMode) s.connectCloud else s.logout,
                    onClick = {
                        if (controller.isLocalMode) controller.showAuthScreen = true else controller.logout()
                    },
                )
            }
        }
    }
}
