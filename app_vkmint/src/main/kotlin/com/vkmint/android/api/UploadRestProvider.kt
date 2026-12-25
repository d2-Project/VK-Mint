package com.vkmint.android.api

import android.annotation.SuppressLint
import com.vkmint.android.Constants
import com.vkmint.android.UserAgentTool
import com.vkmint.android.api.HttpLoggerAndParser.toRequestBuilder
import com.vkmint.android.api.HttpLoggerAndParser.vkHeader
import com.vkmint.android.api.interfaces.providers.IUploadRestProvider
import com.vkmint.android.api.rest.SimplePostHttp
import com.vkmint.android.settings.IProxySettings
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@SuppressLint("CheckResult")
class UploadRestProvider(private val proxySettings: IProxySettings) : IUploadRestProvider {
    private val uploadRestLock = Any()

    @Volatile
    private var uploadRestInstance: SimplePostHttp? = null
    private fun onProxySettingsChanged() {
        synchronized(uploadRestLock) {
            if (uploadRestInstance != null) {
                uploadRestInstance?.stop()
                uploadRestInstance = null
            }
        }
    }

    override fun provideUploadRest(): Flow<SimplePostHttp> {
        return flow {
            if (uploadRestInstance == null) {
                synchronized(uploadRestLock) {
                    if (uploadRestInstance == null) {
                        uploadRestInstance = createUploadRest()
                    }
                }
            }
            emit(uploadRestInstance ?: return@flow)
        }
    }

    private fun createUploadRest(): SimplePostHttp {
        val builder: OkHttpClient.Builder = Utils.newOkHttpBuilder()
            .readTimeout(Constants.UPLOAD_TIMEOUT, TimeUnit.SECONDS)
            .connectTimeout(Constants.API_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(Constants.UPLOAD_TIMEOUT, TimeUnit.SECONDS)
            .callTimeout(Constants.UPLOAD_TIMEOUT, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val reqBuilder = chain.toRequestBuilder(false)
                if (Utils.isTrustedVkHost(chain.request().url.host)) {
                    reqBuilder.vkHeader(
                        Settings.get().accounts().currentType,
                        auth = false,
                        noCache = true
                    ).addHeader(
                        "Origin", Constants.WEB_ORIGIN
                    ).addHeader(
                        "Referer", Constants.WEB_REFERER
                    )
                }
                reqBuilder.addHeader("User-Agent", UserAgentTool.USER_AGENT_CURRENT_ACCOUNT)
                chain.proceed(reqBuilder.build())
            })
        ProxyUtil.applyProxyConfig(builder, proxySettings.activeProxy)
        HttpLoggerAndParser.adjustUpload(builder)
        HttpLoggerAndParser.configureToIgnoreCertificates(builder)
        return SimplePostHttp(
            "https://" + Settings.get().main().apiDomain + "/method",
            builder
        )
    }

    init {
        proxySettings.observeActive
            .sharedFlowToMain { onProxySettingsChanged() }
    }
}
