package eu.kanade.presentation.library.components

internal fun shouldShowContinueViewingAction(
    hasContinueAction: Boolean,
    remainingCount: Long,
): Boolean {
    return hasContinueAction && remainingCount > 0L
}

internal fun hasVisibleAuroraLibraryBadge(
    downloadCount: Long,
    remainingCount: Long,
    showUnreadBadge: Boolean,
    isLocal: Boolean,
    sourceLanguage: String,
): Boolean {
    return downloadCount > 0L ||
        (showUnreadBadge && remainingCount > 0L) ||
        isLocal ||
        sourceLanguage.isNotBlank()
}
