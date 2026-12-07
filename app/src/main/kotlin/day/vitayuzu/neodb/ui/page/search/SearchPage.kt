package day.vitayuzu.neodb.ui.page.search

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import day.vitayuzu.neodb.R
import day.vitayuzu.neodb.ui.component.EntryMarkCard
import day.vitayuzu.neodb.ui.component.EntryTypeFilterChipsRow
import day.vitayuzu.neodb.ui.component.ShelfTypeLabel
import day.vitayuzu.neodb.ui.component.StatusBarProtection
import day.vitayuzu.neodb.ui.model.Entry
import day.vitayuzu.neodb.ui.model.QuickMarkFeedbackEffect
import day.vitayuzu.neodb.ui.theme.NeoDBYouTheme
import day.vitayuzu.neodb.util.BASE_URL
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.LocalNavigator
import day.vitayuzu.neodb.util.ShelfType
import day.vitayuzu.neodb.util.sharedBoundsTransition
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchPage(modifier: Modifier = Modifier, viewModel: SearchViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val textFieldState = rememberTextFieldState()
    val appNavigator = LocalNavigator.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboardEmptyMessage = stringResource(R.string.search_clipboard_empty)

    LaunchedEffect(textFieldState, viewModel) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { viewModel.onQueryChanged(it) }
    }

    QuickMarkFeedbackEffect(
        feedback = viewModel.feedback,
        snackbarHostState = snackbarHostState,
        onUndo = viewModel::undoQuickWishlist,
    )

    val handleQuickWishlist: (Entry) -> Unit = { entry ->
        if (!appNavigator.checkLogin()) {
            appNavigator.gotoLogin()
        } else {
            viewModel.quickWishlist(entry)
        }
    }

    val handlePasteLink: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pasted = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (pasted.isNotEmpty()) {
            textFieldState.setTextAndPlaceCursorAtEnd(pasted)
            viewModel.submitQuery(pasted)
        } else {
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = clipboardEmptyMessage,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().sharedBoundsTransition(
            key = SearchPageKey,
            enter = scaleIn(),
            exit = scaleOut() + fadeOut(),
        ),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            SearchPageContent(
                windowInsetsPadding = padding,
                textFieldState = textFieldState,
                instanceName = viewModel.instanceName,
                result = uiState.results,
                isSearching = uiState.isSearching,
                hasSearched = uiState.hasSearched,
                userMarksByUuid = uiState.userMarksByUuid,
                onSubmit = viewModel::submitQuery,
                onClear = { viewModel.onQueryChanged("") },
                onPasteLink = handlePasteLink,
                onQuickWishlist = handleQuickWishlist,
            )
            if (uiState.isSearching && uiState.results.isEmpty()) {
                LoadingIndicator(
                    Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

data object SearchPageKey

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchPageContent(
    modifier: Modifier = Modifier,
    windowInsetsPadding: PaddingValues = PaddingValues(),
    textFieldState: TextFieldState = rememberTextFieldState(),
    instanceName: String = BASE_URL,
    result: List<Entry> = emptyList(),
    isSearching: Boolean = false,
    hasSearched: Boolean = false,
    userMarksByUuid: Map<String, ShelfType> = emptyMap(),
    onSubmit: (String) -> Unit = {},
    onClear: () -> Unit = {},
    onPasteLink: () -> Unit = {},
    onQuickWishlist: (Entry) -> Unit = {},
) {
    val selectedEntryTypes = rememberSaveable { mutableStateSetOf<EntryType>() }
    val lazyListState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (textFieldState.text.isEmpty()) {
            focusRequester.requestFocus()
        }
    }

    val filteredResults = remember(result, selectedEntryTypes.toList()) {
        result.filter { selectedEntryTypes.isEmpty() || it.category in selectedEntryTypes }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = lazyListState,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(
            top = windowInsetsPadding.calculateTopPadding() + 8.dp,
            bottom = windowInsetsPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "search_bar") {
            SearchBarInputField(
                state = textFieldState,
                instanceName = instanceName,
                focusRequester = focusRequester,
                onSubmit = onSubmit,
                onClear = onClear,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )
        }

        if (result.isNotEmpty() || selectedEntryTypes.isNotEmpty()) {
            item(key = "filter_chips") {
                EntryTypeFilterChipsRow(
                    selectedEntryTypes = selectedEntryTypes.toImmutableSet(),
                    onClick = {
                        if (it in selectedEntryTypes) {
                            selectedEntryTypes.remove(it)
                        } else {
                            selectedEntryTypes.add(it)
                        }
                    },
                    onClearFilter = { selectedEntryTypes.clear() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (textFieldState.text.isBlank() && result.isEmpty() && !isSearching) {
            item(key = "link_import_card") {
                LinkImportDiscoveryCard(
                    onPasteLink = onPasteLink,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        } else if (hasSearched && !isSearching && result.isEmpty()) {
            item(key = "no_results_empty") {
                SearchEmptyStateCard(
                    title = stringResource(R.string.search_empty_title),
                    description = stringResource(R.string.search_empty_desc),
                    actionLabel = stringResource(R.string.search_reset),
                    onAction = {
                        textFieldState.clearText()
                        selectedEntryTypes.clear()
                        onClear()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else if (result.isNotEmpty() && filteredResults.isEmpty()) {
            item(key = "filtered_empty") {
                SearchEmptyStateCard(
                    title = stringResource(R.string.search_filtered_empty),
                    description = stringResource(R.string.library_empty_filtered_desc),
                    actionLabel = stringResource(R.string.common_clear_filters),
                    onAction = { selectedEntryTypes.clear() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        items(
            items = filteredResults,
            key = { it.uuid },
        ) { entry ->
            val shelfType = userMarksByUuid[entry.uuid]
            EntryMarkCard(
                entry = entry,
                mark = null,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .animateItem(),
                trailingAction = {
                    if (shelfType != null) {
                        ShelfTypeLabel(shelfType = shelfType, compact = true)
                    } else {
                        IconButton(
                            onClick = { onQuickWishlist(entry) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bookmark_add),
                                contentDescription = stringResource(R.string.quick_wishlist_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )
        }

        if (isSearching && result.isNotEmpty()) {
            item(key = "loading_more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(modifier = Modifier.size(28.dp))
                }
            }
        }
    }

    StatusBarProtection(lazyListState)
}

@Composable
private fun SearchBarInputField(
    modifier: Modifier = Modifier,
    state: TextFieldState = rememberTextFieldState(),
    instanceName: String = BASE_URL,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onSubmit: (String) -> Unit = {},
    onClear: () -> Unit = {},
) {
    val appNavigator = LocalNavigator.current
    val imeController = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current

    Surface(
        modifier = modifier.heightIn(min = 56.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    imeController?.hide()
                    appNavigator.back()
                },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            }
            BasicTextField(
                state = state,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .padding(vertical = 12.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = {
                    imeController?.hide()
                    focus.clearFocus()
                    onSubmit(state.text.toString())
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorator = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.textfield_search, instanceName),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (state.text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        state.clearText()
                        onClear()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.cd_clear),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkImportDiscoveryCard(
    onPasteLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val supportedPlatforms = remember {
        listOf("Douban", "IMDb", "Steam", "Bangumi", "Goodreads", "Spotify")
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.internet_outline),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.search_link_import_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = stringResource(R.string.search_link_import_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                supportedPlatforms.forEach { platform ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = platform,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            FilledTonalButton(
                onClick = onPasteLink,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(text = stringResource(R.string.search_paste_link))
            }
        }
    }
}

@Composable
private fun SearchEmptyStateCard(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.size(4.dp))
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

@Preview
@Composable
private fun PreviewSearchPage() {
    val result = buildList {
        repeat(4) { index ->
            add(Entry.TEST.copy(uuid = index.toString()))
        }
    }
    NeoDBYouTheme {
        Surface(Modifier.fillMaxSize()) { SearchPageContent(result = result) }
    }
}
