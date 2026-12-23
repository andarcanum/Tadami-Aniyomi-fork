package tachiyomi.domain.progress.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MediaProgressTest {

    @Test
    fun `mid chapter 49 with 48 read reports 48 completed and 49 active`() {
        val units = (1..100).map { n ->
            ProgressUnit(
                id = n.toLong(),
                number = n.toDouble(),
                name = "Ch $n",
                sourceOrder = (100 - n).toLong(),
                isCompleted = n <= 48,
                itemFraction = if (n == 49) 0.5f else null,
            )
        }
        val summary = ResolveMediaProgress.resolve(
            sortedUnits = units,
            lastHistory = HistoryAnchor(itemId = 49L, readAtMillis = 1000L),
        )

        assertEquals(48, summary.completedCount)
        assertEquals(100, summary.totalCount)
        assertEquals(1, summary.inProgressCount)
        assertEquals(49L, summary.activeItem?.itemId)
        assertEquals(49.0, summary.activeItem?.number)
        assertEquals(ResumeKind.InProgress, summary.activeItem?.kind)
        assertEquals(ConsumptionLifecycle.InProgress, summary.lifecycle)
        assertTrue(summary.hasStarted)
    }

    @Test
    fun `completed history chapter 48 advances to unread 49 instead of repeating 48`() {
        val units = listOf(
            ProgressUnit(1, 1.0, "Ch 1", 2, isCompleted = false),
            ProgressUnit(48, 48.0, "Ch 48", 1, isCompleted = true),
            ProgressUnit(49, 49.0, "Ch 49", 0, isCompleted = false),
        )
        val summary = ResolveMediaProgress.resolve(
            sortedUnits = units,
            lastHistory = HistoryAnchor(itemId = 48L, readAtMillis = 5000L),
        )

        assertEquals(49L, summary.activeItem?.itemId)
        assertEquals(ResumeKind.NextUnread, summary.activeItem?.kind)
    }

    @Test
    fun `reset history with readAt 0 is ignored`() {
        val units = listOf(
            ProgressUnit(1, 1.0, "Ch 1", 1, isCompleted = false),
            ProgressUnit(2, 2.0, "Ch 2", 0, isCompleted = false),
        )
        val summary = ResolveMediaProgress.resolve(
            sortedUnits = units,
            lastHistory = HistoryAnchor(itemId = 2L, readAtMillis = 0L),
        )

        assertEquals(1L, summary.activeItem?.itemId)
        assertEquals(ResumeKind.StartFirst, summary.activeItem?.kind)
        assertFalse(summary.hasStarted)
    }

    @Test
    fun `first chapter in progress marks entry started even with zero completed`() {
        val units = listOf(
            ProgressUnit(1, 1.0, "Ch 1", 1, isCompleted = false, itemFraction = 0.25f),
            ProgressUnit(2, 2.0, "Ch 2", 0, isCompleted = false),
        )
        val summary = ResolveMediaProgress.resolve(units)

        assertEquals(0, summary.completedCount)
        assertEquals(1, summary.inProgressCount)
        assertEquals(1L, summary.activeItem?.itemId)
        assertEquals(ConsumptionLifecycle.InProgress, summary.lifecycle)
        assertTrue(summary.hasStarted)
    }

    @Test
    fun `unrecognized negative chapter numbers sort after recognized chapters`() {
        val units = listOf(
            ProgressUnit(10, -1.0, "Extra", 1, isCompleted = false),
            ProgressUnit(2, 2.0, "Ch 2", 2, isCompleted = false),
            ProgressUnit(1, 1.0, "Ch 1", 3, isCompleted = false),
            ProgressUnit(11, -1.0, "Afterword", 0, isCompleted = false),
        )
        val sorted = units.sortedWith(
            canonicalReadingOrderComparator(
                numberSelector = { it.number },
                sourceOrderSelector = { it.sourceOrder },
                idSelector = { it.id },
            ),
        )

        assertEquals(listOf(1L, 2L, 10L, 11L), sorted.map { it.id })
    }

    @Test
    fun `book anchor wins over chapter heuristic`() {
        val units = listOf(
            ProgressUnit(1, 1.0, "Ch 1", 2, isCompleted = true),
            ProgressUnit(2, 2.0, "Ch 2", 1, isCompleted = false),
            ProgressUnit(3, 3.0, "Ch 3", 0, isCompleted = false),
        )
        val summary = ResolveMediaProgress.resolve(
            sortedUnits = units,
            lastHistory = HistoryAnchor(itemId = 1L, readAtMillis = 100L),
            bookAnchor = BookAnchor(enabled = true, lastChapterId = 3L, charOffset = 500L, totalChars = 1000L),
        )

        assertEquals(3L, summary.activeItem?.itemId)
        assertEquals(ResumeKind.InProgress, summary.activeItem?.kind)
        assertEquals(0.5f, summary.effectivePercent)
    }
}
