package com.vkmint.common.view.natives.animation

import android.content.Context
import android.util.Log
import com.vkmint.common.Common
import com.vkmint.common.util.coroutines.CommonCoroutines.isActive
import okhttp3.OkHttpClient
import okio.BufferedSource
import okio.buffer
import okio.sink
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

class ThorVGLottieNetworkCache(context: Context) {
    private val appContext = context.applicationContext

    fun fetch(url: String): File? {
        return synchronized(sync) {
            val cachedFile = File(parentDir(appContext), filenameForUrl(url, false))
            if (!cachedFile.exists()) {
                null
            } else {
                if (Common.isDebug) {
                    Log.d(
                        "ThorVGLottieNetworkCache",
                        "Cache hit for $url at ${cachedFile.absolutePath}"
                    )
                }
                cachedFile
            }
        }
    }

    fun isCachedFile(url: String): Boolean {
        synchronized(sync) {
            return File(parentDir(appContext), filenameForUrl(url, false)).exists()
        }
    }

    suspend fun writeTempCacheFile(url: String, source: BufferedSource): Boolean {
        val file = File(parentDir(appContext), filenameForUrl(url, true))
        val newFile: File
        synchronized(sync) {
            newFile = File(parentDir(appContext), filenameForUrl(url, false))
            if (newFile.exists()) {
                return true
            }
        }
        try {
            file.sink().buffer().use { output ->
                output.writeAll(source)
            }
        } catch (e: Exception) {
            file.delete()
            throw e
        }

        if (!isActive()) {
            file.delete()
            return false
        }
        synchronized(sync) {
            return if (newFile.exists()) {
                file.delete()
                true
            } else {
                val rs = file.renameTo(newFile)
                if (!rs) {
                    file.delete()
                }
                rs
            }
        }
    }

    companion object {
        private var okHttpBuilder: OnOkhttpCreate? = null
        private var okHttpClient: OkHttpClient? = null
        private val counter = AtomicInteger(0)
        private val sync = Any()
        private const val EXTENSION = ".json"

        fun setOnOkhttpCreate(client: () -> OkHttpClient.Builder) {
            okHttpBuilder = object : OnOkhttpCreate {
                override fun createOkHttpClient(): OkHttpClient = client().build()
            }
        }

        fun releaseOkHttpClient() {
            synchronized(this) {
                okHttpClient?.dispatcher?.cancelAll()
                okHttpClient?.connectionPool?.evictAll()
                okHttpClient = null
            }
        }

        fun getOkHttpClient(): OkHttpClient? {
            synchronized(this) {
                if (okHttpClient == null && okHttpBuilder != null) {
                    okHttpClient = okHttpBuilder?.createOkHttpClient()
                }
                return okHttpClient
            }
        }

        private fun sha256Hex(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format("%02x", b))
            }
            return sb.toString()
        }

        internal fun filenameForUrl(url: String, isTemp: Boolean) =
            "lottie_cache_" + sha256Hex(url) + if (isTemp) "$EXTENSION." + counter.addAndGet(1)
                .toString() + ".temp" else EXTENSION

        internal fun parentDir(context: Context): File {
            val file = File(context.cacheDir, "lottie_cache")
            if (file.isFile) {
                file.delete()
            }
            if (!file.exists()) {
                file.mkdirs()
            }
            return file
        }
    }

    interface OnOkhttpCreate {
        fun createOkHttpClient(): OkHttpClient
    }
}