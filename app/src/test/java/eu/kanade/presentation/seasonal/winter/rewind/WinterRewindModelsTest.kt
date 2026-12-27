package eu.kanade.presentation.seasonal.winter.rewind

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.entries.novel.model.NovelCover

class WinterRewindModelsTest {

    @Test
    fun `resolveWinterRewindRank assigns all six tiers deterministically`() {
        val sss = debugWinterRewindSnapshot("LEGEND", year = 2026)
        assertEquals(WinterRewindRankTier.SSS, resolveWinterRewindRank(sss).tier)

        val ssByStreak = sss.copy(hoursCount = 80, longestStreak = 24)
        assertEquals(WinterRewindRankTier.SS, resolveWinterRewindRank(ssByStreak).tier)

        val s = debugWinterRewindSnapshot("ACTIVE", year = 2026)
        assertEquals(WinterRewindRankTier.S, resolveWinterRewindRank(s).tier)

        val aMonoManga = s.copy(
            hoursCount = 48,
            longestStreak = 10,
            mediaShares = listOf(WinterRewindMediaShare(WinterRewindMediaKey.MANGA, 100, 142, 48, "Berserk")),
        )
        val aRank = resolveWinterRewindRank(aMonoManga)
        assertEquals(WinterRewindRankTier.A, aRank.tier)
        assertEquals(WinterRewindMediaKey.MANGA, aRank.monoKey)

        val b = debugWinterRewindSnapshot("CASUAL", year = 2026)
        assertEquals(WinterRewindRankTier.B, resolveWinterRewindRank(b).tier)

        val star = debugWinterRewindSnapshot("NEWBIE", year = 2026)
        assertEquals(WinterRewindRankTier.STAR, resolveWinterRewindRank(star).tier)
    }

    @Test
    fun `resolveRewindSlidePlan returns 3 slides for newbie and 7 for active`() {
        assertEquals(
            listOf(
                WinterRewindSlideId.COVER,
                WinterRewindSlideId.CHAMPION,
                WinterRewindSlideId.LICENSE,
            ),
            resolveRewindSlidePlan(isNewbie = true),
        )
        assertEquals(7, resolveRewindSlidePlan(isNewbie = false).size)
    }

    @Test
    fun `computeActiveMediaMask sets bits for active formats only`() {
        val legend = debugWinterRewindSnapshot("LEGEND")
        assertEquals(7, legend.activeMediaMask)

        val active = debugWinterRewindSnapshot("ACTIVE")
        assertEquals(
            WinterRewindMediaKey.ANIME.bit or WinterRewindMediaKey.NOVEL.bit,
            active.activeMediaMask,
        )

        val casual = debugWinterRewindSnapshot("CASUAL")
        assertEquals(
            WinterRewindMediaKey.ANIME.bit or WinterRewindMediaKey.MANGA.bit,
            casual.activeMediaMask,
        )

        val newbie = debugWinterRewindSnapshot("NEWBIE")
        assertEquals(0, newbie.activeMediaMask)
    }

    @Test
    fun `computeLicenseSerialSuffix returns stable 4 digit number`() {
        val first = computeLicenseSerialSuffix("@KuroReader", 186, 214)
        val second = computeLicenseSerialSuffix("@KuroReader", 186, 214)
        assertEquals(first, second)
        assertEquals(4, first.length)
        assertTrue(first.all { it.isDigit() })
    }

    @Test
    fun `resolveDnaBannerChoice prefers secondary action match over calm no1`() {
        val legend = debugWinterRewindSnapshot("LEGEND").let { snap ->
            snap.copy(
                top5 = snap.top5.mapIndexed { idx, entry ->
                    entry.copy(
                        coverUrl = "https://example.com/cov_$idx.webp",
                        bannerUrl = "https://example.com/ban_$idx.webp",
                    )
                },
            )
        }
        val choice = resolveDnaBannerChoice(legend)
        assertEquals(WinterRewindDnaSourceKind.ACTION_MATCH, choice.sourceKind)
        assertEquals("Hunter × Hunter (2011)", choice.sourceTitle)
    }

    @Test
    fun `toCoilCoverModel returns typed library covers for real entries and verified URLs for debug`() {
        val animeEntry = WinterRewindTopEntry(
            title = "Frieren",
            mediaKey = WinterRewindMediaKey.ANIME,
            subtitle = "Madhouse",
            genres = "Fantasy",
            hours = 20,
            unitCount = 28,
            coverUrl = "https://example.com/a.jpg",
            entryId = 42L,
            sourceId = 7L,
            isFavorite = true,
            coverLastModified = 12345L,
        )
        val animeModel = animeEntry.toCoilCoverModel()
        assertTrue(animeModel is AnimeCover)
        assertEquals(42L, (animeModel as AnimeCover).animeId)
        assertEquals(12345L, animeModel.lastModified)

        val mangaShare = WinterRewindMediaShare(
            key = WinterRewindMediaKey.MANGA,
            pct = 50,
            count = 100,
            hours = 20,
            topTitle = "Berserk",
            coverUrl = "https://example.com/m.jpg",
            entryId = 19L,
            sourceId = 3L,
        )
        assertTrue(mangaShare.toCoilCoverModel() is MangaCover)

        val novelShare = WinterRewindMediaShare(
            key = WinterRewindMediaKey.NOVEL,
            pct = 50,
            count = 40,
            hours = 18,
            topTitle = "86",
            coverUrl = "https://example.com/n.jpg",
            entryId = 99L,
            sourceId = 5L,
        )
        assertTrue(novelShare.toCoilCoverModel() is NovelCover)

        val debugLegend = debugWinterRewindSnapshot("LEGEND")
        val debugModel = debugLegend.top5.first().toCoilCoverModel()
        assertTrue(debugModel is String && debugModel.startsWith("https://s4.anilist.co/"))
    }

    @Test
    fun `resolveLicensePaletteForMood produces distinct Yorknew Manga and EInk palettes`() {
        val darkPal = resolveWinterRewindPaletteForTest(isDark = true, isAmoled = false, isEInk = false)
        val yorknew = resolveLicensePaletteForMood(WinterRewindRankTier.SSS, darkPal, WinterRewindExportMood.YORKNEW)
        val manga = resolveLicensePaletteForMood(WinterRewindRankTier.SSS, darkPal, WinterRewindExportMood.MANGA)
        val eink = resolveLicensePaletteForMood(WinterRewindRankTier.SSS, darkPal, WinterRewindExportMood.EINK)

        assertNotEquals(yorknew.metalStart, manga.metalStart)
        assertNotEquals(yorknew.gem, manga.gem)
        assertEquals(Color(0xFFFFFFFF), eink.metalStart)
        assertEquals(Color(0xFF000000), eink.frameInk)
        assertEquals(Color(0xFF000000), eink.gem)
    }

    @Test
    fun `isNonGenreMetaTag filters scraper tags and keeps real genres`() {
        assertTrue(isNonGenreMetaTag("ГГ мужчина"))
        assertTrue(isNonGenreMetaTag("В цвете"))
        assertTrue(isNonGenreMetaTag("Full Color"))
        assertTrue(isNonGenreMetaTag("Маньхуа"))
        assertTrue(!isNonGenreMetaTag("Фэнтези"))
        assertTrue(!isNonGenreMetaTag("Приключения"))
        assertTrue(!isNonGenreMetaTag("Детектив"))
    }

    @Test
    fun `formatRewindInt and formatRewindSharePct handle grouping and tiny shares`() {
        assertEquals("1\u00A0591", formatRewindInt(1591, isRussian = true))
        assertEquals("7\u00A0393", formatRewindInt(7393, isRussian = true))
        assertEquals("1,591", formatRewindInt(1591, isRussian = false))

        val tinyNovel =
            WinterRewindMediaShare(WinterRewindMediaKey.NOVEL, pct = 0, count = 22, hours = 5, topTitle = "X")
        assertEquals("<1%", formatRewindSharePct(tinyNovel))
        val fullManga =
            WinterRewindMediaShare(WinterRewindMediaKey.MANGA, pct = 100, count = 7371, hours = 982, topTitle = "Y")
        assertEquals("99%", formatRewindSharePct(fullManga, hasSubOnePercentSibling = true))
        assertEquals("100%", formatRewindSharePct(fullManga, hasSubOnePercentSibling = false))

        assertEquals("глава", pluralizeRu(1, "глава", "главы", "глав"))
        assertEquals("главы", pluralizeRu(22, "глава", "главы", "глав"))
        assertEquals("глав", pluralizeRu(11, "глава", "главы", "глав"))
        assertEquals("глава", pluralizeRu(7371, "глава", "главы", "глав"))
    }

    private fun resolveWinterRewindPaletteForTest(
        isDark: Boolean,
        isAmoled: Boolean,
        isEInk: Boolean,
    ): WinterRewindPalette {
        val c = if (isDark) Color(0xFF09090D) else Color(0xFFFFFFFF)
        return WinterRewindPalette(
            isDark = isDark,
            isLight = !isDark && !isEInk,
            isAmoled = isAmoled,
            isEInk = isEInk,
            isEInkMono = isEInk,
            isEInkColor = false,
            bg = c,
            bgGradStart = c,
            surface = c,
            tileBg = c,
            heroBandBg = c,
            heroBandBorder = c,
            glassBg = c,
            rimTop = c,
            rimBottom = c,
            hairline = c,
            text = c,
            textMuted = c,
            textSubtle = c,
            accent = c,
            onAccent = c,
            crimson = c,
            crimsonFg = c,
            gold = c,
            goldSoft = c,
            novelAccent = c,
            slateBar = c,
            barInactive = c,
            progressInactive = c,
            badgeGoldBg = c,
            badgeGoldFg = c,
            scrimmedDarkTop = c,
            scrimmedDarkMid = c,
            scrimmedDarkEnd = c,
            scrimmedLightTop = c,
            scrimmedLightMid = c,
            scrimmedLightEnd = c,
            onScrimLight = c,
            onScrimDark = c,
            cardBorder = c,
            genreThird = c,
            genreFourth = c,
            rankMuted = c,
            top1RowTint = c,
            cardFrameBorder = c,
            nickBadgeBg = c,
            nickBadgeFg = c,
            dockDivider = c,
            dockIconFg = c,
            dockMutedText = c,
            haloRing = c,
            ok = c,
            okSoft = c,
            shadowBlack = c,
            licenseInk = c,
            licensePaper = c,
            licenseMutedInk = c,
            licenseLineAlpha = c,
        )
    }

    @Test
    fun `hasEnoughData excludes newbie and zero-unit snapshots`() {
        val active = debugWinterRewindSnapshot("LEGEND", year = 2026)
        assertTrue(active.hasEnoughData)

        val newbie = debugWinterRewindSnapshot("NEWBIE", year = 2026)
        assertFalse(newbie.hasEnoughData)

        val zeroUnits = active.copy(unitsCount = 0)
        assertFalse(zeroUnits.hasEnoughData)
    }
}
