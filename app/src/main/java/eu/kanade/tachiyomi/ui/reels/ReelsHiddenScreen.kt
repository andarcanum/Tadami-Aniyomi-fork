package eu.kanade.tachiyomi.ui.reels

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import tachiyomi.domain.reels.anime.model.ReelsHiddenEntry
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Hidden-content manager (audit H7): lists every local "not interested" decision with its
 * source, allows unhiding one entry or all of them. Reachable from the feed's More menu.
 */
class ReelsHiddenScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReelsHiddenScreenModel() }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val colors = AuroraTheme.colors
        var confirmClearAll by remember { mutableStateOf(false) }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(MR.strings.reels_hidden_manage),
                    subtitle = if (state.entries.isNotEmpty()) {
                        state.entries.size.toString()
                    } else {
                        null
                    },
                    onNavigateUp = navigator::pop,
                    showGlowDivider = true,
                    actions = {
                        if (state.entries.isNotEmpty()) {
                            ReelsAuroraIconButton(
                                icon = Icons.Outlined.DeleteSweep,
                                contentDescription = stringResource(MR.strings.reels_hidden_clear_all),
                                onClick = { confirmClearAll = true },
                            )
                        }
                    },
                )
            },
        ) { paddingValues ->
            ReelsHiddenBody(
                state = state,
                contentPadding = paddingValues,
                showInlineControls = false,
                confirmClearAll = confirmClearAll,
                onRequestClearAll = { confirmClearAll = true },
                onDismissClearAll = { confirmClearAll = false },
                onUnhide = screenModel::unhide,
                onUnhideAll = screenModel::unhideAll,
            )
        }
    }
}

/**
 * Embedded Hidden Content tab for `ReelsVaultScreen`.
 */
@Composable
internal fun Screen.ReelsHiddenVaultTabContent(contentPadding: PaddingValues) {
    val screenModel = rememberScreenModel { ReelsHiddenScreenModel() }
    val state by screenModel.state.collectAsStateWithLifecycle()
    var confirmClearAll by remember { mutableStateOf(false) }

    ReelsHiddenBody(
        state = state,
        contentPadding = contentPadding,
        showInlineControls = true,
        confirmClearAll = confirmClearAll,
        onRequestClearAll = { confirmClearAll = true },
        onDismissClearAll = { confirmClearAll = false },
        onUnhide = screenModel::unhide,
        onUnhideAll = screenModel::unhideAll,
    )
}

@Composable
private fun ReelsHiddenBody(
    state: ReelsHiddenScreenModel.State,
    contentPadding: PaddingValues,
    showInlineControls: Boolean,
    confirmClearAll: Boolean,
    onRequestClearAll: () -> Unit,
    onDismissClearAll: () -> Unit,
    onUnhide: (ReelsHiddenEntry) -> Unit,
    onUnhideAll: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val hiddenAuthors = remember(state.entries) {
        state.entries.filter { it.kind == ReelsHiddenEntry.KIND_AUTHOR }
    }
    val hiddenVideos = remember(state.entries) {
        state.entries.filter { it.kind != ReelsHiddenEntry.KIND_AUTHOR }
    }

    if (confirmClearAll) {
        AuroraFrostDialog(
            onDismiss = onDismissClearAll,
            title = stringResource(MR.strings.reels_hidden_clear_all),
            innerScroll = false,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = onDismissClearAll,
                )
                AuroraFrostConfirm(
                    label = stringResource(MR.strings.reels_hidden_clear_all),
                    onClick = {
                        onDismissClearAll()
                        onUnhideAll()
                    },
                )
            },
        ) {
            Text(
                text = stringResource(MR.strings.reels_hidden_clear_confirm),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }

    if (state.entries.isEmpty()) {
        HiddenEmptyState(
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
                        text = state.entries.size.toString(),
                        color = colors.textSecondary,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    ReelsAuroraChip(
                        label = stringResource(MR.strings.reels_hidden_clear_all),
                        icon = Icons.Outlined.DeleteSweep,
                        selected = false,
                        onClick = onRequestClearAll,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (hiddenAuthors.isNotEmpty()) {
                    item(key = "section_authors") {
                        HiddenEditorialSection(
                            title = stringResource(MR.strings.reels_search_tab_creators),
                            entries = hiddenAuthors,
                            sourceNames = state.sourceNames,
                            onUnhide = onUnhide,
                        )
                    }
                }
                if (hiddenVideos.isNotEmpty()) {
                    item(key = "section_videos") {
                        HiddenEditorialSection(
                            title = stringResource(MR.strings.reels_albums_library_section),
                            entries = hiddenVideos,
                            sourceNames = state.sourceNames,
                            onUnhide = onUnhide,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HiddenEditorialSection(
    title: String,
    entries: List<ReelsHiddenEntry>,
    sourceNames: Map<Long, String>,
    onUnhide: (ReelsHiddenEntry) -> Unit,
) {
    val colors = AuroraTheme.colors
    val sectionShape = RoundedCornerShape(18.dp)
    val containerBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entries.size.toString(),
                color = colors.textSecondary,
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Glass, shape = sectionShape)
                .clip(sectionShape)
                .background(containerBg, sectionShape)
                .then(
                    when {
                        colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, sectionShape)
                        colors.isDark && colors.isAmoled -> Modifier.border(
                            1.dp,
                            colors.textPrimary.copy(alpha = 0.12f),
                            sectionShape,
                        )
                        else -> Modifier
                    },
                ),
        ) {
            entries.forEachIndexed { index, entry ->
                key(Triple(entry.sourceId, entry.kind, entry.value)) {
                    HiddenEditorialRow(
                        entry = entry,
                        sourceName = sourceNames[entry.sourceId],
                        onUnhide = { onUnhide(entry) },
                    )
                    if (index < entries.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(1.dp)
                                .background(
                                    if (colors.isEInk) {
                                        colors.divider
                                    } else {
                                        colors.divider.copy(alpha = 0.45f)
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HiddenEditorialRow(
    entry: ReelsHiddenEntry,
    sourceName: String?,
    onUnhide: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val iconShape = RoundedCornerShape(10.dp)
    val iconBg = if (colors.isEInk) colors.surface else colors.textPrimary.copy(alpha = 0.06f)
    val restoreInteraction = remember { MutableInteractionSource() }
    val pillShape = CircleShape

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(iconShape)
                .background(iconBg, iconShape)
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.dp, colors.textPrimary, iconShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (entry.kind == ReelsHiddenEntry.KIND_AUTHOR) {
                    Icons.Filled.Person
                } else {
                    Icons.Filled.Movie
                },
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = entry.label ?: entry.value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (sourceName != null) {
                Text(
                    text = sourceName,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.width(4.dp))

        Box(
            modifier = Modifier
                .reelsTactileSpringPress(interactionSource = restoreInteraction, isEInk = colors.isEInk)
                .clip(pillShape)
                .background(
                    color = if (colors.isEInk) colors.surface else colors.accent.copy(alpha = 0.14f),
                    shape = pillShape,
                )
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.5.dp, colors.textPrimary, pillShape)
                    } else {
                        Modifier
                    },
                )
                .clickable(
                    interactionSource = restoreInteraction,
                    indication = LocalIndication.current,
                    onClick = {
                        appHaptics.tap()
                        onUnhide()
                    },
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(MR.strings.reels_hidden_unhide),
                color = if (colors.isEInk) colors.textPrimary else colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HiddenEmptyState(modifier: Modifier = Modifier) {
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
                    imageVector = Icons.Filled.VisibilityOff,
                    contentDescription = null,
                    tint = resolveAuroraHeaderIconTint(colors = colors, isActive = false),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(MR.strings.reels_hidden_empty),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
