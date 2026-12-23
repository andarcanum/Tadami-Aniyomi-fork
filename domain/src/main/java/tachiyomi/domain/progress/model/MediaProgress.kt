package tachiyomi.domain.progress.model

enum class ConsumptionLifecycle {
    NotStarted,
    InProgress,
    CaughtUp,
    Completed,
}

enum class ResumeKind {
    InProgress,
    NextUnread,
    StartFirst,
    RereadLast,
}

data class ResumeTarget(
    val itemId: Long,
    val number: Double,
    val name: String,
    val kind: ResumeKind,
    val itemFraction: Float? = null,
) {
    val isRecognizedNumber: Boolean
        get() = number.isFinite() && number >= 0.0
}

data class ProgressUnit(
    val id: Long,
    val number: Double,
    val name: String,
    val sourceOrder: Long,
    val isCompleted: Boolean,
    val itemFraction: Float? = null,
) {
    val isInProgress: Boolean
        get() = !isCompleted && (itemFraction ?: 0f) > 0f
}

data class HistoryAnchor(
    val itemId: Long,
    val readAtMillis: Long,
) {
    val isValid: Boolean
        get() = readAtMillis > 0L
}

data class BookAnchor(
    val enabled: Boolean,
    val lastChapterId: Long?,
    val charOffset: Long,
    val totalChars: Long,
) {
    val fraction: Float?
        get() = if (enabled && totalChars > 0L) {
            (charOffset.toFloat() / totalChars.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

data class MediaProgressSummary(
    val completedCount: Int,
    val totalCount: Int,
    val inProgressCount: Int,
    val activeItem: ResumeTarget?,
    val effectivePercent: Float?,
    val lifecycle: ConsumptionLifecycle,
) {
    val hasStarted: Boolean
        get() = lifecycle != ConsumptionLifecycle.NotStarted

    val hasCompletedProgress: Boolean
        get() = completedCount > 0

    val isAllCompleted: Boolean
        get() = totalCount > 0 && completedCount >= totalCount
}

/**
 * Shared canonical reading-order comparator for chapters/episodes across all media types.
 *
 * Recognized numbers (`>= 0`) are ordered ascending before unrecognized ones (`< 0`), and
 * ties/unrecognized items fall back to `sourceOrder DESC` (since source list index `0` is newest)
 * then `id ASC`.
 */
fun <T> canonicalReadingOrderComparator(
    numberSelector: (T) -> Double,
    sourceOrderSelector: (T) -> Long,
    idSelector: (T) -> Long,
): Comparator<T> = Comparator { a, b ->
    val numA = numberSelector(a)
    val numB = numberSelector(b)
    val recA = numA.isFinite() && numA >= 0.0
    val recB = numB.isFinite() && numB >= 0.0
    when {
        recA && recB -> {
            val cmp = numA.compareTo(numB)
            if (cmp != 0) return@Comparator cmp
        }
        recA != recB -> return@Comparator if (recA) -1 else 1
    }
    val orderCmp = sourceOrderSelector(b).compareTo(sourceOrderSelector(a))
    if (orderCmp != 0) return@Comparator orderCmp
    idSelector(a).compareTo(idSelector(b))
}

object ResolveMediaProgress {

    fun resolve(
        sortedUnits: List<ProgressUnit>,
        lastHistory: HistoryAnchor? = null,
        bookAnchor: BookAnchor? = null,
        isEntryFinishedStatus: Boolean = false,
    ): MediaProgressSummary {
        if (sortedUnits.isEmpty()) {
            val bookFraction = bookAnchor?.fraction
            val bookStarted = bookAnchor?.enabled == true && bookAnchor.charOffset > 0L
            return MediaProgressSummary(
                completedCount = 0,
                totalCount = 0,
                inProgressCount = if (bookStarted) 1 else 0,
                activeItem = null,
                effectivePercent = bookFraction?.takeIf { it > 0f },
                lifecycle = if (bookStarted) ConsumptionLifecycle.InProgress else ConsumptionLifecycle.NotStarted,
            )
        }

        val totalCount = sortedUnits.size
        val completedCount = sortedUnits.count { it.isCompleted }
        val validHistory = lastHistory?.takeIf { it.isValid }
        val historyIndex = validHistory?.let { anchor ->
            sortedUnits.indexOfFirst { it.id == anchor.itemId }.takeIf { it >= 0 }
        }

        val inProgressCount = sortedUnits.count { unit ->
            unit.isInProgress || (historyIndex != null && sortedUnits[historyIndex].id == unit.id && !unit.isCompleted)
        }

        val activeItem = resolveActiveTarget(
            sortedUnits = sortedUnits,
            completedCount = completedCount,
            totalCount = totalCount,
            historyIndex = historyIndex,
            bookAnchor = bookAnchor,
        )

        val bookFraction = if (bookAnchor?.enabled == true && bookAnchor.totalChars > 0L) {
            bookAnchor.fraction
        } else {
            null
        }
        val activeFraction = activeItem
            ?.takeIf { it.kind == ResumeKind.InProgress }
            ?.itemFraction
            ?.coerceIn(0f, 0.99f)
            ?: 0f
        val effectivePercent = when {
            bookFraction != null -> bookFraction.takeIf { it > 0f || completedCount > 0 }
            completedCount > 0 || activeFraction > 0f ->
                ((completedCount.toFloat() + activeFraction) / totalCount.toFloat()).coerceIn(0f, 1f)
            else -> null
        }

        val hasAnyStart = completedCount > 0 ||
            inProgressCount > 0 ||
            historyIndex != null ||
            (bookAnchor?.enabled == true && bookAnchor.charOffset > 0L)
        val lifecycle = when {
            completedCount >= totalCount && isEntryFinishedStatus -> ConsumptionLifecycle.Completed
            completedCount >= totalCount -> ConsumptionLifecycle.CaughtUp
            hasAnyStart -> ConsumptionLifecycle.InProgress
            else -> ConsumptionLifecycle.NotStarted
        }

        return MediaProgressSummary(
            completedCount = completedCount,
            totalCount = totalCount,
            inProgressCount = inProgressCount,
            activeItem = activeItem,
            effectivePercent = effectivePercent,
            lifecycle = lifecycle,
        )
    }

    private fun resolveActiveTarget(
        sortedUnits: List<ProgressUnit>,
        completedCount: Int,
        totalCount: Int,
        historyIndex: Int?,
        bookAnchor: BookAnchor?,
    ): ResumeTarget? {
        if (bookAnchor?.enabled == true && bookAnchor.lastChapterId != null) {
            val bookUnit = sortedUnits.firstOrNull { it.id == bookAnchor.lastChapterId }
            if (bookUnit != null) {
                return ResumeTarget(
                    itemId = bookUnit.id,
                    number = bookUnit.number,
                    name = bookUnit.name,
                    kind = ResumeKind.InProgress,
                    itemFraction = bookAnchor.fraction,
                )
            }
        }

        if (historyIndex != null) {
            val historyUnit = sortedUnits[historyIndex]
            if (!historyUnit.isCompleted) {
                return ResumeTarget(
                    itemId = historyUnit.id,
                    number = historyUnit.number,
                    name = historyUnit.name,
                    kind = ResumeKind.InProgress,
                    itemFraction = historyUnit.itemFraction,
                )
            }
            sortedUnits.drop(historyIndex + 1).firstOrNull { !it.isCompleted }?.let { next ->
                return ResumeTarget(
                    itemId = next.id,
                    number = next.number,
                    name = next.name,
                    kind = ResumeKind.NextUnread,
                    itemFraction = next.itemFraction,
                )
            }
            if (completedCount < totalCount) {
                sortedUnits.firstOrNull { !it.isCompleted }?.let { next ->
                    return ResumeTarget(
                        itemId = next.id,
                        number = next.number,
                        name = next.name,
                        kind = ResumeKind.NextUnread,
                        itemFraction = next.itemFraction,
                    )
                }
            }
            return ResumeTarget(
                itemId = historyUnit.id,
                number = historyUnit.number,
                name = historyUnit.name,
                kind = ResumeKind.RereadLast,
                itemFraction = 1f,
            )
        }

        sortedUnits.firstOrNull { it.isInProgress }?.let { inProgress ->
            return ResumeTarget(
                itemId = inProgress.id,
                number = inProgress.number,
                name = inProgress.name,
                kind = ResumeKind.InProgress,
                itemFraction = inProgress.itemFraction,
            )
        }

        val lastCompletedIndex = sortedUnits.indexOfLast { it.isCompleted }
        if (lastCompletedIndex >= 0) {
            sortedUnits.drop(lastCompletedIndex + 1).firstOrNull { !it.isCompleted }?.let { next ->
                return ResumeTarget(
                    itemId = next.id,
                    number = next.number,
                    name = next.name,
                    kind = ResumeKind.NextUnread,
                    itemFraction = next.itemFraction,
                )
            }
            sortedUnits.firstOrNull { !it.isCompleted }?.let { next ->
                return ResumeTarget(
                    itemId = next.id,
                    number = next.number,
                    name = next.name,
                    kind = ResumeKind.NextUnread,
                    itemFraction = next.itemFraction,
                )
            }
            val lastCompleted = sortedUnits[lastCompletedIndex]
            return ResumeTarget(
                itemId = lastCompleted.id,
                number = lastCompleted.number,
                name = lastCompleted.name,
                kind = ResumeKind.RereadLast,
                itemFraction = 1f,
            )
        }

        return sortedUnits.firstOrNull()?.let { first ->
            ResumeTarget(
                itemId = first.id,
                number = first.number,
                name = first.name,
                kind = ResumeKind.StartFirst,
                itemFraction = first.itemFraction,
            )
        }
    }
}
