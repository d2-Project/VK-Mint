package com.vkmint.android.util.hls

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.net.URL

class M3U8Test {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = OkHttpClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun checkProperty_parsesValidAndRejectsInvalidTags() {
        val fileProp = M3U8.checkProperty("seg0.ts")
        assertNotNull(fileProp)
        assertEquals("FILE", fileProp?.type)
        assertEquals("seg0.ts", fileProp?.value)

        val stream = M3U8.checkProperty("#EXT-X-STREAM-INF:BANDWIDTH=1280000,CODECS=\"avc1.4d401f\"")
        assertNotNull(stream)
        assertEquals("EXT-X-STREAM-INF", stream?.type)
        assertEquals("1280000", stream?.properties?.get("BANDWIDTH"))

        assertNull(M3U8.checkProperty("#EXT-X-STREAM-INF:BANDWIDTH=abc"))

        val extInf = M3U8.checkProperty("#EXTINF:10.23,")
        assertNotNull(extInf)
        assertEquals("10.23", extInf?.values?.get(0))
        assertNull(M3U8.checkProperty("#EXTINF:invalid,"))

        assertNotNull(
            M3U8.checkProperty("#EXT-X-KEY:METHOD=AES-128,URI=\"k.bin\",IV=0x0123456789abcdef0123456789abcdef")
        )
        assertNotNull(M3U8.checkProperty("#EXT-X-KEY:METHOD=NONE"))
        assertNull(M3U8.checkProperty("#EXT-X-KEY:METHOD=AES-128"))
        assertNull(M3U8.checkProperty("#EXT-X-KEY:METHOD=AES-128,URI=\"k.bin\",IV=0x1234"))
    }

    @Test
    fun fetchSegmentLength_usesHeadContentLengthFirst() {
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Length", "4096"))
        val len = M3U8.fetchSegmentLength(client, URL(server.url("/seg1.ts").toString()))
        assertEquals(4096L, len)
        assertEquals(1, server.requestCount)
        assertEquals("HEAD", server.takeRequest().method)
    }

    @Test
    fun fetchSegmentLength_fallsBackToRangeOn405() {
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-0/8192")
                .setBody("x")
        )
        val len = M3U8.fetchSegmentLength(client, URL(server.url("/seg2.ts").toString()))
        assertEquals(8192L, len)
        assertEquals(2, server.requestCount)
        assertEquals("HEAD", server.takeRequest().method)
        val rangeRequest = server.takeRequest()
        assertEquals("GET", rangeRequest.method)
        assertEquals("bytes=0-0", rangeRequest.getHeader("Range"))
    }

    @Test
    fun fetchSegmentLength_returnsZeroWhenBothProbesFail() {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(404))
        val len = M3U8.fetchSegmentLength(client, URL(server.url("/missing.ts").toString()))
        assertEquals(0L, len)
        assertEquals(2, server.requestCount)
    }
}
