package eu.kanade.tachiyomi.ui.reader.setting

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure-Kotlin representation of an Adobe `.cube` 3D LUT (`LUT_3D_SIZE` 2..65).
 * Stored in spec order: R varies fastest, then G, then B (`index = ((b * N + g) * N + r) * 3`).
 */
internal data class Lut3D(
    val title: String?,
    val size: Int,
    val domainMin: FloatArray,
    val domainMax: FloatArray,
    val data: FloatArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Lut3D) return false
        return title == other.title &&
            size == other.size &&
            domainMin.contentEquals(other.domainMin) &&
            domainMax.contentEquals(other.domainMax) &&
            data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = title?.hashCode() ?: 0
        result = 31 * result + size
        result = 31 * result + domainMin.contentHashCode()
        result = 31 * result + domainMax.contentHashCode()
        result = 31 * result + data.contentHashCode()
        return result
    }
}

/**
 * Opaque `ARGB_8888` (`A=255`) 2D atlas packing `size` blue slices into a `cols × rows` grid.
 * For `N = 65`, layout is `9 × 8` (`585 × 520` px, ~1.2 MB).
 */
internal data class PackedLutAtlas(
    val size: Int,
    val cols: Int,
    val rows: Int,
    val width: Int,
    val height: Int,
    val domainMin: FloatArray,
    val domainMax: FloatArray,
    val pixels: IntArray,
)

@Serializable
enum class ReaderLutCategory {
    UNIVERSAL,
    COLOR,
    BW,
}

@Serializable
data class ReaderLutEntry(
    val id: String,
    val name: String,
    val size: Int,
    val fileName: String,
    val isBuiltIn: Boolean = false,
    val category: ReaderLutCategory? = null,
)

internal object ReaderLutBuiltins {
    const val ASSET_DIR = "reader_luts"

    val entries: List<ReaderLutEntry> = listOf(
        ReaderLutEntry(
            "builtin:01_universal_warm_paper",
            "Warm Paper",
            33,
            "01_universal_warm_paper.tlut",
            true,
            ReaderLutCategory.UNIVERSAL,
        ),
        ReaderLutEntry(
            "builtin:02_universal_neutral_punch",
            "Neutral Punch",
            33,
            "02_universal_neutral_punch.tlut",
            true,
            ReaderLutCategory.UNIVERSAL,
        ),
        ReaderLutEntry(
            "builtin:03_universal_eye_care_night",
            "Eye Care Night",
            33,
            "03_universal_eye_care_night.tlut",
            true,
            ReaderLutCategory.UNIVERSAL,
        ),
        ReaderLutEntry(
            "builtin:04_universal_soft_matte",
            "Soft Matte",
            33,
            "04_universal_soft_matte.tlut",
            true,
            ReaderLutCategory.UNIVERSAL,
        ),
        ReaderLutEntry(
            "builtin:05_color_manhwa_vivid",
            "Manhwa Vivid",
            33,
            "05_color_manhwa_vivid.tlut",
            true,
            ReaderLutCategory.COLOR,
        ),
        ReaderLutEntry(
            "builtin:06_color_portra_artbook",
            "Portra Artbook",
            33,
            "06_color_portra_artbook.tlut",
            true,
            ReaderLutCategory.COLOR,
        ),
        ReaderLutEntry(
            "builtin:07_color_night_teal_amber",
            "Teal & Amber",
            33,
            "07_color_night_teal_amber.tlut",
            true,
            ReaderLutCategory.COLOR,
        ),
        ReaderLutEntry(
            "builtin:08_color_muted_pastel",
            "Muted Pastel",
            33,
            "08_color_muted_pastel.tlut",
            true,
            ReaderLutCategory.COLOR,
        ),
        ReaderLutEntry("builtin:09_bw_sumi_ink", "Sumi Ink", 33, "09_bw_sumi_ink.tlut", true, ReaderLutCategory.BW),
        ReaderLutEntry(
            "builtin:10_bw_warm_volume",
            "Warm Volume",
            33,
            "10_bw_warm_volume.tlut",
            true,
            ReaderLutCategory.BW,
        ),
        ReaderLutEntry(
            "builtin:11_bw_crisp_archival",
            "Crisp Archival",
            33,
            "11_bw_crisp_archival.tlut",
            true,
            ReaderLutCategory.BW,
        ),
        ReaderLutEntry(
            "builtin:12_bw_silver_gelatin",
            "Silver Gelatin",
            33,
            "12_bw_silver_gelatin.tlut",
            true,
            ReaderLutCategory.BW,
        ),
    )

    private val byId = entries.associateBy { it.id }

    fun findById(id: String): ReaderLutEntry? = byId[id]
}

/**
 * Compact lossless binary format for bundled 3D LUT assets:
 * `[magic="TLUT"(4B), version=1(1B), size(1B), domainMin(3×f32 LE), domainMax(3×f32 LE), rgb888(size³×3B)]`.
 */
internal object ReaderLutBinary {
    private val MAGIC = byteArrayOf('T'.code.toByte(), 'L'.code.toByte(), 'U'.code.toByte(), 'T'.code.toByte())
    private const val VERSION: Byte = 1
    private const val HEADER_BYTES = 30

    fun parseToAtlas(input: InputStream): Result<PackedLutAtlas> = runCatching {
        val headerBytes = ByteArray(HEADER_BYTES)
        readFully(input, headerBytes)
        for (i in 0..3) {
            require(headerBytes[i] == MAGIC[i]) { "Invalid TLUT magic header" }
        }
        require(headerBytes[4] == VERSION) { "Unsupported TLUT version: ${headerBytes[4]}" }
        val n = headerBytes[5].toInt() and 0xFF
        require(n in ReaderLutParser.MIN_SIZE..ReaderLutParser.MAX_SIZE) {
            "TLUT size must be between ${ReaderLutParser.MIN_SIZE} and ${ReaderLutParser.MAX_SIZE} (got $n)"
        }
        val headerBuf = ByteBuffer.wrap(headerBytes, 6, 24).order(ByteOrder.LITTLE_ENDIAN)
        val domainMin = FloatArray(3) { headerBuf.float }
        val domainMax = FloatArray(3) { headerBuf.float }
        for (c in 0..2) {
            require(domainMin[c].isFinite() && domainMax[c].isFinite() && domainMax[c] > domainMin[c]) {
                "Invalid TLUT domain bounds"
            }
        }

        val rgbSize = n * n * n * 3
        val rgb = ByteArray(rgbSize)
        readFully(input, rgb)
        require(input.read() == -1) { "Unexpected trailing bytes in TLUT payload" }

        val cols = ReaderLutAtlasBuilder.gridCols(n)
        val rows = ReaderLutAtlasBuilder.gridRows(n, cols)
        val width = cols * n
        val height = rows * n
        val pixels = IntArray(width * height) { 0xFF000000.toInt() }

        var srcIdx = 0
        for (b in 0 until n) {
            val cellX = b % cols
            val cellY = b / cols
            val baseX = cellX * n
            val baseY = cellY * n
            for (g in 0 until n) {
                val rowOffset = (baseY + g) * width + baseX
                for (r in 0 until n) {
                    val rr = rgb[srcIdx++].toInt() and 0xFF
                    val gg = rgb[srcIdx++].toInt() and 0xFF
                    val bb = rgb[srcIdx++].toInt() and 0xFF
                    pixels[rowOffset + r] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                }
            }
        }

        PackedLutAtlas(
            size = n,
            cols = cols,
            rows = rows,
            width = width,
            height = height,
            domainMin = domainMin,
            domainMax = domainMax,
            pixels = pixels,
        )
    }

    private fun readFully(input: InputStream, dest: ByteArray) {
        var offset = 0
        while (offset < dest.size) {
            val read = input.read(dest, offset, dest.size - offset)
            require(read > 0) { "Truncated TLUT stream (expected ${dest.size} bytes, got $offset)" }
            offset += read
        }
    }
}

internal object ReaderLutLibrary {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun decode(raw: String): List<ReaderLutEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<ReaderLutEntry>>(raw)
                .filter {
                    it.id.isNotBlank() &&
                        !it.isBuiltIn &&
                        !it.id.startsWith("builtin:") &&
                        it.fileName.isNotBlank() &&
                        it.size in ReaderLutParser.MIN_SIZE..ReaderLutParser.MAX_SIZE
                }
        }.getOrDefault(emptyList())
    }

    fun encode(entries: List<ReaderLutEntry>): String {
        if (entries.isEmpty()) return ""
        return json.encodeToString(entries)
    }
}

/**
 * Streaming `.cube` 3D LUT parser with strict memory and validation guards.
 */
internal object ReaderLutParser {
    const val MIN_SIZE = 2
    const val MAX_SIZE = 65
    const val MAX_BYTES = 16L * 1024L * 1024L

    fun parse(
        input: InputStream,
        maxBytes: Long = MAX_BYTES,
    ): Result<Lut3D> = runCatching {
        val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
        var bytesRead = 0L
        var title: String? = null
        var size: Int? = null
        val domainMin = floatArrayOf(0f, 0f, 0f)
        val domainMax = floatArrayOf(1f, 1f, 1f)
        var data: FloatArray? = null
        var dataIndex = 0
        var isFirstLine = true

        while (true) {
            var line = reader.readLine() ?: break
            bytesRead += line.length.toLong() + 1L
            require(bytesRead <= maxBytes) { "LUT file exceeds size limit (${maxBytes / (1024 * 1024)} MB)" }

            if (isFirstLine) {
                isFirstLine = false
                if (line.startsWith("\uFEFF")) {
                    line = line.substring(1)
                }
            }

            val commentIdx = line.indexOf('#')
            if (commentIdx >= 0) {
                line = line.substring(0, commentIdx)
            }
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            when {
                trimmed.startsWith("TITLE", ignoreCase = true) &&
                    (trimmed.length == 5 || trimmed[5].isWhitespace()) -> {
                    val rawTitle = trimmed.substring(5).trim()
                    title = rawTitle.removeSurrounding("\"").trim().ifBlank { null }
                }

                trimmed.startsWith("LUT_1D_SIZE", ignoreCase = true) -> {
                    throw IllegalArgumentException("1D .cube LUTs are not supported; please import a 3D LUT")
                }

                trimmed.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                    require(size == null) { "Duplicate LUT_3D_SIZE declaration" }
                    val parts = trimmed.split(WHITESPACE_REGEX)
                    require(parts.size == 2) { "Invalid LUT_3D_SIZE line" }
                    val parsed = parts[1].toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid LUT_3D_SIZE value: ${parts[1]}")
                    require(parsed in MIN_SIZE..MAX_SIZE) {
                        "LUT_3D_SIZE must be between $MIN_SIZE and $MAX_SIZE (got $parsed)"
                    }
                    size = parsed
                    val total = parsed * parsed * parsed * 3
                    data = FloatArray(total)
                }

                trimmed.startsWith("DOMAIN_MIN", ignoreCase = true) -> {
                    parseTriple(trimmed, "DOMAIN_MIN", domainMin)
                }

                trimmed.startsWith("DOMAIN_MAX", ignoreCase = true) -> {
                    parseTriple(trimmed, "DOMAIN_MAX", domainMax)
                }

                trimmed.startsWith("LUT_3D_INPUT_RANGE", ignoreCase = true) -> {
                    val parts = trimmed.split(WHITESPACE_REGEX)
                    require(parts.size == 3) { "Invalid LUT_3D_INPUT_RANGE line" }
                    val lo = parts[1].toFloatOrNull() ?: throw IllegalArgumentException("Invalid input range min")
                    val hi = parts[2].toFloatOrNull() ?: throw IllegalArgumentException("Invalid input range max")
                    require(lo.isFinite() && hi.isFinite() && hi > lo) { "Invalid LUT_3D_INPUT_RANGE bounds" }
                    for (c in 0..2) {
                        domainMin[c] = lo
                        domainMax[c] = hi
                    }
                }

                else -> {
                    val table = data
                        ?: throw IllegalArgumentException("Missing LUT_3D_SIZE before data entries")
                    require(dataIndex + 3 <= table.size) { "Too many LUT data entries" }
                    val tokens = trimmed.split(WHITESPACE_REGEX)
                    require(tokens.size == 3) { "Expected 3 RGB values per line, got ${tokens.size}" }
                    for (c in 0..2) {
                        val v = tokens[c].toFloatOrNull()
                            ?: throw IllegalArgumentException("Invalid float in LUT data: ${tokens[c]}")
                        require(v.isFinite()) { "Non-finite value in LUT data" }
                        table[dataIndex++] = v
                    }
                }
            }
        }

        val finalSize = size ?: throw IllegalArgumentException("Missing LUT_3D_SIZE declaration")
        val finalData = data ?: throw IllegalArgumentException("Missing LUT data")
        val expected = finalSize * finalSize * finalSize * 3
        require(dataIndex == expected) { "Expected ${expected / 3} RGB rows, got ${dataIndex / 3}" }
        for (c in 0..2) {
            require(domainMax[c] > domainMin[c]) { "DOMAIN_MAX must be greater than DOMAIN_MIN" }
        }

        Lut3D(
            title = title,
            size = finalSize,
            domainMin = domainMin,
            domainMax = domainMax,
            data = finalData,
        )
    }

    private fun parseTriple(line: String, keyword: String, out: FloatArray) {
        val parts = line.split(WHITESPACE_REGEX)
        require(parts.size == 4) { "Invalid $keyword line" }
        for (c in 0..2) {
            val v = parts[c + 1].toFloatOrNull()
                ?: throw IllegalArgumentException("Invalid float in $keyword: ${parts[c + 1]}")
            require(v.isFinite()) { "Non-finite value in $keyword" }
            out[c] = v
        }
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}

internal object ReaderLutAtlasBuilder {
    fun gridCols(size: Int): Int = ceil(sqrt(size.toDouble())).toInt().coerceAtLeast(1)

    fun gridRows(size: Int, cols: Int = gridCols(size)): Int =
        ((size + cols - 1) / cols).coerceAtLeast(1)

    fun packRgba8888(lut: Lut3D): PackedLutAtlas {
        val n = lut.size
        val cols = gridCols(n)
        val rows = gridRows(n, cols)
        val width = cols * n
        val height = rows * n
        val pixels = IntArray(width * height) { 0xFF000000.toInt() }
        val src = lut.data

        var srcIdx = 0
        for (b in 0 until n) {
            val cellX = b % cols
            val cellY = b / cols
            val baseX = cellX * n
            val baseY = cellY * n
            for (g in 0 until n) {
                val rowOffset = (baseY + g) * width + baseX
                for (r in 0 until n) {
                    val rr = (src[srcIdx++].coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    val gg = (src[srcIdx++].coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    val bb = (src[srcIdx++].coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    // Always A=255 so premultiplied alpha paths can never corrupt stored LUT RGB bytes.
                    pixels[rowOffset + r] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                }
            }
        }

        return PackedLutAtlas(
            size = n,
            cols = cols,
            rows = rows,
            width = width,
            height = height,
            domainMin = lut.domainMin.copyOf(),
            domainMax = lut.domainMax.copyOf(),
            pixels = pixels,
        )
    }

    /**
     * Pure-Kotlin mirror of the AGSL trilinear atlas sampling (`2` bilinear slice taps + `mix` B,
     * with `0.5px` texel-center inset). Used by JVM unit tests.
     */
    fun sampleTrilinear(
        atlas: PackedLutAtlas,
        r: Float,
        g: Float,
        b: Float,
    ): FloatArray {
        val n = atlas.size
        val ur = ((r - atlas.domainMin[0]) / (atlas.domainMax[0] - atlas.domainMin[0])).coerceIn(0f, 1f)
        val ug = ((g - atlas.domainMin[1]) / (atlas.domainMax[1] - atlas.domainMin[1])).coerceIn(0f, 1f)
        val ub = ((b - atlas.domainMin[2]) / (atlas.domainMax[2] - atlas.domainMin[2])).coerceIn(0f, 1f)

        val z = ub * (n - 1)
        val z0 = floor(z).toInt().coerceIn(0, n - 1)
        val z1 = min(z0 + 1, n - 1)
        val fz = z - z0

        val c0 = sampleSliceBilinear(atlas, z0, ur, ug)
        val c1 = sampleSliceBilinear(atlas, z1, ur, ug)
        return floatArrayOf(
            c0[0] + (c1[0] - c0[0]) * fz,
            c0[1] + (c1[1] - c0[1]) * fz,
            c0[2] + (c1[2] - c0[2]) * fz,
        )
    }

    private fun sampleSliceBilinear(
        atlas: PackedLutAtlas,
        slice: Int,
        ur: Float,
        ug: Float,
    ): FloatArray {
        val n = atlas.size
        val cellX = slice % atlas.cols
        val cellY = slice / atlas.cols
        val fx = cellX * n + 0.5f + ur * (n - 1) - 0.5f
        val fy = cellY * n + 0.5f + ug * (n - 1) - 0.5f
        val minX = cellX * n
        val maxX = minX + n - 1
        val minY = cellY * n
        val maxY = minY + n - 1

        val x0 = floor(fx).toInt().coerceIn(minX, maxX)
        val x1 = min(x0 + 1, maxX)
        val y0 = floor(fy).toInt().coerceIn(minY, maxY)
        val y1 = min(y0 + 1, maxY)
        val tx = (fx - x0).coerceIn(0f, 1f)
        val ty = (fy - y0).coerceIn(0f, 1f)

        val p00 = atlas.pixels[y0 * atlas.width + x0]
        val p10 = atlas.pixels[y0 * atlas.width + x1]
        val p01 = atlas.pixels[y1 * atlas.width + x0]
        val p11 = atlas.pixels[y1 * atlas.width + x1]

        fun lerpChannel(shift: Int): Float {
            val v00 = ((p00 shr shift) and 0xFF) / 255f
            val v10 = ((p10 shr shift) and 0xFF) / 255f
            val v01 = ((p01 shr shift) and 0xFF) / 255f
            val v11 = ((p11 shr shift) and 0xFF) / 255f
            val top = v00 + (v10 - v00) * tx
            val bot = v01 + (v11 - v01) * tx
            return top + (bot - top) * ty
        }

        return floatArrayOf(lerpChannel(16), lerpChannel(8), lerpChannel(0))
    }

    fun toBitmap(atlas: PackedLutAtlas): Bitmap {
        return Bitmap.createBitmap(
            atlas.pixels,
            atlas.width,
            atlas.height,
            Bitmap.Config.ARGB_8888,
        )
    }
}

internal object ReaderLutStorage {
    private const val DIR_NAME = "reader_luts"

    private fun lutDir(context: Context): File {
        return File(context.filesDir, DIR_NAME).apply { mkdirs() }
    }

    private fun safeFile(context: Context, fileName: String): File? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
            return null
        }
        val dir = lutDir(context).canonicalFile
        val target = File(dir, fileName).canonicalFile
        return target.takeIf { it.parentFile == dir }
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        fallbackName: String,
    ): Result<ReaderLutEntry> = runCatching {
        val dir = lutDir(context)
        val tmp = File.createTempFile("lut_", ".tmp", dir)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open selected LUT file")
            var total = 0L
            input.use { src ->
                tmp.outputStream().use { dst ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = src.read(buf)
                        if (n <= 0) break
                        total += n
                        require(total <= ReaderLutParser.MAX_BYTES) { "LUT file exceeds 16 MB limit" }
                        dst.write(buf, 0, n)
                    }
                }
            }
            val parsed = tmp.inputStream().use { ReaderLutParser.parse(it) }.getOrThrow()
            val id = UUID.randomUUID().toString()
            val fileName = "$id.cube"
            val dest = File(dir, fileName)
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            val cleanName = (parsed.title ?: fallbackName.removeSuffix(".cube").removeSuffix(".CUBE"))
                .trim()
                .ifBlank { "LUT ${parsed.size}" }
                .take(32)
            ReaderLutEntry(
                id = id,
                name = cleanName,
                size = parsed.size,
                fileName = fileName,
            )
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    fun loadAtlas(context: Context, entry: ReaderLutEntry): PackedLutAtlas? {
        if (entry.isBuiltIn) {
            if (entry.fileName.isBlank() || entry.fileName.contains('/') || entry.fileName.contains('\\') ||
                entry.fileName.contains("..")
            ) {
                return null
            }
            return runCatching {
                context.assets.open("${ReaderLutBuiltins.ASSET_DIR}/${entry.fileName}").use {
                    ReaderLutBinary.parseToAtlas(it).getOrThrow()
                }
            }.getOrNull()
        }
        val file = safeFile(context, entry.fileName) ?: return null
        if (!file.exists()) return null
        return runCatching {
            val lut = file.inputStream().use { ReaderLutParser.parse(it) }.getOrThrow()
            ReaderLutAtlasBuilder.packRgba8888(lut)
        }.getOrNull()
    }

    fun delete(context: Context, entry: ReaderLutEntry) {
        if (entry.isBuiltIn) return
        safeFile(context, entry.fileName)?.delete()
    }
}
