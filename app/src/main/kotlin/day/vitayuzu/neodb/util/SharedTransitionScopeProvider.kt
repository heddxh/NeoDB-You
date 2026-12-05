package day.vitayuzu.neodb.util

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@OptIn(ExperimentalSharedTransitionApi::class)
class SharedTransitionScopeProvider(
    val sharedTransitionScope: SharedTransitionScope,
)

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.sharedBoundsTransition(
    key: Any,
    enter: EnterTransition = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
    exit: ExitTransition = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) = with(LocalSharedTransitionScope.current?.sharedTransitionScope) {
    if (this == null) {
        this@sharedBoundsTransition
    } else {
        this@sharedBoundsTransition.sharedBounds(
            rememberSharedContentState(key),
            animatedVisibilityScope ?: LocalNavAnimatedContentScope.current,
            enter = enter,
            exit = exit,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedElementTransition(
    key: Any,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) = with(LocalSharedTransitionScope.current?.sharedTransitionScope) {
    if (this == null) {
        this@sharedElementTransition
    } else {
        this@sharedElementTransition.sharedElement(
            rememberSharedContentState(key),
            animatedVisibilityScope ?: LocalNavAnimatedContentScope.current,
        )
    }
}

val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScopeProvider?> { null }
