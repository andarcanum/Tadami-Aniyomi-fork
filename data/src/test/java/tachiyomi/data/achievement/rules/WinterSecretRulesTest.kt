package tachiyomi.data.achievement.rules

import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.achievement.rule.RuleContext
import tachiyomi.domain.achievement.rule.RuleResult
import java.time.LocalDateTime
import java.time.ZoneOffset

class WinterSecretRulesTest {

    private val context: RuleContext = mockk()
    private val utc = ZoneOffset.UTC

    private fun tsUtc(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).toInstant(utc).toEpochMilli()

    @Test
    fun `feature secret rules trigger only on matching feature and before unlock`() {
        runTest {
            val cases = listOf(
                WinterWarmBreathRule() to AchievementEvent.Feature.WINTER_FROST_PEEK,
                WinterBellRingerRule() to AchievementEvent.Feature.WINTER_GLOBE_CHIME,
                WinterTriptychRule() to AchievementEvent.Feature.WINTER_TRIPTYCH_COMPLETE,
                WinterHearthKeeperRule() to AchievementEvent.Feature.WINTER_HEARTH_PRESERVED,
            )
            for ((rule, feature) in cases) {
                rule.evaluateDelta(
                    AchievementEvent.FeatureUsed(feature),
                    currentProgress = 0,
                    context = context,
                ) shouldBe RuleResult.Update(1)

                rule.evaluateDelta(
                    AchievementEvent.FeatureUsed(feature),
                    currentProgress = 1,
                    context = context,
                ) shouldBe RuleResult.NoChange

                rule.evaluateDelta(
                    AchievementEvent.FeatureUsed(AchievementEvent.Feature.SEARCH),
                    currentProgress = 0,
                    context = context,
                ) shouldBe RuleResult.NoChange

                rule.evaluateFull(context) shouldBe 0
            }
        }
    }

    @Test
    fun `night keeper triggers strictly within 00_00 to 03_59 inclusive`() {
        runTest {
            val rule = WinterNightKeeperRule(zoneId = utc)

            // 23:59 -> outside
            rule.evaluateDelta(
                AchievementEvent.ChapterRead(1L, 1, tsUtc(2027, 1, 2, 23, 59)),
                0,
                context,
            ) shouldBe RuleResult.NoChange

            // 00:00 -> inside
            rule.evaluateDelta(
                AchievementEvent.ChapterRead(1L, 1, tsUtc(2027, 1, 3, 0, 0)),
                0,
                context,
            ) shouldBe RuleResult.Update(1)

            // 03:59 -> inside (Novel & Anime events too)
            rule.evaluateDelta(
                AchievementEvent.NovelChapterRead(1L, 1, tsUtc(2027, 1, 3, 3, 59)),
                0,
                context,
            ) shouldBe RuleResult.Update(1)
            rule.evaluateDelta(
                AchievementEvent.EpisodeWatched(1L, 1, tsUtc(2027, 1, 3, 2, 15)),
                0,
                context,
            ) shouldBe RuleResult.Update(1)

            // 04:00 -> outside
            rule.evaluateDelta(
                AchievementEvent.ChapterRead(1L, 1, tsUtc(2027, 1, 3, 4, 0)),
                0,
                context,
            ) shouldBe RuleResult.NoChange

            // Already unlocked -> NoChange even at 01:00
            rule.evaluateDelta(
                AchievementEvent.ChapterRead(1L, 1, tsUtc(2027, 1, 3, 1, 0)),
                1,
                context,
            ) shouldBe RuleResult.NoChange
        }
    }
}
