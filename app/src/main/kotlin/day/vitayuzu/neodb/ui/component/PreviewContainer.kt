package day.vitayuzu.neodb.ui.component

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.ColorImage
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import day.vitayuzu.neodb.ui.theme.NeoDBYouTheme
import day.vitayuzu.neodb.util.AppNavigator
import day.vitayuzu.neodb.util.LocalNavigator

@OptIn(ExperimentalCoilApi::class)
private val DefaultPreviewImageHandler = AsyncImagePreviewHandler {
    ColorImage(Color.LightGray.toArgb())
}

/**
 * Standard wrapper for Compose Previews providing theme, navigator, and offline image placeholders.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun PreviewContainer(
    modifier: Modifier = Modifier,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val appNavigator = remember { AppNavigator() }
    NeoDBYouTheme(dynamicColor = dynamicColor) {
        CompositionLocalProvider(
            LocalNavigator provides appNavigator,
            LocalAsyncImagePreviewHandler provides DefaultPreviewImageHandler,
        ) {
            Surface(modifier = modifier, content = content)
        }
    }
}
