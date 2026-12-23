package eu.kanade.presentation.reader.novel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

internal enum class NovelCustomCodeKind {
    CSS,
    JS,
}

internal fun normalizeSmartQuotes(input: String): String {
    return input
        .replace('\u201C', '"')
        .replace('\u201D', '"')
        .replace('\u201E', '"')
        .replace('\u2018', '\'')
        .replace('\u2019', '\'')
        .replace('\u201A', '\'')
}

internal fun isStorageSecurityError(errorMessage: String?): Boolean {
    if (errorMessage.isNullOrBlank()) return false
    val lower = errorMessage.lowercase()
    return lower.contains("localstorage") ||
        lower.contains("sessionstorage") ||
        (lower.contains("securityerror") && lower.contains("storage"))
}

internal fun formatCustomCodeSubtitle(
    code: String,
    emptyLabel: String,
    activeLabel: String,
    sourceScopeLabel: String? = null,
    inactivePageModeLabel: String? = null,
): String {
    if (code.isBlank()) return emptyLabel
    val parts = mutableListOf(activeLabel)
    if (!sourceScopeLabel.isNullOrBlank()) {
        parts += sourceScopeLabel
    }
    if (!inactivePageModeLabel.isNullOrBlank()) {
        parts += inactivePageModeLabel
    }
    return parts.joinToString(" · ")
}

private data class CodeSnippet(
    val label: String,
    val code: String,
)

@Composable
internal fun NovelCustomCodePreferenceRow(
    title: String,
    value: String,
    kind: NovelCustomCodeKind,
    scopeKey: String,
    isSourceOverride: Boolean,
    isChapterPageModeActive: Boolean,
    webViewActive: Boolean,
    lastJsError: String? = null,
    onDismissJsError: () -> Unit = {},
    onSave: (String) -> Unit,
) {
    val aurora = AuroraTheme.colors
    var isDialogShown by rememberSaveable(scopeKey, kind.name) { mutableStateOf(false) }

    val subtitle = formatCustomCodeSubtitle(
        code = value,
        emptyLabel = stringResource(AYMR.strings.novel_reader_custom_code_empty),
        activeLabel = stringResource(AYMR.strings.novel_reader_custom_code_active, value.length),
        sourceScopeLabel = if (isSourceOverride) {
            stringResource(AYMR.strings.novel_reader_custom_code_scope_source)
        } else {
            null
        },
        inactivePageModeLabel = if (value.isNotBlank() && isChapterPageModeActive) {
            stringResource(AYMR.strings.novel_reader_custom_code_inactive_page_mode)
        } else {
            null
        },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isDialogShown = true }
            .padding(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = aurora.textPrimary,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = if (kind == NovelCustomCodeKind.JS && !lastJsError.isNullOrBlank()) {
                MaterialTheme.colorScheme.error
            } else {
                aurora.textSecondary
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (isDialogShown) {
        NovelCustomCodeDialog(
            title = title,
            value = value,
            kind = kind,
            scopeKey = scopeKey,
            isSourceOverride = isSourceOverride,
            isChapterPageModeActive = isChapterPageModeActive,
            webViewActive = webViewActive,
            lastJsError = lastJsError,
            onDismissJsError = onDismissJsError,
            onSave = { normalized ->
                onSave(normalized)
                isDialogShown = false
            },
            onDismiss = { isDialogShown = false },
        )
    }
}

@Composable
internal fun NovelCustomCodeDialog(
    title: String,
    value: String,
    kind: NovelCustomCodeKind,
    scopeKey: String,
    isSourceOverride: Boolean,
    isChapterPageModeActive: Boolean,
    webViewActive: Boolean,
    lastJsError: String? = null,
    onDismissJsError: () -> Unit = {},
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val aurora = AuroraTheme.colors
    var textFieldValue by rememberSaveable(value, scopeKey, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(value, selection = TextRange(value.length)))
    }
    var undoBuffer by rememberSaveable(value, scopeKey) { mutableStateOf<String?>(null) }
    var referenceExpanded by rememberSaveable(kind.name) { mutableStateOf(false) }

    val snippets = if (kind == NovelCustomCodeKind.CSS) {
        listOf(
            CodeSnippet(
                label = stringResource(AYMR.strings.novel_reader_custom_code_snippet_bottom_pad),
                code = ".tadami-reader-content {\n  padding-bottom: 120px;\n}",
            ),
            CodeSnippet(
                label = stringResource(AYMR.strings.novel_reader_custom_code_snippet_paragraphs),
                code = ".tadami-reader-content p {\n  letter-spacing: 0.01em;\n}",
            ),
        )
    } else {
        listOf(
            CodeSnippet(
                label = stringResource(AYMR.strings.novel_reader_custom_code_snippet_js_hook),
                code = "const root = tadami.element || document.body;\n" +
                    "root.querySelectorAll('p').forEach(p => {\n  // customize\n});",
            ),
        )
    }

    val scopeLabel = if (isSourceOverride) {
        stringResource(AYMR.strings.novel_reader_custom_code_scope_source)
    } else {
        stringResource(AYMR.strings.novel_reader_custom_code_scope_global)
    }
    val hasChanged = textFieldValue.text != value
    val confirmEnabled = when (kind) {
        NovelCustomCodeKind.JS -> true
        NovelCustomCodeKind.CSS -> hasChanged || textFieldValue.text.isNotBlank()
    }
    val confirmLabel = if (kind == NovelCustomCodeKind.JS) {
        stringResource(AYMR.strings.novel_reader_custom_code_save_and_run)
    } else {
        stringResource(AYMR.strings.novel_reader_custom_code_save)
    }

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = title,
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.action_cancel),
                onClick = onDismiss,
            )
            AuroraFrostConfirm(
                label = confirmLabel,
                onClick = { onSave(normalizeSmartQuotes(textFieldValue.text)) },
                enabled = confirmEnabled,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Compact status row: scope pill + renderer status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = scopeLabel,
                    containerColor = aurora.accent.copy(alpha = 0.16f),
                    contentColor = aurora.accent,
                )
                if (isChapterPageModeActive) {
                    StatusPill(
                        text = stringResource(AYMR.strings.novel_reader_custom_code_inactive_page_mode),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                } else if (webViewActive) {
                    StatusPill(
                        text = stringResource(AYMR.strings.novel_reader_custom_code_webview_active),
                        containerColor = aurora.textSecondary.copy(alpha = 0.14f),
                        contentColor = aurora.textPrimary,
                    )
                }
            }

            if (isChapterPageModeActive) {
                Text(
                    text = stringResource(AYMR.strings.novel_reader_custom_code_page_mode_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Dismissible last JS error banner
            if (kind == NovelCustomCodeKind.JS && !lastJsError.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp),
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(AYMR.strings.novel_reader_custom_code_js_error_title),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        IconButton(
                            onClick = onDismissJsError,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = lastJsError.take(300),
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        ),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isStorageSecurityError(lastJsError)) {
                        Text(
                            text = stringResource(AYMR.strings.novel_reader_custom_code_js_storage_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            // Compact editor toolbar (Clear + single-step Undo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (undoBuffer != null) {
                    TextButton(
                        onClick = {
                            val restored = undoBuffer.orEmpty()
                            undoBuffer = null
                            textFieldValue = TextFieldValue(
                                text = restored,
                                selection = TextRange(restored.length),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(text = stringResource(AYMR.strings.novel_reader_custom_code_undo))
                    }
                }
                if (textFieldValue.text.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            undoBuffer = textFieldValue.text
                            textFieldValue = TextFieldValue("")
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(text = stringResource(AYMR.strings.novel_reader_custom_code_clear))
                    }
                }
            }

            OutlinedTextField(
                value = textFieldValue,
                onValueChange = { incoming ->
                    val normalized = normalizeSmartQuotes(incoming.text)
                    textFieldValue = if (normalized == incoming.text) {
                        incoming
                    } else {
                        incoming.copy(text = normalized)
                    }
                },
                singleLine = false,
                minLines = 6,
                maxLines = 14,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = aurora.textPrimary,
                ),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None,
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = aurora.accent,
                    unfocusedBorderColor = aurora.textSecondary.copy(alpha = 0.35f),
                    cursorColor = aurora.accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Collapsible reference & snippets section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { referenceExpanded = !referenceExpanded }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(AYMR.strings.novel_reader_custom_code_reference),
                    style = MaterialTheme.typography.labelMedium,
                    color = aurora.textSecondary,
                )
                Icon(
                    imageVector = if (referenceExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = aurora.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedVisibility(visible = referenceExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (kind == NovelCustomCodeKind.CSS) {
                            ".tadami-reader-content  .tadami-chapter\n--tadami-bg  --tadami-fg  --tadami-font-size\n--tadami-padding-top  --tadami-padding-bottom"
                        } else {
                            "tadami = { mode, section, chapterId, element }\nEvent: 'tadami:section-mounted'"
                        },
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = aurora.textSecondary,
                        ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        snippets.forEach { snippet ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(aurora.accent.copy(alpha = 0.12f))
                                    .border(
                                        width = 1.dp,
                                        color = aurora.accent.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .clickable {
                                        val current = textFieldValue.text
                                        val appended = if (current.isBlank()) {
                                            snippet.code
                                        } else {
                                            "$current\n\n${snippet.code}"
                                        }
                                        undoBuffer = current
                                        textFieldValue = TextFieldValue(
                                            text = appended,
                                            selection = TextRange(appended.length),
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "+ ${snippet.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aurora.accent,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
        )
    }
}
