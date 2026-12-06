package day.vitayuzu.neodb.ui.model

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import day.vitayuzu.neodb.R
import day.vitayuzu.neodb.data.NeoDBRepository
import day.vitayuzu.neodb.data.QuickWishlistResult
import day.vitayuzu.neodb.util.ShelfType
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest

sealed interface QuickMarkFeedbackType {
    data object Added : QuickMarkFeedbackType

    data class AlreadyMarked(val shelf: ShelfType) : QuickMarkFeedbackType

    data object Undone : QuickMarkFeedbackType

    data object Failed : QuickMarkFeedbackType
}

data class QuickMarkFeedback(
    val entryTitle: String,
    val uuid: String,
    val type: QuickMarkFeedbackType,
)

suspend fun NeoDBRepository.quickWishlistFeedback(entry: Entry): QuickMarkFeedback {
    val type = when (val result = quickWishlist(entry.uuid)) {
        QuickWishlistResult.Added -> QuickMarkFeedbackType.Added
        is QuickWishlistResult.AlreadyMarked -> QuickMarkFeedbackType.AlreadyMarked(result.shelf)
        QuickWishlistResult.Failed -> QuickMarkFeedbackType.Failed
    }
    return QuickMarkFeedback(entryTitle = entry.title, uuid = entry.uuid, type = type)
}

suspend fun NeoDBRepository.undoQuickWishlistFeedback(uuid: String, title: String) =
    QuickMarkFeedback(
        entryTitle = title,
        uuid = uuid,
        type = if (undoQuickWishlist(uuid)) {
            QuickMarkFeedbackType.Undone
        } else {
            QuickMarkFeedbackType.Failed
        },
    )

@Composable
fun QuickMarkFeedbackEffect(
    feedback: SharedFlow<QuickMarkFeedback>,
    snackbarHostState: SnackbarHostState,
    onUndo: (uuid: String, title: String) -> Unit,
) {
    val context = LocalContext.current
    val currentOnUndo by rememberUpdatedState(onUndo)

    LaunchedEffect(feedback, snackbarHostState) {
        // collectLatest: a new event cancels the snackbar still showing instead of queueing.
        feedback.collectLatest { event ->
            val isAdded = event.type == QuickMarkFeedbackType.Added
            val result = snackbarHostState.showSnackbar(
                message = event.message(context),
                actionLabel = if (isAdded) context.getString(R.string.common_undo) else null,
                duration = SnackbarDuration.Short,
            )
            if (isAdded && result == SnackbarResult.ActionPerformed) {
                currentOnUndo(event.uuid, event.entryTitle)
            }
        }
    }
}

private fun QuickMarkFeedback.message(context: Context): String = when (type) {
    QuickMarkFeedbackType.Added -> context.getString(R.string.quick_wishlist_added, entryTitle)

    is QuickMarkFeedbackType.AlreadyMarked -> context.getString(
        R.string.quick_wishlist_already_marked,
        context.getString(type.shelf.toR()),
    )

    QuickMarkFeedbackType.Undone -> context.getString(R.string.quick_wishlist_undone)

    QuickMarkFeedbackType.Failed -> context.getString(R.string.quick_wishlist_failed)
}
