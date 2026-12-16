package eu.kanade.tachiyomi.ui.reels.player

import android.net.Uri
import android.os.ConditionVariable
import android.os.SystemClock
import android.text.TextUtils
import android.util.SparseArray
import android.util.SparseBooleanArray
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.unmockkConstructor
import io.mockk.unmockkStatic
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.IdentityHashMap
import java.util.Locale
import java.util.concurrent.CountDownLatch

class ReelsMediaTracksTest {

    @BeforeEach
    fun setUpAndroidStubs() {
        mockkStatic(SystemClock::class)
        every { SystemClock.elapsedRealtime() } returns 1_000L
        mockkStatic(TextUtils::class)
        every { TextUtils.isEmpty(any()) } answers {
            val s = firstArg<CharSequence?>()
            s == null || s.isEmpty()
        }
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val raw = firstArg<String>()
            mockk<Uri>(relaxed = true) {
                every { this@mockk.toString() } returns raw
            }
        }
        every { Uri.fromFile(any()) } answers {
            val file = firstArg<File>()
            mockk<Uri>(relaxed = true) {
                every { path } returns file.path
                every { scheme } returns "file"
                every { this@mockk.toString() } returns file.toURI().toString()
            }
        }
        mockkConstructor(ConditionVariable::class)
        val latches = IdentityHashMap<ConditionVariable, CountDownLatch>()
        fun latchFor(cv: ConditionVariable): CountDownLatch = synchronized(latches) {
            latches.getOrPut(cv) { CountDownLatch(1) }
        }
        every { anyConstructed<ConditionVariable>().open() } answers {
            latchFor(self as ConditionVariable).countDown()
        }
        every { anyConstructed<ConditionVariable>().block() } answers {
            latchFor(self as ConditionVariable).await()
        }
        mockkConstructor(SparseBooleanArray::class)
        val boolMaps = IdentityHashMap<SparseBooleanArray, MutableMap<Int, Boolean>>()
        fun boolMapFor(arr: SparseBooleanArray): MutableMap<Int, Boolean> = synchronized(boolMaps) {
            boolMaps.getOrPut(arr) { linkedMapOf() }
        }
        every { anyConstructed<SparseBooleanArray>().put(any(), any()) } answers {
            boolMapFor(self as SparseBooleanArray)[firstArg()] = secondArg()
        }
        every { anyConstructed<SparseBooleanArray>().get(any()) } answers {
            boolMapFor(self as SparseBooleanArray)[firstArg()] ?: false
        }
        every { anyConstructed<SparseBooleanArray>().get(any(), any()) } answers {
            boolMapFor(self as SparseBooleanArray)[firstArg()] ?: secondArg()
        }
        every { anyConstructed<SparseBooleanArray>().delete(any()) } answers {
            boolMapFor(self as SparseBooleanArray).remove(firstArg())
            Unit
        }
        every { anyConstructed<SparseBooleanArray>().size() } answers {
            boolMapFor(self as SparseBooleanArray).size
        }
        every { anyConstructed<SparseBooleanArray>().keyAt(any()) } answers {
            boolMapFor(self as SparseBooleanArray).keys.elementAt(firstArg())
        }
        every { anyConstructed<SparseBooleanArray>().valueAt(any()) } answers {
            boolMapFor(self as SparseBooleanArray).values.elementAt(firstArg())
        }
        every { anyConstructed<SparseBooleanArray>().clear() } answers {
            boolMapFor(self as SparseBooleanArray).clear()
        }
        mockkConstructor(SparseArray::class)
        val objMaps = IdentityHashMap<SparseArray<*>, MutableMap<Int, Any?>>()
        fun objMapFor(arr: SparseArray<*>): MutableMap<Int, Any?> = synchronized(objMaps) {
            objMaps.getOrPut(arr) { linkedMapOf() }
        }
        every { anyConstructed<SparseArray<Any?>>().put(any(), any()) } answers {
            objMapFor(self as SparseArray<*>)[firstArg()] = secondArg()
        }
        every { anyConstructed<SparseArray<Any?>>().get(any()) } answers {
            objMapFor(self as SparseArray<*>)[firstArg()]
        }
        every { anyConstructed<SparseArray<Any?>>().remove(any()) } answers {
            objMapFor(self as SparseArray<*>).remove(firstArg())
            Unit
        }
        every { anyConstructed<SparseArray<Any?>>().size() } answers {
            objMapFor(self as SparseArray<*>).size
        }
        every { anyConstructed<SparseArray<Any?>>().keyAt(any()) } answers {
            objMapFor(self as SparseArray<*>).keys.elementAt(firstArg())
        }
        every { anyConstructed<SparseArray<Any?>>().valueAt(any()) } answers {
            objMapFor(self as SparseArray<*>).values.elementAt(firstArg())
        }
        every { anyConstructed<SparseArray<Any?>>().clear() } answers {
            objMapFor(self as SparseArray<*>).clear()
        }
    }

    @AfterEach
    fun tearDownAndroidStubs() {
        unmockkConstructor(SparseArray::class)
        unmockkConstructor(SparseBooleanArray::class)
        unmockkConstructor(ConditionVariable::class)
        unmockkStatic(SystemClock::class)
        unmockkStatic(TextUtils::class)
        unmockkStatic(Uri::class)
    }

    @Test
    fun `isValidHlsManifestBytes accepts plain and BOM manifests and rejects gzip or html`() {
        val plain = "#EXTM3U\n#EXT-X-VERSION:7\n".encodeToByteArray()
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + plain
        val withWhitespace = "\r\n  #EXTM3U\n".encodeToByteArray()
        val gzipBytes = byteArrayOf(0x1F.toByte(), 0x8B.toByte(), 0x08, 0x00, '#'.code.toByte())
        val htmlError = "<!DOCTYPE html><html>403</html>".encodeToByteArray()
        val tooShort = "#EXTM".encodeToByteArray()

        isValidHlsManifestBytes(plain) shouldBe true
        isValidHlsManifestBytes(withBom) shouldBe true
        isValidHlsManifestBytes(withWhitespace) shouldBe true
        isValidHlsManifestBytes(gzipBytes) shouldBe false
        isValidHlsManifestBytes(htmlError) shouldBe false
        isValidHlsManifestBytes(tooShort) shouldBe false
    }

    @Test
    fun `isMalformedManifestError accepts only manifest parse errors and ignores container errors`() {
        val malformedManifest = PlaybackException(
            "bad manifest",
            null,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        )
        val wrappedManifestParser = PlaybackException(
            "io wrapper",
            ParserException.createForMalformedManifest("bad", null),
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        )
        val wrappedContainerParser = PlaybackException(
            "container malformed",
            ParserException.createForMalformedContainer("bad mp4", null),
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        )
        val ioOther = PlaybackException(
            "network timeout",
            java.io.IOException("timeout"),
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        )

        isMalformedManifestError(malformedManifest) shouldBe true
        isMalformedManifestError(wrappedManifestParser) shouldBe true
        isMalformedManifestError(wrappedContainerParser) shouldBe false
        isMalformedManifestError(ioOther) shouldBe false
    }

    @Test
    fun `extractReelsTracksSnapshot separates AD audio from SDH text and keeps compact badge codes`() {
        val adAudioFormat = Format.Builder()
            .setId("a-ad")
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .setLanguage("fr")
            .setLabel("French")
            .setRoleFlags(C.ROLE_FLAG_DESCRIBES_VIDEO)
            .build()
        val mainAudioFormat = Format.Builder()
            .setId("a-main")
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .setLanguage("en")
            .setLabel("English")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val subEnFormat = Format.Builder()
            .setId("s-en")
            .setSampleMimeType(MimeTypes.TEXT_VTT)
            .setLanguage("en")
            .setLabel("English")
            .setRoleFlags(C.ROLE_FLAG_TRANSCRIBES_DIALOG)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val sdhDeFormat = Format.Builder()
            .setId("s-de-sdh")
            .setSampleMimeType(MimeTypes.TEXT_VTT)
            .setLanguage("de")
            .setLabel("Deutsch")
            .setRoleFlags(C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND)
            .build()

        val adGroup = Tracks.Group(
            TrackGroup(adAudioFormat),
            false,
            intArrayOf(C.FORMAT_HANDLED),
            booleanArrayOf(false),
        )
        val mainGroup = Tracks.Group(
            TrackGroup(mainAudioFormat),
            false,
            intArrayOf(C.FORMAT_HANDLED),
            booleanArrayOf(true),
        )
        val subGroup = Tracks.Group(
            TrackGroup(subEnFormat),
            false,
            intArrayOf(C.FORMAT_HANDLED),
            booleanArrayOf(true),
        )
        val sdhGroup = Tracks.Group(
            TrackGroup(sdhDeFormat),
            false,
            intArrayOf(C.FORMAT_HANDLED),
            booleanArrayOf(false),
        )

        val tracks = Tracks(listOf(adGroup, mainGroup, subGroup, sdhGroup))
        val prevLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
        try {
            val enabledSnapshot = extractReelsTracksSnapshot(tracks, textDisabled = false)
            enabledSnapshot.audioTracks shouldHaveSize 2
            enabledSnapshot.audioTracks[0].label shouldBe "English"
            enabledSnapshot.audioTracks[0].compactBadgeCode() shouldBe "EN"
            enabledSnapshot.audioTracks[0].isSelected shouldBe true
            enabledSnapshot.audioTracks[1].isAudioDescription shouldBe true
            enabledSnapshot.audioTracks[1].isSdh shouldBe false
            enabledSnapshot.audioTracks[1].label shouldBe "French (AD)"

            enabledSnapshot.textTracks shouldHaveSize 2
            enabledSnapshot.textTracks[0].isAudioDescription shouldBe false
            enabledSnapshot.textTracks[0].isSdh shouldBe false
            enabledSnapshot.textTracks[0].isSelected shouldBe true
            enabledSnapshot.textTracks[1].isSdh shouldBe true
            enabledSnapshot.textTracks[1].isAudioDescription shouldBe false
            enabledSnapshot.textTracks[1].label shouldBe "German (SDH)"

            val disabledSnapshot = extractReelsTracksSnapshot(tracks, textDisabled = true)
            disabledSnapshot.textTracks shouldHaveSize 2
            disabledSnapshot.textTracks[0].isSelected shouldBe false
            disabledSnapshot.isTextDisabled shouldBe true
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun `formatTrackDisplayLabel preserves extra descriptive labels and deduplicates bare language labels`() {
        val prevLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
        try {
            val commentary = Format.Builder()
                .setId("a1")
                .setLanguage("en")
                .setLabel("English (Commentary)")
                .build()
            val voFrench = Format.Builder()
                .setId("a2")
                .setLanguage("fr")
                .setLabel("Français (Version originale)")
                .build()
            val forcedGerman = Format.Builder()
                .setId("s1")
                .setLanguage("de")
                .setLabel("Deutsch (Forced)")
                .build()
            val redundantBare = Format.Builder()
                .setId("a3")
                .setLanguage("en")
                .setLabel("English (en)")
                .build()
            val shortCodeLabel = Format.Builder()
                .setId("a4")
                .setLanguage("fr")
                .setLabel("VOF")
                .build()

            formatTrackDisplayLabel(commentary, false, false, 1).first shouldBe "English (Commentary)"
            formatTrackDisplayLabel(voFrench, false, false, 2).first shouldBe "Français (Version originale)"
            formatTrackDisplayLabel(forcedGerman, false, false, 1).first shouldBe "Deutsch (Forced)"
            formatTrackDisplayLabel(redundantBare, false, false, 3).first shouldBe "English"
            formatTrackDisplayLabel(shortCodeLabel, false, false, 4).first shouldBe "French · VOF"
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun `extractReelsTracksSnapshot gives distinct badges to unnamed HLS tracks and flags overrides`() {
        val unnamed1 = Format.Builder()
            .setId("a-1")
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .build()
        val unnamed2 = Format.Builder()
            .setId("a-2")
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .build()
        val tg1 = TrackGroup(unnamed1)
        val tg2 = TrackGroup(unnamed2)
        val tracks = Tracks(
            listOf(
                Tracks.Group(tg1, false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(false)),
                Tracks.Group(tg2, false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(true)),
            ),
        )
        val params = TrackSelectionParameters.Builder()
            .addOverride(TrackSelectionOverride(tg2, 0))
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()

        val snapshot = extractReelsTracksSnapshot(tracks, params)
        snapshot.audioTracks shouldHaveSize 2
        snapshot.audioTracks[0].compactBadgeCode() shouldBe "#1"
        snapshot.audioTracks[1].compactBadgeCode() shouldBe "#2"
        snapshot.hasManualAudioOverride shouldBe true
        snapshot.hasManualTextOverride shouldBe false
        snapshot.isTextDisabled shouldBe true

        trackLanguageMatches("en-US", "en") shouldBe true
        trackLanguageMatches("fr", "en") shouldBe false
        trackLanguageMatches(null, "en") shouldBe false
    }

    @Test
    @OptIn(UnstableApi::class)
    fun `commitValidatedManifestToCache and readValidatedManifestFromCache persist bytes and redirect URI safely`(
        @TempDir tempDir: File,
    ) = runBlocking<Unit> {
        @Suppress("DEPRECATION")
        val cache = SimpleCache(tempDir, NoOpCacheEvictor())
        try {
            val url = "https://manifest-arte.akamaized.net/api/manifest/v1/Generate/test/en/master.m3u8"
            val redirectedUrl = "https://cdn-edge.akamaized.net/hls/live/master.m3u8"
            val manifestText = "#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-STREAM-INF:BANDWIDTH=1200000\nchild.m3u8\n"
            val manifestBytes = manifestText.encodeToByteArray()

            // Invalid/gzip payload must be rejected without touching cache.
            val gzipBytes = byteArrayOf(0x1F.toByte(), 0x8B.toByte(), 0x08, 0x00, '#'.code.toByte())
            commitValidatedManifestToCache(cache, url, redirectedUrl, gzipBytes) shouldBe false
            cache.isCached(url, 0L, gzipBytes.size.toLong()) shouldBe false

            // Valid manifest commits atomically with exo_len and exo_redir.
            commitValidatedManifestToCache(cache, url, redirectedUrl, manifestBytes) shouldBe true
            cache.isCached(url, 0L, manifestBytes.size.toLong()) shouldBe true
            ContentMetadata.getContentLength(cache.getContentMetadata(url)) shouldBe manifestBytes.size.toLong()

            val cached = readValidatedManifestFromCache(cache, url)
            cached shouldBe (redirectedUrl to manifestText)

            // Concurrent write lock held by ExoPlayer must cause non-blocking skip without evicting.
            val lockedUrl = "https://manifest-arte.akamaized.net/api/manifest/v1/Generate/locked/en/master.m3u8"
            val holdSpan = cache.startReadWriteNonBlocking(lockedUrl, 0L, manifestBytes.size.toLong())
            try {
                commitValidatedManifestToCache(cache, lockedUrl, lockedUrl, manifestBytes) shouldBe false
            } finally {
                if (holdSpan != null && !holdSpan.isCached) {
                    cache.releaseHoleSpan(holdSpan)
                }
            }
        } finally {
            cache.release()
        }
    }
}
