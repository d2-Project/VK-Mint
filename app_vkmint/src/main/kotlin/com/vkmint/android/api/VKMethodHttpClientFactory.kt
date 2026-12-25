package com.vkmint.android.api

import com.vkmint.android.AccountType
import com.vkmint.android.Constants
import com.vkmint.android.UserAgentTool
import com.vkmint.android.api.HttpLoggerAndParser.toRequestBuilder
import com.vkmint.android.api.HttpLoggerAndParser.vkHeader
import com.vkmint.android.api.interfaces.providers.IVKMethodHttpClientFactory
import com.vkmint.android.model.ProxyConfig
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class VKMethodHttpClientFactory : IVKMethodHttpClientFactory {
    override fun createDefaultVkHttpClient(
        accountId: Long,
        config: ProxyConfig?
    ): OkHttpClient.Builder {
        return createDefaultVkApiOkHttpClient(
            DefaultVKApiInterceptor(
                accountId,
                Constants.API_VERSION
            ), config
        )
    }

    override fun createCustomVkHttpClient(
        accountId: Long,
        token: String,
        config: ProxyConfig?
    ): OkHttpClient.Builder {
        return createDefaultVkApiOkHttpClient(
            CustomTokenVKApiInterceptor(
                token,
                Constants.API_VERSION,
                Settings.get().accounts().getType(accountId),
                Settings.get().accounts().getDevice(accountId),
                accountId
            ), config
        )
    }

    private fun createDefaultVkApiOkHttpClient(
        interceptor: AbsVKApiInterceptor,
        config: ProxyConfig?
    ): OkHttpClient.Builder {
        val builder: OkHttpClient.Builder = Utils.newOkHttpBuilder()
            .addInterceptor(interceptor)
            .readTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .connectTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .callTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .addInterceptor(Utils.uncompressInterceptor)
        ProxyUtil.applyProxyConfig(builder, config)
        HttpLoggerAndParser.adjust(builder)
        HttpLoggerAndParser.configureToIgnoreCertificates(builder)
        return builder
    }

    override fun createRawVkApiOkHttpClient(
        @AccountType type: Int,
        customDeviceName: String?,
        config: ProxyConfig?
    ): OkHttpClient.Builder {
        val builder: OkHttpClient.Builder = Utils.newOkHttpBuilder()
            .readTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .connectTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .callTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val request = chain.toRequestBuilder(true).vkHeader(
                    type,
                    auth = false,
                    noCache = true
                )
                    .addHeader(
                        "User-Agent",
                        UserAgentTool.getAccountUserAgent(type, customDeviceName, false)
                    ).build()
                chain.proceed(request)
            }).addInterceptor(Utils.uncompressInterceptor)
        ProxyUtil.applyProxyConfig(builder, config)
        HttpLoggerAndParser.adjust(builder)
        HttpLoggerAndParser.configureToIgnoreCertificates(builder)
        return builder
    }
}
