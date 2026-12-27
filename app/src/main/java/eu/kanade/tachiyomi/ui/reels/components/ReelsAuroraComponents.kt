package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.browse.components.chromeAccentDetails
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import tachiyomi.presentation.core.util.LocalAppHaptics

internal fun Modifier.reelsAuroraBackdrop(colors: AuroraColors): Modifier =
    if (colors.isEInk) {
        background(colors.background)
    } else {
        background(colors.backgroundGradient)
    }

@Composable
internal fun ReelsAuroraTopBar(
    title: String,
    subtitle: String? = null,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    showGlowDivider: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = AuroraTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReelsAuroraIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                onClick = onNavigateUp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        if (showGlowDivider) {
            ReelsAuroraGlowDivider()
        }
    }
}

/**
 * Circular optical glass lens button matching [eu.kanade.presentation.browse.anime.components.BrowseAnimeSourceToolbar]
 * (`auroraHeaderIconSurface`: vertical specular top highlight rim + active accent gradient).
 */
@Composable
internal fun ReelsAuroraIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    badgeCount: Int = 0,
    iconTint: Color? = null,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val tint = iconTint ?: resolveAuroraHeaderIconTint(colors = colors, isActive = active)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .auroraHeaderIconSurface(
                    colors = colors,
                    hazeState = LocalHomeHazeState.current,
                    isActive = active,
                )
                .clickable {
                    appHaptics.tap()
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (colors.isEInk) colors.textPrimary else colors.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (colors.isEInk) colors.background else colors.textOnAccent,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Compact pill search field matching [eu.kanade.presentation.browse.anime.AnimeSourcesScreen]:
 * CircleShape 44dp glass surface with a vertical specular gradient rim.
 */
@Composable
internal fun ReelsAuroraSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    clearContentDescription: String? = null,
    forceDarkGlass: Boolean = false,
) {
    val colors = AuroraTheme.colors
    val cinema = rememberReelsCinemaPalette(colors)
    val appHaptics = LocalAppHaptics.current
    val useDarkGlass = forceDarkGlass || colors.isDark
    val fieldShape = if (forceDarkGlass) RoundedCornerShape(14.dp) else CircleShape
    val textColor = when {
        colors.isEInk -> colors.textPrimary
        forceDarkGlass -> cinema.textPrimary
        else -> colors.textPrimary
    }
    val secondaryColor = when {
        colors.isEInk -> colors.textSecondary
        forceDarkGlass -> cinema.textSecondary
        else -> colors.textSecondary
    }
    val cursorColor = when {
        colors.isEInk -> colors.textPrimary
        forceDarkGlass -> cinema.accent
        else -> colors.accent
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(fieldShape)
                .background(
                    color = when {
                        colors.isEInk -> colors.surface
                        forceDarkGlass -> cinema.capsuleBg
                        useDarkGlass -> Color.White.copy(alpha = 0.06f)
                        else -> Color.White.copy(alpha = 0.55f)
                    },
                    shape = fieldShape,
                )
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.5.dp, colors.textPrimary, fieldShape)
                    } else {
                        Modifier.border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                if (useDarkGlass) {
                                    listOf(
                                        Color.White.copy(alpha = 0.18f),
                                        Color.White.copy(alpha = 0.06f),
                                    )
                                } else {
                                    listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Black.copy(alpha = 0.04f),
                                    )
                                },
                            ),
                            shape = fieldShape,
                        )
                    },
                )
                .padding(start = 12.dp, end = if (query.isNotEmpty()) 2.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = secondaryColor,
                modifier = Modifier.size(18.dp),
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                cursorBrush = SolidColor(cursorColor),
                keyboardOptions = KeyboardOptions(
                    imeAction = if (onSubmit != null) ImeAction.Search else ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { onSubmit?.invoke() },
                    onDone = { onSubmit?.invoke() },
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            appHaptics.tap()
                            if (onClear != null) {
                                onClear()
                            } else {
                                onQueryChange("")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                color = if (colors.isEInk) {
                                    colors.textPrimary
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = clearContentDescription,
                            tint = if (colors.isEInk) colors.background else textColor,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Aurora catalog pill chip matching `AnimeListingChip` in `BrowseAnimeSourceScreen`:
 * full pill shape (`999.dp`), glass vertical gradient, subtle rim, and 2dp top specular dim.
 */
@Composable
internal fun ReelsAuroraChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    forceDarkGlass: Boolean = false,
) {
    val colors = AuroraTheme.colors
    val chrome = chromeAccentDetails()
    val appHaptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(999.dp)
    val useDarkGlass = forceDarkGlass || colors.isDark

    val contentColor = when {
        colors.isEInk && selected -> colors.background
        colors.isEInk -> colors.textPrimary
        selected -> Color.White
        forceDarkGlass -> Color.White.copy(alpha = 0.85f)
        else -> colors.textSecondary
    }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(shape)
                .then(
                    if (colors.isEInk) {
                        Modifier
                            .background(if (selected) colors.textPrimary else colors.surface, shape)
                            .border(1.dp, colors.textPrimary, shape)
                    } else {
                        Modifier
                            .background(
                                brush = if (selected) {
                                    Brush.linearGradient(
                                        listOf(
                                            colors.accent.copy(alpha = 0.45f),
                                            lerp(colors.accent, Color.Black, 0.45f).copy(alpha = 0.50f),
                                        ),
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        if (useDarkGlass) {
                                            listOf(
                                                Color.White.copy(alpha = 0.08f),
                                                Color.White.copy(alpha = 0.03f),
                                            )
                                        } else {
                                            listOf(
                                                Color.White.copy(alpha = 0.60f),
                                                Color.White.copy(alpha = 0.42f),
                                            )
                                        },
                                    )
                                },
                                shape = shape,
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    selected -> colors.accent.copy(alpha = 0.65f)
                                    useDarkGlass -> Color.White.copy(alpha = 0.12f)
                                    else -> Color.Black.copy(alpha = 0.08f)
                                },
                                shape = shape,
                            )
                    },
                )
                .clickable {
                    appHaptics.tap()
                    onClick()
                }
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            if (leadingContent != null) {
                leadingContent()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!colors.isEInk) {
            // Signature Aurora 2dp top specular highlight fading at edges.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    if (selected) chrome.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.35f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

/** Two-layer glowing divider matching `AnimeTopBarGlowDivider` in `BrowseAnimeSourceScreen`. */
@Composable
internal fun ReelsAuroraGlowDivider(modifier: Modifier = Modifier) {
    val colors = AuroraTheme.colors
    if (colors.isEInk) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider),
        )
        return
    }
    val chrome = chromeAccentDetails()
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.linearGradient(
                        listOf(Color.Transparent, chrome.copy(alpha = 0.12f), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.linearGradient(
                        listOf(Color.Transparent, chrome.copy(alpha = 0.45f), Color.Transparent),
                    ),
                ),
        )
    }
}
