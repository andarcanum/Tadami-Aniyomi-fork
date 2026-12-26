package tachiyomi.data.achievement.rules

import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.achievement.rule.AchievementRule
import tachiyomi.domain.achievement.rule.RuleContext
import tachiyomi.domain.achievement.rule.RuleResult
import java.time.Instant
import java.time.ZoneId

/**
 * Rules for the 5 permanent secret achievements introduced in Winter Edition I (2026–2027).
 */
class WinterFeatureSecretRule(
    override val achievementId: String,
    private val targetFeature: AchievementEvent.Feature,
) : AchievementRule {

    override suspend fun evaluateDelta(
        event: AchievementEvent,
        currentProgress: Int,
        context: RuleContext,
    ): RuleResult {
        if (event is AchievementEvent.FeatureUsed && event.feature == targetFeature && currentProgress < 1) {
            return RuleResult.Update(1)
        }
        return RuleResult.NoChange
    }

    override suspend fun evaluateFull(context: RuleContext): Int = 0
}

class WinterWarmBreathRule :
    AchievementRule by WinterFeatureSecretRule(
        achievementId = "winter_warm_breath",
        targetFeature = AchievementEvent.Feature.WINTER_FROST_PEEK,
    )

class WinterBellRingerRule :
    AchievementRule by WinterFeatureSecretRule(
        achievementId = "winter_bell_ringer",
        targetFeature = AchievementEvent.Feature.WINTER_GLOBE_CHIME,
    )

class WinterTriptychRule :
    AchievementRule by WinterFeatureSecretRule(
        achievementId = "winter_triptych",
        targetFeature = AchievementEvent.Feature.WINTER_TRIPTYCH_COMPLETE,
    )

class WinterHearthKeeperRule :
    AchievementRule by WinterFeatureSecretRule(
        achievementId = "winter_hearth_keeper",
        targetFeature = AchievementEvent.Feature.WINTER_HEARTH_PRESERVED,
    )

/**
 * Unlocks when reading a manga/novel chapter or watching an episode between 00:00 and 03:59 local time.
 */
class WinterNightKeeperRule(
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : AchievementRule {
    override val achievementId: String = "winter_night_keeper"

    override suspend fun evaluateDelta(
        event: AchievementEvent,
        currentProgress: Int,
        context: RuleContext,
    ): RuleResult {
        if (currentProgress >= 1) return RuleResult.NoChange
        val isMediaEvent = event is AchievementEvent.ChapterRead ||
            event is AchievementEvent.NovelChapterRead ||
            event is AchievementEvent.EpisodeWatched

        if (isMediaEvent) {
            val hour = Instant.ofEpochMilli(event.timestamp).atZone(zoneId).hour
            if (hour in 0..3) {
                return RuleResult.Update(1)
            }
        }
        return RuleResult.NoChange
    }

    override suspend fun evaluateFull(context: RuleContext): Int = 0
}
