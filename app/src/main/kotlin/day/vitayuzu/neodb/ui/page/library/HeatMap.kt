package day.vitayuzu.neodb.ui.page.library

import android.icu.text.DateFormatSymbols
import android.icu.util.ULocale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.valentinilk.shimmer.shimmer
import day.vitayuzu.neodb.R
import day.vitayuzu.neodb.ui.component.ShelfTypeLabel
import day.vitayuzu.neodb.ui.model.Mark
import day.vitayuzu.neodb.ui.theme.NeoDBYouTheme
import day.vitayuzu.neodb.ui.theme.kindColorPair
import day.vitayuzu.neodb.ui.theme.kindColors
import day.vitayuzu.neodb.util.EntryType
import day.vitayuzu.neodb.util.rememberAppLocale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

private const val DAYS_PER_WEEK = 7
private const val BLOCK_SIZE = 15
private const val BLOCK_SPACING = 2
private const val WEEK_HEIGHT = DAYS_PER_WEEK * BLOCK_SIZE + (DAYS_PER_WEEK - 1) * BLOCK_SPACING
private val tripleBlockWidth = (BLOCK_SIZE / 3f).dp
private val quadBlockSize = (BLOCK_SIZE / 2f).dp

private const val SHIMMER_WEEKS = 24

@OptIn(ExperimentalTime::class)
@Composable
fun HeatMapCard(
    weeks: ImmutableList<HeatMapWeekUiState>,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = true,
    totalYearActivityCount: Int = 0,
    selectedDate: LocalDate? = null,
    selectedDateMarks: ImmutableList<Mark> = persistentListOf(),
    highlightedType: EntryType? = null,
    onToggleExpand: () -> Unit = {},
    onDateSelect: (LocalDate?) -> Unit = {},
    onLegendToggle: (EntryType) -> Unit = {},
    onMarkClick: (Mark) -> Unit = {},
) {
    val currentYear = Clock.System.todayIn(TimeZone.currentSystemDefault()).year
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "heatmap_chevron_rotation",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.library_activity_title, currentYear),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (totalYearActivityCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = totalYearActivityCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.library_heatmap_toggle_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isLoading && weeks.isEmpty()) {
                        ShimmerHeatMapGrid()
                    } else {
                        HeatMapGrid(
                            weeks = weeks,
                            selectedDate = selectedDate,
                            highlightedType = highlightedType,
                            onDateSelect = onDateSelect,
                        )
                    }

                    AnimatedVisibility(visible = selectedDate != null) {
                        if (selectedDate != null) {
                            DayInspectorStrip(
                                date = selectedDate,
                                marks = selectedDateMarks,
                                onDismiss = { onDateSelect(null) },
                                onMarkClick = onMarkClick,
                            )
                        }
                    }

                    HeatMapLegend(
                        highlightedType = highlightedType,
                        onLegendToggle = onLegendToggle,
                    )

                    if (selectedDate == null && highlightedType == null && !isLoading) {
                        Text(
                            text = stringResource(R.string.library_heatmap_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShimmerHeatMapGrid(modifier: Modifier = Modifier) {
    val skeletonColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
    val shimmerBlockModifier = Modifier
        .size(BLOCK_SIZE.dp)
        .clip(MaterialTheme.shapes.extraSmall)
        .background(skeletonColor)

    Row(
        horizontalArrangement = Arrangement.spacedBy(BLOCK_SPACING.dp, Alignment.End),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = (WEEK_HEIGHT + 20).dp)
            .clipToBounds()
            .shimmer(),
    ) {
        repeat(SHIMMER_WEEKS) { weekIdx ->
            Column(verticalArrangement = Arrangement.spacedBy(BLOCK_SPACING.dp)) {
                Box(
                    modifier = Modifier
                        .height(16.dp)
                        .width(BLOCK_SIZE.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (weekIdx % 4 == 0) {
                        Box(
                            modifier = Modifier
                                .wrapContentWidth(Alignment.Start, unbounded = true)
                                .size(width = 24.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(skeletonColor),
                        )
                    }
                }
                repeat(DAYS_PER_WEEK) {
                    Box(shimmerBlockModifier)
                }
            }
        }
    }
}

@Composable
private fun HeatMapGrid(
    weeks: ImmutableList<HeatMapWeekUiState>,
    selectedDate: LocalDate?,
    highlightedType: EntryType?,
    onDateSelect: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = rememberAppLocale()
    val shortMonths = remember(locale) {
        DateFormatSymbols(ULocale.forLocale(locale)).getMonths(
            DateFormatSymbols.STANDALONE,
            DateFormatSymbols.ABBREVIATED,
        )
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(BLOCK_SPACING.dp, Alignment.End),
        reverseLayout = true,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = (WEEK_HEIGHT + 20).dp),
    ) {
        itemsIndexed(items = weeks, key = { _, week -> week.index }) { index, week ->
            val monthText = week.monthLabel?.let { month ->
                shortMonths.getOrNull(month - 1).orEmpty()
            }.orEmpty()
            HeatMapWeekColumn(
                monthLabel = monthText,
                isLatestWeek = index == 0,
                blocks = week.blocks,
                selectedDate = selectedDate,
                highlightedType = highlightedType,
                onDateSelect = onDateSelect,
            )
        }
    }
}

@Composable
private fun DayInspectorStrip(
    date: LocalDate,
    marks: ImmutableList<Mark>,
    onDismiss: () -> Unit,
    onMarkClick: (Mark) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.library_heatmap_day_summary,
                        date.toString(),
                        marks.size,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.cd_clear),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            marks.forEach { mark ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onMarkClick(mark) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = mark.entry.coverUrl,
                        contentDescription = mark.entry.title,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        placeholder = painterResource(R.drawable.image_placeholder),
                        fallback = painterResource(R.drawable.image_placeholder),
                        error = painterResource(R.drawable.image_placeholder),
                        modifier = Modifier
                            .size(width = 34.dp, height = 46.dp)
                            .clip(MaterialTheme.shapes.small)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.small,
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.kindColors(mark.entry.category)),
                    )
                    Text(
                        text = mark.entry.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    ShelfTypeLabel(shelfType = mark.shelfType, compact = true)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeatMapLegend(
    highlightedType: EntryType?,
    onLegendToggle: (EntryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EntryType.entries.forEach { type ->
            val isHighlighted = highlightedType == type
            val dimmed = highlightedType != null && !isHighlighted
            val pair = MaterialTheme.colorScheme.kindColorPair(type)
            Surface(
                onClick = { onLegendToggle(type) },
                shape = CircleShape,
                color = if (isHighlighted) {
                    pair.container
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (isHighlighted) {
                    pair.onContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.alpha(if (dimmed) 0.45f else 1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.kindColors(type)),
                    )
                    Text(
                        text = stringResource(type.toR()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatMapWeekColumn(
    monthLabel: String,
    isLatestWeek: Boolean,
    blocks: List<HeatMapDayData>,
    selectedDate: LocalDate?,
    highlightedType: EntryType?,
    onDateSelect: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val blockShape = MaterialTheme.shapes.extraSmall
    val blocksByDay = remember(blocks) {
        blocks.associateBy { it.dayIndex }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(BLOCK_SPACING.dp, Alignment.Top),
        horizontalAlignment = Alignment.Start,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .height(16.dp)
                .width(BLOCK_SIZE.dp),
            contentAlignment = if (isLatestWeek) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            if (monthLabel.isNotEmpty()) {
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.wrapContentWidth(
                        align = if (isLatestWeek) Alignment.End else Alignment.Start,
                        unbounded = true,
                    ),
                )
            }
        }
        repeat(DAYS_PER_WEEK) { dayIndex ->
            val dayData = blocksByDay[dayIndex]
            val dayDate = dayData?.date
            val isSelected = dayDate != null && dayDate == selectedDate
            val matchesHighlight = highlightedType == null ||
                (dayData?.categories?.contains(highlightedType) == true)

            val blockModifier = Modifier
                .size(BLOCK_SIZE.dp)
                .clip(blockShape)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = blockShape,
                        )
                    } else {
                        Modifier
                    },
                ).then(
                    if (dayDate != null) {
                        Modifier.clickable { onDateSelect(dayDate) }
                    } else {
                        Modifier
                    },
                ).alpha(if (matchesHighlight || dayData == null) 1f else 0.18f)

            HeatMapBlock(
                type = dayData?.type,
                modifier = blockModifier,
            )
        }
    }
}

@Composable
private fun HeatMapBlock(type: HeatMapBlockType?, modifier: Modifier = Modifier) {
    when (type) {
        null, HeatMapBlockType.None -> {
            DefaultHeatMapBlock(modifier)
        }

        is HeatMapBlockType.Single -> {
            SingleHeatMapBlock(
                kind = type.kind,
                modifier = modifier,
            )
        }

        is HeatMapBlockType.Double -> {
            DoubleHeatMapBlock(
                topRight = type.kind1,
                bottomLeft = type.kind2,
                modifier = modifier,
            )
        }

        is HeatMapBlockType.Triple -> {
            TripleHeatMapBlock(
                kind1 = type.kind1,
                kind2 = type.kind2,
                kind3 = type.kind3,
                modifier = modifier,
            )
        }

        is HeatMapBlockType.Quadruple -> {
            QuadrupleHeatMapBlock(
                kind1 = type.kind1,
                kind2 = type.kind2,
                kind3 = type.kind3,
                kind4 = type.kind4,
                modifier = modifier,
            )
        }
    }
}

data class HeatMapWeekUiState(
    val index: Int = 0,
    val monthLabel: Int? = null,
    val blocks: List<HeatMapDayData> = emptyList(),
)

/**
 * Data for a day in heat map.
 * @param weekIndex: 0-based week index of this year
 * @param dayIndex: 0-based day index of this week (Monday = 0, Sunday = 6)
 * @param type: One of [HeatMapBlockType]
 * @param categories: Every category marked that day, including ones [type] cannot draw
 */
data class HeatMapDayData(
    val weekIndex: Int = 0,
    val dayIndex: Int = 0,
    val type: HeatMapBlockType = HeatMapBlockType.None,
    val date: LocalDate? = null,
    val count: Int = 0,
    val categories: Set<EntryType> = emptySet(),
) {
    constructor(
        weekIndex: Int,
        marks: List<Mark>, // Assume marks is not empty
    ) : this(
        weekIndex = weekIndex,
        dayIndex = marks.first().date.dayOfWeek.isoDayNumber - 1,
        type = determineBlockType(marks),
        date = marks.first().date,
        count = marks.size,
        categories = marks.map { it.entry.category }.toSet(),
    )
}

sealed interface HeatMapBlockType {
    data object None : HeatMapBlockType

    data class Single(val kind: EntryType) : HeatMapBlockType

    data class Double(
        val kind1: EntryType,
        val kind2: EntryType,
    ) : HeatMapBlockType

    data class Triple(
        val kind1: EntryType,
        val kind2: EntryType,
        val kind3: EntryType,
    ) : HeatMapBlockType

    data class Quadruple(
        val kind1: EntryType,
        val kind2: EntryType,
        val kind3: EntryType,
        val kind4: EntryType,
    ) : HeatMapBlockType
}

private fun determineBlockType(marks: List<Mark>): HeatMapBlockType {
    val distinctCategories = marks.map { it.entry.category }.distinct()
    return when (distinctCategories.size) {
        0 -> HeatMapBlockType.None
        1 -> HeatMapBlockType.Single(distinctCategories[0])
        2 -> HeatMapBlockType.Double(distinctCategories[0], distinctCategories[1])
        3 -> HeatMapBlockType.Triple(
            distinctCategories[0],
            distinctCategories[1],
            distinctCategories[2],
        )

        else -> HeatMapBlockType.Quadruple(
            distinctCategories[0],
            distinctCategories[1],
            distinctCategories[2],
            distinctCategories[3],
        )
    }
}

@Composable
private fun DefaultHeatMapBlock(modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
}

@Composable
private fun SingleHeatMapBlock(kind: EntryType, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.kindColors(kind)))
}

@Composable
private fun DoubleHeatMapBlock(
    topRight: EntryType,
    bottomLeft: EntryType,
    modifier: Modifier = Modifier,
) {
    val bottomLeftColor = MaterialTheme.colorScheme.kindColors(bottomLeft)
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.kindColors(topRight))
            .drawWithCache {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                onDrawBehind {
                    drawPath(path, bottomLeftColor, style = Fill)
                }
            },
    )
}

@Composable
private fun TripleHeatMapBlock(
    kind1: EntryType,
    kind2: EntryType,
    kind3: EntryType,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(tripleBlockWidth, BLOCK_SIZE.dp)
                .background(MaterialTheme.colorScheme.kindColors(kind1)),
        )
        Box(
            modifier = Modifier
                .size(tripleBlockWidth, BLOCK_SIZE.dp)
                .background(MaterialTheme.colorScheme.kindColors(kind2)),
        )
        Box(
            modifier = Modifier
                .size(tripleBlockWidth, BLOCK_SIZE.dp)
                .background(MaterialTheme.colorScheme.kindColors(kind3)),
        )
    }
}

@Composable
private fun QuadrupleHeatMapBlock(
    kind1: EntryType,
    kind2: EntryType,
    kind3: EntryType,
    kind4: EntryType,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row {
            Box(
                modifier = Modifier
                    .size(quadBlockSize)
                    .background(MaterialTheme.colorScheme.kindColors(kind1)),
            )
            Box(
                modifier = Modifier
                    .size(quadBlockSize)
                    .background(MaterialTheme.colorScheme.kindColors(kind2)),
            )
        }
        Row {
            Box(
                modifier = Modifier
                    .size(quadBlockSize)
                    .background(MaterialTheme.colorScheme.kindColors(kind3)),
            )
            Box(
                modifier = Modifier
                    .size(quadBlockSize)
                    .background(MaterialTheme.colorScheme.kindColors(kind4)),
            )
        }
    }
}

@Preview
@Composable
private fun PreviewHeatMapCard() {
    val sampleWeeks = persistentListOf(
        HeatMapWeekUiState(
            index = 1,
            monthLabel = 11,
            blocks = listOf(
                HeatMapDayData(
                    1,
                    0,
                    HeatMapBlockType.Single(EntryType.book),
                    date = LocalDate(2026, 11, 16),
                    count = 1,
                ),
                HeatMapDayData(
                    1,
                    2,
                    HeatMapBlockType.Double(EntryType.movie, EntryType.tv),
                    date = LocalDate(2026, 11, 18),
                    count = 2,
                ),
            ),
        ),
        HeatMapWeekUiState(index = 0, monthLabel = 11, blocks = emptyList()),
    )
    NeoDBYouTheme {
        HeatMapCard(
            weeks = sampleWeeks,
            isLoading = false,
            totalYearActivityCount = 3,
            selectedDate = LocalDate(2026, 11, 16),
            selectedDateMarks = listOf(Mark.TEST).toImmutableList(),
        )
    }
}
