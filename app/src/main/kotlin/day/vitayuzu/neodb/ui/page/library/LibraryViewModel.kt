package day.vitayuzu.neodb.ui.page.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import day.vitayuzu.neodb.data.AppSettingsManager
import day.vitayuzu.neodb.data.NeoDBRepository
import day.vitayuzu.neodb.data.UserPreferenceManager
import day.vitayuzu.neodb.ui.model.Mark
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.ShelfType
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

enum class LibraryViewMode {
    List,
    Grid,
}

enum class LibrarySortOrder {
    Recent,
    Rating,
    Title,
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val neoDBRepository: NeoDBRepository,
    userPreferenceManager: UserPreferenceManager,
    settingsManager: AppSettingsManager,
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState>
        field = MutableStateFlow(LibraryUiState())

    private val marks = mutableListOf<Mark>()

    init {
        settingsManager.appSettings
            .filterNotNull()
            .map { it.libraryShelfType }
            .distinctUntilChanged()
            .onEach { type ->
                uiState.update { it.copy(selectedShelfType = type) }
                refreshDisplayedMarks()
            }.launchIn(viewModelScope)
        neoDBRepository.userShelfState
            .map { it.isLoading }
            .distinctUntilChanged()
            .onEach { loading -> uiState.update { it.copy(isLoading = loading) } }
            .launchIn(viewModelScope)
        combine(
            neoDBRepository.userShelfState
                .map { it.marks to it.hasLoaded }
                .distinctUntilChanged(),
            userPreferenceManager.preference
                .map { it.language }
                .distinctUntilChanged(),
        ) { marksAndLoaded, preferredLang ->
            val [rawMarks, hasLoaded] = marksAndLoaded
            marks.clear()
            rawMarks.mapTo(marks) { Mark(it, preferredLang) }
            refreshDisplayedMarks()
            if (hasLoaded || marks.isNotEmpty()) {
                generateHeatMap()
            } else {
                uiState.update { it.copy(heatMap = emptyList(), totalYearActivityCount = 0) }
            }
        }.launchIn(viewModelScope)
    }

    fun refresh() {
        neoDBRepository.refreshUserShelf()
    }

    fun toggleSelectedEntryType(which: EntryType) {
        uiState.update {
            it.copy(
                selectedEntryTypes = if (which in it.selectedEntryTypes) {
                    it.selectedEntryTypes.removing(which)
                } else {
                    it.selectedEntryTypes.adding(which)
                },
            )
        }
        refreshDisplayedMarks()
    }

    fun resetEntryType() {
        uiState.update { it.copy(selectedEntryTypes = persistentSetOf()) }
        refreshDisplayedMarks()
    }

    fun switchShelfType(type: ShelfType) {
        uiState.update { it.copy(selectedShelfType = type) }
        refreshDisplayedMarks()
    }

    fun toggleViewMode() {
        uiState.update { curr ->
            curr.copy(
                viewMode = when (curr.viewMode) {
                    LibraryViewMode.List -> LibraryViewMode.Grid
                    LibraryViewMode.Grid -> LibraryViewMode.List
                },
            )
        }
    }

    fun setSortOrder(order: LibrarySortOrder) {
        if (uiState.value.sortOrder == order) return
        uiState.update { it.copy(sortOrder = order) }
        refreshDisplayedMarks()
    }

    fun toggleHeatMapExpanded() {
        uiState.update { it.copy(isHeatMapExpanded = !it.isHeatMapExpanded) }
    }

    fun selectHeatMapDate(date: LocalDate?) {
        uiState.update { curr ->
            val nextDate = if (date == null || date == curr.selectedHeatmapDate) null else date
            val dayMarks = if (nextDate == null) {
                emptyList()
            } else {
                marks.filter { it.date == nextDate }.sortedBy { it.entry.title.lowercase() }
            }
            curr.copy(
                selectedHeatmapDate = nextDate,
                selectedDateMarks = dayMarks,
            )
        }
    }

    fun toggleHeatMapLegendType(type: EntryType) {
        uiState.update { curr ->
            curr.copy(
                highlightedHeatMapType = if (curr.highlightedHeatMapType == type) null else type,
            )
        }
    }

    private fun refreshDisplayedMarks() {
        val counts = ShelfType.entries.associateWith { shelf ->
            marks.count { it.shelfType == shelf }
        }
        uiState.update { curr ->
            val filtered = marks.filter { mark ->
                mark.shelfType == curr.selectedShelfType &&
                    (curr.selectedEntryTypes.isEmpty() ||
                        mark.entry.category in curr.selectedEntryTypes)
            }
            val sorted = when (curr.sortOrder) {
                LibrarySortOrder.Recent -> filtered.sortedByDescending { it.date }
                LibrarySortOrder.Rating -> filtered.sortedWith(
                    compareByDescending<Mark> { it.rating ?: -1 }
                        .thenByDescending { it.date },
                )

                LibrarySortOrder.Title -> filtered.sortedBy { it.entry.title.lowercase() }
            }
            val dayMarks = curr.selectedHeatmapDate?.let { selected ->
                marks.filter { it.date == selected }.sortedBy { it.entry.title.lowercase() }
            } ?: emptyList()

            curr.copy(
                displayedMarks = sorted,
                shelfCounts = counts,
                selectedDateMarks = dayMarks,
            )
        }
    }

    @OptIn(ExperimentalTime::class)
    private fun generateHeatMap() {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val currentYear = today.year
        val jan1 = LocalDate(currentYear, 1, 1)
        val jan1DayOffset = jan1.dayOfWeek.isoDayNumber - 1 // Monday = 0 .. Sunday = 6
        val gridStartDate = jan1.minus(jan1DayOffset, DateTimeUnit.DAY)

        val yearMarks = marks.filter { it.date.year == currentYear }
        val heatMapDaysByWeek = yearMarks
            .groupBy { mark ->
                ((mark.date.dayOfYear - 1) + jan1DayOffset) / 7
            }.mapValues { [weekIndex, weekMarks] ->
                weekMarks
                    .groupBy { it.date }
                    .map { [_, sameDayMarks] ->
                        HeatMapDayData(weekIndex, sameDayMarks)
                    }
            }

        val currentWeekIndex = ((today.dayOfYear - 1) + jan1DayOffset) / 7
        val heatMap = (currentWeekIndex downTo 0).map { weekIndex ->
            val weekStart = gridStartDate.plus(weekIndex * 7, DateTimeUnit.DAY)
            val monthStart = (0..6)
                .map { dayOffset -> weekStart.plus(dayOffset, DateTimeUnit.DAY) }
                .firstOrNull { date ->
                    date.year == currentYear && (date.day == 1 || weekIndex == 0 && date == jan1)
                }?.month?.number

            HeatMapWeekUiState(
                index = weekIndex,
                monthLabel = monthStart,
                blocks = heatMapDaysByWeek[weekIndex] ?: emptyList(),
            )
        }
        uiState.update {
            it.copy(
                heatMap = heatMap,
                totalYearActivityCount = yearMarks.size,
            )
        }
    }
}

data class LibraryUiState(
    val isLoading: Boolean = false,
    val displayedMarks: List<Mark> = emptyList(),
    val selectedEntryTypes: PersistentSet<EntryType> = persistentSetOf(),
    val selectedShelfType: ShelfType = ShelfType.wishlist,
    val shelfCounts: Map<ShelfType, Int> = emptyMap(),
    val heatMap: List<HeatMapWeekUiState> = emptyList(),
    val viewMode: LibraryViewMode = LibraryViewMode.List,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.Recent,
    val isHeatMapExpanded: Boolean = true,
    val selectedHeatmapDate: LocalDate? = null,
    val selectedDateMarks: List<Mark> = emptyList(),
    val highlightedHeatMapType: EntryType? = null,
    val totalYearActivityCount: Int = 0,
)
