package eu.kanade.tachiyomi.ui.reels

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import eu.kanade.presentation.theme.resolveAuroraSurfaceColor
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraSearchField
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.ReelsErrorState
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import eu.kanade.tachiyomi.ui.reels.components.reelsTactileSpringPress
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Custom-feed editor (contract v19) styled as Aurora Feed Builder:
 * create mode when [feedId] is null; edit mode otherwise.
 * The tag list is the source's catalog (searchable, multi-select); save creates or updates.
 */
data class ReelsCustomFeedEditorScreen(
    val sourceId: Long,
    val feedId: String? = null,
    val initialName: String? = null,
) : Screen {

    override val key: String
        get() = "ReelsCustomFeedEditorScreen:$sourceId:$feedId"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel {
            ReelsCustomFeedEditorScreenModel(sourceId = sourceId, feedId = feedId, initialName = initialName)
        }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val colors = AuroraTheme.colors
        val appHaptics = LocalAppHaptics.current

        LaunchedEffect(state.isSaved) {
            if (state.isSaved) navigator.pop()
        }

        // Audit H11: unsaved edits must not die silently on back — snapshot the first loaded
        // state as the baseline and confirm the discard when the user diverges from it.
        // F06: an edit form is only a valid baseline after its detail loaded.
        var baseline by remember { mutableStateOf<Pair<String, Set<String>>?>(null) }
        LaunchedEffect(state.isLoading, state.isDetailLoaded) {
            if (!state.isLoading && state.isDetailLoaded && baseline == null) {
                baseline = state.name to state.selectedTags
            }
        }
        val dirty = baseline?.let { it.first != state.name || it.second != state.selectedTags } ?: false
        var confirmDiscard by remember { mutableStateOf(false) }
        BackHandler(enabled = dirty) { confirmDiscard = true }

        if (confirmDiscard) {
            AuroraFrostDialog(
                onDismiss = { confirmDiscard = false },
                title = stringResource(MR.strings.reels_editor_discard),
                innerScroll = false,
                footer = {
                    AuroraFrostCancel(
                        label = stringResource(MR.strings.action_cancel),
                        onClick = { confirmDiscard = false },
                    )
                    AuroraFrostConfirm(
                        label = stringResource(MR.strings.action_close),
                        onClick = {
                            confirmDiscard = false
                            navigator.pop()
                        },
                    )
                },
            ) {}
        }

        val canSave = state.name.isNotBlank() &&
            state.isDetailLoaded &&
            !state.isSaving &&
            !state.isLoading

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(
                        if (feedId != null) MR.strings.reels_custom_feed_edit else MR.strings.reels_custom_feed_new,
                    ),
                    onNavigateUp = {
                        if (dirty) confirmDiscard = true else navigator.pop()
                    },
                    showGlowDivider = true,
                )
            },
        ) { contentPadding ->
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = if (colors.isEInk) colors.textPrimary else colors.accent,
                        )
                    }
                }
                // F06: without the detail there are no trustworthy tags to edit. Showing the
                // form here would let the user save an empty list over the existing feed.
                !state.isDetailLoaded -> {
                    ReelsErrorState(
                        message = "",
                        stringRes = state.errorRes ?: MR.strings.reels_feed_load_failed,
                        onRetry = screenModel::retryLoad,
                        modifier = Modifier.padding(contentPadding),
                    )
                }
                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding())
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(2.dp))

                        FeedPreviewHeader(
                            title = state.name,
                            selectedCount = state.selectedTags.size,
                            isEditMode = feedId != null,
                        )

                        AuroraTonalFeedNameField(
                            value = state.name,
                            onValueChange = screenModel::setName,
                            label = stringResource(MR.strings.reels_custom_feed_name),
                            clearContentDescription = stringResource(MR.strings.action_clear),
                        )

                        TagPicker(
                            allTags = state.allTags,
                            selectedTags = state.selectedTags,
                            onToggle = screenModel::toggleTag,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    StickySaveBottomDock(
                        canSave = canSave,
                        isSaving = state.isSaving,
                        error = state.error,
                        errorRes = state.errorRes,
                        onSave = {
                            appHaptics.tap()
                            screenModel.save()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedPreviewHeader(
    title: String,
    selectedCount: Int,
    isEditMode: Boolean,
) {
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(18.dp)
    val cardBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }
    val trimmedTitle = title.trim()
    val monogram = trimmedTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "#"

    Row(
        modifier = Modifier
            .fillMaxWidth()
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
                    colors.isDark -> Modifier.border(
                        0.75.dp,
                        colors.glass.copy(alpha = 0.16f),
                        cardShape,
                    )
                    else -> Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .auroraHeaderIconSurface(
                    colors = colors,
                    shape = RoundedCornerShape(12.dp),
                    hazeState = LocalHomeHazeState.current,
                    isActive = trimmedTitle.isNotEmpty(),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = monogram,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = when {
                    colors.isEInk && trimmedTitle.isNotEmpty() -> colors.background
                    colors.isEInk -> colors.textPrimary
                    trimmedTitle.isNotEmpty() && colors.isDark -> Color.White
                    trimmedTitle.isNotEmpty() -> colors.accent
                    else -> colors.textSecondary
                },
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(
                    if (isEditMode) MR.strings.reels_custom_feed_edit else MR.strings.reels_custom_feed_new,
                ),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (colors.isEInk) colors.textSecondary else colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = trimmedTitle.ifEmpty { stringResource(MR.strings.reels_untitled) },
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (trimmedTitle.isEmpty()) colors.textSecondary else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val countBg = when {
            colors.isEInk -> colors.surface
            colors.isDark -> colors.accent.copy(alpha = 0.18f)
            else -> colors.accent.copy(alpha = 0.12f)
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(countBg, CircleShape)
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.dp, colors.textPrimary, CircleShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = selectedCount.toString(),
                style = TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = if (colors.isEInk) colors.textPrimary else colors.accent,
                maxLines = 1,
            )
            Text(
                text = stringResource(MR.strings.reels_selected),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AuroraTonalFeedNameField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    clearContentDescription: String,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    val containerColor = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.surface
        colors.isDark -> colors.textPrimary.copy(alpha = 0.06f)
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Subtle)
    }
    val borderColor = when {
        colors.isEInk && isFocused -> colors.textPrimary
        colors.isEInk -> colors.divider
        isFocused -> colors.accent.copy(alpha = 0.72f)
        colors.isDark && colors.isAmoled -> colors.textPrimary.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val borderWidth = if (colors.isEInk && isFocused) 1.5.dp else 1.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(containerColor, shape)
                .then(
                    if (borderColor != Color.Transparent) {
                        Modifier.border(borderWidth, borderColor, shape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(if (colors.isEInk) colors.textPrimary else colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { isFocused = it.isFocused },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = clearContentDescription,
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            appHaptics.tap()
                            onValueChange("")
                        },
                )
            }
        }
    }
}

@Composable
private fun TagPicker(
    allTags: List<String>,
    selectedTags: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    var query by remember { mutableStateOf("") }
    val filtered = remember(allTags, query) {
        if (query.isBlank()) allTags else allTags.filter { it.contains(query, ignoreCase = true) }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReelsAuroraSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(MR.strings.reels_custom_feed_search_tags),
            clearContentDescription = stringResource(MR.strings.action_clear),
        )

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    // Audit H11: "no feeds" text on an empty TAG SEARCH was misleading —
                    // distinguish "the source has no tags" from "nothing matches the query".
                    text = stringResource(
                        if (allTags.isEmpty()) MR.strings.reels_custom_feeds_empty else MR.strings.no_results_found,
                    ),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it }) { tag ->
                    SelectableTonalTagRow(
                        tag = tag,
                        selected = tag in selectedTags,
                        onClick = { onToggle(tag) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableTonalTagRow(
    tag: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val rowShape = RoundedCornerShape(14.dp)

    val rowBackground = when {
        colors.isEInk -> colors.surface
        selected -> colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.13f)
        colors.isDark && colors.isAmoled -> colors.surface
        colors.isDark -> colors.textPrimary.copy(alpha = 0.05f)
        else -> colors.textPrimary.copy(alpha = 0.04f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .reelsTactileSpringPress(interactionSource = interactionSource, isEInk = colors.isEInk)
            .clip(rowShape)
            .background(rowBackground, rowShape)
            .then(
                if (colors.isEInk) {
                    Modifier.border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) colors.textPrimary else colors.divider,
                        shape = rowShape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (selected) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (colors.isEInk) colors.textPrimary else colors.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (colors.isEInk) colors.background else colors.textOnAccent,
                    modifier = Modifier.size(15.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .then(
                        if (colors.isEInk) {
                            Modifier.border(1.dp, colors.textSecondary, CircleShape)
                        } else {
                            Modifier.background(colors.textPrimary.copy(alpha = 0.08f), CircleShape)
                        },
                    ),
            )
        }
    }
}

@Composable
private fun StickySaveBottomDock(
    canSave: Boolean,
    isSaving: Boolean,
    error: String?,
    errorRes: dev.icerock.moko.resources.StringResource?,
    onSave: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val saveInteraction = remember { MutableInteractionSource() }
    val dockBackground = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.surface.copy(alpha = 0.92f)
        else -> colors.surface.copy(alpha = 0.94f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(dockBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (colors.isEInk) 1.dp else 0.75.dp)
                .background(
                    if (colors.isEInk) colors.textPrimary else colors.divider.copy(alpha = 0.45f),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            error?.takeIf { it.isNotBlank() }?.let { message ->
                Text(
                    text = message,
                    color = if (colors.isEInk) colors.textPrimary else colors.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            errorRes?.let { res ->
                Text(
                    text = stringResource(res),
                    color = if (colors.isEInk) colors.textPrimary else colors.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = onSave,
                enabled = canSave,
                interactionSource = saveInteraction,
                shape = CircleShape,
                border = if (colors.isEInk) {
                    BorderStroke(
                        width = if (canSave) 1.5.dp else 1.dp,
                        color = if (canSave) colors.textPrimary else colors.divider,
                    )
                } else {
                    null
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (colors.isEInk) colors.textPrimary else colors.accent,
                    contentColor = if (colors.isEInk) colors.background else colors.textOnAccent,
                    disabledContainerColor = if (colors.isEInk) {
                        colors.surface
                    } else {
                        colors.textPrimary.copy(alpha = 0.12f)
                    },
                    disabledContentColor = colors.textSecondary.copy(
                        alpha = if (colors.isEInk) 0.7f else 0.55f,
                    ),
                ),
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .then(
                        if (canSave) {
                            Modifier.reelsTactileSpringPress(
                                interactionSource = saveInteraction,
                                isEInk = colors.isEInk,
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = if (colors.isEInk) colors.background else colors.textOnAccent,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = stringResource(MR.strings.reels_custom_feed_save),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
