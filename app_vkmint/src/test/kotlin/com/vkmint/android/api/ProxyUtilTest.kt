package com.vkmint.android.api

import com.vkmint.android.model.ProxyConfig
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Proxy

class ProxyUtilTest {
    private fun proxy407Response(prior: Response? = null): Response {
        val request = Request.Builder().url("https://example.com/method/test").build()
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(407)
            .message("Proxy Authentication Required")
            .priorResponse(prior)
            .build()
    }

    @Test
    fun applyProxyConfig_nullLeavesBuilderUnchanged() {
        val builder = OkHttpClient.Builder()
        ProxyUtil.applyProxyConfig(builder, null)
        val client = builder.build()
        assertNull(client.proxy)
    }

    @Test
    fun applyProxyConfig_setsHttpProxyAndAuthenticatesFirst407Only() {
        val config = ProxyConfig().set(1, "127.0.0.1", 8080).setAuth("alice", "s3cr3t")
        val builder = OkHttpClient.Builder()
        ProxyUtil.applyProxyConfig(builder, config)
        val client = builder.build()

        val proxy = client.proxy
        assertNotNull(proxy)
        assertEquals(Proxy.Type.HTTP, proxy?.type())
        val address = proxy?.address() as InetSocketAddress
        assertEquals(8080, address.port)

        val firstAttempt = client.proxyAuthenticator.authenticate(null, proxy407Response())
        assertNotNull(firstAttempt)
        assertEquals(Credentials.basic("alice", "s3cr3t"), firstAttempt?.header("Proxy-Authorization"))

        val secondAttempt = client.proxyAuthenticator.authenticate(
            null,
            proxy407Response(prior = proxy407Response())
        )
        assertNull(secondAttempt)
    }

    @Test
    fun applyProxyConfig_returnsNullForMissingOrEmptyCredentials() {
        val emptyUser = ProxyConfig().set(2, "proxy.example.com", 3128).setAuth("", "pass")
        val emptyUserClient = OkHttpClient.Builder().also {
            ProxyUtil.applyProxyConfig(it, emptyUser)
        }.build()
        assertNull(emptyUserClient.proxyAuthenticator.authenticate(null, proxy407Response()))

        val nullUser = ProxyConfig().set(3, "proxy.example.com", 3128).setAuth(null, "pass")
        val nullUserClient = OkHttpClient.Builder().also {
            ProxyUtil.applyProxyConfig(it, nullUser)
        }.build()
        assertNull(nullUserClient.proxyAuthenticator.authenticate(null, proxy407Response()))

        val nullPass = ProxyConfig().set(4, "proxy.example.com", 3128).setAuth("alice", null)
        val nullPassClient = OkHttpClient.Builder().also {
            ProxyUtil.applyProxyConfig(it, nullPass)
        }.build()
        assertNull(nullPassClient.proxyAuthenticator.authenticate(null, proxy407Response()))
    }
}
