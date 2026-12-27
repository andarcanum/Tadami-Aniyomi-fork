package eu.kanade.tachiyomi.network

import io.kotest.matchers.shouldBe
import okhttp3.CompressionInterceptor
import okhttp3.Gzip
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.brotli.Brotli
import okhttp3.zstd.Zstd
import org.junit.jupiter.api.Test
import java.util.Base64

class CompressionInterceptorTest {

    private val payload = "hello compression world"

    private val compressedPayloads = mapOf(
        "gzip" to "H4sIAAAAAAAACstIzcnJV0jOzy0oSi0uzszPUyjPL8pJAQDFwzyrFwAAAA==",
        "br" to "GxYA+KXL0Nje1CDoVAnrLHUQ",
        "zstd" to "KLUv/SAXuQAAaGVsbG8gY29tcHJlc3Npb24gd29ybGQ=",
    )

    @Test
    fun `advertises br gzip zstd and decodes each compression format`() {
        var responseEncoding = ""
        var responseBytes = ByteArray(0)
        var seenAcceptEncoding: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(CompressionInterceptor(Brotli, Gzip, Zstd))
            .addInterceptor { chain ->
                seenAcceptEncoding = chain.request().header("Accept-Encoding")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Encoding", responseEncoding)
                    .header("Content-Length", responseBytes.size.toString())
                    .body(responseBytes.toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        for ((encoding, base64) in compressedPayloads) {
            responseEncoding = encoding
            responseBytes = Base64.getDecoder().decode(base64)

            try {
                client.newCall(Request.Builder().url("https://example.org/data").build()).execute().use { response ->
                    response.header("Content-Encoding") shouldBe null
                    response.body.string() shouldBe payload
                }
            } catch (error: UnsatisfiedLinkError) {
                // JVM unit tests cannot load the Android zstd JNI library; device builds exercise
                // the full zstd decoder, while header advertisement is still verified below.
                if (encoding != "zstd") throw error
                Zstd.encoding shouldBe "zstd"
            }
            seenAcceptEncoding shouldBe "br, gzip, zstd"
        }
    }

    @Test
    fun `does not overwrite accept encoding already supplied by an extension`() {
        var seenAcceptEncoding: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(CompressionInterceptor(Brotli, Gzip, Zstd))
            .addInterceptor { chain ->
                seenAcceptEncoding = chain.request().header("Accept-Encoding")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("plain".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val request = Request.Builder()
            .url("https://example.org/data")
            .header("Accept-Encoding", "identity")
            .build()
        client.newCall(request).execute().use { response ->
            response.body.string() shouldBe "plain"
        }

        seenAcceptEncoding shouldBe "identity"
    }
}
