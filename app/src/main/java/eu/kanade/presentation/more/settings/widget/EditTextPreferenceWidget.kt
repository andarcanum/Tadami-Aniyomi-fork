package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.more.settings.LocalSettingsUiStyle
import eu.kanade.presentation.more.settings.SettingsUiStyle
import eu.kanade.presentation.more.settings.settingsAccentColor
import eu.kanade.presentation.more.settings.settingsDialogContainerColor
import eu.kanade.presentation.more.settings.settingsSubtitleColor
import eu.kanade.presentation.more.settings.settingsTitleColor
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EditTextPreferenceWidget(
    title: String,
    subtitle: String?,
    dialogSubtitle: String? = null,
    icon: ImageVector?,
    value: String,
    onConfirm: suspend (String) -> Boolean,
    singleLine: Boolean = true,
    canBeBlank: Boolean = false,
    formatSubtitle: Boolean = true,
    validate: (String) -> Boolean = { true },
    errorMessage: @Composable ((String) -> String)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
) {
    var isDialogShown by rememberSaveable { mutableStateOf(false) }

    TextPreferenceWidget(
        title = title,
        subtitle = if (formatSubtitle) {
            try {
                subtitle?.format(value)
            } catch (ex: IllegalArgumentException) {
                value
            }
        } else {
            subtitle
        },
        icon = icon,
        enabled = enabled,
        onPreferenceClick = { isDialogShown = true },
    )

    if (isDialogShown && enabled) {
        val scope = rememberCoroutineScope()
        val onDismissRequest = { isDialogShown = false }
        val accentColor = settingsAccentColor()
        var textFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
            mutableStateOf(TextFieldValue(value))
        }
        val fieldContent: @Composable () -> Unit = {
            Column {
                if (dialogSubtitle != null) {
                    Text(
                        text = dialogSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = settingsSubtitleColor(),
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                OutlinedTextField(
                    value = textFieldValue,
                    onValueChange = { textFieldValue = it },
                    trailingIcon = {
                        if ((textFieldValue.text.isBlank() && !canBeBlank) || !validate(textFieldValue.text)) {
                            Icon(imageVector = Icons.Filled.Error, contentDescription = null)
                        } else {
                            IconButton(onClick = { textFieldValue = TextFieldValue("") }) {
                                Icon(imageVector = Icons.Filled.Cancel, contentDescription = null)
                            }
                        }
                    },
                    supportingText = {
                        if (!validate(textFieldValue.text) && errorMessage != null) {
                            Text(errorMessage(textFieldValue.text))
                        }
                    },
                    isError = (textFieldValue.text.isBlank() && !canBeBlank) || !validate(textFieldValue.text),
                    singleLine = singleLine,
                    keyboardOptions = keyboardOptions,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        cursorColor = accentColor,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val confirmEnabled =
            textFieldValue.text != value &&
                (textFieldValue.text.isNotBlank() || canBeBlank) &&
                validate(textFieldValue.text)
        val onConfirmClick: () -> Unit = {
            scope.launch {
                if (onConfirm(textFieldValue.text)) {
                    onDismissRequest()
                }
            }
        }
        if (LocalSettingsUiStyle.current == SettingsUiStyle.Aurora) {
            AuroraFrostDialog(
                onDismiss = onDismissRequest,
                title = title,
                footer = {
                    AuroraFrostCancel(
                        label = stringResource(MR.strings.action_cancel),
                        onClick = onDismissRequest,
                    )
                    AuroraFrostConfirm(
                        label = stringResource(MR.strings.action_ok),
                        onClick = onConfirmClick,
                        enabled = confirmEnabled,
                    )
                },
            ) {
                fieldContent()
            }
        } else {
            AlertDialog(
                onDismissRequest = onDismissRequest,
                title = { Text(text = title) },
                text = { fieldContent() },
                properties = DialogProperties(
                    usePlatformDefaultWidth = true,
                ),
                confirmButton = {
                    TextButton(
                        enabled = confirmEnabled,
                        onClick = onConfirmClick,
                    ) {
                        Text(text = stringResource(MR.strings.action_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissRequest) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
                containerColor = settingsDialogContainerColor(),
                titleContentColor = settingsTitleColor(),
                textContentColor = settingsSubtitleColor(),
            )
        }
    }
}
