package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.EpochDays
import com.example.domain.scheduling.HomeInsights
import com.example.domain.scheduling.HomeMode
import com.example.domain.scheduling.TimeFormatting
import com.example.ui.HomeEvent
import com.example.ui.LifeUiState
import com.example.ui.home.AlarmSection
import com.example.ui.home.BriefingSection
import com.example.ui.home.CelebrationOverlay
import com.example.ui.home.CustomizeHomeSheet
import com.example.ui.home.DayAgendaSection
import com.example.ui.home.DayMarks
import com.example.ui.home.HomeActions
import com.example.ui.home.HomeHeader
import com.example.ui.home.HomeLayout
import com.example.ui.home.HomeSection
import com.example.ui.home.NowCard
import com.example.ui.home.OverviewSection
import com.example.ui.home.PrioritiesSection
import com.example.ui.home.QuickActionsSection
import com.example.ui.home.ReviewSection
import com.example.ui.home.RoutinesSection
import com.example.ui.home.SetupPrompt
import com.example.ui.home.UpNextSection
import com.example.ui.home.WeekStrip
import com.example.ui.home.friendlyDuration
import kotlinx.coroutines.flow.Flow

/**
 * Home: a time-aware personal assistant page. What to do now leads; everything else is a
 * section the user can reorder, hide or collapse (saved permanently). All numbers come from the
 * user's real plan and history: nothing on this page is sample or placeholder data.
 */
@Composable
fun HomeScreen(
    uiState: LifeUiState,
    homeEvents: Flow<HomeEvent>,
    actions: HomeActions,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val today = uiState.todayEpochDay
    var selectedDay by rememberSaveable(today) { mutableLongStateOf(today) }
    var showCustomize by remember { mutableStateOf(false) }
    var guidedRoutineId by rememberSaveable { mutableStateOf<Long?>(null) }
    var celebration by remember { mutableStateOf<HomeEvent.Celebrate?>(null) }

    LaunchedEffect(homeEvents) {
        homeEvents.collect { event ->
            if (event is HomeEvent.Celebrate) celebration = event
        }
    }

    val mode = uiState.homeMode
    val sections = HomeLayout.visible(prefs, mode)
    val isToday = selectedDay == today

    val marksCache = remember(uiState.todaysPlan, uiState.routines, uiState.standaloneTasks, prefs.taskWeekdays, today) {
        mutableMapOf<Long, DayMarks>()
    }
    val marksFor: (Long) -> DayMarks = { day ->
        marksCache.getOrPut(day) {
            val plan = uiState.planForDay(day)
            DayMarks(plan.timeline.size, plan.timeline.any { it.isFixedCommitment })
        }
    }

    fun toggleCollapsed(section: HomeSection) {
        val collapsed = prefs.homeCollapsedSections
        actions.onUpdateLayout(
            prefs.homeSectionOrder,
            prefs.homeHiddenSections,
            if (section.id in collapsed) collapsed - section.id else collapsed + section.id,
            prefs.homeSimpleMode
        )
    }

    val header: @Composable (compact: Boolean) -> Unit = { compact ->
        val dateLine = run {
            val (_, month, dom) = EpochDays.civil(today)
            val weekday = TimeFormatting.WEEKDAY_FULL.getOrElse(EpochDays.weekdayIndexMonZero(today)) { "" }
            "$weekday, ${TimeFormatting.MONTH_SHORT.getOrElse(month - 1) { "" }} $dom · " +
                TimeFormatting.formatMinutesOfDay(uiState.nowMinutes)
        }
        val overview = uiState.overview
        val contextLine = when {
            !overview.hasPlan -> "Nothing planned yet. Let's shape your day."
            overview.isAllDone -> "Everything's done for today. Nicely handled."
            else -> "${overview.remainingCount} left today · ${friendlyDuration(overview.freeMinutesLeft)} free until bed"
        }
        HomeHeader(
            greeting = HomeInsights.greeting(uiState.nowMinutes),
            name = uiState.displayName,
            dateLine = dateLine,
            contextLine = contextLine,
            nowMinutes = uiState.nowMinutes,
            weather = uiState.weather,
            weatherEnabled = prefs.weatherEnabled,
            streakDays = prefs.currentStreakDays,
            compact = compact,
            onWeatherClick = { if (uiState.weather != null) actions.onRefreshWeather() else actions.onEnableWeather() },
            onStreakClick = actions.onOpenRewards,
            onOpenProfile = actions.onOpenProfile,
            onCustomize = { showCustomize = true },
            onSendCheckIn = actions.onSendCheckIn,
            onPersonalSetup = actions.onOpenOnboarding
        )
    }

    val sectionModifier = Modifier.padding(horizontal = 16.dp)

    // Sections with nothing real to show are left out entirely (no empty cards, no fake numbers).
    fun hasContent(section: HomeSection): Boolean {
        val current = uiState.todaysPlan.currentItem
        return when (section) {
            HomeSection.WEEK, HomeSection.NOW, HomeSection.ALARM, HomeSection.QUICK -> true
            HomeSection.NEXT -> isToday && (
                uiState.upcoming.isNotEmpty() ||
                    uiState.missed.any { it != current } ||
                    (if (current != null) uiState.anytime.isNotEmpty() else uiState.anytime.size > 3)
                )
            HomeSection.OVERVIEW -> isToday && uiState.overview.hasPlan
            HomeSection.ROUTINES -> isToday && uiState.routinesToday.isNotEmpty()
            HomeSection.REVIEW -> isToday && mode == HomeMode.EVENING
            HomeSection.PRIORITIES, HomeSection.BRIEFING -> isToday
        }
    }

    fun LazyListScope.sectionItems(list: List<HomeSection>) {
        list.forEach { section ->
            if (!hasContent(section)) return@forEach
            item(key = section.id) {
                Box(sectionModifier.animateItem()) {
                    RenderSection(
                        section = section,
                        uiState = uiState,
                        selectedDay = selectedDay,
                        isToday = isToday,
                        actions = actions,
                        collapsed = HomeLayout.isCollapsed(prefs, section),
                        onToggleCollapsed = { toggleCollapsed(section) },
                        marksFor = marksFor,
                        onSelectDay = { selectedDay = it },
                        onStartRoutine = { guidedRoutineId = it }
                    )
                }
            }
        }
    }

    val showSetup = !prefs.hasCompletedOnboarding || uiState.hasSampleData

    // The header photo sits under the status bar: light icons over it, and once the page scrolls,
    // a solid strip so the clock never sits on top of a card.
    val mainListState = rememberLazyListState()
    val scrolledPastHeader by remember { derivedStateOf { mainListState.firstVisibleItemIndex > 0 } }
    val pageBackground = MaterialTheme.colorScheme.background
    val pageIsLight = pageBackground.luminance() > 0.5f
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val wideScreen = configuration.screenWidthDp > configuration.screenHeightDp && configuration.screenWidthDp >= 600
    val iconsOverPage = scrolledPastHeader || wideScreen
    DisposableEffect(iconsOverPage, pageIsLight) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = iconsOverPage && pageIsLight
        onDispose { controller?.isAppearanceLightStatusBars = pageIsLight }
    }
    val scrimAlpha by animateFloatAsState(if (scrolledPastHeader) 1f else 0f, label = "statusScrim")

    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("home_screen")) {
        val wide = maxWidth > maxHeight && maxWidth >= 600.dp
        if (!wide) {
            LazyColumn(
                state = mainListState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header") { header(false) }
                if (showSetup) {
                    item(key = "setup") {
                        Box(sectionModifier) { SetupPrompt(uiState.hasSampleData, uiState.sampleItemCount, actions) }
                    }
                }
                sectionItems(sections)
            }
        } else {
            // Landscape / tablet: what's happening now on the left, everything else on the right.
            val left = sections.filter { it == HomeSection.WEEK || it == HomeSection.NOW || it == HomeSection.NEXT }
            val right = sections - left.toSet()
            Row(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = mainListState,
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "header") { header(true) }
                    sectionItems(left)
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (showSetup) {
                        item(key = "setup") {
                            Box(sectionModifier) { SetupPrompt(uiState.hasSampleData, uiState.sampleItemCount, actions) }
                        }
                    }
                    sectionItems(right)
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(pageBackground.copy(alpha = scrimAlpha))
        )

        celebration?.let { event ->
            CelebrationOverlay(event = event, nowMinutes = uiState.nowMinutes, onFinished = { celebration = null })
        }
    }

    if (showCustomize) {
        CustomizeHomeSheet(
            prefs = prefs,
            mode = mode,
            onDismiss = { showCustomize = false },
            onUpdateLayout = actions.onUpdateLayout,
            onEnableWeather = actions.onEnableWeather,
            onDisableWeather = actions.onDisableWeather
        )
    }

    guidedRoutineId?.let { id ->
        val routine = uiState.routines.firstOrNull { it.routine.id == id }
        if (routine == null) {
            guidedRoutineId = null
        } else {
            GuidedRoutineFocusDialog(
                routineWithTasks = routine,
                onCompleteStep = { taskId -> actions.onComplete(taskId) },
                onDismiss = { guidedRoutineId = null }
            )
        }
    }
}

@Composable
private fun RenderSection(
    section: HomeSection,
    uiState: LifeUiState,
    selectedDay: Long,
    isToday: Boolean,
    actions: HomeActions,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    marksFor: (Long) -> DayMarks,
    onSelectDay: (Long) -> Unit,
    onStartRoutine: (Long) -> Unit
) {
    val prefs = uiState.preferences
    val plan = uiState.todaysPlan
    val today = uiState.todayEpochDay
    when (section) {
        HomeSection.WEEK -> WeekStrip(
            todayEpochDay = today,
            selectedEpochDay = selectedDay,
            nowMinutes = uiState.nowMinutes,
            marksFor = marksFor,
            onSelect = onSelectDay
        )

        HomeSection.NOW -> if (isToday) {
            NowCard(
                plan = plan,
                overview = uiState.overview,
                anytime = uiState.anytime,
                nowMinutes = uiState.nowMinutes,
                nowMillis = uiState.nowMillis,
                dailyXp = prefs.dailyXp,
                onboarded = prefs.hasCompletedOnboarding,
                actions = actions,
                onPlanTomorrow = { onSelectDay(today + 1) }
            )
        } else {
            val (_, month, dom) = EpochDays.civil(selectedDay)
            val title = "${TimeFormatting.WEEKDAY_FULL.getOrElse(EpochDays.weekdayIndexMonZero(selectedDay)) { "" }}, " +
                "${TimeFormatting.MONTH_SHORT.getOrElse(month - 1) { "" }} $dom"
            DayAgendaSection(
                title = title,
                isPast = selectedDay < today,
                plan = uiState.planForDay(selectedDay),
                actions = actions,
                onBackToToday = { onSelectDay(today) }
            )
        }

        HomeSection.NEXT -> UpNextSection(
            upcoming = uiState.upcoming,
            missed = uiState.missed.filter { it != plan.currentItem },
            anytime = if (plan.currentItem != null) uiState.anytime else uiState.anytime.drop(3),
            afterMinutes = plan.currentItem?.let { HomeInsights.end(it) } ?: uiState.nowMinutes,
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed,
            actions = actions
        )

        HomeSection.PRIORITIES -> {
            val linked = uiState.priorities.mapNotNull { it.taskId }.toSet()
            PrioritiesSection(
                priorities = uiState.priorities,
                carryOverCount = uiState.carryOverPriorityCount,
                suggestions = plan.timeline.filter {
                    !it.isCompleted && !it.isSkipped && it.routineId == null && it.taskId !in linked
                },
                collapsed = collapsed,
                onToggleCollapsed = onToggleCollapsed,
                actions = actions
            )
        }

        HomeSection.OVERVIEW -> if (uiState.overview.hasPlan) {
            OverviewSection(
                overview = uiState.overview,
                dailyXp = prefs.dailyXp,
                dailyGoal = prefs.dailyXpGoal,
                level = uiState.levelInfo,
                nowMinutes = uiState.nowMinutes,
                collapsed = collapsed,
                onToggleCollapsed = onToggleCollapsed,
                onOpenRewards = actions.onOpenRewards
            )
        }

        HomeSection.ROUTINES -> if (uiState.routinesToday.isNotEmpty()) {
            RoutinesSection(
                routines = uiState.routinesToday,
                collapsed = collapsed,
                onToggleCollapsed = onToggleCollapsed,
                onStart = onStartRoutine,
                onOpenRoutines = actions.onOpenRoutines
            )
        }

        HomeSection.BRIEFING -> BriefingSection(
            prefs = prefs,
            briefing = uiState.dailyBriefing,
            weather = uiState.weather,
            todayIndex = uiState.todayWeekdayIndex,
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed,
            actions = actions
        )

        HomeSection.ALARM -> AlarmSection(
            wakeTimeMinutes = prefs.wakeTimeMinutes,
            challengeLabel = prefs.alarmChallengeType.label,
            nowMinutes = uiState.nowMinutes,
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed,
            onChangeTime = actions.onOpenProfile,
            onTryChallenge = actions.onTryAlarmChallenge
        )

        HomeSection.QUICK -> QuickActionsSection(actions)

        HomeSection.REVIEW -> if (uiState.homeMode == HomeMode.EVENING) {
            ReviewSection(
                overview = uiState.overview,
                missed = uiState.missed,
                tomorrow = uiState.tomorrowPlan,
                wakeTimeMinutes = prefs.wakeTimeMinutes,
                collapsed = collapsed,
                onToggleCollapsed = onToggleCollapsed,
                onSeeTomorrow = { onSelectDay(today + 1) },
                actions = actions
            )
        }
    }
}
