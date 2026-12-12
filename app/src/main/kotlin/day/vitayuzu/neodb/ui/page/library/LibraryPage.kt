package day.vitayuzu.neodb.ui.page.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import day.vitayuzu.neodb.R
import day.vitayuzu.neodb.ui.component.ConnectedButtonGroup
import day.vitayuzu.neodb.ui.component.EntryMarkCard
import day.vitayuzu.neodb.ui.component.EntryTypeFilterChipsRow
import day.vitayuzu.neodb.ui.component.FloatingDockBottomPadding
import day.vitayuzu.neodb.ui.component.StarIcon
import day.vitayuzu.neodb.ui.component.formatScore
import day.vitayuzu.neodb.ui.model.Mark
import day.vitayuzu.neodb.ui.theme.NeoDBYouTheme
import day.vitayuzu.neodb.ui.theme.kindColorPair
import day.vitayuzu.neodb.ui.theme.statusColor
import day.vitayuzu.neodb.util.AppNavigator
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.LocalNavigator
import day.vitayuzu.neodb.util.ShelfType
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryPage(
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val appNavigator = LocalNavigator.current
    val pullToRefreshState = rememberPullToRefreshState()
    val lazyListState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 8
        }
    }
    val stickyContainerColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "library_sticky_bg",
    )

    Scaffold(
        modifier = modifier,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            PullToRefreshBox(
                state = pullToRefreshState,
                isRefreshing = uiState.isLoading,
                onRefresh = viewModel::refresh,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        modifier = Modifier.align(Alignment.TopCenter),
                        state = pullToRefreshState,
                        isRefreshing = uiState.isLoading,
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding()),
            ) {
                LibraryContent(
                    uiState = uiState,
                    lazyListState = lazyListState,
                    stickyContainerColor = stickyContainerColor,
                    isScrolled = isScrolled,
                    bottomPadding = FloatingDockBottomPadding + padding.calculateBottomPadding(),
                    onShelfTypeChange = viewModel::switchShelfType,
                    onEntryTypeToggle = viewModel::toggleSelectedEntryType,
                    onClearFilter = viewModel::resetEntryType,
                    onToggleHeatMapExpand = viewModel::toggleHeatMapExpanded,
                    onHeatMapDateSelect = viewModel::selectHeatMapDate,
                    onHeatMapLegendToggle = viewModel::toggleHeatMapLegendType,
                    onSortOrderChange = viewModel::setSortOrder,
                    onToggleViewMode = viewModel::toggleViewMode,
                    onMarkClick = { mark ->
                        appNavigator goto AppNavigator.Detail(
                            mark.entry.category,
                            mark.entry.uuid,
                        )
                    },
                    onExploreClick = { appNavigator goto AppNavigator.Search },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(stickyContainerColor),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryContent(
    uiState: LibraryUiState,
    modifier: Modifier = Modifier,
    lazyListState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    stickyContainerColor: Color = MaterialTheme.colorScheme.surface,
    isScrolled: Boolean = false,
    bottomPadding: Dp = FloatingDockBottomPadding,
    onShelfTypeChange: (ShelfType) -> Unit = {},
    onEntryTypeToggle: (EntryType) -> Unit = {},
    onClearFilter: () -> Unit = {},
    onToggleHeatMapExpand: () -> Unit = {},
    onHeatMapDateSelect: (LocalDate?) -> Unit = {},
    onHeatMapLegendToggle: (EntryType) -> Unit = {},
    onSortOrderChange: (LibrarySortOrder) -> Unit = {},
    onToggleViewMode: () -> Unit = {},
    onMarkClick: (Mark) -> Unit = {},
    onExploreClick: () -> Unit = {},
) {
    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        stickyHeader(contentType = "sticky") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(stickyContainerColor),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ConnectedButtonGroup(
                    options = ShelfType.entries,
                    selected = uiState.selectedShelfType,
                    onSelectedChange = onShelfTypeChange,
                    accent = { MaterialTheme.colorScheme.statusColor(it) },
                    checkedWeight = 1.25f,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                ) { shelf ->
                    val count = uiState.shelfCounts[shelf]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(shelf.toR()),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (count != null) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
                EntryTypeFilterChipsRow(
                    selectedEntryTypes = uiState.selectedEntryTypes,
                    onClick = onEntryTypeToggle,
                    onClearFilter = onClearFilter,
                )
                if (isScrolled) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }

        item(contentType = "heatmap") {
            HeatMapCard(
                weeks = uiState.heatMap.toImmutableList(),
                isLoading = uiState.isLoading,
                isExpanded = uiState.isHeatMapExpanded,
                totalYearActivityCount = uiState.totalYearActivityCount,
                selectedDate = uiState.selectedHeatmapDate,
                selectedDateMarks = uiState.selectedDateMarks.toImmutableList(),
                highlightedType = uiState.highlightedHeatMapType,
                onToggleExpand = onToggleHeatMapExpand,
                onDateSelect = onHeatMapDateSelect,
                onLegendToggle = onHeatMapLegendToggle,
                onMarkClick = onMarkClick,
            )
        }

        item(contentType = "controls") {
            LibraryControlBar(
                itemCount = uiState.displayedMarks.size,
                sortOrder = uiState.sortOrder,
                viewMode = uiState.viewMode,
                onSortOrderChange = onSortOrderChange,
                onToggleViewMode = onToggleViewMode,
            )
        }

        if (!uiState.isLoading && uiState.displayedMarks.isEmpty()) {
            item(contentType = "empty") {
                LibraryEmptyStateCard(
                    hasFilter = uiState.selectedEntryTypes.isNotEmpty(),
                    onClearFilter = onClearFilter,
                    onExploreClick = onExploreClick,
                )
            }
        } else if (uiState.viewMode == LibraryViewMode.List) {
            items(
                contentType = { "marks" },
                items = uiState.displayedMarks,
                key = { it.entry.uuid },
            ) { mark ->
                EntryMarkCard(
                    entry = mark.entry,
                    mark = mark,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .animateItem(),
                )
            }
        } else {
            items(
                contentType = { "grid_marks" },
                items = uiState.displayedMarks.chunked(2),
                key = { row -> row.joinToString("_") { it.entry.uuid } },
            ) { rowMarks ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowMarks.forEach { mark ->
                        LibraryPosterGridCard(
                            mark = mark,
                            onClick = { onMarkClick(mark) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowMarks.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryControlBar(
    itemCount: Int,
    sortOrder: LibrarySortOrder,
    viewMode: LibraryViewMode,
    onSortOrderChange: (LibrarySortOrder) -> Unit,
    onToggleViewMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library_items_count, itemCount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                FilterChip(
                    selected = false,
                    onClick = { sortMenuExpanded = true },
                    label = { Text(stringResource(sortOrder.toR())) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = stringResource(R.string.library_sort_cd),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                ) {
                    LibrarySortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(stringResource(order.toR())) },
                            onClick = {
                                sortMenuExpanded = false
                                onSortOrderChange(order)
                            },
                            trailingIcon = if (order == sortOrder) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
            FilledTonalIconButton(
                onClick = onToggleViewMode,
                modifier = Modifier.size(48.dp),
            ) {
                when (viewMode) {
                    LibraryViewMode.List -> Icon(
                        painter = painterResource(R.drawable.ic_grid_view),
                        contentDescription = stringResource(R.string.library_view_grid_cd),
                    )

                    LibraryViewMode.Grid -> Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = stringResource(R.string.library_view_list_cd),
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryPosterGridCard(
    mark: Mark,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coverShape = MaterialTheme.shapes.medium
    val kindPair = MaterialTheme.colorScheme.kindColorPair(mark.entry.category)

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(coverShape)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = coverShape,
                    ),
            ) {
                AsyncImage(
                    model = mark.entry.coverUrl,
                    contentDescription = mark.entry.title,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    placeholder = painterResource(R.drawable.image_placeholder),
                    fallback = painterResource(R.drawable.image_placeholder),
                    error = painterResource(R.drawable.image_placeholder),
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = CircleShape,
                    color = kindPair.container,
                    contentColor = kindPair.onContainer,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = stringResource(mark.entry.category.toR()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                if (mark.rating != null && mark.rating > 0) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.68f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            StarIcon(size = 12)
                            Text(
                                text = formatScore(mark.rating),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = mark.entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mark.date.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LibraryEmptyStateCard(
    hasFilter: Boolean,
    onClearFilter: () -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                text = stringResource(
                    if (hasFilter) {
                        R.string.library_empty_filtered_title
                    } else {
                        R.string.library_empty_shelf_title
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(
                    if (hasFilter) {
                        R.string.library_empty_filtered_desc
                    } else {
                        R.string.library_empty_shelf_desc
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.size(4.dp))
            FilledTonalButton(
                onClick = if (hasFilter) onClearFilter else onExploreClick,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(
                        if (hasFilter) {
                            R.string.common_clear_filters
                        } else {
                            R.string.library_empty_explore_cta
                        },
                    ),
                )
            }
        }
    }
}

private fun LibrarySortOrder.toR(): Int = when (this) {
    LibrarySortOrder.Recent -> R.string.library_sort_recent
    LibrarySortOrder.Rating -> R.string.library_sort_rating
    LibrarySortOrder.Title -> R.string.library_sort_title
}

@Preview
@Composable
private fun PreviewLibraryContent() {
    val sampleMarks = listOf(Mark.TEST)
    val sampleHeatMap = listOf(
        HeatMapWeekUiState(
            index = 0,
            monthLabel = 11,
            blocks = listOf(
                HeatMapDayData(
                    weekIndex = 0,
                    dayIndex = 0,
                    type = HeatMapBlockType.Single(EntryType.book),
                ),
                HeatMapDayData(
                    weekIndex = 0,
                    dayIndex = 2,
                    type = HeatMapBlockType.Double(EntryType.movie, EntryType.tv),
                ),
            ),
        ),
        HeatMapWeekUiState(index = 1, blocks = emptyList()),
    )
    NeoDBYouTheme {
        Surface {
            LibraryContent(
                uiState = LibraryUiState(
                    displayedMarks = sampleMarks,
                    selectedEntryTypes = persistentSetOf(),
                    selectedShelfType = ShelfType.complete,
                    shelfCounts = mapOf(
                        ShelfType.wishlist to 12,
                        ShelfType.progress to 4,
                        ShelfType.complete to 38,
                        ShelfType.dropped to 2,
                    ),
                    heatMap = sampleHeatMap,
                ),
            )
        }
    }
}
