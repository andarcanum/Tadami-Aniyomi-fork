package eu.kanade.presentation.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.util.system.copyToClipboard
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalSearchResultItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .padding(
                    start = MaterialTheme.padding.medium,
                    end = MaterialTheme.padding.extraSmall,
                )
                .fillMaxWidth()
                .clickable(onClick = onClick),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(text = subtitle)
            }
            IconButton(onClick = onClick) {
                Icon(imageVector = Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
            }
        }
        content()
    }
}

@Composable
fun GlobalSearchLoadingResultItem() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MaterialTheme.padding.medium),
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(16.dp)
                .align(Alignment.Center),
            strokeWidth = 2.dp,
        )
    }
}

@Composable
fun GlobalSearchErrorResultItem(
    throwable: Throwable,
    onClick: () -> Unit = {},
) {
    val formatted = remember(throwable) { GlobalSearchErrorFormatter.format(throwable) }
    val summary = when (formatted.kind) {
        GlobalSearchErrorKind.TIMEOUT -> stringResource(
            MR.strings.global_search_error_timeout,
            formatted.timeoutSeconds ?: 30,
        )
        GlobalSearchErrorKind.INCOMPATIBLE_EXTENSION -> stringResource(
            MR.strings.global_search_error_incompatible_extension,
        )
        GlobalSearchErrorKind.EXTENSION_ERROR -> stringResource(
            MR.strings.global_search_error_extension_error,
        )
        GlobalSearchErrorKind.OTHER -> formatted.rawMessage ?: stringResource(MR.strings.unknown_error)
    }
    val colors = AuroraTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = MaterialTheme.padding.medium,
                vertical = MaterialTheme.padding.small,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Error,
            contentDescription = null,
            tint = colors.textSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = summary,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(MR.strings.global_search_error_tap_for_details),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

internal data class InspectedGlobalSearchError(
    val sourceName: String,
    val sourceId: Long,
    val throwable: Throwable,
)

@Composable
fun GlobalSearchErrorDialog(
    throwable: Throwable,
    onDismiss: () -> Unit,
    sourceName: String? = null,
    sourceId: Long? = null,
) {
    val formatted = remember(throwable, sourceName, sourceId) {
        GlobalSearchErrorFormatter.format(
            throwable = throwable,
            sourceName = sourceName,
            sourceId = sourceId,
        )
    }
    val context = LocalContext.current
    val colors = AuroraTheme.colors

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.global_search_error_details_title),
        closeLabel = stringResource(MR.strings.action_close),
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.copy),
                onClick = {
                    context.copyToClipboard("GlobalSearchError", formatted.details)
                },
            )
            AuroraFrostConfirm(
                label = stringResource(MR.strings.action_close),
                onClick = onDismiss,
            )
        },
    ) {
        SelectionContainer {
            Text(
                text = formatted.details,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = colors.textPrimary,
            )
        }
    }
}
