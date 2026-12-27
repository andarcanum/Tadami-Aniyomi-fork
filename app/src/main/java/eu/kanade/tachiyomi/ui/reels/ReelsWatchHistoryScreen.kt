package eu.kanade.tachiyomi.ui.reels

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraSurfaceLevel
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraFloatingSurface
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.presentation.theme.resolveAuroraSurfaceColor
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraIconButton
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import eu.kanade.tachiyomi.ui.reels.components.reelsTactileSpringPress
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.reels.anime.model.ReelsFavorite
import tachiyomi.domain.reels.anime.model.ReelsWatchEntry
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import java.text.DateFormat
import java.util.Calendar

/**
 * Reels watch history (B3.1): the "Recent" grid. Tapping an entry reopens the source's feed
 * with a resume-seek to the stored position; every write is incognito-gated in the feed model.
 */
class ReelsWatchHistoryScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReelsWatchHistoryScreenModel() }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val colors = AuroraTheme.colors
        val snackbarHostState = remember { SnackbarHostState() }
        var confirmClear by remember { mutableStateOf(false) }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(MR.strings.reels_history_title),
                    subtitle = if (state.entries.isNotEmpty()) {
                        stringResource(MR.strings.reels_albums_items_count, state.entries.size)
                    } else {
                        null
                    },
                    onNavigateUp = navigator::pop,
                    showGlowDivider = true,
                    actions = {
                        if (state.entries.isNotEmpty()) {
                            ReelsAuroraIconButton(
                                icon = Icons.Outlined.DeleteSweep,
                                contentDescription = stringResource(MR.strings.reels_history_clear),
                                onClick = { confirmClear = true },
                            )
                        }
                    },
                )
            },
            snackbarHost = {
                ReelsVaultAuroraSnackbarHost(hostState = snackbarHostState)
            },
        ) { contentPadding ->
            ReelsHistoryBody(
                state = state,
                contentPadding = contentPadding,
                snackbarHostState = snackbarHostState,
                showInlineControls = false,
                confirmClear = confirmClear,
                onRequestClear = { confirmClear = true },
                onDismissClear = { confirmClear = false },
                onClearHistory = { screenModel.clearHistory() },
                onRemoveEntry = screenModel::remove,
                onOpenEntry = { entry ->
                    openHistoryEntry(navigator::push, entry)
                },
            )
        }
    }
}

/**
 * Embedded Watch History tab for `ReelsVaultScreen`.
 */
@Composable
internal fun Screen.ReelsHistoryVaultTabContent(contentPadding: PaddingValues) {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = rememberScreenModel { ReelsWatchHistoryScreenModel() }
    val state by screenModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        ReelsHistoryBody(
            state = state,
            contentPadding = contentPadding,
            snackbarHostState = snackbarHostState,
            showInlineControls = true,
            confirmClear = confirmClear,
            onRequestClear = { confirmClear = true },
            onDismissClear = { confirmClear = false },
            onClearHistory = { screenModel.clearHistory() },
            onRemoveEntry = screenModel::remove,
            onOpenEntry = { entry ->
                openHistoryEntry(navigator::push, entry)
            },
        )

        ReelsVaultAuroraSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

private fun openHistoryEntry(
    pushScreen: (Screen) -> Unit,
    entry: ReelsWatchEntry,
) {
    // B4 (audit H10): play the tapped clip DIRECTLY — the live feed
    // is shuffled and the clip rarely lands on its first page, so
    // the row seeds the offline-playlist machinery instead (works
    // whether or not the reel is favorited) and keeps the resume seek.
    ReelsPlaybackSeed.pending = ReelsFavorite(
        videoId = entry.videoId,
        sourceId = entry.sourceId,
        title = entry.title.orEmpty(),
        author = entry.author,
        videoUrl = entry.videoUrl,
        videoUrlHd = null,
        posterUrl = entry.posterUrl.orEmpty(),
        posterUrlVertical = entry.posterUrl,
        webUrl = entry.webUrl,
        durationSec = entry.durationSec,
        hasAudio = true,
        addedAt = entry.watchedAt,
    )
    pushScreen(
        ReelsFeedScreen(
            sourceId = entry.sourceId,
            offlinePlaylist = true,
            initialVideoId = entry.videoId,
            resumeVideoId = entry.videoId,
        ),
    )
}

private data class HistoryDayBucket(
    val dayStartMillis: Long,
    val entries: List<ReelsWatchEntry>,
)

@Composable
private fun ReelsHistoryBody(
    state: ReelsWatchHistoryScreenModel.State,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    showInlineControls: Boolean,
    confirmClear: Boolean,
    onRequestClear: () -> Unit,
    onDismissClear: () -> Unit,
    onClearHistory: suspend () -> Unit,
    onRemoveEntry: (ReelsWatchEntry) -> Unit,
    onOpenEntry: (ReelsWatchEntry) -> Unit,
) {
    val colors = AuroraTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDeleteEntry by remember { mutableStateOf<ReelsWatchEntry?>(null) }

    val dayBounds = remember(state.entries) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = cal.timeInMillis
        today to yesterday
    }
    val todayStart = dayBounds.first
    val yesterdayStart = dayBounds.second

    val buckets = remember(state.entries) {
        val grouped = linkedMapOf<Long, MutableList<ReelsWatchEntry>>()
        val cal = Calendar.getInstance()
        state.entries.forEach { entry ->
            cal.timeInMillis = entry.watchedAt.time
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dayStart = cal.timeInMillis
            grouped.getOrPut(dayStart) { mutableListOf() }.add(entry)
        }
        grouped.entries.map { HistoryDayBucket(it.key, it.value) }
    }

    if (confirmClear) {
        AuroraFrostDialog(
            onDismiss = onDismissClear,
            title = stringResource(MR.strings.reels_history_clear),
            innerScroll = false,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = onDismissClear,
                )
                AuroraFrostConfirm(
                    label = stringResource(MR.strings.action_remove),
                    onClick = {
                        onDismissClear()
                        scope.launch {
                            val count = state.entries.size
                            onClearHistory()
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.reels_history_cleared, count),
                            )
                        }
                    },
                )
            },
        ) {
            Text(
                text = stringResource(MR.strings.reels_history_clear_confirm),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }

    // Single-entry removal (audit H10): long-press → confirm, consistent with the
    // destructive-action pattern elsewhere in the app.
    pendingDeleteEntry?.let { entry ->
        AuroraFrostDialog(
            onDismiss = { pendingDeleteEntry = null },
            title = stringResource(MR.strings.reels_history_delete),
            innerScroll = false,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = { pendingDeleteEntry = null },
                )
                AuroraFrostConfirm(
                    label = stringResource(MR.strings.action_remove),
                    onClick = {
                        pendingDeleteEntry = null
                        onRemoveEntry(entry)
                    },
                )
            },
        ) {
            Text(
                text = entry.author?.let { "@$it" }
                    ?: entry.title
                    ?: stringResource(MR.strings.reels_default_video_title),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }

    if (state.entries.isEmpty()) {
        HistoryEmptyState(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            if (showInlineControls) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(MR.strings.reels_albums_items_count, state.entries.size),
                        color = colors.textSecondary,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    ReelsAuroraChip(
                        label = stringResource(MR.strings.reels_history_clear),
                        icon = Icons.Outlined.DeleteSweep,
                        selected = false,
                        onClick = onRequestClear,
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                buckets.forEach { bucket ->
                    item(
                        key = "header:${bucket.dayStartMillis}",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        HistoryDateBucketHeader(
                            dayStartMillis = bucket.dayStartMillis,
                            todayStartMillis = todayStart,
                            yesterdayStartMillis = yesterdayStart,
                            count = bucket.entries.size,
                        )
                    }
                    items(
                        items = bucket.entries,
                        key = { it.videoId + ":" + it.sourceId },
                    ) { entry ->
                        HistoryCell(
                            entry = entry,
                            sourceName = state.sourceNames[entry.sourceId],
                            onClick = { onOpenEntry(entry) },
                            onLongClick = { pendingDeleteEntry = entry },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDateBucketHeader(
    dayStartMillis: Long,
    todayStartMillis: Long,
    yesterdayStartMillis: Long,
    count: Int,
) {
    val colors = AuroraTheme.colors
    val label = when {
        dayStartMillis >= todayStartMillis ->
            stringResource(AYMR.strings.novel_reader_dictionary_history_group_today)
        dayStartMillis >= yesterdayStartMillis ->
            stringResource(AYMR.strings.novel_reader_dictionary_history_group_yesterday)
        else -> remember(dayStartMillis) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(dayStartMillis)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = count.toString(),
            color = colors.textSecondary,
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryCell(
    entry: ReelsWatchEntry,
    sourceName: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val cellShape = RoundedCornerShape(12.dp)
    val thumbBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }
    val progress = remember(entry.positionMs, entry.durationSec) {
        val durationSec = entry.durationSec
        when {
            entry.positionMs <= 0L -> 0f
            durationSec != null && durationSec > 0.0 ->
                (entry.positionMs / (durationSec * 1000.0)).toFloat().coerceIn(0.06f, 1f)
            else -> 0.35f
        }
    }
    val resumeLabel = remember(entry.positionMs) {
        if (entry.positionMs > 0L) {
            formatReelsDuration((entry.positionMs / 1000f).coerceAtLeast(1f))
        } else {
            null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .reelsTactileSpringPress(interactionSource = interactionSource, isEInk = colors.isEInk)
            .clip(cellShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onClick()
                },
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Subtle, shape = cellShape)
                .clip(cellShape)
                .background(thumbBg, cellShape)
                .then(
                    when {
                        colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cellShape)
                        colors.isDark && colors.isAmoled -> Modifier.border(
                            1.dp,
                            colors.textPrimary.copy(alpha = 0.12f),
                            cellShape,
                        )
                        else -> Modifier
                    },
                ),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(entry.posterUrl)
                    .crossfade(!colors.isEInk)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            if (!colors.isEInk) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.56f)),
                            ),
                        ),
                )
            }

            if (resumeLabel != null) {
                val badgeShape = RoundedCornerShape(6.dp)
                val badgeBg = if (colors.isEInk) colors.surface else Color.Black.copy(alpha = 0.72f)
                val badgeText = if (colors.isEInk) colors.textPrimary else Color.White
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 5.dp, bottom = 7.dp)
                        .clip(badgeShape)
                        .background(badgeBg, badgeShape)
                        .then(
                            if (colors.isEInk) {
                                Modifier.border(1.dp, colors.textPrimary, badgeShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = badgeText,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = resumeLabel,
                        color = badgeText,
                        style = TextStyle(
                            fontSize = 10.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            if (colors.isEInk) colors.divider else colors.textPrimary.copy(alpha = 0.22f),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(if (colors.isEInk) colors.textPrimary else colors.accent),
                    )
                }
            }
        }

        Text(
            text = entry.author?.let { "@$it" }
                ?: entry.title
                ?: stringResource(MR.strings.reels_default_video_title),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp, start = 2.dp, end = 2.dp),
        )
        // Audit H11: an uninstalled source must not silently drop the name row (Favorites
        // shows "Unknown source") — the cell stays explainable and the tap failure predictable.
        Text(
            text = sourceName ?: stringResource(MR.strings.reels_unknown_source),
            style = MaterialTheme.typography.labelSmall,
            color = when {
                colors.isEInk -> colors.textSecondary
                sourceName != null -> colors.accent
                else -> colors.warning
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun HistoryEmptyState(modifier: Modifier = Modifier) {
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(22.dp)
    val cardBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }

    Box(
        modifier = modifier.padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Glass, shape = cardShape)
                .clip(cardShape)
                .background(cardBg, cardShape)
                .then(
                    when {
                        colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cardShape)
                        colors.isDark && colors.isAmoled -> Modifier.border(
                            1.dp,
                            colors.textPrimary.copy(alpha = 0.12f),
                            cardShape,
                        )
                        else -> Modifier
                    },
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .auroraHeaderIconSurface(
                        colors = colors,
                        shape = CircleShape,
                        hazeState = LocalHomeHazeState.current,
                        isActive = false,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = resolveAuroraHeaderIconTint(colors = colors, isActive = false),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(MR.strings.reels_history_empty),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
