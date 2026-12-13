package day.vitayuzu.neodb.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import kotlin.math.roundToInt

/**
 * @author https://github.com/ReadYouApp/ReadYou/blob/main/app/src/main/java/me/ash/reader/ui/motion/ExpressiveTransitions.kt
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun sharedXAxisTransition(direction: MotionHorizontallyDirection): ContentTransform {
    val distanceRatio = when (direction) {
        MotionHorizontallyDirection.Forward -> 0.1f
        MotionHorizontallyDirection.Backward -> -0.1f
    }
    val animationDuration = 300
    val exit = (animationDuration * .35f).roundToInt()
    val enter = animationDuration - exit
    return (
        slideInHorizontally(
            initialOffsetX = { (it * distanceRatio).toInt() },
            animationSpec = tween(
                durationMillis = animationDuration,
                easing = FastOutSlowInEasing,
            ),
        ) + fadeIn(
            animationSpec = tween(
                delayMillis = exit,
                durationMillis = enter,
                easing = LinearOutSlowInEasing,
            ),
        )
    ) togetherWith (
        slideOutHorizontally(
            targetOffsetX = { (it * -distanceRatio).toInt() },
            animationSpec = tween(
                durationMillis = animationDuration,
                easing = FastOutSlowInEasing,
            ),
        ) + fadeOut(tween(durationMillis = exit, easing = FastOutLinearInEasing))
    )
}

enum class MotionHorizontallyDirection { Forward, Backward }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun horizontalRevealEnter(
    expandFrom: Alignment.Horizontal = Alignment.Start,
): EnterTransition = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
    expandHorizontally(
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        expandFrom = expandFrom,
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun horizontalRevealExit(
    shrinkTowards: Alignment.Horizontal = Alignment.Start,
): ExitTransition = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
    shrinkHorizontally(
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        shrinkTowards = shrinkTowards,
    )
