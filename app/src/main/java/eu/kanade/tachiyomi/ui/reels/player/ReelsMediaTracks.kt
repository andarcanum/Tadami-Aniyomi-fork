package eu.kanade.tachiyomi.ui.reels.player

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import eu.kanade.domain.source.service.SourcePreferences
import java.util.Locale

private val EXT_M3U_HEADER = "#EXTM3U".encodeToByteArray()

@Immutable
data class ReelsMediaTrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String?,
    val label: String,
    val isFallbackLabel: Boolean,
    val roleFlags: Int,
    val isSelected: Boolean,
    val isDefault: Boolean,
    val isAudioDescription: Boolean,
    val isSdh: Boolean,
    val fallbackIndex: Int = trackIndex + 1,
) {
    val isSecondaryAccessibility: Boolean get() = isAudioDescription || isSdh

    fun compactBadgeCode(): String {
        val code = language?.substringBefore('-')?.trim()?.takeIf { it.isNotEmpty() }
        if (code != null) return code.take(3).uppercase(Locale.ROOT)
        if (isAudioDescription) return "AD"
        if (isSdh) return "SDH"
        return "#$fallbackIndex"
    }
}

@Immutable
data class ReelsTracksSnapshot(
    val audioTracks: List<ReelsMediaTrackOption> = emptyList(),
    val textTracks: List<ReelsMediaTrackOption> = emptyList(),
    val isTextDisabled: Boolean = false,
    val hasManualAudioOverride: Boolean = false,
    val hasManualTextOverride: Boolean = false,
) {
    val selectedAudio: ReelsMediaTrackOption? get() = audioTracks.firstOrNull { it.isSelected }
    val selectedText: ReelsMediaTrackOption? get() = textTracks.firstOrNull { it.isSelected }
    val hasMultipleAudio: Boolean get() = audioTracks.size > 1
    val hasSubtitles: Boolean get() = textTracks.isNotEmpty()
    val hasSelectableTracks: Boolean get() = hasMultipleAudio || hasSubtitles
}

sealed interface ReelsTrackSelectionCommand {
    val version: Long

    data class SelectAudioAuto(override val version: Long) : ReelsTrackSelectionCommand
    data class SelectAudioTrack(
        override val version: Long,
        val groupIndex: Int,
        val trackIndex: Int,
    ) : ReelsTrackSelectionCommand

    data class SelectTextAuto(override val version: Long) : ReelsTrackSelectionCommand
    data class DisableText(override val version: Long) : ReelsTrackSelectionCommand
    data class SelectTextTrack(
        override val version: Long,
        val groupIndex: Int,
        val trackIndex: Int,
    ) : ReelsTrackSelectionCommand
}

/**
 * Validates that [bytes] represent a plain-text `#EXTM3U` HLS playlist (allowing an optional
 * UTF-8 BOM and leading ASCII whitespace) and rejects gzip-compressed or HTML error payloads
 * that would poison [androidx.media3.datasource.cache.SimpleCache].
 */
internal fun isValidHlsManifestBytes(bytes: ByteArray, length: Int = bytes.size): Boolean {
    val safeLen = length.coerceIn(0, bytes.size)
    if (safeLen < EXT_M3U_HEADER.size) return false
    if (bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) return false

    var offset = 0
    if (safeLen >= 3 &&
        bytes[0] == 0xEF.toByte() &&
        bytes[1] == 0xBB.toByte() &&
        bytes[2] == 0xBF.toByte()
    ) {
        offset = 3
    }
    while (offset < safeLen) {
        val b = bytes[offset].toInt() and 0xFF
        if (b == ' '.code || b == '\t'.code || b == '\r'.code || b == '\n'.code) {
            offset++
        } else {
            break
        }
    }
    if (offset + EXT_M3U_HEADER.size > safeLen) return false
    for (i in EXT_M3U_HEADER.indices) {
        if (bytes[offset + i] != EXT_M3U_HEADER[i]) return false
    }
    return true
}

internal fun isMalformedManifestError(error: PlaybackException): Boolean {
    if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED) return true
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is ParserException && cause.dataType == C.DATA_TYPE_MANIFEST) return true
        cause = cause.cause
    }
    return false
}

@OptIn(UnstableApi::class)
internal fun extractReelsTracksSnapshot(
    tracks: Tracks,
    parameters: TrackSelectionParameters,
): ReelsTracksSnapshot = extractReelsTracksSnapshot(
    tracks = tracks,
    textDisabled = parameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT),
    hasManualAudioOverride = parameters.overrides.values.any { it.type == C.TRACK_TYPE_AUDIO },
    hasManualTextOverride = parameters.overrides.values.any { it.type == C.TRACK_TYPE_TEXT },
)

@OptIn(UnstableApi::class)
internal fun extractReelsTracksSnapshot(
    tracks: Tracks,
    textDisabled: Boolean,
    hasManualAudioOverride: Boolean = false,
    hasManualTextOverride: Boolean = false,
): ReelsTracksSnapshot {
    val audio = mutableListOf<ReelsMediaTrackOption>()
    val text = mutableListOf<ReelsMediaTrackOption>()

    tracks.groups.forEachIndexed { groupIndex, group ->
        val type = group.type
        if (type != C.TRACK_TYPE_AUDIO && type != C.TRACK_TYPE_TEXT) return@forEachIndexed
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            val format = group.getTrackFormat(trackIndex)
            val isAd = type == C.TRACK_TYPE_AUDIO && (
                format.roleFlags and (
                    C.ROLE_FLAG_DESCRIBES_VIDEO or
                        C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND or
                        C.ROLE_FLAG_TRICK_PLAY
                    )
                ) != 0
            val isSdh = type == C.TRACK_TYPE_TEXT &&
                (format.roleFlags and C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND) != 0
            val fallbackIndex = if (type == C.TRACK_TYPE_AUDIO) audio.size + 1 else text.size + 1
            val formatted = formatTrackDisplayLabel(
                format = format,
                isAudioDescription = isAd,
                isSdh = isSdh,
                fallbackIndex = fallbackIndex,
            )
            val option = ReelsMediaTrackOption(
                id = "$groupIndex:$trackIndex",
                groupIndex = groupIndex,
                trackIndex = trackIndex,
                language = normalizeTrackLanguage(format.language),
                label = formatted.first,
                isFallbackLabel = formatted.second,
                roleFlags = format.roleFlags,
                isSelected = if (type == C.TRACK_TYPE_TEXT && textDisabled) {
                    false
                } else {
                    group.isTrackSelected(trackIndex)
                },
                isDefault = (format.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0,
                isAudioDescription = isAd,
                isSdh = isSdh,
                fallbackIndex = fallbackIndex,
            )
            if (type == C.TRACK_TYPE_AUDIO) {
                audio.add(option)
            } else {
                text.add(option)
            }
        }
    }

    return ReelsTracksSnapshot(
        audioTracks = audio.sortedWith(compareBy<ReelsMediaTrackOption> { it.isSecondaryAccessibility }),
        textTracks = text.sortedWith(compareBy<ReelsMediaTrackOption> { it.isSecondaryAccessibility }),
        isTextDisabled = textDisabled,
        hasManualAudioOverride = hasManualAudioOverride,
        hasManualTextOverride = hasManualTextOverride,
    )
}

internal fun normalizeTrackLanguage(rawLanguage: String?): String? {
    val trimmed = rawLanguage?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", ignoreCase = true) }
        ?: return null
    return trimmed.lowercase(Locale.ROOT)
}

internal fun trackLanguageMatches(trackLang: String?, prefLang: String?): Boolean {
    val a = normalizeTrackLanguage(trackLang) ?: return false
    val b = normalizeTrackLanguage(prefLang) ?: return false
    return a == b || a.substringBefore('-') == b.substringBefore('-')
}

internal fun formatTrackLanguageName(rawLanguage: String?): String? {
    val normalized = normalizeTrackLanguage(rawLanguage) ?: return null
    val locale = Locale.forLanguageTag(normalized)
    val display = locale.getDisplayLanguage(Locale.getDefault()).trim()
    return if (display.isNotEmpty() && !display.equals("und", ignoreCase = true)) {
        display.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    } else {
        normalized.uppercase(Locale.ROOT)
    }
}

internal fun formatTrackDisplayLabel(
    format: Format,
    isAudioDescription: Boolean,
    isSdh: Boolean,
    fallbackIndex: Int,
): Pair<String, Boolean> {
    val normalized = normalizeTrackLanguage(format.language)
    val langDisplay = formatTrackLanguageName(normalized)
    val rawLabel = format.label?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals(format.id, ignoreCase = true) }

    val localeNameCandidates = if (normalized != null && rawLabel != null) {
        val tagLocale = Locale.forLanguageTag(normalized)
        val baseCode = normalized.substringBefore('-')
        listOfNotNull(
            langDisplay,
            tagLocale.getDisplayLanguage(Locale.ENGLISH).trim().takeIf { it.isNotEmpty() },
            tagLocale.getDisplayLanguage(tagLocale).trim().takeIf { it.isNotEmpty() },
            normalized,
            baseCode,
        ).distinct()
    } else {
        emptyList()
    }
    val redundantWithLocale = if (normalized != null && rawLabel != null) {
        val baseCode = normalized.substringBefore('-')
        localeNameCandidates.any { name ->
            rawLabel.equals(name, ignoreCase = true) ||
                rawLabel.equals("$name ($normalized)", ignoreCase = true) ||
                rawLabel.equals("$name ($baseCode)", ignoreCase = true)
        }
    } else {
        false
    }
    val rawLabelAlreadyIncludesLanguage = if (normalized != null && rawLabel != null && !redundantWithLocale) {
        localeNameCandidates.any { name ->
            rawLabel.length > name.length &&
                rawLabel.startsWith(name, ignoreCase = true) &&
                rawLabel[name.length] in charArrayOf(' ', '(', '-', '·', '/', ':')
        }
    } else {
        false
    }

    var isFallback = false
    val base = when {
        rawLabel != null && langDisplay != null && redundantWithLocale -> langDisplay
        rawLabel != null && rawLabelAlreadyIncludesLanguage -> rawLabel
        rawLabel != null && langDisplay != null -> "$langDisplay · $rawLabel"
        rawLabel != null -> rawLabel
        langDisplay != null -> langDisplay
        else -> {
            isFallback = true
            "$fallbackIndex"
        }
    }

    val labeled = when {
        isFallback -> base
        isAudioDescription && !base.contains("AD", ignoreCase = false) &&
            !base.contains("description", ignoreCase = true) -> "$base (AD)"
        isSdh && !base.contains("SDH", ignoreCase = true) -> "$base (SDH)"
        else -> base
    }
    return labeled to isFallback
}

@OptIn(UnstableApi::class)
internal fun applyReelsAudioPreference(
    player: Player,
    audioPref: String,
    clearOverrides: Boolean,
    preserveManualOverrideIfAuto: Boolean = false,
) {
    val builder = player.trackSelectionParameters.buildUpon()
    if (audioPref.isBlank() || audioPref == SourcePreferences.REELS_TRACK_AUTO) {
        if (clearOverrides || !preserveManualOverrideIfAuto) {
            builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        }
        builder.setPreferredAudioLanguages()
    } else {
        val currentAudioOverrideLang = currentOverrideLanguage(player, C.TRACK_TYPE_AUDIO)
        if (clearOverrides ||
            (
                hasOverrideOfType(player, C.TRACK_TYPE_AUDIO) &&
                    currentAudioOverrideLang != normalizeTrackLanguage(audioPref)
                )
        ) {
            builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        }
        builder.setPreferredAudioLanguages(audioPref)
    }
    val updated = builder.build()
    if (updated != player.trackSelectionParameters) {
        player.trackSelectionParameters = updated
    }
}

@OptIn(UnstableApi::class)
internal fun applyReelsTextPreference(
    player: Player,
    textPref: String,
    clearOverrides: Boolean,
    preserveManualOverrideIfAuto: Boolean = false,
) {
    val builder = player.trackSelectionParameters.buildUpon()
    when {
        textPref == SourcePreferences.REELS_TRACK_OFF -> {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            builder.setPreferredTextLanguages()
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
        textPref.isBlank() || textPref == SourcePreferences.REELS_TRACK_AUTO -> {
            if (clearOverrides || !preserveManualOverrideIfAuto) {
                builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            }
            builder.setPreferredTextLanguages()
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        }
        else -> {
            val currentTextOverrideLang = currentOverrideLanguage(player, C.TRACK_TYPE_TEXT)
            if (clearOverrides ||
                (
                    hasOverrideOfType(player, C.TRACK_TYPE_TEXT) &&
                        currentTextOverrideLang != normalizeTrackLanguage(textPref)
                    )
            ) {
                builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            }
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setPreferredTextLanguages(textPref)
        }
    }
    val updated = builder.build()
    if (updated != player.trackSelectionParameters) {
        player.trackSelectionParameters = updated
    }
}

@OptIn(UnstableApi::class)
private fun hasOverrideOfType(player: Player, trackType: Int): Boolean =
    player.trackSelectionParameters.overrides.values.any { it.type == trackType }

@OptIn(UnstableApi::class)
private fun currentOverrideLanguage(player: Player, trackType: Int): String? {
    val overrides = player.trackSelectionParameters.overrides
    val group = player.currentTracks.groups.firstOrNull { candidate ->
        candidate.type == trackType && overrides.containsKey(candidate.mediaTrackGroup)
    } ?: return null
    val trackIndex = overrides[group.mediaTrackGroup]?.trackIndices?.firstOrNull() ?: return null
    return normalizeTrackLanguage(group.getTrackFormat(trackIndex).language)
}

@OptIn(UnstableApi::class)
internal fun applyReelsTrackCommand(
    player: Player,
    command: ReelsTrackSelectionCommand,
) {
    val builder = player.trackSelectionParameters.buildUpon()
    val groups = player.currentTracks.groups
    when (command) {
        is ReelsTrackSelectionCommand.SelectAudioAuto -> {
            builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            builder.setPreferredAudioLanguages()
        }
        is ReelsTrackSelectionCommand.SelectAudioTrack -> {
            val group = groups.getOrNull(command.groupIndex) ?: return
            if (group.type != C.TRACK_TYPE_AUDIO || command.trackIndex !in 0 until group.length) return
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, command.trackIndex))
            normalizeTrackLanguage(group.getTrackFormat(command.trackIndex).language)
                ?.let { builder.setPreferredAudioLanguages(it) }
                ?: builder.setPreferredAudioLanguages()
        }
        is ReelsTrackSelectionCommand.SelectTextAuto -> {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            builder.setPreferredTextLanguages()
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        }
        is ReelsTrackSelectionCommand.DisableText -> {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            builder.setPreferredTextLanguages()
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
        is ReelsTrackSelectionCommand.SelectTextTrack -> {
            val group = groups.getOrNull(command.groupIndex) ?: return
            if (group.type != C.TRACK_TYPE_TEXT || command.trackIndex !in 0 until group.length) return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, command.trackIndex))
            normalizeTrackLanguage(group.getTrackFormat(command.trackIndex).language)
                ?.let { builder.setPreferredTextLanguages(it) }
                ?: builder.setPreferredTextLanguages()
        }
    }
    player.trackSelectionParameters = builder.build()
}

internal fun spannedToSubtitleAnnotatedString(rawText: CharSequence): AnnotatedString {
    val text = rawText.toString().trim()
    if (text.isEmpty()) return AnnotatedString("")
    if (rawText !is Spanned) return AnnotatedString(text)

    val startOffset = rawText.indexOf(text).coerceAtLeast(0)
    val endOffset = (startOffset + text.length).coerceAtMost(rawText.length)
    return buildAnnotatedString {
        append(text)
        rawText.getSpans(startOffset, endOffset, StyleSpan::class.java).forEach { span ->
            val s = (rawText.getSpanStart(span) - startOffset).coerceIn(0, text.length)
            val e = (rawText.getSpanEnd(span) - startOffset).coerceIn(0, text.length)
            if (s < e) {
                when (span.style) {
                    Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, e)
                    Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, e)
                    Typeface.BOLD_ITALIC -> addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                        s,
                        e,
                    )
                }
            }
        }
        rawText.getSpans(startOffset, endOffset, UnderlineSpan::class.java).forEach { span ->
            val s = (rawText.getSpanStart(span) - startOffset).coerceIn(0, text.length)
            val e = (rawText.getSpanEnd(span) - startOffset).coerceIn(0, text.length)
            if (s < e) {
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), s, e)
            }
        }
    }
}
