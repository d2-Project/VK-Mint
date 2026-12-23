package com.vkmint.android.api

import com.vkmint.android.model.ProxyConfig
import com.vkmint.android.util.ValidationUtil
import okhttp3.Authenticator
import okhttp3.Credentials.basic
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy

object ProxyUtil {
    private fun responseCount(response: okhttp3.Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }

    private fun obtainAddress(config: ProxyConfig): InetSocketAddress {
        return if (ValidationUtil.isValidIpAddress(config.getAddress())) {
            InetSocketAddress(config.getAddress(), config.getPort())
        } else {
            InetSocketAddress.createUnresolved(config.getAddress(), config.getPort())
        }
    }

    fun applyProxyConfig(builder: OkHttpClient.Builder, config: ProxyConfig?) {
        if (config != null) {
            val proxy = Proxy(
                Proxy.Type.HTTP, obtainAddress(
                    config
                )
            )
            builder.proxy(proxy)
            if (config.isAuthEnabled()) {
                val authenticator = Authenticator { _, response ->
                    if (responseCount(response) >= 2) {
                        return@Authenticator null
                    }
                    val user = config.getUser()
                    val pass = config.getPass()
                    if (user.isNullOrEmpty() || pass == null) {
                        return@Authenticator null
                    }
                    response.request.newBuilder()
                        .header("Proxy-Authorization", basic(user, pass))
                        .build()
                }
                builder.proxyAuthenticator(authenticator)
            }
        }
    }
}