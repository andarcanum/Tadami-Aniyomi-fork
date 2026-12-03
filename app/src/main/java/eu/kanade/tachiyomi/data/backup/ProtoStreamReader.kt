package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.lnreader.LNReaderBackup
import kotlinx.serialization.SerializationException
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.util.zip.GZIPInputStream

private const val STREAM_BUFFER_SIZE = 64 * 1024
private const val LNREADER_PEEK_BYTES = 64
private const val SKIP_BUFFER_SIZE = 16 * 1024

internal fun openBackupPayloadStream(rawStream: InputStream): BufferedInputStream {
    val buffered = BufferedInputStream(rawStream, STREAM_BUFFER_SIZE)
    buffered.mark(4)
    val b0 = buffered.read()
    val b1 = buffered.read()
    buffered.reset()
    return if (b0 == 0x1F && b1 == 0x8B) {
        BufferedInputStream(GZIPInputStream(buffered, STREAM_BUFFER_SIZE), STREAM_BUFFER_SIZE)
    } else {
        buffered
    }
}

internal fun isLNReaderPayload(payloadStream: BufferedInputStream): Boolean {
    payloadStream.mark(LNREADER_PEEK_BYTES)
    val probe = ByteArray(LNREADER_PEEK_BYTES)
    val read = payloadStream.read(probe)
    payloadStream.reset()
    if (read <= 0) return false
    val header = if (read == probe.size) probe else probe.copyOf(read)
    return LNReaderBackup.isLNReaderContainer(header)
}

internal class ProtoStreamReader(
    private val input: InputStream,
) {
    private val skipBuffer = ByteArray(SKIP_BUFFER_SIZE)
    var bytesRead: Long = 0L
        private set

    inline fun forEachFieldUntil(
        endOffset: Long,
        block: (fieldNumber: Int, wireType: Int) -> Unit,
    ) {
        while (bytesRead < endOffset) {
            val tag = readVarintOrEof() ?: throw SerializationException("Truncated submessage")
            val fieldNumber = (tag ushr 3).toInt()
            val wireType = (tag and 0x7L).toInt()
            if (fieldNumber == 0) {
                throw SerializationException("Invalid protobuf field number 0")
            }
            block(fieldNumber, wireType)
        }
        if (bytesRead != endOffset) {
            throw SerializationException("Protobuf submessage length overrun")
        }
    }

    fun readVarintOrEof(): Long? {
        var result = 0L
        var shift = 0
        while (true) {
            val b = input.read()
            if (b < 0) {
                if (shift == 0) return null
                throw SerializationException("Truncated varint")
            }
            bytesRead++
            result = result or ((b.toLong() and 0x7F) shl shift)
            if (b and 0x80 == 0) return result
            shift += 7
            if (shift >= 64) throw SerializationException("Varint too long")
        }
    }

    fun readVarint(): Long = readVarintOrEof() ?: throw SerializationException("Truncated varint")

    fun readLength(): Int {
        val raw = readVarint()
        if (raw < 0 || raw > Int.MAX_VALUE) {
            throw SerializationException("Invalid protobuf length $raw")
        }
        return raw.toInt()
    }

    fun readBytes(length: Int, maxBytes: Int): ByteArray {
        if (length < 0 || length > maxBytes) {
            throw SerializationException("Protobuf field length $length exceeds limit $maxBytes")
        }
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buffer, offset, length - offset)
            if (read < 0) throw EOFException("Truncated protobuf message")
            offset += read
            bytesRead += read
        }
        return buffer
    }

    fun readString(length: Int, maxBytes: Int): String {
        if (length == 0) return ""
        return String(readBytes(length, maxBytes), Charsets.UTF_8)
    }

    fun skipField(wireType: Int) {
        when (wireType) {
            0 -> readVarint()
            1 -> skip(8L)
            2 -> skip(readLength().toLong())
            5 -> skip(4L)
            else -> throw SerializationException("Unsupported protobuf wire type $wireType")
        }
    }

    fun skip(count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val toRead = minOf(remaining, skipBuffer.size.toLong()).toInt()
            val read = input.read(skipBuffer, 0, toRead)
            if (read < 0) throw EOFException("Truncated protobuf message")
            remaining -= read
            bytesRead += read
        }
    }
}
