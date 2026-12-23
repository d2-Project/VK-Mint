package com.vkmint.android.api

import android.annotation.SuppressLint
import com.vkmint.android.AccountType
import com.vkmint.android.Constants
import com.vkmint.android.UserAgentTool
import com.vkmint.android.api.HttpLoggerAndParser.toRequestBuilder
import com.vkmint.android.api.HttpLoggerAndParser.vkHeader
import com.vkmint.android.api.interfaces.providers.IOtherVKRestProvider
import com.vkmint.android.api.rest.SimplePostHttp
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.settings.IProxySettings
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.UncompressDefaultInterceptor
import com.vkmint.android.util.Utils
import com.vkmint.android.util.coroutines.CoroutinesUtils.sharedFlowToMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.FormBody
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class OtherVKRestProvider @SuppressLint("CheckResult") constructor(private val proxySettings: IProxySettings) :
    IOtherVKRestProvider {
    private val longpollRestLock = Any()
    private val localServerRestLock = Any()
    @Volatile
    private var longpollRestInstance: SimplePostHttp? = null

    @Volatile
    private var localServerRestInstance: SimplePostHttp? = null
    private var localServerRestKey: Pair<String?, String?>? = null
    private fun onProxySettingsChanged() {
        synchronized(longpollRestLock) {
            if (longpollRestInstance != null) {
                longpollRestInstance?.stop()
                longpollRestInstance = null
            }
        }
        resetLocalServerRest()
    }

    private fun resetLocalServerRest() {
        synchronized(localServerRestLock) {
            if (localServerRestInstance != null) {
                localServerRestInstance?.stop()
                localServerRestInstance = null
            }
            localServerRestKey = null
        }
    }

    override fun provideAuthRest(
        @AccountType accountType: Int,
        customDevice: String?
    ): Flow<SimplePostHttp> {
        return flow {
            val builder: OkHttpClient.Builder = OkHttpClient.Builder()
                .readTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .connectTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .writeTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .callTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .addInterceptor(Interceptor { chain ->
                    val request =
                        chain.toRequestBuilder(false).vkHeader(
                            accountType,
                            auth = true,
                            noCache = true
                        )
                            .addHeader(
                                "User-Agent",
                                UserAgentTool.getAccountUserAgent(accountType, customDevice, true)
                            ).build()
                    chain.proceed(request)
                })
                .addInterceptor(UncompressDefaultInterceptor)
            ProxyUtil.applyProxyConfig(builder, proxySettings.activeProxy)
            HttpLoggerAndParser.adjust(builder)
            HttpLoggerAndParser.configureToIgnoreCertificates(builder)
            emit(SimplePostHttp("https://" + Settings.get().main().authDomain, builder))
        }
    }

    override fun provideAuthServiceRest(): Flow<SimplePostHttp> {
        return flow {
            val builder: OkHttpClient.Builder = OkHttpClient.Builder()
                .readTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .connectTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .writeTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .callTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
                .addInterceptor(Interceptor { chain ->
                    var vkAccessToken: String? = null
                    val original: Request = chain.request()
                    val formBuilder = FormBody.Builder()
                    val body = original.body
                    if (body is FormBody) {
                        for (i in 0 until body.size) {
                            val name = body.name(i)
                            when (name) {
                                "access_token" -> {
                                    vkAccessToken = body.value(i)
                                    continue
                                }
                            }
                            val value = body.value(i)
                            formBuilder.add(name, value)
                        }
                    }
                    val request =
                        chain.toRequestBuilder(false)
                            .vkHeader(
                                Settings.get().accounts().currentType,
                                auth = true,
                                noCache = true
                            )
                            .addHeader(
                                "User-Agent", UserAgentTool.AUTH_USER_AGENT_CURRENT_ACCOUNT
                            )
                            .apply {
                                if (body is FormBody) {
                                    post(formBuilder.build())
                                }
                            }
                    if (vkAccessToken.nonNullNoEmpty()) {
                        chain.proceed(
                            request.addHeader("Authorization", "Bearer $vkAccessToken").build()
                        )
                    } else {
                        chain.proceed(request.build())
                    }
                })
                .addInterceptor(UncompressDefaultInterceptor)
            ProxyUtil.applyProxyConfig(builder, proxySettings.activeProxy)
            HttpLoggerAndParser.adjust(builder)
            HttpLoggerAndParser.configureToIgnoreCertificates(builder)
            emit(
                SimplePostHttp(
                    "https://" + Settings.get().main().apiDomain + "/method",
                    builder
                )
            )
        }
    }

    private fun createLocalServerRest(): SimplePostHttp {
        val localSettings = Settings.get().main().localServer
        val builder: OkHttpClient.Builder = OkHttpClient.Builder()
            .readTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .connectTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .callTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val request =
                    chain.toRequestBuilder(false)
                        .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
                        .addHeader(
                            "User-Agent", UserAgentTool.USER_AGENT_CURRENT_ACCOUNT
                        ).build()
                chain.proceed(request)
            }).addInterceptor(Interceptor { chain ->
                if (chain.request().body is MultipartBody) {
                    return@Interceptor chain.proceed(chain.request())
                }
                val original = chain.request()
                val formBuilder = FormBody.Builder()
                val body = original.body
                if (body is FormBody) {
                    for (i in 0 until body.size) {
                        formBuilder.add(body.name(i), body.value(i))
                    }
                }
                localSettings.password.nonNullNoEmpty {
                    formBuilder.add("password", it)
                }
                val request = original.newBuilder()
                    .post(formBuilder.build())
                    .build()
                chain.proceed(request)
            }).addInterceptor(UncompressDefaultInterceptor)
        HttpLoggerAndParser.adjust(builder)
        HttpLoggerAndParser.configureToIgnoreCertificates(builder)
        val url = Utils.firstNonEmptyString(localSettings.url, "https://debug.dev")!!
        return SimplePostHttp("$url/method", builder)
    }

    private fun createLongpollRestInstance(): SimplePostHttp {
        val builder: OkHttpClient.Builder = OkHttpClient.Builder()
            .readTimeout(Constants.LONGPOLL_TIMEOUT, TimeUnit.SECONDS)
            .connectTimeout(Constants.LONGPOLL_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(Constants.LONGPOLL_TIMEOUT, TimeUnit.SECONDS)
            .callTimeout(Constants.LONGPOLL_TIMEOUT, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val request =
                    chain.toRequestBuilder(false)
                        .vkHeader(
                            Settings.get().accounts().currentType,
                            auth = false,
                            noCache = true
                        ).addHeader(
                            "User-Agent", UserAgentTool.USER_AGENT_CURRENT_ACCOUNT
                        ).build()
                chain.proceed(request)
            })
            .addInterceptor(UncompressDefaultInterceptor)
        ProxyUtil.applyProxyConfig(builder, proxySettings.activeProxy)
        HttpLoggerAndParser.adjust(builder)
        HttpLoggerAndParser.configureToIgnoreCertificates(builder)
        return SimplePostHttp(
            "https://" + Settings.get().main().apiDomain + "/method",
            builder
        )
    }

    override fun provideLocalServerRest(): Flow<SimplePostHttp> {
        return flow {
            val localSettings = Settings.get().main().localServer
            val currentKey = localSettings.url to localSettings.password
            val instance = synchronized(localServerRestLock) {
                if (localServerRestInstance == null || localServerRestKey != currentKey) {
                    localServerRestInstance?.stop()
                    localServerRestInstance = createLocalServerRest()
                    localServerRestKey = currentKey
                }
                localServerRestInstance
            }
            emit(instance ?: return@flow)
        }
    }

    override fun provideLongpollRest(): Flow<SimplePostHttp> {
        return flow {
            if (longpollRestInstance == null) {
                synchronized(longpollRestLock) {
                    if (longpollRestInstance == null) {
                        longpollRestInstance = createLongpollRestInstance()
                    }
                }
            }
            emit(longpollRestInstance ?: return@flow)
        }
    }

    init {
        proxySettings.observeActive
            .sharedFlowToMain { onProxySettingsChanged() }
    }
}
