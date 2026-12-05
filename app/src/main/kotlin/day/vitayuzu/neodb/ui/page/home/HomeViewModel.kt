package day.vitayuzu.neodb.ui.page.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import day.vitayuzu.neodb.data.AppSettingsManager
import day.vitayuzu.neodb.data.AuthRepository
import day.vitayuzu.neodb.data.NeoDBRepository
import day.vitayuzu.neodb.data.UserPreferenceManager
import day.vitayuzu.neodb.ui.model.Entry
import day.vitayuzu.neodb.ui.model.QuickMarkFeedback
import day.vitayuzu.neodb.ui.model.quickWishlistFeedback
import day.vitayuzu.neodb.ui.model.undoQuickWishlistFeedback
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.ShelfType
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val neoDBRepository: NeoDBRepository,
    private val userPreferenceManager: UserPreferenceManager,
    private val settingsManager: AppSettingsManager,
    authRepository: AuthRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState>
        field = MutableStateFlow(HomeUiState())

    val feedback: SharedFlow<QuickMarkFeedback>
        field = MutableSharedFlow(extraBufferCapacity = 4)

    private var refreshJob: Job? = null

    // Trending types used by the latest refresh, null before the first one.
    private var requestedTypes: List<EntryType>? = null

    init {
        // Refresh data when trending types change after the first refresh has started.
        settingsManager.appSettings
            .filterNotNull()
            .map { it.homeTrendingTypes }
            .distinctUntilChanged()
            .onEach { types ->
                if (uiState.value.selectedFilter !in types) {
                    uiState.update { it.copy(selectedFilter = null) }
                }
                if (requestedTypes != null && requestedTypes != types) {
                    updateTrending()
                }
            }.launchIn(viewModelScope)
        // Refresh data when login status changes.
        authRepository.accountStatus
            .distinctUntilChangedBy { it.isLogin }
            .onEach { status ->
                updateTrending()
                if (status.isLogin) {
                    viewModelScope.launch { neoDBRepository.refreshShelfMarks() }
                } else {
                    neoDBRepository.clearShelfMarks()
                }
            }.launchIn(viewModelScope)
        neoDBRepository.shelfMarks
            .onEach { marks -> uiState.update { it.copy(userMarksByUuid = marks.orEmpty()) } }
            .launchIn(viewModelScope)
    }

    fun updateTrending() {
        viewModelScope.launch {
            // Since it is the first screen when entering,
            // wait until finish loading user preference
            userPreferenceManager.preference.first { !it.loading }
            // Snapshot the types so results can never be paired with a newer list.
            val types = settingsManager.appSettings.filterNotNull().first().homeTrendingTypes
            requestedTypes = types

            refreshJob?.cancelAndJoin()
            // Should after job cancellation since it will toggle it to false
            uiState.update { it.copy(isLoading = true) }
            refreshJob = viewModelScope
                .launch {
                    val jobs = types.map { entryType ->
                        async {
                            neoDBRepository
                                .fetchTrendingByEntryType(entryType)
                                .firstOrNull()
                                ?.map { Entry(it) }
                                ?: emptyList()
                        }
                    }
                    uiState.update {
                        it.copy(data = (types zip jobs.awaitAll()).toMap())
                    }
                }.apply {
                    invokeOnCompletion { uiState.update { it.copy(isLoading = false) } }
                }
        }
    }

    fun selectFilter(type: EntryType?) {
        uiState.update { curr ->
            curr.copy(selectedFilter = if (type != null && curr.selectedFilter == type) null else type)
        }
    }

    fun quickWishlist(entry: Entry) {
        val snapshot = uiState.value
        if (entry.uuid in snapshot.userMarksByUuid || entry.uuid in snapshot.pendingWishlistUuids) {
            return
        }
        uiState.update { it.copy(pendingWishlistUuids = it.pendingWishlistUuids + entry.uuid) }
        viewModelScope.launch {
            val result = neoDBRepository.quickWishlistFeedback(entry)
            uiState.update { it.copy(pendingWishlistUuids = it.pendingWishlistUuids - entry.uuid) }
            feedback.emit(result)
        }
    }

    fun undoQuickWishlist(uuid: String, title: String) {
        viewModelScope.launch {
            feedback.emit(neoDBRepository.undoQuickWishlistFeedback(uuid, title))
        }
    }
}

data class HomeUiState(
    val isLoading: Boolean = false,
    val data: Map<EntryType, List<Entry>> = emptyMap(),
    val selectedFilter: EntryType? = null,
    val userMarksByUuid: Map<String, ShelfType> = emptyMap(),
    val pendingWishlistUuids: Set<String> = emptySet(),
)
