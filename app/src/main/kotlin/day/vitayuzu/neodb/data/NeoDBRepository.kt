package day.vitayuzu.neodb.data

import android.util.Log
import day.vitayuzu.neodb.AppScope
import day.vitayuzu.neodb.data.schema.EntrySchema
import day.vitayuzu.neodb.data.schema.HasPages
import day.vitayuzu.neodb.data.schema.MarkInSchema
import day.vitayuzu.neodb.data.schema.MarkSchema
import day.vitayuzu.neodb.data.schema.ResultSchema
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.ShelfType
import day.vitayuzu.neodb.util.Visibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NeoDBRepository @Inject constructor(
    private val remoteSource: RemoteSource,
    private val authRepository: AuthRepository,
    @AppScope private val appScope: CoroutineScope,
) {

    private data class LocalMarkOverride(val shelf: ShelfType?, val seq: Long)

    private val overrideSeq = AtomicLong(0L)
    private val localOverrides = MutableStateFlow<Map<String, LocalMarkOverride>>(emptyMap())
    private val refreshTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val userShelfState: StateFlow<UserShelfState>
        field = MutableStateFlow(UserShelfState())

    /**
     * Shared in-memory summary of the user's marks (item uuid -> shelf), combining the latest
     * full shelf sync with any newer local optimistic edits.
     */
    val shelfMarks: StateFlow<Map<String, ShelfType>> =
        combine(userShelfState, localOverrides) { shelf, overrides ->
            buildMap(shelf.marks.size + overrides.size) {
                shelf.marks.forEach { put(it.entrySchema.uuid, ShelfType.valueOf(it.shelfType)) }
                overrides.forEach { [uuid, override] ->
                    if (override.shelf == null) remove(uuid) else put(uuid, override.shelf)
                }
            }
        }.stateIn(appScope, SharingStarted.Eagerly, emptyMap())

    // Concurrently fetch all shelves
    @OptIn(ExperimentalCoroutinesApi::class)
    private val userShelf = flowOf(*ShelfType.entries.toTypedArray())
        .flatMapMerge {
            fetchMyShelfByShelfType(it)
        }

    init {
        observeAccountShelf()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeAccountShelf() {
        authRepository.accountStatus
            .map { it.isLogin to it.instanceUrl }
            .distinctUntilChanged()
            .flatMapLatest { [isLogin, _] ->
                if (!isLogin) {
                    localOverrides.value = emptyMap()
                    userShelfState.value = UserShelfState()
                    emptyFlow()
                } else {
                    refreshTrigger
                        .onStart { emit(Unit) }
                        .flatMapLatest { fetchAllShelvesFlow() }
                }
            }.launchIn(appScope)
    }

    private fun fetchAllShelvesFlow(): Flow<Unit> = flow {
        val startSeq = overrideSeq.get()
        userShelfState.update { it.copy(isLoading = true) }
        val collected = mutableListOf<MarkSchema>()
        userShelf.collect { paged ->
            collected += paged.data.orEmpty()
        }
        userShelfState.value = UserShelfState(
            marks = collected,
            isLoading = false,
            hasLoaded = true,
        )
        localOverrides.update { overrides ->
            overrides.filterValues { it.seq > startSeq }
        }
        emit(Unit)
    }

    fun refreshUserShelf() {
        refreshTrigger.tryEmit(Unit)
    }

    fun fetchTrendingByEntryType(type: EntryType): Flow<List<EntrySchema>> = flow {
        emit(remoteSource.fetchTrending(type))
    }.log(type.toString())

    private fun fetchMyShelfByShelfType(shelfType: ShelfType) = pagedRequest { page ->
        remoteSource.fetchMyShelf(shelfType, page)
    }.log(shelfType.toString())

    fun fetchDetail(type: EntryType, uuid: String) = flow {
        emit(remoteSource.fetchDetail(type, uuid))
    }.log("$type $uuid")

    fun fetchItemPosts(uuid: String) = pagedRequest { page ->
        remoteSource.fetchItemPosts(uuid, "comment", page)
    }.log("comment in $uuid")

    private fun <T : HasPages> pagedRequest(request: suspend (Int) -> T) = flow {
        val initialResponse = request(1)
        val totalPages = initialResponse.pages
        emit(initialResponse)
        for (page in 2..totalPages) {
            emit(request(page))
        }
    }

    fun fetchItemUserMark(uuid: String) = flow {
        emit(remoteSource.fetchItemUserMark(uuid))
    }.log("fetch user mark in $uuid")

    fun postMark(uuid: String, data: MarkInSchema) = flow {
        emit(remoteSource.postMark(uuid, data))
    }.validate().log("post mark in $uuid")

    fun deleteMark(uuid: String) = flow {
        emit(remoteSource.deleteMark(uuid))
    }.validate().log("delete mark in $uuid")

    fun searchWithKeyword(keywords: String) = pagedRequest {
        remoteSource.searchWithKeywords(keywords, null, it)
    }.log("search with keyword $keywords")

    /** Record an optimistic local shelf update for [uuid]; `null` represents deletion. */
    fun setShelfMark(uuid: String, shelf: ShelfType?) {
        if (!authRepository.accountStatus.value.isLogin) return
        val seq = overrideSeq.incrementAndGet()
        localOverrides.update { it + (uuid to LocalMarkOverride(shelf, seq)) }
    }

    /**
     * Add [uuid] to the wishlist without touching an existing mark: the server is checked first,
     * because posting would overwrite the rating and comment of a mark this client missed.
     */
    suspend fun quickWishlist(uuid: String): QuickWishlistResult {
        val existing = fetchItemUserMark(uuid).firstOrNull()
        if (existing != null) {
            val shelf = ShelfType.valueOf(existing.shelfType)
            setShelfMark(uuid, shelf)
            return QuickWishlistResult.AlreadyMarked(shelf)
        }
        val previous = shelfMarks.value[uuid]
        setShelfMark(uuid, ShelfType.wishlist)
        val data = MarkInSchema(
            shelfType = ShelfType.wishlist,
            visibility = Visibility.Public.ordinal,
            commentText = null,
            ratingGrade = null,
            tags = emptyList(),
            createdTime = null,
            postToFediverse = false,
        )
        return if (postMark(uuid, data).firstOrNull() != null) {
            QuickWishlistResult.Added
        } else {
            setShelfMark(uuid, previous)
            QuickWishlistResult.Failed
        }
    }

    /** Undo [quickWishlist]; only meant for marks that it just created. */
    suspend fun undoQuickWishlist(uuid: String): Boolean {
        val previous = shelfMarks.value[uuid]
        setShelfMark(uuid, null)
        val success = deleteMark(uuid).firstOrNull() != null
        if (!success) setShelfMark(uuid, previous)
        return success
    }
}

data class UserShelfState(
    val marks: List<MarkSchema> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
)

sealed interface QuickWishlistResult {
    data object Added : QuickWishlistResult

    data class AlreadyMarked(val shelf: ShelfType) : QuickWishlistResult

    data object Failed : QuickWishlistResult
}

/**
 * Helper function to log the request for a flow.
 */
fun <T> Flow<T>.log(msg: String, tag: String = "Repository") = this
    .onStart {
        Log.d(tag, "Start fetching $msg")
    }.onCompletion {
        Log.d(tag, "End fetching $msg")
    }.catch {
        Log.e(tag, "Error fetching $msg: $it")
    }

fun Flow<ResultSchema>.validate() = this.filter { it.message == "OK" }
