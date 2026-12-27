package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Top Navigation Bar for native landscape reels (Variant V1).
 *
 * Uses 48dp minimum touch targets around compact 36dp optical glass controls arranged in a
 * two-sided header:
 * - Left: Back, Source switcher pill (or unified Source/Feed pill), Feed section pill,
 *   active `#tag` clear chip, or inline search input when expanded.
 * - Right: Search toggle (if supported), Settings (opens Aurora Frost Drawer), Exit landscape
 *   (when wired), and Clear Display.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun ReelsLandscapeTopBar(
    sourceName: String,
    onBackClick: () -> Unit,
    onOpenPlaylist: () -> Unit,
    @Suppress("UNUSED_PARAMETER")
    onClearDisplay: () -> Unit = {},
    playbackSpeed: Float = 1f,
    isCropMode: Boolean = false,
    onCycleSpeed: () -> Unit = {},
    onToggleCropMode: () -> Unit = {},
    showSearch: Boolean = false,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchSubmit: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onOpenSourcePicker: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onExitLandscape: (() -> Unit)? = null,
    feedSectionLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    val contentTint = if (isEInk) auroraColors.textPrimary else Color.White
    val sectionTitle = feedSectionLabel ?: stringResource(MR.strings.reels_menu_section_for_you)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Group: Back + Source / Feed Pills (or Inline Search Field)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        ) {
            LandscapeTopCircleButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(MR.strings.action_bar_up_description),
                tint = contentTint,
                iconSize = 24.dp,
                onClick = onBackClick,
            )

            if (showSearch && isSearchOpen) {
                LandscapeInlineSearchCluster(
                    searchQuery = searchQuery,
                    contentTint = contentTint,
                    onSearchSubmit = onSearchSubmit,
                    onClearSearch = onClearSearch,
                    onCloseSearch = onToggleSearch,
                    modifier = Modifier.weight(1f),
                )
            } else {
                if (onOpenSourcePicker != null) {
                    LandscapeTopPill(
                        contentDescription = stringResource(MR.strings.reels_switch_source),
                        onClick = onOpenSourcePicker,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        ActiveSourceDot()
                        Text(
                            text = sourceName.ifBlank { sectionTitle },
                            color = contentTint,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = null,
                            tint = if (isEInk) contentTint else contentTint.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    LandscapeTopPill(
                        onClick = onOpenPlaylist,
                    ) {
                        Text(
                            text = sectionTitle,
                            color = if (isEInk) contentTint else contentTint.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = null,
                            tint = if (isEInk) contentTint else contentTint.copy(alpha = 0.75f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                } else {
                    LandscapeTopPill(
                        onClick = onOpenPlaylist,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        ActiveSourceDot()
                        Text(
                            text = if (sourceName.isNotBlank()) "$sourceName • $sectionTitle" else sectionTitle,
                            color = contentTint,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = null,
                            tint = if (isEInk) contentTint else contentTint.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                if (searchQuery.isNotBlank()) {
                    val chipTint = if (isEInk) auroraColors.textPrimary else auroraColors.accent
                    LandscapeTopPill(
                        contentDescription = stringResource(MR.strings.action_clear),
                        onClick = onClearSearch,
                        modifier = Modifier.widthIn(max = 156.dp),
                    ) {
                        Text(
                            text = "#$searchQuery",
                            color = chipTint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = chipTint,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        // Right Group: Search, Settings, Portrait Exit, Clear Display
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (showSearch) {
                LandscapeTopCircleButton(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(MR.strings.action_search),
                    isActive = isSearchOpen,
                    tint = if (isEInk) {
                        auroraColors.textPrimary
                    } else if (isSearchOpen) {
                        auroraColors.accent
                    } else {
                        contentTint
                    },
                    onClick = onToggleSearch,
                )
            }

            LandscapeTopCircleButton(
                icon = Icons.Outlined.Settings,
                contentDescription = stringResource(MR.strings.action_settings),
                tint = contentTint,
                onClick = onOpenSettings ?: onOpenPlaylist,
            )

            if (onExitLandscape != null) {
                LandscapeTopCircleButton(
                    icon = Icons.Filled.StayCurrentPortrait,
                    contentDescription = stringResource(MR.strings.reels_landscape_exit),
                    tint = contentTint,
                    onClick = onExitLandscape,
                )
            }
        }
    }
}

@Composable
private fun ActiveSourceDot() {
    val auroraColors = AuroraTheme.colors
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (auroraColors.isEInk) auroraColors.textPrimary else auroraColors.success),
    )
}

@Composable
private fun LandscapeTopCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    isActive: Boolean = false,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
) {
    val cinema = rememberReelsCinemaPalette()
    ReelsSpatialIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        cinema = cinema,
        active = isActive,
        tint = if (isActive) {
            null
        } else if (cinema.isEInk) {
            cinema.textPrimary
        } else {
            tint
        },
        touchSize = 48.dp,
        visualSize = REELS_LANDSCAPE_CONTROL_VISUAL_HEIGHT_DP.dp,
        iconSize = if (cinema.isEInk) 18.dp else iconSize,
        showDot = isActive,
        dotAlignment = Alignment.BottomCenter,
    )
}

@Composable
private fun LandscapeTopPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val cinema = rememberReelsCinemaPalette()
    ReelsSpatialPillButton(
        onClick = onClick,
        modifier = modifier,
        cinema = cinema,
        visualHeight = REELS_LANDSCAPE_CONTROL_VISUAL_HEIGHT_DP.dp,
        horizontalPadding = 11.dp,
        contentDescription = contentDescription,
        content = content,
    )
}

@Composable
private fun LandscapeInlineSearchCluster(
    searchQuery: String,
    contentTint: Color,
    onSearchSubmit: (String) -> Unit,
    onClearSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinema = rememberReelsCinemaPalette()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var textInput by remember(searchQuery) { mutableStateOf(searchQuery) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Row(
        modifier = modifier.widthIn(max = 420.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(REELS_LANDSCAPE_CONTROL_VISUAL_HEIGHT_DP.dp)
                    .spatialOpticalSurface(
                        cinema = cinema,
                        shape = CircleShape,
                        baseColor = cinema.hudLensBg,
                        topHighlightAlpha = 0.14f,
                        rimTopAlpha = 0.28f,
                        rimBottomAlpha = 0.05f,
                        elevation = 0.dp,
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = if (cinema.isMonochromeEInk) cinema.textPrimary else cinema.accent,
                    modifier = Modifier.size(16.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (textInput.isEmpty()) {
                        Text(
                            text = stringResource(MR.strings.reels_search_hint),
                            color = cinema.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = cinema.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(if (cinema.isMonochromeEInk) cinema.textPrimary else cinema.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                onSearchSubmit(textInput.trim())
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
            }
        }

        LandscapeTopCircleButton(
            icon = Icons.Filled.Close,
            contentDescription = stringResource(
                if (textInput.isNotEmpty()) MR.strings.action_clear else MR.strings.action_close,
            ),
            tint = contentTint,
            onClick = {
                if (textInput.isNotEmpty()) {
                    textInput = ""
                    onClearSearch()
                } else {
                    focusManager.clearFocus()
                    onCloseSearch()
                }
            },
        )
    }
}
