package day.vitayuzu.neodb.ui.page.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.valentinilk.shimmer.shimmer
import day.vitayuzu.neodb.R
import day.vitayuzu.neodb.ui.component.EntryTypeText
import day.vitayuzu.neodb.ui.component.FloatingDockBottomPadding
import day.vitayuzu.neodb.ui.component.ShelfTypeLabel
import day.vitayuzu.neodb.ui.component.StarIcon
import day.vitayuzu.neodb.ui.component.StatusBarProtection
import day.vitayuzu.neodb.ui.component.formatScore
import day.vitayuzu.neodb.ui.model.Entry
import day.vitayuzu.neodb.ui.model.QuickMarkFeedbackEffect
import day.vitayuzu.neodb.ui.theme.NeoDBYouTheme
import day.vitayuzu.neodb.ui.theme.kindColorPair
import day.vitayuzu.neodb.ui.theme.kindColors
import day.vitayuzu.neodb.ui.theme.statusColorPair
import day.vitayuzu.neodb.util.AppNavigator
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.LocalNavigator
import day.vitayuzu.neodb.util.ShelfType
import day.vitayuzu.neodb.util.sharedBoundsTransition

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val appNavigator = LocalNavigator.current
    val snackbarHostState = remember { SnackbarHostState() }
    val lazyListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()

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

    val heroEntries = remember(uiState.data) {
        buildHeroEntries(uiState.data)
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                // Scaffold already lifts the snackbar above the navigation bar inset.
                modifier = Modifier.padding(bottom = FloatingDockBottomPadding),
            )
        },
    ) { padding ->
        PullToRefreshBox(
            state = pullToRefreshState,
            isRefreshing = uiState.isLoading,
            onRefresh = { viewModel.updateTrending() },
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = padding.calculateTopPadding()),
                    state = pullToRefreshState,
                    isRefreshing = uiState.isLoading,
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = FloatingDockBottomPadding + padding.calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "header") {
                    HomeBrandHeader(modifier = Modifier.padding(horizontal = 16.dp))
                }

                if (uiState.data.isNotEmpty()) {
                    item(key = "filter_pills") {
                        HomeCategoryFilterRow(
                            types = uiState.data.keys.toList(),
                            selectedFilter = uiState.selectedFilter,
                            onSelect = viewModel::selectFilter,
                        )
                    }
                }

                if (uiState.isLoading && uiState.data.isEmpty()) {
                    item(key = "skeleton") {
                        HomeLoadingSkeleton()
                    }
                } else if (uiState.selectedFilter == null) {
                    if (heroEntries.isNotEmpty()) {
                        item(key = "hero_carousel") {
                            key(heroEntries.size) {
                                HeroTrendingCarousel(
                                    entries = heroEntries,
                                    userMarksByUuid = uiState.userMarksByUuid,
                                    onQuickWishlist = handleQuickWishlist,
                                )
                            }
                        }
                    }

                    uiState.data.forEach { [type, entries] ->
                        if (entries.isNotEmpty()) {
                            item(key = "section_${type.name}") {
                                TrendingSection(
                                    entries = entries,
                                    type = type,
                                    userMarksByUuid = uiState.userMarksByUuid,
                                    onSeeAll = { viewModel.selectFilter(type) },
                                    onQuickWishlist = handleQuickWishlist,
                                )
                            }
                        }
                    }
                } else {
                    val activeType = uiState.selectedFilter!!
                    val filteredEntries = uiState.data[activeType].orEmpty()
                    items(
                        items = filteredEntries.chunked(2),
                        key = { row -> row.joinToString("_") { it.uuid } },
                    ) { rowEntries ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .animateItem(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowEntries.forEach { entry ->
                                HomeGridEntryCard(
                                    entry = entry,
                                    type = activeType,
                                    shelfType = uiState.userMarksByUuid[entry.uuid],
                                    onQuickWishlist = { handleQuickWishlist(entry) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowEntries.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    StatusBarProtection(lazyListState)
}

private fun buildHeroEntries(data: Map<EntryType, List<Entry>>): List<Entry> {
    if (data.isEmpty()) return emptyList()
    val queues = data.values.map { list ->
        list.filter { !it.coverUrl.isNullOrBlank() }.ifEmpty { list }
    }
    val seen = mutableSetOf<String>()
    val result = mutableListOf<Entry>()
    var index = 0
    while (result.size < 8) {
        var addedInPass = false
        for (list in queues) {
            val item = list.getOrNull(index)
            if (item != null && seen.add(item.uuid)) {
                result += item
                addedInPass = true
                if (result.size >= 8) break
            }
        }
        if (!addedInPass) break
        index++
    }
    return result
}

@Composable
private fun HomeBrandHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(40.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            )
        }
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.home_subtitle_trending),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeCategoryFilterRow(
    types: List<EntryType>,
    selectedFilter: EntryType?,
    onSelect: (EntryType?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            val selected = selectedFilter == null
            FilterChip(
                selected = selected,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.home_filter_all)) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        }
        items(types, key = { it.name }) { type ->
            val selected = selectedFilter == type
            val pair = MaterialTheme.colorScheme.kindColorPair(type)
            FilterChip(
                selected = selected,
                onClick = { onSelect(type) },
                label = { Text(stringResource(type.toR())) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = pair.container,
                    selectedLabelColor = pair.onContainer,
                    selectedLeadingIconColor = pair.onContainer,
                ),
                leadingIcon = {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.kindColors(type)),
                        )
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeroTrendingCarousel(
    entries: List<Entry>,
    userMarksByUuid: Map<String, ShelfType>,
    onQuickWishlist: (Entry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appNavigator = LocalNavigator.current
    val carouselState = rememberCarouselState { entries.size }
    val shape = MaterialTheme.shapes.extraLarge
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = 264.dp,
        itemSpacing = 10.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(228.dp),
    ) { index ->
        val entry = entries[index]
        val kindColors = MaterialTheme.colorScheme.kindColorPair(entry.category)
        val shelfType = userMarksByUuid[entry.uuid]

        Box(
            modifier = Modifier
                .fillMaxSize()
                .maskClip(shape)
                .maskBorder(BorderStroke(1.dp, borderColor), shape)
                .clickable { appNavigator goto AppNavigator.Detail(entry.category, entry.uuid) },
        ) {
            AsyncImage(
                model = entry.coverUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                placeholder = painterResource(R.drawable.image_placeholder),
                fallback = painterResource(R.drawable.image_placeholder),
                error = painterResource(R.drawable.image_placeholder),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.25f),
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = kindColors.container,
                    contentColor = kindColors.onContainer,
                ) {
                    Text(
                        text = stringResource(entry.category.toR()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (shelfType != null) {
                    ShelfTypeLabel(shelfType = shelfType, compact = true)
                } else {
                    IconButton(
                        onClick = { onQuickWishlist(entry) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            contentColor = Color.White,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bookmark_add),
                                    contentDescription = stringResource(R.string.quick_wishlist_cd),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.rating != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StarIcon(size = 14)
                        Text(
                            text = formatScore(entry.rating),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingSection(
    entries: List<Entry>,
    type: EntryType,
    userMarksByUuid: Map<String, ShelfType>,
    onSeeAll: () -> Unit,
    onQuickWishlist: (Entry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appNavigator = LocalNavigator.current
    val cardWidth = (type.coverDimension.first * 1.16f).dp
    val coverHeight = (type.coverDimension.second * 1.12f).dp
    val coverShape = MaterialTheme.shapes.medium

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProvideTextStyle(MaterialTheme.typography.titleLarge) {
                EntryTypeText(type)
            }
            TextButton(onClick = onSeeAll) {
                Text(text = stringResource(R.string.home_see_all))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = entries, key = { it.uuid }) { item ->
                val shelfType = userMarksByUuid[item.uuid]
                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .sharedBoundsTransition(SharedTrendingItemKey(item.uuid)),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(coverHeight)
                            .clip(coverShape)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                shape = coverShape,
                            ).clickable {
                                appNavigator goto AppNavigator.Detail(type, item.uuid)
                            },
                    ) {
                        AsyncImage(
                            model = item.coverUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            placeholder = painterResource(R.drawable.image_placeholder),
                            fallback = painterResource(R.drawable.image_placeholder),
                            error = painterResource(R.drawable.image_placeholder),
                            modifier = Modifier.fillMaxSize(),
                        )
                        QuickWishlistCornerOverlay(
                            rating = item.rating,
                            shelfType = shelfType,
                            onQuickWishlist = { onQuickWishlist(item) },
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeGridEntryCard(
    entry: Entry,
    type: EntryType,
    shelfType: ShelfType?,
    onQuickWishlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appNavigator = LocalNavigator.current
    val aspectRatio = type.coverDimension.first.toFloat() / type.coverDimension.second.toFloat()
    val coverShape = MaterialTheme.shapes.medium

    Card(
        modifier = modifier.sharedBoundsTransition(SharedTrendingItemKey(entry.uuid)),
        shape = MaterialTheme.shapes.large,
        onClick = { appNavigator goto AppNavigator.Detail(type, entry.uuid) },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .clip(coverShape)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = coverShape,
                    ),
            ) {
                AsyncImage(
                    model = entry.coverUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    placeholder = painterResource(R.drawable.image_placeholder),
                    fallback = painterResource(R.drawable.image_placeholder),
                    error = painterResource(R.drawable.image_placeholder),
                    modifier = Modifier.fillMaxSize(),
                )
                QuickWishlistCornerOverlay(
                    rating = entry.rating,
                    shelfType = shelfType,
                    onQuickWishlist = onQuickWishlist,
                )
            }
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.des.isNotBlank()) {
                    Text(
                        text = entry.des,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.QuickWishlistCornerOverlay(
    rating: Float?,
    shelfType: ShelfType?,
    onQuickWishlist: () -> Unit,
) {
    if (rating != null) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.68f),
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                StarIcon(size = 12)
                Text(
                    text = formatScore(rating),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (shelfType != null) {
        val statusPair = MaterialTheme.colorScheme.statusColorPair(shelfType)
        Surface(
            shape = CircleShape,
            color = statusPair.container,
            contentColor = statusPair.onContainer,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_bookmark_added),
                    contentDescription = stringResource(shelfType.toR()),
                    tint = statusPair.dot,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    } else {
        IconButton(
            onClick = onQuickWishlist,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.52f),
                contentColor = Color.White,
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bookmark_add),
                        contentDescription = stringResource(R.string.quick_wishlist_cd),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .shimmer()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        )
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(24.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .height(166.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .shimmer()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                }
            }
        }
    }
}

data class SharedTrendingItemKey(val uuid: String)

@Preview
@Composable
private fun PreviewTrendingSection() {
    val data = buildList {
        repeat(6) { index ->
            add(Entry.TEST.copy(uuid = index.toString()))
        }
    }
    NeoDBYouTheme {
        Surface {
            TrendingSection(
                entries = data,
                type = EntryType.movie,
                userMarksByUuid = mapOf("0" to ShelfType.wishlist),
                onSeeAll = {},
                onQuickWishlist = {},
            )
        }
    }
}

/**
 * Dimensions of cover for different types of entries.
 * @return Pair of (width, height)
 */
val EntryType.coverDimension: Pair<Int, Int>
    get() = when (this) {
        // Octavo size(229 x 152), commonly used for hardbacks.
        // See: https://en.wikipedia.org/wiki/Book_size#United_States
        EntryType.book -> (100 to 151)
        // Copy from one of switch game cover on NeoDB(268 x 434), sorry...
        EntryType.game -> (100 to 162)
        // One Sheet size in US.
        // See: https://en.wikipedia.org/wiki/Film_poster#United_States
        EntryType.movie -> (100 to 148)
        // Album size
        // See: https://en.wikipedia.org/wiki/Album_cover#Album_covers_in_the_age_of_downloads_and_streaming
        EntryType.music -> (100 to 100)
        // From the TVDB
        EntryType.tv -> (100 to 147)
        else -> (100 to 100)
    }
