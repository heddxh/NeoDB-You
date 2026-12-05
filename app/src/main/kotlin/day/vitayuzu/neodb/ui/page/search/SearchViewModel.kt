package day.vitayuzu.neodb.ui.page.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import day.vitayuzu.neodb.data.AuthRepository
import day.vitayuzu.neodb.data.NeoDBRepository
import day.vitayuzu.neodb.ui.model.Entry
import day.vitayuzu.neodb.ui.model.QuickMarkFeedback
import day.vitayuzu.neodb.ui.model.quickWishlistFeedback
import day.vitayuzu.neodb.ui.model.undoQuickWishlistFeedback
import day.vitayuzu.neodb.util.BASE_URL
import day.vitayuzu.neodb.util.ShelfType
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: NeoDBRepository,
    authRepository: AuthRepository,
) : ViewModel() {
    val uiState: StateFlow<SearchUiState>
        field = MutableStateFlow(SearchUiState())

    val feedback: SharedFlow<QuickMarkFeedback>
        field = MutableSharedFlow(extraBufferCapacity = 4)

    private val query = MutableStateFlow("")
    private var searchJob: Job? = null

    val instanceName = authRepository.accountStatus.value.instanceUrl
        .ifEmpty { BASE_URL }

    init {
        viewModelScope.launch {
            // No distinctUntilChanged here: triggerSearch dedupes against activeQuery, which a
            // cleared field resets, so retyping the same word right after clearing still searches.
            query
                .debounce(450)
                .collect { raw ->
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) {
                        resetResults()
                    } else {
                        triggerSearch(trimmed)
                    }
                }
        }

        authRepository.accountStatus
            .distinctUntilChangedBy { it.isLogin }
            .onEach { status ->
                if (status.isLogin) {
                    viewModelScope.launch { repository.refreshShelfMarks() }
                }
            }.launchIn(viewModelScope)
        repository.shelfMarks
            .onEach { marks -> uiState.update { it.copy(userMarksByUuid = marks.orEmpty()) } }
            .launchIn(viewModelScope)
    }

    fun onQueryChanged(newQuery: String) {
        query.value = newQuery
        if (newQuery.isBlank()) {
            resetResults()
        }
    }

    fun submitQuery(rawQuery: String) {
        val trimmed = rawQuery.trim()
        query.value = trimmed
        if (trimmed.isEmpty()) {
            resetResults()
        } else {
            // Explicit submit may retry a finished query, but never restarts a running one.
            triggerSearch(trimmed, force = true)
        }
    }

    private fun resetResults() {
        searchJob?.cancel()
        uiState.update {
            it.copy(
                results = emptyList(),
                isSearching = false,
                hasSearched = false,
                activeQuery = "",
            )
        }
    }

    private fun triggerSearch(trimmedQuery: String, force: Boolean = false) {
        val current = uiState.value
        if (trimmedQuery == current.activeQuery) {
            if (current.isSearching) return
            if (current.hasSearched && !force) return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val seenUuids = mutableSetOf<String>()
            uiState.update {
                it.copy(
                    results = emptyList(),
                    isSearching = true,
                    hasSearched = true,
                    activeQuery = trimmedQuery,
                )
            }
            repository.searchWithKeyword(trimmedQuery).collect { page ->
                val entries = page.data.mapNotNull { entry ->
                    if (seenUuids.add(entry.uuid)) Entry(entry) else null
                }
                uiState.update { it.copy(results = it.results + entries) }
            }
            // Not in `finally`: a cancelled search must not clear the flag of the one replacing it.
            // Errors are already caught by the repository's log().
            uiState.update { it.copy(isSearching = false) }
        }
    }

    fun quickWishlist(entry: Entry) {
        val snapshot = uiState.value
        if (entry.uuid in snapshot.userMarksByUuid || entry.uuid in snapshot.pendingWishlistUuids) {
            return
        }
        uiState.update { it.copy(pendingWishlistUuids = it.pendingWishlistUuids + entry.uuid) }
        viewModelScope.launch {
            val result = repository.quickWishlistFeedback(entry)
            uiState.update { it.copy(pendingWishlistUuids = it.pendingWishlistUuids - entry.uuid) }
            feedback.emit(result)
        }
    }

    fun undoQuickWishlist(uuid: String, title: String) {
        viewModelScope.launch {
            feedback.emit(repository.undoQuickWishlistFeedback(uuid, title))
        }
    }
}

data class SearchUiState(
    val results: List<Entry> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val activeQuery: String = "",
    val userMarksByUuid: Map<String, ShelfType> = emptyMap(),
    val pendingWishlistUuids: Set<String> = emptySet(),
)
