package eu.kanade.tachiyomi.data.backup

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.create.creators.AchievementBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupAchievement
import eu.kanade.tachiyomi.data.backup.models.BackupDayActivity
import eu.kanade.tachiyomi.data.backup.models.BackupUserProfile
import eu.kanade.tachiyomi.data.backup.restore.restorers.AchievementRestorer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.data.achievement.ActivityDataRepositoryImpl
import tachiyomi.data.achievement.UnlockableManager
import tachiyomi.data.achievement.UserProfileManager
import tachiyomi.data.achievement.UserProfileRepositoryImpl
import tachiyomi.data.achievement.database.AchievementsDatabase
import tachiyomi.data.achievement.repository.AchievementRepositoryImpl
import tachiyomi.domain.achievement.model.Achievement
import tachiyomi.domain.achievement.model.AchievementCategory
import tachiyomi.domain.achievement.model.AchievementProgress
import tachiyomi.domain.achievement.model.AchievementType
import tachiyomi.domain.achievement.model.Reward
import tachiyomi.domain.achievement.model.RewardType
import tachiyomi.domain.achievement.model.UserProfile
import tachiyomi.domain.achievement.repository.AchievementRepository
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import tachiyomi.db.achievement.AchievementsDatabase as SqlDelightAchievementsDatabase

/**
 * Integration tests for achievement backup/restore cycle.
 * Tests end-to-end scenarios including:
 * - Full backup creation
 * - Restore with merging
 * - Backward compatibility (legacy format)
 * - Data integrity after restore
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class AchievementBackupRestoreIntegrationTest {

    private lateinit var context: Context
    private lateinit var driver: JdbcSqliteDriver
    private lateinit var database: AchievementsDatabase
    private lateinit var achievementRepository: AchievementRepositoryImpl
    private lateinit var activityRepository: ActivityDataRepositoryImpl
    private lateinit var userProfileRepository: UserProfileRepositoryImpl
    private lateinit var userProfileManager: UserProfileManager
    private lateinit var unlockableManager: UnlockableManager
    private lateinit var backupCreator: AchievementBackupCreator
    private lateinit var restorer: AchievementRestorer
    private lateinit var memorial: tachiyomi.data.easteregg.crystal.CrystalMemorialRepositoryImpl

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()

        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SqlDelightAchievementsDatabase.Schema.create(driver)
        database = AchievementsDatabase(driver)

        achievementRepository = AchievementRepositoryImpl(database)
        activityRepository = ActivityDataRepositoryImpl(database)
        userProfileRepository = UserProfileRepositoryImpl(database)
        userProfileManager = UserProfileManager(userProfileRepository)
        val treasuryPrefs = context.getSharedPreferences(
            "achievement_unlockables_test",
            Context.MODE_PRIVATE,
        )
        unlockableManager = UnlockableManager(treasuryPrefs, userProfileManager)

        memorial = tachiyomi.data.easteregg.crystal.CrystalMemorialRepositoryImpl(database, { granted ->
            tachiyomi.domain.easteregg.crystal.CrystalMemorialIds.REWARDS.forEach { id ->
                if (granted) unlockableManager.setUnlockableUnlocked(id) else unlockableManager.removeUnlockable(id)
            }
        })

        // Note: AchievementBackupCreator requires more dependencies, simplified version for testing
        restorer = AchievementRestorer(
            achievementRepository = achievementRepository,
            activityDataRepository = activityRepository,
            userProfileRepository = userProfileRepository,
            userProfileManager = userProfileManager,
            unlockableManager = unlockableManager,
            memorialRepository = memorial,
        )
    }

    @Test
    fun crystalReceiptRestoresSixItemsWithoutReplayingXp() = runTest {
        val ids = tachiyomi.domain.easteregg.crystal.CrystalMemorialIds
        val definition = tachiyomi.domain.achievement.model.Achievement(
            id = ids.GRANT_KEY,
            type = tachiyomi.domain.achievement.model.AchievementType.EVENT,
            category = tachiyomi.domain.achievement.model.AchievementCategory.SECRET,
            threshold = 1,
            points = 999,
            title = "Crystal",
            rewards = ids.REWARDS.map { id ->
                tachiyomi.domain.achievement.model.Reward(
                    tachiyomi.domain.achievement.model.RewardType.SPECIAL,
                    id,
                    title = id,
                )
            },
        )
        achievementRepository.insertAchievement(definition)
        val eligible = memorial.makeEligible(tachiyomi.domain.easteregg.crystal.CrystalEligibilityReason.RELEASE)
        memorial.completeMemorial(eligible.generation)
        val snapshot = memorial.snapshotForBackup()
        val record = eu.kanade.tachiyomi.data.backup.models.BackupCrystalMemorial.fromState(snapshot.state)
        val profile = BackupUserProfile.fromUserProfile(snapshot.profile!!)
        val entry = BackupAchievement.fromAchievement(definition, snapshot.progress)
        memorial.debugReset()
        userProfileManager.addXP(5000)
        repeat(2) { restorer.restoreAchievements(listOf(entry), profile, emptyList(), backupCrystalMemorial = record) }
        assertEquals(5999, userProfileManager.getCurrentProfile().totalXP)
        assertTrue(memorial.getState().isGranted)
        ids.REWARDS.forEach { id -> assertTrue(unlockableManager.isUnlockableUnlocked(id)) }
        assertTrue(userProfileManager.getCurrentProfile().titles.isEmpty())
    }

    @Test
    fun nativeExportUsesCoherentReceiptEvenWhenGrantOccursAfterCatalogRead() = runTest {
        val ids = tachiyomi.domain.easteregg.crystal.CrystalMemorialIds
        val definition = tachiyomi.domain.achievement.model.Achievement(
            id = ids.GRANT_KEY,
            type = tachiyomi.domain.achievement.model.AchievementType.EVENT,
            category = tachiyomi.domain.achievement.model.AchievementCategory.SECRET,
            threshold = 1,
            points = 999,
            title = "Crystal",
            rewards = ids.REWARDS.map { id ->
                tachiyomi.domain.achievement.model.Reward(
                    tachiyomi.domain.achievement.model.RewardType.SPECIAL,
                    id,
                    title = id,
                )
            },
        )
        achievementRepository.insertAchievement(definition)
        val duringGrant = object : AchievementRepository by achievementRepository {
            override fun getAllProgress() = kotlinx.coroutines.flow.flow {
                val previous = achievementRepository.getAllProgress().first()
                val state = memorial.makeEligible(tachiyomi.domain.easteregg.crystal.CrystalEligibilityReason.RELEASE)
                memorial.completeMemorial(state.generation)
                emit(previous)
            }
        }
        backupCreator = AchievementBackupCreator(
            achievementRepository = duringGrant,
            activityDataRepository = activityRepository,
            achievementsDatabase = database,
            getLibraryManga = io.mockk.mockk(), getLibraryAnime = io.mockk.mockk(),
            getTotalReadDuration = io.mockk.mockk(),
            getTracksPerManga = io.mockk.mockk(),
            getAnimeTracks = io.mockk.mockk(),
            mangaDownloadManager = io.mockk.mockk(),
            animeDownloadManager = io.mockk.mockk(),
            getEpisodesByAnimeId = io.mockk.mockk(),
            trackerManager = io.mockk.mockk(), preferences = io.mockk.mockk(), memorialRepository = memorial,
        )
        val result =
            backupCreator(eu.kanade.tachiyomi.data.backup.create.BackupOptions(achievements = true, stats = false))
        assertEquals(999, result.userProfile?.totalXP)
        assertEquals(999, result.crystalMemorial?.grantedXp)
        assertTrue(result.achievements.single { it.id == ids.GRANT_KEY }.isUnlocked)
        val excluded =
            backupCreator(eu.kanade.tachiyomi.data.backup.create.BackupOptions(achievements = false, stats = false))
        assertNull(excluded.crystalMemorial)
        assertNull(excluded.userProfile)
        assertTrue(excluded.achievements.isEmpty())
    }

    @After
    fun teardown() {
        driver.close()
    }

    @Test
    fun `full backup and restore cycle preserves data`() {
        runTest {
            // Setup initial data
            val achievement = createTestAchievement("test_1")
            val progress = createTestProgress("test_1", unlocked = true)

            achievementRepository.insertAchievement(achievement)
            achievementRepository.insertOrUpdateProgress(progress)

            val profile = UserProfile.createDefault().copy(
                level = 10,
                totalXP = 5000,
                titles = listOf("Pro", "Master"),
            )
            userProfileRepository.saveProfile(profile)

            // Create backup
            val backupAchievements = listOf(BackupAchievement.fromAchievement(achievement, progress))
            val backupProfile = BackupUserProfile.fromUserProfile(profile)
            val backupActivity = generateTestActivityLog()

            // Clear database to simulate restore to clean state
            achievementRepository.deleteAllAchievements()
            activityRepository.deleteAllActivityData()
            userProfileRepository.deleteProfile("default")

            // Restore
            restorer.restoreAchievements(
                backupAchievements = backupAchievements,
                backupUserProfile = backupProfile,
                backupActivityLog = backupActivity,
                backupStats = null,
            )

            // Verify achievement restored
            val restoredAchievements = achievementRepository.getAll().first()
            assertEquals(1, restoredAchievements.size)
            assertEquals("test_1", restoredAchievements.first().id)

            val restoredProgress = achievementRepository.getProgress("test_1").first()
            assertNotNull(restoredProgress)
            assertTrue(restoredProgress.isUnlocked)

            // Verify profile restored
            val restoredProfile = userProfileRepository.getProfileSync("default")
            assertNotNull(restoredProfile)
            assertEquals(10, restoredProfile.level)
            assertEquals(5000, restoredProfile.totalXP)
            assertEquals(2, restoredProfile.titles.size)

            // Verify activity restored
            val restoredActivity = activityRepository.getActivityData(days = 30).first()
            assertTrue(restoredActivity.isNotEmpty())
        }
    }

    @Test
    fun `restore with merge preserves higher values`() {
        runTest {
            // Existing data in database
            val existingProfile = UserProfile.createDefault().copy(
                level = 15,
                totalXP = 8000,
                titles = listOf("Veteran"),
            )
            userProfileRepository.saveProfile(existingProfile)

            // Backup with lower values
            val backupProfile = UserProfile.createDefault().copy(
                level = 10,
                totalXP = 5000,
                titles = listOf("Newbie", "Pro"),
            )

            // Restore (should merge)
            restorer.restoreAchievements(
                backupAchievements = emptyList(),
                backupUserProfile = BackupUserProfile.fromUserProfile(backupProfile),
                backupActivityLog = emptyList(),
                backupStats = null,
            )

            // Verify merge kept higher values
            val merged = userProfileRepository.getProfileSync("default")
            assertNotNull(merged)
            assertEquals(15, merged.level) // Kept existing (higher)
            assertEquals(8000, merged.totalXP) // Kept existing (higher)
            assertEquals(3, merged.titles.size) // Merged lists: Veteran + Newbie + Pro
            assertTrue(merged.titles.contains("Veteran"))
            assertTrue(merged.titles.contains("Pro"))
        }
    }

    @Test
    fun `legacy backup format restores correctly`() {
        runTest {
            // Create legacy format backup (ProtoNumbers 1-3 only, no detailed metrics)
            val legacyActivity = listOf(
                BackupDayActivity(
                    date = LocalDate.now().toString(),
                    level = 3,
                    type = 1, // READING
                    // Legacy: no chaptersRead, episodesWatched, etc.
                ),
                BackupDayActivity(
                    date = LocalDate.now().minusDays(1).toString(),
                    level = 2,
                    type = 2, // WATCHING
                ),
            )

            // Restore legacy format
            restorer.restoreAchievements(
                backupAchievements = emptyList(),
                backupUserProfile = null,
                backupActivityLog = legacyActivity,
                backupStats = null,
            )

            // Verify data restored (with zero metrics)
            val restored = activityRepository.getActivityData(days = 2).first()
            assertEquals(2, restored.size)

            // Legacy format should restore with default metrics (0)
            val record = database.activityLogQueries
                .getActivityForDate(LocalDate.now().toString())
                .executeAsOneOrNull()

            assertNotNull(record)
            assertEquals(0, record.chapters_read.toInt()) // Default value for legacy format
            assertEquals(0, record.episodes_watched.toInt())
        }
    }

    @Test
    fun `new backup format with detailed metrics restores correctly`() {
        runTest {
            // Create new format backup (ProtoNumbers 1-8)
            val newActivity = listOf(
                BackupDayActivity(
                    date = LocalDate.now().toString(),
                    level = 3,
                    type = 1,
                    chaptersRead = 25,
                    episodesWatched = 10,
                    appOpens = 1,
                    achievementsUnlocked = 2,
                    durationMs = 7200000,
                ),
            )

            // Restore
            restorer.restoreAchievements(
                backupAchievements = emptyList(),
                backupUserProfile = null,
                backupActivityLog = newActivity,
                backupStats = null,
            )

            // Verify all detailed metrics restored
            val record = database.activityLogQueries
                .getActivityForDate(LocalDate.now().toString())
                .executeAsOne()

            assertEquals(25, record.chapters_read.toInt())
            assertEquals(10, record.episodes_watched.toInt())
            assertEquals(1, record.app_opens.toInt())
            assertEquals(2, record.achievements_unlocked.toInt())
            assertEquals(7200000L, record.duration_ms)
        }
    }

    @Test
    fun `achievement progress merge keeps best progress`() {
        runTest {
            // Existing achievement with some progress
            val achievement = createTestAchievement("test_merge")
            achievementRepository.insertAchievement(achievement)

            val existingProgress = createTestProgress("test_merge", unlocked = false).copy(
                progress = 50,
            )
            achievementRepository.insertOrUpdateProgress(existingProgress)

            // Backup with higher progress
            val backupProgress = existingProgress.copy(
                progress = 75, // Higher than existing
            )
            val backup = BackupAchievement.fromAchievement(achievement, backupProgress)

            // Restore
            restorer.restoreAchievements(
                backupAchievements = listOf(backup),
                backupUserProfile = null,
                backupActivityLog = emptyList(),
                backupStats = null,
            )

            // Verify higher progress was kept
            val merged = achievementRepository.getProgress("test_merge").first()
            assertNotNull(merged)
            assertEquals(75, merged.progress)
        }
    }

    @Test
    fun `tier progress is preserved during restore`() {
        runTest {
            val achievement = createTestAchievement("test_tier")
            achievementRepository.insertAchievement(achievement)

            // Backup with tier progress
            val progress = createTestProgress("test_tier", unlocked = true).copy(
                currentTier = 3,
                maxTier = 5,
                tierProgress = 450,
                tierMaxProgress = 500,
            )
            val backup = BackupAchievement.fromAchievement(achievement, progress)

            // Restore
            restorer.restoreAchievements(
                backupAchievements = listOf(backup),
                backupUserProfile = null,
                backupActivityLog = emptyList(),
                backupStats = null,
            )

            // Verify tier data restored
            val restored = achievementRepository.getProgress("test_tier").first()
            assertNotNull(restored)
            assertEquals(3, restored.currentTier)
            assertEquals(5, restored.maxTier)
            assertEquals(450, restored.tierProgress)
            assertEquals(500, restored.tierMaxProgress)
        }
    }

    @Test
    fun `empty backup does not corrupt existing data`() {
        runTest {
            // Setup existing data
            val profile = UserProfile.createDefault().copy(level = 10)
            userProfileRepository.saveProfile(profile)

            // Restore empty backup
            restorer.restoreAchievements(
                backupAchievements = emptyList(),
                backupUserProfile = null,
                backupActivityLog = emptyList(),
                backupStats = null,
            )

            // Verify existing data unchanged
            val existing = userProfileRepository.getProfileSync("default")
            assertNotNull(existing)
            assertEquals(10, existing.level)
        }
    }

    @Test
    fun `restore replays unlockables for unlocked achievements`() {
        runTest {
            // Sanity: prefs start empty (Robolectric shared prefs are isolated per test)
            assertEquals(false, unlockableManager.isUnlockableUnlocked("theme_ONYX_GOLD"))

            // An unlocked secret_onepiece achievement with its canonical reward.
            val achievement = Achievement(
                id = "secret_onepiece",
                type = AchievementType.SECRET,
                category = AchievementCategory.SECRET,
                threshold = 1000,
                points = 500,
                title = "Pirate King",
                rewards = listOf(
                    Reward(
                        type = RewardType.THEME,
                        id = "theme_ONYX_GOLD",
                        title = "Obsidian Gold",
                    ),
                ),
            )
            val progress = AchievementProgress(
                achievementId = "secret_onepiece",
                progress = 1000,
                maxProgress = 1000,
                isUnlocked = true,
                unlockedAt = System.currentTimeMillis(),
                lastUpdated = System.currentTimeMillis(),
            )
            val backup = BackupAchievement.fromAchievement(achievement, progress)

            restorer.restoreAchievements(
                backupAchievements = listOf(backup),
                backupUserProfile = null,
                backupActivityLog = emptyList(),
                backupStats = null,
            )

            // Treasury should now be rehydrated
            assertEquals(true, unlockableManager.isUnlockableUnlocked("theme_ONYX_GOLD"))
        }
    }

    @Test
    fun `restore rehydrates unlockables from merged state`() {
        runTest {
            // Local database starts with an unlocked achievement
            val localAchievement = Achievement(
                id = "local_unlocked_achievement",
                type = AchievementType.SECRET,
                category = AchievementCategory.SECRET,
                threshold = 1,
                points = 100,
                title = "Local Master",
                rewards = listOf(
                    Reward(
                        type = RewardType.THEME,
                        id = "theme_ONYX_GOLD",
                        title = "Gold Theme",
                    ),
                ),
            )
            val localProgress = AchievementProgress(
                achievementId = "local_unlocked_achievement",
                progress = 1,
                maxProgress = 1,
                isUnlocked = true,
                unlockedAt = System.currentTimeMillis(),
                lastUpdated = System.currentTimeMillis(),
            )
            achievementRepository.insertAchievement(localAchievement)
            achievementRepository.insertOrUpdateProgress(localProgress)

            // Preferences (Treasury) start empty
            assertEquals(false, unlockableManager.isUnlockableUnlocked("theme_ONYX_GOLD"))

            // Restore with an empty backup list (no backup achievements present)
            restorer.restoreAchievements(
                backupAchievements = emptyList(),
                backupUserProfile = null,
                backupActivityLog = emptyList(),
                backupStats = null,
            )

            // Treasury should be rehydrated from the local merged state
            assertEquals(true, unlockableManager.isUnlockableUnlocked("theme_ONYX_GOLD"))
        }
    }

    @Test
    fun `restoreActivityLog uses MAX merge and does not overwrite higher local counts`() = runTest {
        val today = LocalDate.now()
        activityRepository.upsertActivityData(
            date = today,
            chaptersRead = 20,
            episodesWatched = 10,
            appOpens = 5,
            achievementsUnlocked = 1,
            durationMs = 1200000L,
        )

        val backupActivity = listOf(
            BackupDayActivity(
                date = today.toString(),
                level = 2,
                type = 2,
                chaptersRead = 5,
                episodesWatched = 15,
                appOpens = 2,
                achievementsUnlocked = 0,
                durationMs = 300000L,
            ),
        )

        restorer.restoreAchievements(
            backupAchievements = emptyList(),
            backupUserProfile = null,
            backupActivityLog = backupActivity,
            backupStats = null,
        )

        val record = database.activityLogQueries.getActivityForDate(today.toString()).executeAsOne()
        assertEquals(20, record.chapters_read.toInt())
        assertEquals(15, record.episodes_watched.toInt())
        assertEquals(5, record.app_opens.toInt())
        assertEquals(1, record.achievements_unlocked.toInt())
        assertEquals(1200000L, record.duration_ms)
    }

    @Test
    fun `restoreActivityLog preserves legacy level greater than zero days`() = runTest {
        val today = LocalDate.now()
        val legacyActivity = listOf(
            BackupDayActivity(
                date = today.toString(),
                level = 3,
                type = 1,
            ),
        )

        restorer.restoreAchievements(
            backupAchievements = emptyList(),
            backupUserProfile = null,
            backupActivityLog = legacyActivity,
            backupStats = null,
        )

        val restored = activityRepository.getActivityData(days = 1).first()
        assertEquals(1, restored.size)
        assertTrue(restored.single().level > 0)
    }

    // Helper methods
    private fun createTestAchievement(id: String): Achievement {
        return Achievement(
            id = id,
            type = AchievementType.QUANTITY,
            category = AchievementCategory.MANGA,
            threshold = 100,
            points = 50,
            title = "Test Achievement",
            description = "Test description",
            badgeIcon = "рџЏ†",
            isHidden = false,
            isSecret = false,
            unlockableId = null,
            version = 1,
            createdAt = System.currentTimeMillis(),
        )
    }

    private fun createTestProgress(achievementId: String, unlocked: Boolean): AchievementProgress {
        return AchievementProgress(
            achievementId = achievementId,
            progress = if (unlocked) 100 else 50,
            maxProgress = 100,
            isUnlocked = unlocked,
            unlockedAt = if (unlocked) System.currentTimeMillis() else null,
            lastUpdated = System.currentTimeMillis(),
        )
    }

    private fun generateTestActivityLog(): List<BackupDayActivity> {
        val activities = mutableListOf<BackupDayActivity>()
        for (i in 0 until 7) {
            activities.add(
                BackupDayActivity(
                    date = LocalDate.now().minusDays(i.toLong()).toString(),
                    level = (i % 4) + 1,
                    type = i % 3,
                    chaptersRead = (i + 1) * 5,
                    episodesWatched = (i + 1) * 2,
                    appOpens = 1,
                    achievementsUnlocked = if (i == 3) 1 else 0,
                    durationMs = (i + 1) * 600000L,
                ),
            )
        }
        return activities
    }
}
