package com.vkmint.android.util

import dev.ragnarok.fenrir.module.FenrirNative
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class UncompressDefaultInterceptorTest {
    private lateinit var server: MockWebServer
    private var savedCompressFlag: Boolean = true
    private var savedNativeLoaded: Boolean = false

    @Before
    fun setUp() {
        savedCompressFlag = Utils.isCompressIncomingTraffic
        savedNativeLoaded = FenrirNative.isNativeLoaded
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        Utils.isCompressIncomingTraffic = savedCompressFlag
        setNativeLoaded(savedNativeLoaded)
        server.shutdown()
    }

    private fun setNativeLoaded(value: Boolean) {
        val field = FenrirNative::class.java.getDeclaredField("isNativeLoaded")
        field.isAccessible = true
        field.setBoolean(FenrirNative, value)
    }

    private fun gzip(text: String): Buffer {
        val out = Buffer()
        GzipSink(out).buffer().use { sink ->
            sink.writeUtf8(text)
        }
        return out
    }

    @Test
    fun sendsIdentityWhenCompressionDisabledOrNativeMissing() {
        Utils.isCompressIncomingTraffic = false
        setNativeLoaded(true)
        server.enqueue(MockResponse().setBody("ok"))

        val client = OkHttpClient.Builder()
            .addInterceptor(UncompressDefaultInterceptor)
            .build()
        client.newCall(Request.Builder().url(server.url("/a")).build()).execute().use { resp ->
            assertEquals("ok", resp.body.string())
        }
        assertEquals("identity", server.takeRequest().getHeader("Accept-Encoding"))

        Utils.isCompressIncomingTraffic = true
        setNativeLoaded(false)
        server.enqueue(MockResponse().setBody("ok2"))
        client.newCall(Request.Builder().url(server.url("/b")).build()).execute().use { resp ->
            assertEquals("ok2", resp.body.string())
        }
        assertEquals("identity", server.takeRequest().getHeader("Accept-Encoding"))
    }

    @Test
    fun sendsZstdAndGzipHeaderWhenEnabledAndNativeLoaded() {
        Utils.isCompressIncomingTraffic = true
        setNativeLoaded(true)
        server.enqueue(MockResponse().setBody("plain"))

        val client = OkHttpClient.Builder()
            .addInterceptor(UncompressDefaultInterceptor)
            .build()
        client.newCall(Request.Builder().url(server.url("/c")).build()).execute().use { resp ->
            assertEquals("plain", resp.body.string())
        }
        assertEquals("zstd, gzip", server.takeRequest().getHeader("Accept-Encoding"))
    }

    @Test
    fun decompressesGzipAndRewritesHeaders() {
        Utils.isCompressIncomingTraffic = true
        setNativeLoaded(false)
        val compressed = gzip("hello compressed world")
        val compressedSize = compressed.size.toString()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Encoding", "gzip")
                .setBody(compressed)
        )

        val client = OkHttpClient.Builder()
            .addInterceptor(UncompressDefaultInterceptor)
            .build()
        client.newCall(Request.Builder().url(server.url("/gz")).build()).execute().use { resp ->
            assertEquals("hello compressed world", resp.body.string())
            assertNull(resp.header("Content-Encoding"))
            assertNull(resp.header("Content-Length"))
            assertEquals(compressedSize, resp.header("Compressed-Content-Length"))
        }
    }
}
