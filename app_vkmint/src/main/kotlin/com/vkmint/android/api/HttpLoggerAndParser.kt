package com.vkmint.android.api

import android.annotation.SuppressLint
import android.os.Build
import com.vkmint.android.AccountType
import com.vkmint.android.Constants
import com.vkmint.android.api.model.Params
import com.vkmint.android.api.auth.AuthFailurePolicy
import com.vkmint.android.model.ParserType
import com.vkmint.android.settings.Settings
import com.vkmint.common.net.OkHttp3LoggingInterceptor
import com.vkmint.android.util.Utils
import okhttp3.CacheControl
import okhttp3.FormBody
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.GzipSink
import okio.buffer
import okio.gzip
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object HttpLoggerAndParser {
    abstract class GzipFormBody(val original: List<Params>) : RequestBody()

    fun FormBody.gzipFormBody(): GzipFormBody {
        val o = ArrayList<Params>(size)
        for (i in 0 until size) {
            val tmp = Params()
            tmp.key = name(i)
            tmp.value = value(i)
            o.add(tmp)
        }
        return object : GzipFormBody(o) {
            private val compressedBytes: ByteArray by lazy {
                val g = Buffer()
                GzipSink(g).buffer().use { f ->
                    this@gzipFormBody.writeTo(f)
                }
                g.readByteArray()
            }

            override fun contentType(): MediaType {
                return this@gzipFormBody.contentType()
            }

            override fun contentLength(): Long {
                return compressedBytes.size.toLong()
            }

            @Throws(IOException::class)
            override fun writeTo(sink: BufferedSink) {
                sink.write(compressedBytes)
            }

            override fun isOneShot(): Boolean {
                return this@gzipFormBody.isOneShot()
            }
        }
    }

    fun Interceptor.Chain.toRequestBuilder(supportCompressGzip: Boolean): Request.Builder {
        val request = request()
        val o = request.newBuilder()
        if (supportCompressGzip && request.body is FormBody && Utils.isCompressOutgoingTraffic) {
            (request.body as FormBody).gzipFormBody().let {
                o.header("Content-Encoding", "gzip")
                o.post(it)
            }
        }
        return o
    }

    fun Request.Builder.makeVK(supportCompressGzip: Boolean): Request.Builder {
        val request = build()
        if (supportCompressGzip && request.body is FormBody && Utils.isCompressOutgoingTraffic) {
            (request.body as FormBody).gzipFormBody().let {
                header("Content-Encoding", "gzip")
                post(it)
            }
        }
        return this
    }

    @Suppress("unused_parameter")
    fun Request.Builder.vkHeader(
        @AccountType type: Int,
        auth: Boolean,
        noCache: Boolean
    ): Request.Builder {
        addHeader("X-VK-Android-Client", "new")
            .addHeader("Client-Agent", "cv=1")
            .addHeader("X-Get-Processing-Time", "1")
            .addHeader("from", "mobile")
            .addHeader("net", "okhttp")
        if (noCache) {
            cacheControl(CacheControl.FORCE_NETWORK)
        }
        if (type != AccountType.IOS_HIDDEN) {
            addHeader("os", "android")
        } else {
            addHeader("os", "ios")
            addHeader("os-v", Build.VERSION.SDK_INT.toString())
            addHeader("sdk", Build.VERSION.SDK_INT.toString())
        }
        if (Utils.isOfficialVKType(type)) {
            addHeader("app", "vk")
            addHeader(
                "v",
                if (auth) Constants.AUTH_VK_ANDROID_APP_VERSION_NAME else Constants.API_VERSION
            )
            addHeader(
                "b",
                if (auth) Constants.AUTH_VK_ANDROID_APP_VERSION_CODE.toString() else Constants.VK_ANDROID_APP_VERSION_CODE.toString()
            )
        } else {
            addHeader("app", "kate")
            addHeader(
                "v",
                Constants.KATE_APP_VERSION_NAME
            )
            addHeader(
                "b",
                Constants.KATE_APP_VERSION_CODE.toString()
            )
        }
        if (Utils.currentParser == ParserType.MSGPACK) {
            addHeader("X-Response-Format", "msgpack")
        }
        return this
    }

    private val DEFAULT_LOGGING_INTERCEPTOR: OkHttp3LoggingInterceptor by lazy {
        OkHttp3LoggingInterceptor(
            pathSuppressor = AuthFailurePolicy::suppressBodyLogging
        ).apply {
            redactHeader("Authorization")
            redactHeader("Proxy-Authorization")
            redactHeader("Cookie")
            setLevel(OkHttp3LoggingInterceptor.Level.BODY)
        }
    }

    private val UPLOAD_LOGGING_INTERCEPTOR: OkHttp3LoggingInterceptor by lazy {
        OkHttp3LoggingInterceptor(
            pathSuppressor = AuthFailurePolicy::suppressBodyLogging
        ).apply {
            redactHeader("Authorization")
            redactHeader("Proxy-Authorization")
            redactHeader("Cookie")
            setLevel(OkHttp3LoggingInterceptor.Level.HEADERS)
        }
    }

    fun adjust(builder: OkHttpClient.Builder) {
        if (Constants.IS_DEBUG) {
            /*
            if (Settings.get().main().currentParser == ParserType.JSON) {
                builder.addInterceptor(DEFAULT_LOGGING_INTERCEPTOR)
            } else {
                builder.addInterceptor(UPLOAD_LOGGING_INTERCEPTOR)
            }
             */
            builder.addInterceptor(DEFAULT_LOGGING_INTERCEPTOR)
        }
    }

    fun adjustUpload(builder: OkHttpClient.Builder) {
        if (Constants.IS_DEBUG) {
            builder.addInterceptor(UPLOAD_LOGGING_INTERCEPTOR)
        }
    }

    fun configureToIgnoreCertificates(builder: OkHttpClient.Builder) {
        if (Settings.get().main().isValidate_tls) {
            return
        }
        try {
            val trustAllCerts: Array<TrustManager> = arrayOf(
                @SuppressLint("CustomX509TrustManager")
                object : X509TrustManager {
                    @SuppressLint("TrustAllX509TrustManager")
                    @Throws(CertificateException::class)
                    override fun checkClientTrusted(
                        chain: Array<X509Certificate>,
                        authType: String?
                    ) {
                    }

                    @SuppressLint("TrustAllX509TrustManager")
                    @Throws(CertificateException::class)
                    override fun checkServerTrusted(
                        chain: Array<X509Certificate>,
                        authType: String?
                    ) {
                    }

                    override fun getAcceptedIssuers(): Array<X509Certificate> {
                        return arrayOf()
                    }
                }
            )
            val sslContext: SSLContext = SSLContext.getInstance("TLS")
            sslContext.init(null, trustAllCerts, SecureRandom())
            val sslSocketFactory: SSLSocketFactory = sslContext.socketFactory
            builder.sslSocketFactory(sslSocketFactory, trustAllCerts[0] as X509TrustManager)
            builder.hostnameVerifier { _, _ -> true }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
