package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.ui.reels.MixSourceStatus
import eu.kanade.tachiyomi.ui.reels.ReelsMultiSourceCoordinator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentHashMapOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

@Composable
fun ReelsSourcePickerSheet(
    onDismissRequest: () -> Unit,
    sources: ImmutableList<AnimeSource>,
    currentSourceId: Long,
    onSelectSource: (Long) -> Unit,
    icons: ImmutableMap<Long, ImageBitmap> = persistentHashMapOf(),
    allSourcesId: Long = SourcePreferences.REELS_ALL_SOURCES_ID,
    excludedMixSourceIds: Set<String> = emptySet(),
    mixBurstSize: Int = 2,
    mixUnseenOnly: Boolean = true,
    mixSourceStatuses: Map<Long, MixSourceStatus> = emptyMap(),
    onToggleMixSourceExcluded: (Long) -> Unit = {},
    onSetMixBurstSize: (Int) -> Unit = {},
    onToggleMixUnseenOnly: () -> Unit = {},
) {
    var showMixConfig by remember(currentSourceId, allSourcesId) {
        mutableStateOf(currentSourceId == allSourcesId)
    }
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val appHaptics = LocalAppHaptics.current
    val showMixEntry = sources.size > 1
    val activeMixCount = remember(sources, excludedMixSourceIds) {
        sources.count { it.id.toString() !in excludedMixSourceIds }
    }

    AuroraFrostDialog(
        onDismiss = onDismissRequest,
        title = stringResource(MR.strings.reels_sources_section_header),
        innerScroll = false,
        bottomAligned = true,
        contentSpacing = 12.dp,
    ) {
        if (showMixEntry) {
            MixFormulaBar(
                sources = sources,
                excludedMixSourceIds = excludedMixSourceIds,
                mixSourceStatuses = mixSourceStatuses,
                activeMixCount = activeMixCount,
                colors = colors,
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
        ) {
            if (showMixEntry) {
                item(key = "mix_all_sources") {
                    val isMixSelected = currentSourceId == allSourcesId
                    val mixRowInteraction = remember { MutableInteractionSource() }
                    val configInteraction = remember { MutableInteractionSource() }
                    val rowShape = RoundedCornerShape(16.dp)
                    val squircleShape = RoundedCornerShape(11.dp)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .reelsTactileSpringPress(
                                    interactionSource = mixRowInteraction,
                                    isEInk = isEInk,
                                )
                                .reelsStudioTonalSurface(
                                    colors = colors,
                                    selected = isMixSelected,
                                    shape = rowShape,
                                )
                                .clickable(
                                    interactionSource = mixRowInteraction,
                                    indication = if (isEInk) null else LocalIndication.current,
                                ) {
                                    appHaptics.tap()
                                    onSelectSource(allSourcesId)
                                    onDismissRequest()
                                }
                                .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(squircleShape)
                                        .background(
                                            color = when {
                                                isEInk && isMixSelected -> colors.textPrimary
                                                isEInk -> colors.surface
                                                isMixSelected -> colors.accent
                                                else -> colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.15f)
                                            },
                                            shape = squircleShape,
                                        )
                                        .then(
                                            if (isEInk) {
                                                Modifier.border(1.5.dp, colors.textPrimary, squircleShape)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shuffle,
                                        contentDescription = null,
                                        tint = when {
                                            isEInk && isMixSelected -> colors.textOnAccent
                                            isEInk -> colors.textPrimary
                                            isMixSelected -> colors.textOnAccent
                                            else -> colors.accent
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(MR.strings.reels_mix_title),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMixSelected && !isEInk) {
                                            colors.accent
                                        } else {
                                            colors.textPrimary
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(
                                            MR.strings.reels_mix_subtitle,
                                            activeMixCount,
                                            sources.size,
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isMixSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = stringResource(MR.strings.reels_selected),
                                        tint = if (isEInk) colors.textPrimary else colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                val chipShape = RoundedCornerShape(10.dp)
                                val configChipFg = when {
                                    showMixConfig && isEInk -> colors.textOnAccent
                                    showMixConfig -> colors.accent
                                    else -> colors.textSecondary
                                }
                                Row(
                                    modifier = Modifier
                                        .reelsTactileSpringPress(
                                            interactionSource = configInteraction,
                                            isEInk = isEInk,
                                        )
                                        .reelsStudioTonalSurface(
                                            colors = colors,
                                            selected = showMixConfig,
                                            shape = chipShape,
                                            eInkFilledWhenSelected = true,
                                        )
                                        .clickable(
                                            interactionSource = configInteraction,
                                            indication = if (isEInk) null else LocalIndication.current,
                                        ) {
                                            appHaptics.tap()
                                            showMixConfig = !showMixConfig
                                        }
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = stringResource(MR.strings.reels_mix_customize),
                                        tint = configChipFg,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = stringResource(MR.strings.reels_mix_configure_short),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = configChipFg,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (isEInk) {
                            if (showMixConfig) {
                                MixConfigPanel(
                                    mixBurstSize = mixBurstSize,
                                    mixUnseenOnly = mixUnseenOnly,
                                    colors = colors,
                                    onSetMixBurstSize = onSetMixBurstSize,
                                    onToggleMixUnseenOnly = onToggleMixUnseenOnly,
                                )
                            }
                        } else {
                            AnimatedVisibility(visible = showMixConfig) {
                                MixConfigPanel(
                                    mixBurstSize = mixBurstSize,
                                    mixUnseenOnly = mixUnseenOnly,
                                    colors = colors,
                                    onSetMixBurstSize = onSetMixBurstSize,
                                    onToggleMixUnseenOnly = onToggleMixUnseenOnly,
                                )
                            }
                        }
                    }
                }
            }

            items(sources, key = { it.id }) { source ->
                val isSelected = source.id == currentSourceId
                val isMixIncluded = source.id.toString() !in excludedMixSourceIds
                val status = mixSourceStatuses[source.id]
                val statusNote = when (status) {
                    MixSourceStatus.NEEDS_AUTH -> stringResource(MR.strings.reels_mix_status_needs_auth)
                    MixSourceStatus.COOLDOWN -> stringResource(MR.strings.reels_mix_status_cooldown)
                    MixSourceStatus.CIRCUIT_OPEN -> stringResource(MR.strings.reels_mix_status_unavailable)
                    MixSourceStatus.EXHAUSTED -> stringResource(MR.strings.reels_mix_status_exhausted)
                    else -> null
                }
                val rowSelected = isSelected && !showMixConfig
                val rowInteraction = remember { MutableInteractionSource() }
                val rowShape = RoundedCornerShape(16.dp)
                val squircleShape = RoundedCornerShape(11.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .reelsTactileSpringPress(
                            interactionSource = rowInteraction,
                            isEInk = isEInk,
                        )
                        .reelsStudioTonalSurface(
                            colors = colors,
                            selected = rowSelected,
                            shape = rowShape,
                        )
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = if (isEInk) null else LocalIndication.current,
                        ) {
                            appHaptics.tap()
                            onSelectSource(source.id)
                            onDismissRequest()
                        }
                        .padding(
                            start = 12.dp,
                            end = if (showMixConfig && showMixEntry) 6.dp else 12.dp,
                            top = 10.dp,
                            bottom = 10.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (showMixConfig && showMixEntry && !isMixIncluded) 0.52f else 1f),
                    ) {
                        val icon = icons[source.id]
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(squircleShape)
                                    .then(
                                        if (isEInk) {
                                            Modifier.border(1.5.dp, colors.textPrimary, squircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        } else {
                            val squircleBg = when {
                                isEInk && rowSelected -> colors.textPrimary
                                isEInk -> colors.surface
                                rowSelected -> colors.accent
                                else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.10f else 0.08f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(squircleShape)
                                    .background(squircleBg, squircleShape)
                                    .then(
                                        if (isEInk) {
                                            Modifier.border(1.5.dp, colors.textPrimary, squircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                val initial = source.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                                Text(
                                    text = initial,
                                    color = when {
                                        isEInk && rowSelected -> colors.textOnAccent
                                        isEInk -> colors.textPrimary
                                        rowSelected -> colors.textOnAccent
                                        else -> colors.textPrimary
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            val textColor = if (rowSelected && !isEInk) {
                                colors.accent
                            } else {
                                colors.textPrimary
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                SourceStatusDot(
                                    status = status,
                                    isMixIncluded = isMixIncluded,
                                    colors = colors,
                                )
                                Text(
                                    text = source.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (rowSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                            if (statusNote != null) {
                                Text(
                                    text = statusNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (showMixConfig && showMixEntry) {
                        Checkbox(
                            checked = isMixIncluded,
                            onCheckedChange = {
                                appHaptics.tap()
                                onToggleMixSourceExcluded(source.id)
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = if (isEInk) colors.textPrimary else colors.accent,
                                checkmarkColor = colors.textOnAccent,
                                uncheckedColor = colors.textSecondary,
                            ),
                        )
                    } else if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(MR.strings.reels_selected),
                            tint = if (isEInk) colors.textPrimary else colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MixFormulaBar(
    sources: ImmutableList<AnimeSource>,
    excludedMixSourceIds: Set<String>,
    mixSourceStatuses: Map<Long, MixSourceStatus>,
    activeMixCount: Int,
    colors: AuroraColors,
) {
    val isEInk = colors.isEInk
    val isAmoled = colors.isDark && colors.isAmoled
    val barShape = RoundedCornerShape(10.dp)
    val segmentPalette = remember(colors) {
        listOf(
            colors.accent,
            colors.progressCyan,
            colors.gradientPurple,
            colors.accentVariant,
            colors.success,
        )
    }
    val activeSources = remember(sources, excludedMixSourceIds) {
        sources.filter { it.id.toString() !in excludedMixSourceIds }
    }
    val excludedCount = (sources.size - activeSources.size).coerceAtLeast(0)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(MR.strings.reels_mix_sources_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$activeMixCount/${sources.size}",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = when {
                    isEInk -> colors.textPrimary
                    activeMixCount > 0 -> colors.accent
                    else -> colors.textSecondary
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(barShape)
                .background(
                    color = when {
                        isEInk -> colors.surface
                        isAmoled -> colors.background
                        else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.08f else 0.07f)
                    },
                    shape = barShape,
                )
                .then(
                    when {
                        isEInk -> Modifier.border(1.5.dp, colors.textPrimary, barShape)
                        isAmoled -> Modifier.border(1.dp, colors.textPrimary.copy(alpha = 0.12f), barShape)
                        else -> Modifier
                    },
                ),
        ) {
            if (activeSources.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    activeSources.forEachIndexed { index, source ->
                        val status = mixSourceStatuses[source.id]
                        val segmentColor = when {
                            isEInk && (status == MixSourceStatus.CIRCUIT_OPEN || status == MixSourceStatus.EXHAUSTED) ->
                                colors.divider
                            isEInk && index % 2 == 0 -> colors.textPrimary
                            isEInk -> colors.textSecondary
                            status == MixSourceStatus.CIRCUIT_OPEN -> colors.error.copy(alpha = 0.55f)
                            status == MixSourceStatus.NEEDS_AUTH || status == MixSourceStatus.COOLDOWN ->
                                colors.warning.copy(alpha = 0.72f)
                            status == MixSourceStatus.EXHAUSTED -> colors.textSecondary.copy(alpha = 0.32f)
                            else -> segmentPalette[index % segmentPalette.size]
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(segmentColor),
                        )
                    }
                    if (excludedCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(excludedCount.toFloat())
                                .fillMaxHeight()
                                .background(Color.Transparent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceStatusDot(
    status: MixSourceStatus?,
    isMixIncluded: Boolean,
    colors: AuroraColors,
) {
    val dotColor = when {
        colors.isEInk && !isMixIncluded -> colors.divider
        colors.isEInk && status == MixSourceStatus.CIRCUIT_OPEN -> colors.textPrimary
        colors.isEInk && (status == MixSourceStatus.COOLDOWN || status == MixSourceStatus.NEEDS_AUTH) ->
            colors.textSecondary
        colors.isEInk -> colors.textPrimary
        !isMixIncluded || status == MixSourceStatus.EXHAUSTED -> colors.textSecondary.copy(alpha = 0.42f)
        status == MixSourceStatus.CIRCUIT_OPEN -> colors.error
        status == MixSourceStatus.NEEDS_AUTH || status == MixSourceStatus.COOLDOWN -> colors.warning
        else -> colors.success
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(dotColor, CircleShape),
    )
}

@Composable
private fun MixConfigPanel(
    mixBurstSize: Int,
    mixUnseenOnly: Boolean,
    colors: AuroraColors,
    onSetMixBurstSize: (Int) -> Unit,
    onToggleMixUnseenOnly: () -> Unit,
) {
    val isEInk = colors.isEInk
    val appHaptics = LocalAppHaptics.current
    val panelShape = RoundedCornerShape(16.dp)
    val burstRange = ReelsMultiSourceCoordinator.MIN_BURST_SIZE..ReelsMultiSourceCoordinator.MAX_BURST_SIZE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .reelsStudioTonalSurface(
                colors = colors,
                selected = false,
                shape = panelShape,
                subtle = true,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(MR.strings.reels_mix_burst_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                burstRange.forEach { count ->
                    val active = mixBurstSize == count
                    val chipInteraction = remember { MutableInteractionSource() }
                    val chipShape = RoundedCornerShape(10.dp)
                    val chipBg = when {
                        active && isEInk -> colors.textPrimary
                        active -> colors.accent
                        isEInk -> colors.surface
                        colors.isDark && colors.isAmoled -> colors.background
                        else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.08f else 0.06f)
                    }
                    val chipText = when {
                        active -> colors.textOnAccent
                        else -> colors.textPrimary
                    }
                    Box(
                        modifier = Modifier
                            .reelsTactileSpringPress(
                                interactionSource = chipInteraction,
                                isEInk = isEInk,
                            )
                            .clip(chipShape)
                            .background(chipBg, chipShape)
                            .then(
                                when {
                                    isEInk -> Modifier.border(1.5.dp, colors.textPrimary, chipShape)
                                    colors.isDark && colors.isAmoled -> Modifier.border(
                                        1.dp,
                                        if (active) colors.accent else colors.textPrimary.copy(alpha = 0.12f),
                                        chipShape,
                                    )
                                    else -> Modifier
                                },
                            )
                            .clickable(
                                interactionSource = chipInteraction,
                                indication = if (isEInk) null else LocalIndication.current,
                            ) {
                                appHaptics.tap()
                                onSetMixBurstSize(count)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.Bold,
                            color = chipText,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    appHaptics.tap()
                    onToggleMixUnseenOnly()
                }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(MR.strings.reels_mix_unseen_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = mixUnseenOnly,
                onCheckedChange = {
                    appHaptics.tap()
                    onToggleMixUnseenOnly()
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.textOnAccent,
                    checkedTrackColor = if (isEInk) colors.textPrimary else colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = if (isEInk) colors.surface else colors.textPrimary.copy(alpha = 0.08f),
                    uncheckedBorderColor = if (isEInk) colors.textPrimary else colors.divider,
                ),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(MR.strings.reels_mix_sources_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(MR.strings.reels_mix_sources_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

private fun Modifier.reelsStudioTonalSurface(
    colors: AuroraColors,
    selected: Boolean,
    shape: Shape,
    subtle: Boolean = false,
    eInkFilledWhenSelected: Boolean = false,
): Modifier {
    val isEInk = colors.isEInk
    val isAmoled = colors.isDark && colors.isAmoled
    val backgroundColor = when {
        isEInk && selected && eInkFilledWhenSelected -> colors.textPrimary
        isEInk -> colors.surface
        isAmoled && selected -> colors.accent.copy(alpha = 0.14f)
        isAmoled -> colors.background
        selected -> colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
        subtle -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.045f else 0.04f)
        else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.065f else 0.05f)
    }
    val borderModifier = when {
        isEInk -> Modifier.border(
            width = if (selected && !eInkFilledWhenSelected) 2.dp else 1.5.dp,
            color = colors.textPrimary,
            shape = shape,
        )
        isAmoled -> Modifier.border(
            width = 1.dp,
            color = if (selected) colors.accent.copy(alpha = 0.45f) else colors.textPrimary.copy(alpha = 0.10f),
            shape = shape,
        )
        else -> Modifier
    }
    return this
        .clip(shape)
        .background(backgroundColor, shape)
        .then(borderModifier)
}
