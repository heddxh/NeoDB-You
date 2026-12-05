package day.vitayuzu.neodb.data

import android.util.Log
import day.vitayuzu.neodb.data.schema.EntrySchema
import day.vitayuzu.neodb.data.schema.HasPages
import day.vitayuzu.neodb.data.schema.MarkInSchema
import day.vitayuzu.neodb.data.schema.PagedMarkSchema
import day.vitayuzu.neodb.data.schema.ResultSchema
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.ShelfType
import day.vitayuzu.neodb.util.Visibility
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NeoDBRepository @Inject constructor(private val remoteSource: RemoteSource) {

    /**
     * Shared in-memory summary of the user's marks (item uuid -> shelf), so that every page sees
     * the same state. `null` means it has not been loaded yet.
     */
    val shelfMarks: StateFlow<Map<String, ShelfType>?>
        field = MutableStateFlow(null)

    private val shelfMarksLock = Any()
    private val shelfMarksMutex = Mutex()

    // Local edits made while a full shelf sync may be in flight: uuid -> edit sequence number.
    private val localEdits = mutableMapOf<String, Long>()
    private var editSeq = 0L

    // Concurrently fetch all shelves
    @OptIn(ExperimentalCoroutinesApi::class)
    val userShelf = flowOf(*ShelfType.entries.toTypedArray())
        .flatMapMerge {
            fetchMyShelfByShelfType(it)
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

    /** Update a single entry of [shelfMarks] after a local change; `null` removes it. */
    fun setShelfMark(uuid: String, shelf: ShelfType?) {
        synchronized(shelfMarksLock) {
            localEdits[uuid] = ++editSeq
            shelfMarks.update { current ->
                val base = current.orEmpty()
                if (shelf == null) base - uuid else base + (uuid to shelf)
            }
        }
    }

    /** Sequence number to pass to [publishShelfMarks] when starting a full shelf fetch. */
    fun beginShelfMarksSync(): Long = synchronized(shelfMarksLock) { editSeq }

    /**
     * Replace [shelfMarks] with a freshly fetched summary, keeping any local edit made after
     * [startSeq] so that an in-flight fetch never rolls back a newer change.
     */
    fun publishShelfMarks(startSeq: Long, fetched: Map<String, ShelfType>) {
        synchronized(shelfMarksLock) {
            val newerEdits = localEdits.filterValues { it > startSeq }.keys
            shelfMarks.update { current ->
                val local = current.orEmpty()
                val merged = fetched.toMutableMap()
                newerEdits.forEach { uuid ->
                    val localShelf = local[uuid]
                    if (localShelf == null) merged.remove(uuid) else merged[uuid] = localShelf
                }
                merged
            }
            localEdits.keys.retainAll(newerEdits)
        }
    }

    /** Fetch every shelf to fill [shelfMarks]; skipped when already loaded unless [force]. */
    suspend fun refreshShelfMarks(force: Boolean = false) {
        shelfMarksMutex.withLock {
            if (!force && shelfMarks.value != null) return
            val startSeq = beginShelfMarksSync()
            val fetched = mutableMapOf<String, ShelfType>()
            userShelf.collect { paged -> fetched += paged.toShelfMarks() }
            publishShelfMarks(startSeq, fetched)
        }
    }

    fun clearShelfMarks() {
        synchronized(shelfMarksLock) {
            localEdits.clear()
            shelfMarks.value = null
        }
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
        val previous = shelfMarks.value?.get(uuid)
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
        val previous = shelfMarks.value?.get(uuid)
        setShelfMark(uuid, null)
        val success = deleteMark(uuid).firstOrNull() != null
        if (!success) setShelfMark(uuid, previous)
        return success
    }
}

sealed interface QuickWishlistResult {
    data object Added : QuickWishlistResult

    data class AlreadyMarked(val shelf: ShelfType) : QuickWishlistResult

    data object Failed : QuickWishlistResult
}

fun PagedMarkSchema.toShelfMarks(): Map<String, ShelfType> = data.orEmpty()
    .associate { it.entrySchema.uuid to ShelfType.valueOf(it.shelfType) }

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
