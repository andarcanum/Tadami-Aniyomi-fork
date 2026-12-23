package eu.kanade.presentation.seasonal.winter

import androidx.compose.ui.graphics.Color
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.seasonal.winter.treasury.lockToastMessage
import eu.kanade.presentation.seasonal.winter.treasury.shortLockLabel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class WinterSeasonPolicyTest {

    private fun stats(
        titlesCount: Int = 0,
        chaptersAndEpisodes: Int = 0,
        longestStreak: Int = 0,
        hasAllThreeMedia: Boolean = false,
    ): WinterReaderStats {
        return WinterReaderStats(
            titlesCount = titlesCount,
            chaptersAndEpisodes = chaptersAndEpisodes,
            longestStreak = longestStreak,
            animePct = if (hasAllThreeMedia) 33 else 100,
            mangaPct = if (hasAllThreeMedia) 34 else 0,
            novelPct = if (hasAllThreeMedia) 33 else 0,
            topTitle = "Test title",
            topCoverUrl = null,
            peakHourLabel = "22:00",
            hasAllThreeMedia = hasAllThreeMedia,
        )
    }

    private fun renderTier(
        act: WinterAct = WinterAct.ACT3_HOLIDAYS,
        seasonalEnabled: Boolean = true,
        animatedBgEnabled: Boolean = true,
        isEInk: Boolean = false,
        isPowerSave: Boolean = false,
        isLowBattery: Boolean = false,
        animatorsEnabled: Boolean = true,
    ): WinterRenderTier {
        return resolveWinterRenderTier(
            act = act,
            seasonalEnabled = seasonalEnabled,
            animatedBgEnabled = animatedBgEnabled,
            isEInk = isEInk,
            isPowerSave = isPowerSave,
            isLowBattery = isLowBattery,
            animatorsEnabled = animatorsEnabled,
        )
    }

    @Test
    fun `calendar windows resolve the four winter acts`() {
        assertEquals(WinterAct.OFF, resolveWinterAct(LocalDate.of(2026, 12, 21)))
        assertEquals(WinterAct.ACT1_ANTICIPATION, resolveWinterAct(LocalDate.of(2026, 12, 22)))
        assertEquals(WinterAct.ACT1_ANTICIPATION, resolveWinterAct(LocalDate.of(2026, 12, 30)))
        assertEquals(WinterAct.ACT2_NEW_YEARS_EVE, resolveWinterAct(LocalDate.of(2026, 12, 31)))
        assertEquals(WinterAct.ACT2_NEW_YEARS_EVE, resolveWinterAct(LocalDate.of(2027, 1, 2)))
        assertEquals(WinterAct.ACT3_HOLIDAYS, resolveWinterAct(LocalDate.of(2027, 1, 3)))
        assertEquals(WinterAct.ACT3_HOLIDAYS, resolveWinterAct(LocalDate.of(2027, 1, 14)))
        assertEquals(WinterAct.OFF, resolveWinterAct(LocalDate.of(2027, 1, 15)))
    }

    @Test
    fun `debug act overrides win over the calendar`() {
        val july = LocalDate.of(2027, 7, 15)

        assertEquals(WinterAct.ACT1_ANTICIPATION, resolveWinterAct(july, "ACT1"))
        assertEquals(WinterAct.ACT2_NEW_YEARS_EVE, resolveWinterAct(july, "ACT2"))
        assertEquals(WinterAct.ACT3_HOLIDAYS, resolveWinterAct(july, "ACT3"))
        assertEquals(WinterAct.ACT3_HOLIDAYS, resolveWinterAct(LocalDate.of(2027, 1, 15), "THAW_50"))
        assertEquals(WinterAct.OFF, resolveWinterAct(LocalDate.of(2026, 12, 31), "OFF"))
        assertEquals(WinterAct.ACT2_NEW_YEARS_EVE, resolveWinterAct(LocalDate.of(2026, 12, 31), "AUTO"))
        assertEquals(WinterAct.OFF, resolveWinterAct(july, "NOT_A_REAL_OVERRIDE"))
        assertEquals(WinterAct.ACT1_ANTICIPATION, resolveWinterAct(july, " act1 "))
    }

    @Test
    fun `thaw scale stays full before january 13 and fades across the 48 hour window`() {
        assertEquals(1f, resolveThawScale(LocalDate.of(2026, 12, 22), 12), 0.0001f)
        assertEquals(1f, resolveThawScale(LocalDate.of(2027, 1, 12), 23), 0.0001f)
        assertEquals(1f, resolveThawScale(LocalDate.of(2027, 1, 13), 0), 0.0001f)

        val midpoint = resolveThawScale(LocalDate.of(2027, 1, 13), 12)
        assertTrue(midpoint < 1f)
        assertTrue(midpoint > 0.08f)

        val nextDay = resolveThawScale(LocalDate.of(2027, 1, 14), 0)
        assertTrue(nextDay < midpoint)
        assertTrue(nextDay > 0.08f)

        assertEquals(0.08f, resolveThawScale(LocalDate.of(2027, 1, 14), 23), 0.0001f)
        assertEquals(0f, resolveThawScale(LocalDate.of(2027, 1, 15), 12), 0.0001f)
    }

    @Test
    fun `thaw overrides short-circuit the calendar`() {
        assertEquals(0.5f, resolveThawScale(LocalDate.of(2027, 1, 13), 12, "THAW_50"), 0.0001f)
        assertEquals(0.5f, resolveThawScale(LocalDate.of(2027, 7, 13), 12, "THAW_50"), 0.0001f)
        assertEquals(0f, resolveThawScale(LocalDate.of(2026, 12, 25), 12, "OFF"), 0.0001f)
    }

    @Test
    fun `render tier turns off out of season or when the season is disabled`() {
        assertEquals(WinterRenderTier.OFF, renderTier(act = WinterAct.OFF))
        assertEquals(WinterRenderTier.OFF, renderTier(seasonalEnabled = false))
    }

    @Test
    fun `e ink always uses the static e ink tier`() {
        assertEquals(
            WinterRenderTier.STATIC_EINK,
            renderTier(isEInk = true, isPowerSave = true, isLowBattery = true, animatorsEnabled = false),
        )
    }

    @Test
    fun `power save, low battery and reduced motion use the low power tier`() {
        assertEquals(WinterRenderTier.STATIC_LOW_POWER, renderTier(isPowerSave = true))
        assertEquals(WinterRenderTier.STATIC_LOW_POWER, renderTier(isLowBattery = true))
        assertEquals(WinterRenderTier.STATIC_LOW_POWER, renderTier(animatorsEnabled = false))
    }

    @Test
    fun `disabled aurora animated background no longer freezes winter snowfall`() {
        assertEquals(WinterRenderTier.FULL_ANIMATED, renderTier(animatedBgEnabled = false))
    }

    @Test
    fun `full winter animation requires every signal to be green`() {
        assertEquals(WinterRenderTier.FULL_ANIMATED, renderTier())
    }

    @Test
    fun `snow pause reason explains why snowfall is hidden or paused`() {
        assertEquals(
            WinterSnowPauseReason.NONE,
            resolveWinterSnowPauseReason(
                renderTier = WinterRenderTier.FULL_ANIMATED,
                isEInk = false,
                isPowerSave = false,
                isLowBattery = false,
                animatorsEnabled = true,
                suppressAtmosphere = false,
            ),
        )
        assertEquals(
            WinterSnowPauseReason.EINK,
            resolveWinterSnowPauseReason(
                renderTier = WinterRenderTier.STATIC_EINK,
                isEInk = true,
                isPowerSave = true,
                isLowBattery = true,
                animatorsEnabled = false,
                suppressAtmosphere = true,
            ),
        )
        assertEquals(
            WinterSnowPauseReason.SPECIAL_BACKGROUND,
            resolveWinterSnowPauseReason(
                renderTier = WinterRenderTier.FULL_ANIMATED,
                isEInk = false,
                isPowerSave = false,
                isLowBattery = false,
                animatorsEnabled = true,
                suppressAtmosphere = true,
            ),
        )
        assertEquals(
            WinterSnowPauseReason.POWER_SAVE,
            resolveWinterSnowPauseReason(
                renderTier = WinterRenderTier.STATIC_LOW_POWER,
                isEInk = false,
                isPowerSave = true,
                isLowBattery = true,
                animatorsEnabled = false,
                suppressAtmosphere = false,
            ),
        )
        assertEquals(
            WinterSnowPauseReason.LOW_BATTERY,
            resolveWinterSnowPauseReason(
                renderTier = WinterRenderTier.STATIC_LOW_POWER,
                isEInk = false,
                isPowerSave = false,
                isLowBattery = true,
                animatorsEnabled = false,
                suppressAtmosphere = false,
            ),
        )
        assertEquals(
            WinterSnowPauseReason.REDUCED_MOTION,
            resolveWinterSnowPauseReason(
                renderTier = WinterRenderTier.STATIC_LOW_POWER,
                isEInk = false,
                isPowerSave = false,
                isLowBattery = false,
                animatorsEnabled = false,
                suppressAtmosphere = false,
            ),
        )
    }

    @Test
    fun `legend with all three media wins the kintsugi merit edition`() {
        val result = resolveNengajoDraw(
            stats = stats(titlesCount = 12, chaptersAndEpisodes = 320, longestStreak = 40, hasAllThreeMedia = true),
            year = 2027,
            userSeed = 0,
        )

        assertEquals(NengajoEdition.KINTSUGI, result.edition)
        assertEquals(OmikujiRarity.DAIDAIKICHI, result.rarity)
        assertTrue(result.isMeritAward)
        assertTrue(result.fortuneIndex in WinterCopyCatalog.omikujiFortunesFor(result.rarity).indices)
    }

    @Test
    fun `active streak wins the observatory merit edition`() {
        val result = resolveNengajoDraw(
            stats = stats(titlesCount = 8, chaptersAndEpisodes = 140, longestStreak = 9, hasAllThreeMedia = false),
            year = 2027,
            userSeed = 0,
        )

        assertEquals(NengajoEdition.OBSERVATORY, result.edition)
        assertEquals(OmikujiRarity.DAIKICHI, result.rarity)
        assertTrue(result.isMeritAward)
    }

    @Test
    fun `legend threshold requires all three media`() {
        val result = resolveNengajoDraw(
            stats = stats(titlesCount = 12, chaptersAndEpisodes = 320, longestStreak = 40, hasAllThreeMedia = false),
            year = 2027,
            userSeed = 0,
        )

        assertEquals(NengajoEdition.OBSERVATORY, result.edition)
        assertEquals(OmikujiRarity.DAIKICHI, result.rarity)
        assertTrue(result.isMeritAward)
    }

    @Test
    fun `casual and newbie readers get a deterministic base edition`() {
        val casual = stats(titlesCount = 4, chaptersAndEpisodes = 25, longestStreak = 2)
        val casualFirst = resolveNengajoDraw(casual, year = 2027, userSeed = 77)
        val casualSecond = resolveNengajoDraw(casual, year = 2027, userSeed = 77)

        assertEquals(casualFirst, casualSecond)
        assertFalse(casualFirst.edition.isMeritOnly)
        assertFalse(casualFirst.isMeritAward)
        assertTrue(casualFirst.fortuneIndex in WinterCopyCatalog.omikujiFortunesFor(casualFirst.rarity).indices)

        val newbie = stats()
        val newbieFirst = resolveNengajoDraw(newbie, year = 2027, userSeed = 77)
        val newbieSecond = resolveNengajoDraw(newbie, year = 2027, userSeed = 77)

        assertEquals(newbieFirst, newbieSecond)
        assertFalse(newbieFirst.edition.isMeritOnly)
        assertFalse(newbieFirst.isMeritAward)
        assertTrue(newbieFirst.fortuneIndex in WinterCopyCatalog.omikujiFortunesFor(newbieFirst.rarity).indices)
    }

    @Test
    fun `debug overrides force edition, rarity and profile`() {
        val legend = stats(titlesCount = 12, chaptersAndEpisodes = 320, longestStreak = 40, hasAllThreeMedia = true)

        val overridden = resolveNengajoDraw(
            stats = legend,
            year = 2027,
            userSeed = 0,
            editionOverride = "FUSHIMI",
            rarityOverride = "SHOKICHI",
        )
        assertEquals(NengajoEdition.FUSHIMI, overridden.edition)
        assertEquals(OmikujiRarity.SHOKICHI, overridden.rarity)
        assertTrue(overridden.isMeritAward)

        val forcedLegend = resolveNengajoDraw(
            stats = stats(),
            year = 2027,
            userSeed = 0,
            profileOverride = "LEGEND",
        )
        assertEquals(NengajoEdition.KINTSUGI, forcedLegend.edition)
        assertEquals(OmikujiRarity.DAIDAIKICHI, forcedLegend.rarity)
        assertTrue(forcedLegend.isMeritAward)

        val forcedCasual = resolveNengajoDraw(
            stats = legend,
            year = 2027,
            userSeed = 0,
            profileOverride = "CASUAL",
        )
        assertFalse(forcedCasual.edition.isMeritOnly)
        assertFalse(forcedCasual.isMeritAward)
    }

    @Test
    fun `winter year rolls forward in december and stays put in january`() {
        assertEquals(2027, resolveWinterYearForSeason(LocalDate.of(2026, 12, 22)))
        assertEquals(2027, resolveWinterYearForSeason(LocalDate.of(2027, 1, 3)))
    }

    @Test
    fun `thermal profile follows hue and winter hearth is always warm`() {
        assertEquals(
            WinterThermalProfile.WARM_HEARTH,
            resolveThermalProfile(AppTheme.WINTER_HEARTH, Color(0xFF0095FF)),
        )
        assertEquals(
            WinterThermalProfile.WARM_HEARTH,
            resolveThermalProfile(AppTheme.DEFAULT, Color(0xFFC85468)),
        )
        assertEquals(
            WinterThermalProfile.COOL_AURORA,
            resolveThermalProfile(AppTheme.DEFAULT, Color(0xFF0095FF)),
        )
        assertEquals(
            WinterThermalProfile.COOL_AURORA,
            resolveThermalProfile(AppTheme.DEFAULT, Color(0xFF7C4DFF)),
        )
    }

    @Test
    fun `copy catalog exposes 100 fortunes and 4 friend wishes`() {
        assertEquals(100, WinterCopyCatalog.omikujiFortunes.size)
        assertEquals(4, WinterCopyCatalog.greetFriendWishes.size)
        assertEquals(100, WinterCopyCatalog.omikujiFortunes.map { it.ru }.distinct().size)
        assertEquals(100, WinterCopyCatalog.omikujiFortunes.map { it.en }.distinct().size)
        assertEquals(20, WinterCopyCatalog.omikujiFortunesFor(OmikujiRarity.SHOKICHI).size)
        assertEquals(20, WinterCopyCatalog.omikujiFortunesFor(OmikujiRarity.KICHI).size)
        assertEquals(20, WinterCopyCatalog.omikujiFortunesFor(OmikujiRarity.CHUKICHI).size)
        assertEquals(20, WinterCopyCatalog.omikujiFortunesFor(OmikujiRarity.DAIKICHI).size)
        assertEquals(20, WinterCopyCatalog.omikujiFortunesFor(OmikujiRarity.DAIDAIKICHI).size)

        WinterCopyCatalog.omikujiFortunes.forEach { line ->
            assertTrue(line.ru.isNotBlank())
            assertTrue(line.en.isNotBlank())
        }
        WinterCopyCatalog.greetFriendWishes.forEach { line ->
            assertTrue(line.ru.isNotBlank())
            assertTrue(line.en.isNotBlank())
        }

        assertEquals(WinterCopyCatalog.omikujiFortunes[0].ru, WinterCopyCatalog.omikujiFortune(0, isRussian = true))
        assertEquals(WinterCopyCatalog.omikujiFortunes[0].en, WinterCopyCatalog.omikujiFortune(0, isRussian = false))
        assertEquals(WinterCopyCatalog.omikujiFortunes[99].ru, WinterCopyCatalog.omikujiFortune(-1, isRussian = true))
        assertEquals(
            WinterCopyCatalog.omikujiFortunesFor(OmikujiRarity.SHOKICHI)[0].ru,
            WinterCopyCatalog.omikujiFortune(
                rarity = OmikujiRarity.SHOKICHI,
                index = 0,
                isRussian = true,
            ),
        )
        assertEquals(
            WinterCopyCatalog.greetFriendWishes[3].en,
            WinterCopyCatalog.greetFriendWish(3, isRussian = false),
        )
    }

    @Test
    fun `pre launch hides all five relics before december 22`() {
        val dates = listOf(
            LocalDate.of(2026, 12, 19),
            LocalDate.of(2026, 12, 20),
            LocalDate.of(2026, 12, 21),
        )
        dates.forEach { date ->
            assertEquals(WinterEventPhase.PRE_LAUNCH, resolveWinterEventPhase(date, "AUTO"))
            assertEquals(false, canUnsealWinterEnvelope(date, "AUTO"))
            WinterRelicKey.entries.forEach { relic ->
                assertEquals(
                    WinterRelicAvailability.HIDDEN_PRE_LAUNCH,
                    resolveWinterRelicAvailability(relic, date, emptySet(), "AUTO"),
                )
            }
        }
    }

    @Test
    fun `december 22 to 24 unlocks only theme and locks other relics by date`() {
        listOf(LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 24)).forEach { date ->
            assertEquals(WinterEventPhase.IN_SEASON, resolveWinterEventPhase(date, "AUTO"))
            assertEquals(false, canUnsealWinterEnvelope(date, "AUTO"))
            assertEquals(
                WinterRelicAvailability.CLAIMABLE,
                resolveWinterRelicAvailability(WinterRelicKey.THEME, date, emptySet(), "AUTO"),
            )
            assertEquals(
                WinterRelicAvailability.LOCKED_UNTIL_DEC25,
                resolveWinterRelicAvailability(WinterRelicKey.WASHI, date, emptySet(), "AUTO"),
            )
            listOf(WinterRelicKey.NENGAJO, WinterRelicKey.RING, WinterRelicKey.HATSUYOMI).forEach { relic ->
                assertEquals(
                    WinterRelicAvailability.LOCKED_UNTIL_JAN1,
                    resolveWinterRelicAvailability(relic, date, emptySet(), "AUTO"),
                )
            }
        }
    }

    @Test
    fun `december 25 to 31 unlocks washi while keeping envelope sealed until january 1`() {
        listOf(LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 31)).forEach { date ->
            assertEquals(WinterEventPhase.IN_SEASON, resolveWinterEventPhase(date, "AUTO"))
            assertEquals(false, canUnsealWinterEnvelope(date, "AUTO"))
            assertEquals(
                WinterRelicAvailability.CLAIMABLE,
                resolveWinterRelicAvailability(WinterRelicKey.THEME, date, emptySet(), "AUTO"),
            )
            assertEquals(
                WinterRelicAvailability.CLAIMABLE,
                resolveWinterRelicAvailability(WinterRelicKey.WASHI, date, emptySet(), "AUTO"),
            )
            listOf(WinterRelicKey.NENGAJO, WinterRelicKey.RING, WinterRelicKey.HATSUYOMI).forEach { relic ->
                assertEquals(
                    WinterRelicAvailability.LOCKED_UNTIL_JAN1,
                    resolveWinterRelicAvailability(relic, date, emptySet(), "AUTO"),
                )
            }
        }
    }

    @Test
    fun `january 1 to 14 unlocks envelope and all five relics for latecomers`() {
        listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 14)).forEach { date ->
            assertEquals(WinterEventPhase.IN_SEASON, resolveWinterEventPhase(date, "AUTO"))
            assertEquals(true, canUnsealWinterEnvelope(date, "AUTO"))
            WinterRelicKey.entries.forEach { relic ->
                assertEquals(
                    WinterRelicAvailability.CLAIMABLE,
                    resolveWinterRelicAvailability(relic, date, emptySet(), "AUTO"),
                )
            }
        }
    }

    @Test
    fun `post season keeps owned relics forever and marks unowned relics as missed`() {
        val date = LocalDate.of(2027, 1, 15)
        val owned = setOf(WinterRelicKey.THEME, WinterRelicKey.NENGAJO, WinterRelicKey.RING)
        assertEquals(WinterEventPhase.POST_SEASON, resolveWinterEventPhase(date, "AUTO"))
        assertEquals(false, canUnsealWinterEnvelope(date, "AUTO"))
        owned.forEach { relic ->
            assertEquals(
                WinterRelicAvailability.OWNED,
                resolveWinterRelicAvailability(relic, date, owned, "AUTO"),
            )
        }
        listOf(WinterRelicKey.WASHI, WinterRelicKey.HATSUYOMI).forEach { relic ->
            assertEquals(
                WinterRelicAvailability.LOCKED_MISSED,
                resolveWinterRelicAvailability(relic, date, owned, "AUTO"),
            )
        }
        assertEquals(owned, parseOwnedWinterRelics(serializeOwnedWinterRelics(owned)))
    }

    @Test
    fun `trusted clock blocks forward jump when anchored and offline when auto time is off`() {
        val anchorDate = LocalDate.of(2026, 12, 22)
        val anchorUtc = anchorDate.atTime(12, 0).atZone(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val cheatedDate = LocalDate.of(2027, 1, 2)
        val cheatedUtc = cheatedDate.atTime(12, 0).atZone(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()

        val anchored = resolveTrustedWinterDate(
            deviceDate = cheatedDate,
            deviceUtcMs = cheatedUtc,
            elapsedRealtimeMs = 100_000L + 3_600_000L,
            bootCount = 7,
            autoTimeEnabled = true,
            anchorUtcMs = anchorUtc,
            anchorElapsedMs = 100_000L,
            anchorBootCount = 7,
            lastTrustedEpochDay = anchorDate.toEpochDay(),
            zone = java.time.ZoneOffset.UTC,
        )
        assertEquals(anchorDate, anchored)
        assertTrue(isWinterClockTampered(cheatedDate, anchored))

        val offlineManual = resolveTrustedWinterDate(
            deviceDate = cheatedDate,
            deviceUtcMs = cheatedUtc,
            elapsedRealtimeMs = 100_000L,
            bootCount = 8,
            autoTimeEnabled = false,
            anchorUtcMs = 0L,
            anchorElapsedMs = 0L,
            anchorBootCount = -1,
            lastTrustedEpochDay = LocalDate.of(2026, 12, 21).toEpochDay(),
            zone = java.time.ZoneOffset.UTC,
        )
        assertEquals(LocalDate.of(2026, 12, 21), offlineManual)
        assertTrue(isWinterClockTampered(cheatedDate, offlineManual))

        val legit = resolveTrustedWinterDate(
            deviceDate = anchorDate,
            deviceUtcMs = anchorUtc + 1_800_000L,
            elapsedRealtimeMs = 100_000L + 1_800_000L,
            bootCount = 7,
            autoTimeEnabled = true,
            anchorUtcMs = anchorUtc,
            anchorElapsedMs = 100_000L,
            anchorBootCount = 7,
            lastTrustedEpochDay = anchorDate.toEpochDay(),
            zone = java.time.ZoneOffset.UTC,
        )
        assertEquals(anchorDate, legit)
        assertEquals(false, isWinterClockTampered(anchorDate, legit))
    }

    @Test
    fun `act2 debug override keeps envelope sealed until act2 midnight`() {
        val date = LocalDate.of(2026, 12, 20)
        assertEquals(WinterAct.ACT2_NEW_YEARS_EVE, resolveWinterAct(date, "ACT2"))
        assertEquals(false, canUnsealWinterEnvelope(date, "ACT2"))
        assertEquals(WinterAct.ACT2_NEW_YEARS_EVE, resolveWinterAct(date, "ACT2_MIDNIGHT"))
        assertEquals(true, canUnsealWinterEnvelope(date, "ACT2_MIDNIGHT"))
    }

    @Test
    fun `all 14 nengajo editions and merit draws resolve deterministically`() {
        assertEquals(14, NengajoEdition.entries.size)
        val marathon = WinterReaderStats(
            titlesCount = 12,
            chaptersAndEpisodes = 60,
            longestStreak = 5,
            animePct = 34,
            mangaPct = 33,
            novelPct = 33,
            topTitle = "Test",
            topCoverUrl = null,
            peakHourLabel = "",
            hasAllThreeMedia = false,
            marathonDayCount = 18,
        )
        assertEquals(NengajoEdition.SHRINE_BELL, resolveNengajoDraw(marathon, 2027, 42).edition)

        val marathonFlagOnly = marathon.copy(marathonDayCount = 0, hasMarathonBadge = true)
        assertEquals(NengajoEdition.SHRINE_BELL, resolveNengajoDraw(marathonFlagOnly, 2027, 42).edition)

        val collector = marathon.copy(marathonDayCount = 0, titlesCount = 55)
        assertEquals(NengajoEdition.FUJI_DAWN, resolveNengajoDraw(collector, 2027, 42).edition)

        val mangaFan = collector.copy(titlesCount = 10, mangaPct = 70, animePct = 20, novelPct = 10)
        assertEquals(NengajoEdition.KOTATSU_CAT, resolveNengajoDraw(mangaFan, 2027, 42).edition)

        val animeFan = collector.copy(titlesCount = 10, mangaPct = 10, animePct = 75, novelPct = 15)
        assertEquals(NengajoEdition.PAPER_LANTERN, resolveNengajoDraw(animeFan, 2027, 42).edition)

        val novelFan = collector.copy(titlesCount = 10, mangaPct = 10, animePct = 15, novelPct = 75)
        assertEquals(NengajoEdition.LIBRARY_SNOW, resolveNengajoDraw(novelFan, 2027, 42).edition)
    }

    @Test
    fun `treasury activeCount ignores locked relics`() {
        val snap = eu.kanade.presentation.seasonal.winter.treasury.WinterTreasurySnapshot(
            themeApplied = true,
            washiApplied = true,
            ringEnabled = true,
            hatsuyomiTitle = "Frieren",
            relicAvailability = mapOf(
                eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryRelic.NENGAJO to
                    WinterRelicAvailability.LOCKED_UNTIL_JAN1,
                eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryRelic.THEME to
                    WinterRelicAvailability.OWNED,
                eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryRelic.WASHI to
                    WinterRelicAvailability.LOCKED_UNTIL_DEC25,
                eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryRelic.RING to
                    WinterRelicAvailability.LOCKED_UNTIL_JAN1,
                eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryRelic.HATSUYOMI to
                    WinterRelicAvailability.LOCKED_UNTIL_JAN1,
            ),
        )
        assertEquals(1, snap.activeCount)
    }

    @Test
    fun `winter localization switches cleanly between english and russian`() {
        val cyrillic = Regex("[А-Яа-яЁё]")

        NengajoEdition.entries.forEach { edition ->
            val enPalette = winterNengajoPalette(edition, isLight = false, isRussian = false)
            val ruPalette = winterNengajoPalette(edition, isLight = false, isRussian = true)
            assertFalse(cyrillic.containsMatchIn(enPalette.editionName), "EN editionName: ${enPalette.editionName}")
            assertFalse(cyrillic.containsMatchIn(enPalette.editionBadge), "EN editionBadge: ${enPalette.editionBadge}")
            assertFalse(cyrillic.containsMatchIn(enPalette.admireSubtitle), "EN admire: ${enPalette.admireSubtitle}")
            assertTrue(cyrillic.containsMatchIn(ruPalette.editionName), "RU editionName: ${ruPalette.editionName}")

            val enMeta = eu.kanade.presentation.seasonal.winter.treasury.winterEditionMeta(edition, isRussian = false)
            val ruMeta = eu.kanade.presentation.seasonal.winter.treasury.winterEditionMeta(edition, isRussian = true)
            assertFalse(cyrillic.containsMatchIn(enMeta.nameRu), "EN meta name: ${enMeta.nameRu}")
            assertFalse(cyrillic.containsMatchIn(enMeta.noteRu), "EN meta note: ${enMeta.noteRu}")
            assertFalse(cyrillic.containsMatchIn(enMeta.wishRu), "EN meta wish: ${enMeta.wishRu}")
            assertTrue(cyrillic.containsMatchIn(ruMeta.nameRu), "RU meta name: ${ruMeta.nameRu}")
            assertTrue(cyrillic.containsMatchIn(ruMeta.wishRu), "RU meta wish: ${ruMeta.wishRu}")
        }

        val sampleStats = stats(titlesCount = 12, chaptersAndEpisodes = 350, longestStreak = 20, hasAllThreeMedia = true)
        assertFalse(cyrillic.containsMatchIn(winterYearTitle(sampleStats, isRussian = false)))
        assertTrue(cyrillic.containsMatchIn(winterYearTitle(sampleStats, isRussian = true)))
        assertFalse(cyrillic.containsMatchIn(winterYearSubtitle(sampleStats, isRussian = false)))
        assertTrue(cyrillic.containsMatchIn(winterYearSubtitle(sampleStats, isRussian = true)))
        assertFalse(cyrillic.containsMatchIn(winterYearKicker(2027, isRussian = false)))
        assertTrue(cyrillic.containsMatchIn(winterYearKicker(2027, isRussian = true)))
        assertFalse(cyrillic.containsMatchIn(winterNewYearGreeting(2027, isRussian = false)))
        assertTrue(cyrillic.containsMatchIn(winterNewYearGreeting(2027, isRussian = true)))

        val enLabels = winterStatLabels(sampleStats, isRussian = false)
        val ruLabels = winterStatLabels(sampleStats, isRussian = true)
        assertFalse(cyrillic.containsMatchIn(enLabels.titles))
        assertFalse(cyrillic.containsMatchIn(enLabels.chapters))
        assertFalse(cyrillic.containsMatchIn(enLabels.streak))
        assertTrue(cyrillic.containsMatchIn(ruLabels.titles))

        val enArchetype = resolveWinterReaderArchetype(
            chapters = 350,
            hasAllThreeMedia = true,
            animePct = 34,
            mangaPct = 33,
            novelPct = 33,
            marathonCount = 10,
            longestStreak = 20,
            isRussian = false,
        )
        val ruArchetype = resolveWinterReaderArchetype(
            chapters = 350,
            hasAllThreeMedia = true,
            animePct = 34,
            mangaPct = 33,
            novelPct = 33,
            marathonCount = 10,
            longestStreak = 20,
            isRussian = true,
        )
        assertFalse(cyrillic.containsMatchIn(enArchetype))
        assertTrue(cyrillic.containsMatchIn(ruArchetype))

        val dedEn = eu.kanade.presentation.seasonal.winter.treasury.dedWhisperLines(isRussian = false)
        val dedRu = eu.kanade.presentation.seasonal.winter.treasury.dedWhisperLines(isRussian = true)
        val snegEn = eu.kanade.presentation.seasonal.winter.treasury.snegWhisperLines(isRussian = false)
        val snegRu = eu.kanade.presentation.seasonal.winter.treasury.snegWhisperLines(isRussian = true)
        assertTrue(dedEn.isNotEmpty() && dedEn.size == dedRu.size)
        assertTrue(snegEn.isNotEmpty() && snegEn.size == snegRu.size)
        dedEn.forEach { assertFalse(cyrillic.containsMatchIn(it), "EN Ded: $it") }
        dedRu.forEach { assertTrue(cyrillic.containsMatchIn(it), "RU Ded: $it") }
        snegEn.forEach { assertFalse(cyrillic.containsMatchIn(it), "EN Sneg: $it") }
        snegRu.forEach { assertTrue(cyrillic.containsMatchIn(it), "RU Sneg: $it") }

        val availDec = WinterRelicAvailability.LOCKED_UNTIL_DEC25
        val availJan = WinterRelicAvailability.LOCKED_UNTIL_JAN1
        val availMissed = WinterRelicAvailability.LOCKED_MISSED
        listOf(availDec, availJan, availMissed).forEach { avail ->
            val enShort = avail.shortLockLabel(isRussian = false)!!
            val ruShort = avail.shortLockLabel(isRussian = true)!!
            val enToast = avail.lockToastMessage(isRussian = false)!!
            val ruToast = avail.lockToastMessage(isRussian = true)!!
            assertFalse(cyrillic.containsMatchIn(enShort))
            assertTrue(cyrillic.containsMatchIn(ruShort))
            assertFalse(cyrillic.containsMatchIn(enToast))
            assertTrue(cyrillic.containsMatchIn(ruToast))
        }
    }

    @Test
    fun `amulet label matches new year countdown and shows year on act2 midnight`() {
        val zone = java.time.ZoneOffset.UTC
        val dec21 = LocalDate.of(2026, 12, 21).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val dec22 = LocalDate.of(2026, 12, 22).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(
            "11 дн.",
            winterAmuletLabel(WinterAct.ACT1_ANTICIPATION, dec21, zone, isRussian = true),
        )
        assertEquals(
            "11d",
            winterAmuletLabel(WinterAct.ACT1_ANTICIPATION, dec21, zone, isRussian = false),
        )
        assertEquals(
            winterDaysUntilNewYear(LocalDate.of(2026, 12, 22), 2027).toString() + " дн.",
            winterAmuletLabel(WinterAct.ACT1_ANTICIPATION, dec22, zone, isRussian = true),
        )
        assertEquals(
            "2027",
            winterAmuletLabel(
                WinterAct.ACT2_NEW_YEARS_EVE,
                dec21,
                zone,
                canUnsealEnvelope = true,
                isRussian = true,
            ),
        )
        assertTrue(
            winterAmuletLabel(
                WinterAct.ACT2_NEW_YEARS_EVE,
                dec21,
                zone,
                canUnsealEnvelope = false,
                isRussian = true,
            ).contains(":"),
        )
    }

    @Test
    fun `edition 1 calendar blocks rollback to 2026 jan and does not resurrect in dec 2027`() {
        val rollback = LocalDate.of(2026, 1, 1)
        assertEquals(WinterEventPhase.PRE_LAUNCH, resolveWinterEventPhase(rollback, "AUTO"))
        assertEquals(WinterAct.OFF, resolveWinterAct(rollback, "AUTO"))
        assertFalse(canUnsealWinterEnvelope(rollback, "AUTO"))
        assertFalse(isWashiDateUnlocked(rollback, "AUTO"))

        val nextYear = LocalDate.of(2027, 12, 22)
        assertEquals(WinterEventPhase.POST_SEASON, resolveWinterEventPhase(nextYear, "AUTO"))
        assertEquals(WinterAct.OFF, resolveWinterAct(nextYear, "AUTO"))
        assertFalse(canUnsealWinterEnvelope(nextYear, "AUTO"))
        assertFalse(isWashiDateUnlocked(nextYear, "AUTO"))

        val trustedRollback = resolveTrustedWinterDate(
            deviceDate = rollback,
            deviceUtcMs = rollback.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
            elapsedRealtimeMs = 100_000L,
            bootCount = 1,
            autoTimeEnabled = false,
            anchorUtcMs = 0L,
            anchorElapsedMs = 0L,
            anchorBootCount = -1,
            lastTrustedEpochDay = LocalDate.of(2026, 12, 21).toEpochDay(),
            zone = java.time.ZoneOffset.UTC,
        )
        assertEquals(LocalDate.of(2026, 12, 21), trustedRollback)
        assertTrue(isWinterClockTampered(rollback, trustedRollback))
    }

    @Test
    fun `secure seed, debug sanitizer, act1 parity, midnight 24h, hatsuyomi locale and fail-closed treasury`() {
        val seeds = (1..8).map { generateWinterPinnedSeed() }.toSet()
        assertFalse(0 in seeds)
        assertTrue(seeds.size > 1)

        assertEquals("AUTO", sanitizeWinterDebugOverride("ACT2_MIDNIGHT", isDebugBuild = false))
        assertEquals("ACT2_MIDNIGHT", sanitizeWinterDebugOverride("ACT2_MIDNIGHT", isDebugBuild = true))

        val dec31State = WinterSeasonState(
            act = WinterAct.ACT2_NEW_YEARS_EVE,
            thawScale = 1f,
            renderTier = WinterRenderTier.FULL_ANIMATED,
            thermalProfile = WinterThermalProfile.WARM_HEARTH,
            seasonalEnabled = true,
            suppressAtmosphere = false,
            suppressCapsuleFrost = false,
            relicRingEnabled = true,
            debugActOverride = "AUTO",
            eventPhase = WinterEventPhase.IN_SEASON,
            canUnsealEnvelope = false,
            ownedRelics = emptySet(),
        )
        assertTrue(isWinterAct1View(dec31State))
        assertFalse(isWinterAct1View(dec31State.copy(canUnsealEnvelope = true)))
        assertFalse(isWinterAct1View(dec31State.copy(ownedRelics = setOf(WinterRelicKey.NENGAJO))))

        val zone = java.time.ZoneOffset.UTC
        val dec31Midnight = LocalDate.of(2026, 12, 31).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(
            "24:00:00",
            winterAmuletLabel(
                WinterAct.ACT2_NEW_YEARS_EVE,
                dec31Midnight,
                zone,
                canUnsealEnvelope = false,
                isRussian = true,
            ),
        )

        val jan1 = LocalDate.of(2027, 1, 1)
        assertTrue(formatWinterHatsuyomiDate(jan1, isRussian = true).contains("янв"))
        assertTrue(formatWinterHatsuyomiDate(jan1, isRussian = false).contains("Jan"))

        val emptySnapshot = eu.kanade.presentation.seasonal.winter.treasury.WinterTreasurySnapshot(
            relicAvailability = emptyMap(),
        )
        assertEquals(
            WinterRelicAvailability.LOCKED_MISSED,
            emptySnapshot.availabilityOf(
                eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryRelic.NENGAJO,
            ),
        )
    }

    @Test
    fun `web reader winter paper css respects lamp toggle, pure black and e ink`() {
        val withLamp = eu.kanade.presentation.reader.novel.buildWebReaderAtmosphereCss(
            appearanceMode = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode.THEME,
            backgroundTexture = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture.WINTER_PAPER,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            backgroundHex = "#1A1614",
            winterNovelLampEnabled = true,
            isEInkMode = false,
        )
        assertTrue(withLamp.contains("winter_washi_paper_texture.webp"))
        assertTrue(withLamp.contains("rgba(255,217,160,0.16)"))

        val withoutLamp = eu.kanade.presentation.reader.novel.buildWebReaderAtmosphereCss(
            appearanceMode = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode.THEME,
            backgroundTexture = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture.WINTER_PAPER,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            backgroundHex = "#1A1614",
            winterNovelLampEnabled = false,
            isEInkMode = false,
        )
        assertTrue(withoutLamp.contains("winter_washi_paper_texture.webp"))
        assertFalse(withoutLamp.contains("rgba(255,217,160,0.16)"))

        val pureBlack = eu.kanade.presentation.reader.novel.buildWebReaderAtmosphereCss(
            appearanceMode = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode.THEME,
            backgroundTexture = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture.WINTER_PAPER,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            backgroundHex = "#000000",
            winterNovelLampEnabled = true,
            isEInkMode = false,
        )
        assertEquals("", pureBlack)

        val eInk = eu.kanade.presentation.reader.novel.buildWebReaderAtmosphereCss(
            appearanceMode = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode.THEME,
            backgroundTexture = eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture.WINTER_PAPER,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            backgroundHex = "#FFFFFF",
            winterNovelLampEnabled = true,
            isEInkMode = true,
        )
        assertEquals("", eInk)
    }
}
