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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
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

@Composable
fun ShareItUpApp() {
    val scope = rememberCoroutineScope()
    val controller = remember { WorkspaceController(scope) }

    ShareItUpTheme {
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
                    AdaptiveWorkspaceShell(controller)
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
                .widthIn(max = 430.dp)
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
                LanguageSelectorPill(current = controller.locale, onSelect = controller::setAppLocale)
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = s.subtitleMinimal,
                color = ObsidianPalette.TextSecondary,
                fontSize = 13.sp,
            )

            Spacer(Modifier.height(18.dp))

            // 1-Tap Local Mode CTA (Minimalist zero-friction start)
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

            // Cloud Auth Section (progress.duda.uz)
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
private fun AdaptiveWorkspaceShell(controller: WorkspaceController) {
    val s = controller.strings
    var showCreateBlueprintModal by remember { mutableStateOf(false) }
    var showImportBlueprintModal by remember { mutableStateOf(false) }

    if (showCreateBlueprintModal) {
        BlueprintDialog(
            strings = s,
            templates = controller.templates,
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
            templates = controller.templates,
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
                DesktopSidebar(
                    controller = controller,
                    onOpenNewPlanModal = { showCreateBlueprintModal = true },
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(ObsidianPalette.BgCanvas)
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxSize()) {
                        MainSectionContent(
                            controller = controller,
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
                        onOpenCreateModal = { showCreateBlueprintModal = true },
                        onOpenImportModal = { showImportBlueprintModal = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopSidebar(
    controller: WorkspaceController,
    onOpenNewPlanModal: () -> Unit,
) {
    val s = controller.strings
    Column(
        modifier = Modifier
            .width(248.dp)
            .fillMaxHeight()
            .background(ObsidianPalette.BgSidebar)
            .border(BorderStroke(1.dp, ObsidianPalette.BorderSubtle))
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianPalette.AccentViolet),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("S", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Text(
                        text = s.appTitle,
                        color = ObsidianPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                IconButton(onClick = controller::refreshWorkspace, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = s.syncNow,
                        tint = ObsidianPalette.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            LanguageSelectorPill(
                current = controller.locale,
                onSelect = controller::setAppLocale,
                modifier = Modifier.fillMaxWidth(),
            )

            // Primary Navigation
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SidebarNavRow(Icons.Default.CheckCircle, s.navToday, controller.currentSection == NavSection.TODAY) {
                    controller.currentSection = NavSection.TODAY
                }
                SidebarNavRow(Icons.Default.List, s.navPlan, controller.currentSection == NavSection.PLAN) {
                    controller.currentSection = NavSection.PLAN
                }
                SidebarNavRow(Icons.Default.Create, s.navNotes, controller.currentSection == NavSection.NOTES) {
                    controller.currentSection = NavSection.NOTES
                }
                SidebarNavRow(Icons.Default.Settings, s.navCapacity, controller.currentSection == NavSection.CAPACITY) {
                    controller.currentSection = NavSection.CAPACITY
                }
            }

            HorizontalDivider(color = ObsidianPalette.BorderSubtle)

            // Active Plans / Books Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = s.projectsHeader,
                    color = ObsidianPalette.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenNewPlanModal() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text("+ ${s.newProject}", color = ObsidianPalette.AccentLavender, fontSize = 11.sp)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                controller.tracks.forEach { tr ->
                    val active = tr.id == controller.selectedTrack?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) ObsidianPalette.BgElevated else Color.Transparent)
                            .clickable { controller.selectTrack(tr.id) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr.title,
                            color = if (active) ObsidianPalette.TextPrimary else ObsidianPalette.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${tr.myProgress}%",
                            color = if (active) ObsidianPalette.AccentLavender else ObsidianPalette.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        // Bottom Workspace Status
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HorizontalDivider(color = ObsidianPalette.BorderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Text(
                    text = if (controller.isLocalMode) s.connectCloud else s.logout,
                    color = ObsidianPalette.AccentLavender,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable {
                        if (controller.isLocalMode) controller.showAuthScreen = true else controller.logout()
                    },
                )
            }
        }
    }
}

@Composable
private fun SidebarNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) ObsidianPalette.AccentSoftBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            color = if (selected) ObsidianPalette.TextPrimary else ObsidianPalette.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianPalette.AccentViolet),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("S", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Text(
                    text = controller.selectedTrack?.title ?: controller.strings.appTitle,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 185.dp),
                )
            }
            LanguageSelectorPill(current = controller.locale, onSelect = controller::setAppLocale)
        }

        // Horizontal quick switcher for books/plans on mobile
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
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard)
                        .border(
                            1.dp,
                            if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                            RoundedCornerShape(7.dp),
                        )
                        .clickable { controller.selectTrack(tr.id) }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${tr.title.take(22)} · ${tr.myProgress}%",
                        color = if (sel) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(ObsidianPalette.BgElevated)
                    .clickable { onOpenCreateModal() }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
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
            Triple(NavSection.PLAN, Icons.Default.List, s.navPlan),
            Triple(NavSection.NOTES, Icons.Default.Create, s.navNotes),
            Triple(NavSection.CAPACITY, Icons.Default.Settings, s.navCapacity),
        )
        items.forEach { (sec, icon, label) ->
            NavigationBarItem(
                selected = controller.currentSection == sec,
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
                    Text(err, color = Color(0xFFFCA5A5), fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = "×",
                        color = Color.White,
                        fontSize = 15.sp,
                        modifier = Modifier.clickable { controller.dismissBanners() }.padding(horizontal = 6.dp),
                    )
                }
            }
        }

        when (controller.currentSection) {
            NavSection.TODAY -> TodayScreen(
                controller = controller,
                onOpenImportModal = onOpenImportModal,
                onOpenCreateModal = onOpenCreateModal,
            )

            NavSection.PLAN -> PlanScreen(
                controller = controller,
                onOpenCreateModal = onOpenCreateModal,
                onOpenImportModal = onOpenImportModal,
            )

            NavSection.NOTES -> NotesScreen(controller)
            NavSection.CAPACITY -> CapacityScreen(controller)
        }
    }
}

@Composable
private fun TodayScreen(
    controller: WorkspaceController,
    onOpenImportModal: () -> Unit,
    onOpenCreateModal: () -> Unit,
) {
    val s = controller.strings
    val track = controller.selectedTrack
    val sched = controller.currentSchedule

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (track == null) {
            MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 24.dp) {
                Text(s.nothingLeftToday, color = ObsidianPalette.TextSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryActionBtn(text = s.newProject, onClick = onOpenCreateModal)
            }
            return@Column
        }

        // Clean Header + KPI Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.todayFocusTitle,
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = track.title,
                    color = ObsidianPalette.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GhostActionBtn(text = s.importBookBlueprint, onClick = onOpenImportModal)
        }

        if (sched != null) {
            val unitLbl = s.unitLabel(sched.planningUnit.ifBlank { track.planningUnit })
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile(
                    label = s.projectedFinish,
                    value = sched.projectedFinish.ifBlank { "—" },
                    accent = if (sched.isOverloaded) ObsidianPalette.Amber else ObsidianPalette.Emerald,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = s.weeklyBudget,
                    value = "${fmtNum(sched.weeklyHours)}h / ${fmtNum(sched.requiredWeeklyHours)}h",
                    accent = ObsidianPalette.AccentLavender,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = unitLbl,
                    value = "${fmtNum(sched.completedUnits)} / ${fmtNum(sched.totalUnits)}",
                    accent = ObsidianPalette.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
            }

            // Overload Quick-Fix Banner (only if overloaded)
            if (sched.isOverloaded && sched.quickFixes.isNotEmpty()) {
                MinimalCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 12.dp,
                    backgroundColor = ObsidianPalette.AmberSoft,
                    borderColor = ObsidianPalette.Amber,
                ) {
                    Text(
                        text = "${s.overloadedAlert} (-${fmtNum(sched.deficitHours)}h)",
                        color = ObsidianPalette.Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        sched.quickFixes.forEach { fix ->
                            GhostActionBtn(
                                text = fix.label,
                                onClick = { controller.applyQuickFix(fix) },
                            )
                        }
                    }
                }
            }

            // Calm Focus Timer Strip
            MinimalCard(
                modifier = Modifier.fillMaxWidth(),
                padding = 12.dp,
                backgroundColor = ObsidianPalette.BgSidebar,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = ObsidianPalette.AccentLavender,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = s.focusTimer,
                            color = ObsidianPalette.TextSecondary,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = fmtTimer(controller.timerSecondsLeft),
                            color = ObsidianPalette.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GhostActionBtn(
                            text = if (controller.isTimerRunning) s.pauseTimer else s.startTimer,
                            onClick = controller::toggleTimer,
                        )
                        GhostActionBtn(
                            text = "25m",
                            onClick = { controller.resetTimer(25) },
                        )
                    }
                }
            }

            // Concrete Daily Focus Slices
            if (sched.todaysFocus.isEmpty()) {
                MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 20.dp) {
                    Text(s.nothingLeftToday, color = ObsidianPalette.TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    GhostActionBtn(text = s.importBookBlueprint, onClick = onOpenImportModal)
                }
            } else {
                sched.todaysFocus.forEach { focus ->
                    FocusSliceCard(
                        focus = focus,
                        strings = s,
                        fallbackUnit = track.planningUnit,
                        onComplete = { controller.completeFocusSlice(focus) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    MinimalCard(modifier = modifier, padding = 12.dp) {
        Text(
            text = label,
            color = ObsidianPalette.TextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FocusSliceCard(
    focus: FocusItem,
    strings: AppStrings,
    fallbackUnit: String,
    onComplete: () -> Unit,
) {
    val uLabel = strings.unitLabel(focus.unitName.ifBlank { fallbackUnit })
    val sliceText = if (focus.unitSize > 0.0) {
        "${fmtNum(focus.fromUnit)} → ${fmtNum(focus.targetUnit)} / ${fmtNum(focus.unitSize)} $uLabel  ·  ~${fmtNum(focus.hoursToday)}h"
    } else {
        "${focus.fromPercent}% → ${focus.targetPercent}%  ·  ~${fmtNum(focus.hoursToday)}h"
    }

    MinimalCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 16.dp,
        borderColor = if (focus.isCritical) ObsidianPalette.BorderFocus else ObsidianPalette.BorderSubtle,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (focus.groupName.isNotBlank()) {
                    PillBadge(
                        text = focus.groupName,
                        textColor = ObsidianPalette.TextSecondary,
                        bgColor = ObsidianPalette.BgElevated,
                    )
                }
                if (focus.isCritical) {
                    PillBadge(text = strings.criticalBadge)
                }
            }
            Text(
                text = "${focus.fromPercent}% → ${focus.targetPercent}%",
                color = ObsidianPalette.AccentLavender,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = focus.title,
            color = ObsidianPalette.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = sliceText,
            color = ObsidianPalette.Emerald,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )

        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (focus.targetPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = ObsidianPalette.AccentViolet,
            trackColor = ObsidianPalette.BgElevated,
        )

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryActionBtn(text = strings.completeTarget, onClick = onComplete)
        }
    }
}

@Composable
private fun PlanScreen(
    controller: WorkspaceController,
    onOpenCreateModal: () -> Unit,
    onOpenImportModal: () -> Unit,
) {
    val s = controller.strings
    val track = controller.selectedTrack
    var showTimeline by remember { mutableStateOf(false) }
    var quickTitle by remember { mutableStateOf("") }
    var quickUnits by remember { mutableStateOf("30") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = track?.title ?: s.projectsHeader,
                color = ObsidianPalette.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GhostActionBtn(text = "+ ${s.newProject}", onClick = onOpenCreateModal)
                PrimaryActionBtn(text = s.importBookBlueprint, onClick = onOpenImportModal)
            }
        }

        if (track == null) return@Column

        // Sub-view toggle: Chapters vs CPM Timeline
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GhostActionBtn(text = s.viewChapters, onClick = { showTimeline = false })
                GhostActionBtn(text = s.viewTimeline, onClick = { showTimeline = true })
            }
            PillBadge(
                text = "${controller.currentItems.size} · ${track.myProgress}%",
                textColor = ObsidianPalette.Emerald,
                bgColor = ObsidianPalette.EmeraldSoft,
            )
        }

        if (!showTimeline) {
            // Quick inline chapter adder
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

            // Grouped chapters list
            val grouped = controller.currentItems.groupBy { it.groupName }
            grouped.forEach { (group, list) ->
                if (group.isNotBlank()) {
                    Text(
                        text = group,
                        color = ObsidianPalette.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                list.forEach { item ->
                    ChapterItemRow(
                        item = item,
                        unitLabel = s.unitLabel(track.planningUnit),
                        onStepProgress = { nextPct -> controller.updateItemPercent(item.id, nextPct) },
                        onDelete = { controller.removeItem(item.id) },
                    )
                }
            }
        } else {
            val scheduled = controller.currentSchedule?.items.orEmpty()
            val maxEnd = max(1, scheduled.maxOfOrNull { it.endDayIndex } ?: 1)
            scheduled.forEach { si ->
                TimelineRow(si = si, maxDayIndex = maxEnd, criticalLabel = s.criticalBadge)
            }
        }
    }
}

@Composable
private fun ChapterItemRow(
    item: TrackItem,
    unitLabel: String,
    onStepProgress: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val done = item.myPercent >= 100
    MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = if (done) ObsidianPalette.TextMuted else ObsidianPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "${fmtNum(item.unitSize)} $unitLabel · ~${fmtNum(item.normHours)}h · ${item.myPercent}%",
                    color = ObsidianPalette.TextSecondary,
                    fontSize = 11.sp,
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
                    PillBadge(text = "100%", textColor = ObsidianPalette.Emerald, bgColor = ObsidianPalette.EmeraldSoft)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ObsidianPalette.TextMuted, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(
    si: ScheduledItem,
    maxDayIndex: Int,
    criticalLabel: String,
) {
    val startFraction = (si.startDayIndex.toFloat() / maxDayIndex.toFloat()).coerceIn(0f, 0.92f)
    val widthFraction = (((si.endDayIndex - si.startDayIndex + 1).toFloat()) / (maxDayIndex + 1).toFloat()).coerceIn(0.08f, 1f - startFraction)

    MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = si.title,
                color = ObsidianPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (si.isCritical) {
                    PillBadge(text = criticalLabel)
                }
                Text(
                    text = "${si.plannedStart.takeLast(5)} → ${si.plannedEnd.takeLast(5)}",
                    color = ObsidianPalette.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianPalette.BgElevated),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (startFraction > 0.01f) {
                    Spacer(Modifier.weight(startFraction))
                }
                Box(
                    modifier = Modifier
                        .weight(widthFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (si.isCritical) ObsidianPalette.AccentViolet else ObsidianPalette.Emerald),
                )
                val tail = 1f - startFraction - widthFraction
                if (tail > 0.01f) {
                    Spacer(Modifier.weight(tail))
                }
            }
        }
    }
}

@Composable
private fun NotesScreen(controller: WorkspaceController) {
    val s = controller.strings
    var search by remember { mutableStateOf("") }
    var editingNoteId by remember { mutableStateOf<String?>(controller.notes.firstOrNull()?.id) }
    val selectedNote: Note? = controller.notes.find { it.id == editingNoteId }

    var draftTitle by remember(editingNoteId, selectedNote?.title) {
        mutableStateOf(selectedNote?.title ?: "")
    }
    var draftBody by remember(editingNoteId, selectedNote?.markdown) {
        mutableStateOf(selectedNote?.markdown ?: "")
    }

    val filtered = controller.notes.filter {
        search.isBlank() ||
            it.title.contains(search, ignoreCase = true) ||
            it.markdown.contains(search, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s.notesHeader, color = ObsidianPalette.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            PrimaryActionBtn(
                text = "+ ${s.newNote}",
                onClick = {
                    editingNoteId = null
                    draftTitle = ""
                    draftBody = ""
                },
            )
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(s.searchNotesPlaceholder, fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Horizontal note selector pills
        if (filtered.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filtered.forEach { n ->
                    val sel = n.id == editingNoteId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) ObsidianPalette.AccentSoftBg else ObsidianPalette.BgCard)
                            .border(
                                1.dp,
                                if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BorderSubtle,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable {
                                editingNoteId = n.id
                                draftTitle = n.title
                                draftBody = n.markdown
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = n.title.take(28),
                            color = if (sel) ObsidianPalette.AccentLavender else ObsidianPalette.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        // Clean Obsidian-like Markdown Editor Card
        MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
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
                    .height(240.dp),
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
                    onClick = {
                        controller.saveNote(editingNoteId, draftTitle, draftBody)
                    },
                )
            }
        }
    }
}

@Composable
private fun CapacityScreen(controller: WorkspaceController) {
    val s = controller.strings
    val cal = controller.calendar
    val dayKeys = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
    val totalWeekly = dayKeys.sumOf { cal.weeklyHours[it] ?: 0.0 }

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
            Text(s.capacityHeader, color = ObsidianPalette.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            PillBadge(text = "${fmtNum(totalWeekly)} h / wk")
        }

        Text(s.weeklyScheduleSubtitle, color = ObsidianPalette.TextSecondary, fontSize = 12.sp)

        // Mon-Sun interactive steppers
        MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
            dayKeys.forEachIndexed { idx, key ->
                val hrs = cal.weeklyHours[key] ?: 0.0
                val dayLabel = s.daysShort.getOrElse(idx) { key.uppercase() }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dayLabel,
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(42.dp),
                    )
                    LinearProgressIndicator(
                        progress = { (hrs / 8.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = ObsidianPalette.AccentViolet,
                        trackColor = ObsidianPalette.BgElevated,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GhostActionBtn(
                            text = "−",
                            onClick = {
                                val next = (hrs - 0.5).coerceAtLeast(0.0)
                                val m = cal.weeklyHours.toMutableMap().apply { put(key, next) }
                                controller.saveCalendarSettings(cal.copy(weeklyHours = m))
                            },
                        )
                        Text(
                            text = "${fmtNum(hrs)}h",
                            color = ObsidianPalette.AccentLavender,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(36.dp),
                        )
                        GhostActionBtn(
                            text = "+",
                            onClick = {
                                val next = (hrs + 0.5).coerceAtMost(14.0)
                                val m = cal.weeklyHours.toMutableMap().apply { put(key, next) }
                                controller.saveCalendarSettings(cal.copy(weeklyHours = m))
                            },
                        )
                    }
                }
            }
        }

        // WIP Limit & Safety Buffer Controls
        MinimalCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.wipLimitLabel, color = ObsidianPalette.TextPrimary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(1, 2, 3, 4).forEach { w ->
                        val sel = cal.wipLimit == w
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BgElevated)
                                .clickable { controller.saveCalendarSettings(cal.copy(wipLimit = w)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text("$w", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.safetyBufferLabel, color = ObsidianPalette.TextPrimary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(0, 10, 15, 25).forEach { buf ->
                        val sel = cal.safetyBufferPct == buf
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) ObsidianPalette.AccentViolet else ObsidianPalette.BgElevated)
                                .clickable { controller.saveCalendarSettings(cal.copy(safetyBufferPct = buf)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text("$buf%", color = Color.White, fontSize = 12.sp)
                        }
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
                Column {
                    Text(
                        text = if (controller.isLocalMode) s.offlineLocalMode else s.cloudConnected,
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${currentPlatformLabel()} · v1.0.0 · ${controller.serverUrl}",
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
