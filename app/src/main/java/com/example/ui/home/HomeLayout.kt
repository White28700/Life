package com.example.ui.home

import com.example.domain.model.UserPreferences
import com.example.domain.scheduling.HomeMode

/** Home sections the user can reorder, hide and collapse. Ids are what gets saved. */
enum class HomeSection(val id: String, val title: String, val description: String) {
    WEEK("week", "Week", "Jump between days"),
    NOW("now", "Right now", "What to do right now"),
    NEXT("next", "Up next", "Your next few things and free time"),
    PRIORITIES("priorities", "Top priorities", "Your most important goals today"),
    OVERVIEW("overview", "Day at a glance", "Progress, planned and free time"),
    ROUTINES("routines", "Routines", "Start or resume today's routines"),
    BRIEFING("briefing", "Briefing", "Breakfast, outfit, commute, what to bring"),
    ALARM("alarm", "Wake-up", "Your wake-up time and alarm status"),
    QUICK("quick", "Quick add", "Add a task, event or routine"),
    REVIEW("review", "Evening review", "How today went and tomorrow's plan (evenings)");

    companion object {
        fun fromId(id: String): HomeSection? = entries.firstOrNull { it.id == id }
    }
}

/** Parts of the briefing that can be shown or hidden individually. */
enum class BriefingItem(val id: String, val title: String) {
    WEATHER("brief_weather", "Weather"),
    BREAKFAST("brief_breakfast", "Breakfast"),
    OUTFIT("brief_outfit", "Outfit"),
    COMMUTE("brief_commute", "Work / class & leave-by"),
    BRING("brief_bring", "What to bring"),
    SLEEP("brief_sleep", "Sleep target")
}

object HomeLayout {
    private val SIMPLE = listOf(HomeSection.WEEK, HomeSection.NOW, HomeSection.NEXT, HomeSection.PRIORITIES, HomeSection.REVIEW)

    /** Sensible defaults that follow the day. Used until the user arranges Home themselves. */
    fun defaultOrder(mode: HomeMode): List<HomeSection> = when (mode) {
        HomeMode.MORNING -> listOf(
            HomeSection.WEEK, HomeSection.NOW, HomeSection.BRIEFING, HomeSection.ROUTINES,
            HomeSection.PRIORITIES, HomeSection.NEXT, HomeSection.OVERVIEW, HomeSection.QUICK,
            HomeSection.ALARM, HomeSection.REVIEW
        )
        HomeMode.DAY -> listOf(
            HomeSection.WEEK, HomeSection.NOW, HomeSection.NEXT, HomeSection.PRIORITIES,
            HomeSection.OVERVIEW, HomeSection.ROUTINES, HomeSection.QUICK, HomeSection.BRIEFING,
            HomeSection.ALARM, HomeSection.REVIEW
        )
        HomeMode.EVENING -> listOf(
            HomeSection.WEEK, HomeSection.REVIEW, HomeSection.NOW, HomeSection.NEXT,
            HomeSection.PRIORITIES, HomeSection.ALARM, HomeSection.OVERVIEW, HomeSection.QUICK,
            HomeSection.ROUTINES, HomeSection.BRIEFING
        )
    }

    /** The user's saved order (new sections appended), or the time-of-day default. */
    fun order(prefs: UserPreferences, mode: HomeMode): List<HomeSection> {
        if (prefs.homeSimpleMode) return SIMPLE
        val saved = prefs.homeSectionOrder.mapNotNull { HomeSection.fromId(it) }.distinct()
        if (saved.isEmpty()) return defaultOrder(mode)
        return saved + HomeSection.entries.filter { it !in saved }
    }

    /** Sections to draw right now, in order. The review only appears in the evening. */
    fun visible(prefs: UserPreferences, mode: HomeMode): List<HomeSection> =
        order(prefs, mode).filter { section ->
            section.id !in prefs.homeHiddenSections &&
                (section != HomeSection.REVIEW || mode == HomeMode.EVENING)
        }

    fun isCollapsed(prefs: UserPreferences, section: HomeSection) = section.id in prefs.homeCollapsedSections

    fun isBriefingItemShown(prefs: UserPreferences, item: BriefingItem) = item.id !in prefs.homeHiddenSections
}

/** Everything Home can ask the app to do. */
class HomeActions(
    val onComplete: (Long) -> Unit,
    val onSkip: (Long) -> Unit,
    val onUnskip: (Long) -> Unit,
    val onExtend: (Long, Int) -> Unit,
    val onPush: (Long, Int) -> Unit,
    val onPause: (Long) -> Unit,
    val onResume: (Long) -> Unit,
    val onMoveToTomorrow: (Long) -> Unit,
    val onEditTask: (Long) -> Unit,
    val onAddTask: () -> Unit,
    val onAddEvent: () -> Unit,
    val onAddRoutine: () -> Unit,
    val onOpenSchedule: () -> Unit,
    val onOpenRoutines: () -> Unit,
    val onOpenRewards: () -> Unit,
    val onOpenProfile: () -> Unit,
    val onOpenOnboarding: () -> Unit,
    val onClearSample: () -> Unit,
    val onDismissSetup: () -> Unit,
    val onTryAlarmChallenge: () -> Unit,
    val onSendCheckIn: () -> Unit,
    val onAddPriority: (String, Long?) -> Unit,
    val onTogglePriority: (Long) -> Unit,
    val onRenamePriority: (Long, String) -> Unit,
    val onDeletePriority: (Long) -> Unit,
    val onMovePriority: (Long, Boolean) -> Unit,
    val onCarryOverPriorities: () -> Unit,
    val onUpdateBreakfast: (Int, String) -> Unit,
    val onUpdateOutfit: (Int, String) -> Unit,
    val onToggleBringItem: (String) -> Unit,
    val onAddBringItem: (String) -> Unit,
    val onUpdateLayout: (order: List<String>, hidden: Set<String>, collapsed: Set<String>, simple: Boolean) -> Unit,
    val onEnableWeather: () -> Unit,
    val onDisableWeather: () -> Unit,
    val onRefreshWeather: () -> Unit
)
