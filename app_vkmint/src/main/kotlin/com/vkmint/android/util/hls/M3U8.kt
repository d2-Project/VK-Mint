package com.vkmint.android.util.hls

import android.util.LruCache
import com.google.common.io.ByteStreams
import com.vkmint.android.Constants
import com.vkmint.android.settings.Settings
import com.vkmint.common.orZero
import com.vkmint.android.util.Utils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URL
import java.security.InvalidAlgorithmParameterException
import java.security.InvalidKeyException
import java.security.Key
import java.security.NoSuchAlgorithmException
import java.util.AbstractMap
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.NoSuchPaddingException
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.cancellation.CancellationException

class M3U8 {
    private val url: String
    private val outputFile: File?

    constructor(url: String, filename: String) {
        this.url = url
        outputFile = File(filename).absoluteFile
    }

    constructor(url: String) {
        this.url = url
        outputFile = null
    }

    val length: Flow<Long>
        get() = flow {
            if (Settings.get().main().isSaving_network_traffic) {
                emit(0L)
                return@flow
            }
            lengthCache.get(url)?.let { cached ->
                emit(cached)
                return@flow
            }
            var ret = 0L
            val client = Utils.createOkHttp(Constants.API_TIMEOUT, false).build()
            try {
                val mediaURL: URL
                var m3u8Url = URL(url)
                getStream(client, m3u8Url).use { im ->
                    if (im == null) {
                        emit(0L)
                        return@flow
                    }
                    BufferedReader(InputStreamReader(im)).use { br ->
                        var line: String?
                        val urls = ArrayList<Map.Entry<Long, URL>>()
                        var newurl: Long = 0
                        while (br.readLine().also { line = it } != null) {
                            line = line?.trim()
                            line ?: continue
                            val property = checkProperty(line)
                            newurl = if (property == null) {
                                0
                            } else if (property.type == "EXT-X-STREAM-INF") {
                                property.properties?.get("BANDWIDTH")?.toLongOrNull() ?: 1
                            } else if (property.type == "FILE" && newurl > 0) {
                                urls.add(AbstractMap.SimpleEntry(newurl, URL(m3u8Url, line)))
                                0
                            } else {
                                0
                            }
                        }
                        urls.sortWith { (key), [key1] ->
                            -key.compareTo(key1)
                        }
                        if (urls.isNotEmpty()) {
                            m3u8Url = urls[0].value
                        }
                    }
                }
                mediaURL = m3u8Url
                val list = ArrayList<TSDownload>()
                val iis = getStream(client, mediaURL)
                if (iis == null) {
                    emit(0L)
                    return@flow
                }
                BufferedReader(InputStreamReader(iis)).use { br ->
                    val type = KeyType.NONE
                    val key = ByteArray(16)
                    val iv = ByteArray(16)
                    var line: String?
                    while (br.readLine().also { line = it } != null) {
                        line = line?.trim()
                        line ?: continue
                        val property = checkProperty(line)
                        if (property != null) {
                            if (property.type == "FILE") {
                                val tsUrl = URL(mediaURL, line)
                                list.add(TSDownload(tsUrl, type, key, iv))
                                for (i in iv.size downTo 1) {
                                    iv[i - 1] = (iv[i - 1] + 1).toByte()
                                    if (iv[i - 1] != 0.toByte()) break
                                }
                            }
                        }
                    }
                }
                for (entry in list) {
                    val segLength = fetchSegmentLength(client, entry.url)
                    if (segLength <= 0L) {
                        emit(0L)
                        return@flow
                    }
                    ret += segLength
                }
            } catch (ex: Exception) {
                if (ex is CancellationException) {
                    throw ex
                }
                ex.printStackTrace()
                emit(0L)
                return@flow
            }
            val vtt = ret / 188L
            val result = (ret - vtt * 4).coerceAtLeast(0L)
            if (result > 0L) {
                lengthCache.put(url, result)
            }
            emit(result)
        }

    @Suppress("ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE", "UNUSED_VALUE")
    fun run(): Boolean {
        val client = Utils.createOkHttp(Constants.DOWNLOAD_TIMEOUT, false).build()
        try {
            val mediaURL: URL
            var m3u8Url = URL(url)
            getStream(client, m3u8Url).use { ll ->
                if (ll == null) {
                    return false
                }
                BufferedReader(InputStreamReader(ll)).use { br ->
                    var line: String?
                    val urls = ArrayList<Map.Entry<Long, URL>>()
                    var newurl: Long = 0
                    do {
                        line = br.readLine()?.trim()
                        line ?: continue
                        val property = checkProperty(line)
                        newurl = if (property == null) {
                            0
                        } else if (property.type == "EXT-X-STREAM-INF") {
                            property.properties?.get("BANDWIDTH")?.toLongOrNull() ?: 1
                        } else if (property.type == "FILE" && newurl > 0) {
                            urls.add(AbstractMap.SimpleEntry(newurl, URL(m3u8Url, line)))
                            0
                        } else {
                            0
                        }
                    } while (line != null)
                    urls.sortWith { (key), [key1] ->
                        -key.compareTo(key1)
                    }
                    if (urls.isNotEmpty()) {
                        m3u8Url = urls[0].value
                    }
                }
            }
            mediaURL = m3u8Url
            val list = ArrayList<TSDownload>()
            val iis = getStream(client, mediaURL) ?: return false
            BufferedReader(InputStreamReader(iis)).use { br ->
                var type: KeyType = KeyType.NONE
                val key = ByteArray(16)
                val iv = ByteArray(16)
                var line: String?
                do {
                    line = br.readLine()?.trim()
                    line ?: continue
                    val property = checkProperty(line)
                    if (property != null) {
                        if (property.type == "EXT-X-KEY") {
                            if ("NONE" == property.properties?.get("METHOD")) {
                                type = KeyType.NONE
                                continue
                            }
                            type = KeyType.AES128
                            val keyUrl = URL(mediaURL, property.properties?.get("URI"))
                            val ooo = getStream(client, keyUrl) ?: return false
                            ooo.use { ks ->
                                val keyLen = ks.read(key)
                                if (keyLen != key.size) {
                                    throw RuntimeException("key error")
                                }
                            }
                            if (property.properties?.get("IV") != null) {
                                var ivstr = property.properties?.get("IV")
                                ivstr = ivstr?.substring(2)
                                for (i in iv.indices) {
                                    iv[i] =
                                        ivstr?.substring(i * 2, (i + 1) * 2)?.toInt(16)?.toByte()
                                            .orZero()
                                }
                            } else {
                                Arrays.fill(iv, 0.toByte())
                            }
                        } else if (property.type == "FILE") {
                            val tsUrl = URL(mediaURL, line)
                            list.add(TSDownload(tsUrl, type, key, iv))
                            for (i in iv.size downTo 1) {
                                iv[i - 1] = (iv[i - 1] + 1).toByte()
                                if (iv[i - 1] != 0.toByte()) break
                            }
                        }
                    }
                } while (line != null)
            }
            val targetFile = outputFile ?: return false
            targetFile.parentFile?.mkdirs()
            var completed = false
            try {
                FileOutputStream(targetFile).use { fileStream ->
                    for (segment in list) {
                        if (segment.start(client)) {
                            fileStream.write(segment.data)
                        } else {
                            return false
                        }
                    }
                    completed = true
                }
            } finally {
                if (!completed) {
                    targetFile.delete()
                }
            }
        } catch (ex: Exception) {
            ex.printStackTrace()
            return false
        }
        return true
    }

    private enum class KeyType {
        NONE, AES128
    }

    private class TSDownload(val url: URL, val type: KeyType, key: ByteArray, iv: ByteArray) {
        val key: ByteArray = key.clone()
        val iv: ByteArray = iv.clone()
        lateinit var data: ByteArray
            private set

        fun start(client: OkHttpClient): Boolean {
            try {
                val iis = getStream(client, url) ?: return false
                val bytes: ByteArray = iis.use { raw ->
                    when (type) {
                        KeyType.AES128 -> {
                            CipherInputStream(raw, getAesCp(key, iv)).use { stream ->
                                ByteStreams.toByteArray(stream)
                            }
                        }

                        KeyType.NONE -> {
                            ByteStreams.toByteArray(raw)
                        }
                    }
                }
                check(bytes.size % TS_PACKET_SIZE == 0) { "MPEG2 TS Files that are not" }
                var i = 0
                while (i < bytes.size) {
                    check(bytes[i] == 0x47.toByte()) { "MPEG2 TS Files that are not" }
                    i += TS_PACKET_SIZE
                }
                data = bytes
            } catch (e: Exception) {
                e.printStackTrace()
                return false
            }
            return true
        }

        companion object {
            private const val TS_PACKET_SIZE = 188
            fun closeQuietly(closeable: Closeable?) {
                try {
                    closeable?.close()
                } catch (_: IOException) {
                    // Ignore.
                }
            }

            @Throws(
                NoSuchPaddingException::class,
                NoSuchAlgorithmException::class,
                InvalidAlgorithmParameterException::class,
                InvalidKeyException::class
            )
            fun getAesCp(key: ByteArray, iv: ByteArray): Cipher {
                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                val skey: Key = SecretKeySpec(key, "AES")
                val param = IvParameterSpec(iv)
                cipher.init(Cipher.DECRYPT_MODE, skey, param)
                return cipher
            }
        }

    }

    class Property {
        var type: String? = null
        var properties: MutableMap<String, String?>? = null
        var values: Array<String>? = null
        var value: String? = null
        override fun toString(): String {
            val sb = StringBuilder("Property type = ")
            sb.append(type)
            if (properties != null) {
                sb.append(", properties = { ")
                properties?.let {
                    for ([key, value1] in it) {
                        sb.append(key)
                        sb.append(" = ")
                        sb.append(value1)
                        sb.append(", ")
                    }
                }
                sb.append("}")
            }
            values?.let {
                sb.append(", values = [ ")
                for (i in it) {
                    sb.append(i)
                    sb.append(", ")
                }
                sb.append("]")
            }
            return sb.toString()
        }
    }

    companion object {
        private val lengthCache = LruCache<String, Long>(128)

        internal fun fetchSegmentLength(client: OkHttpClient, url: URL): Long {
            try {
                val headReq = Request.Builder().url(url).head().build()
                client.newCall(headReq).execute().use { response ->
                    if (response.isSuccessful) {
                        val len = response.header("Content-Length")?.toLongOrNull()
                            ?: response.header("Compressed-Content-Length")?.toLongOrNull()
                        if (len != null && len > 0L) {
                            return len
                        }
                    }
                }
            } catch (_: IOException) {
                // Fall back to a 1-byte range probe.
            }
            return try {
                val rangeReq = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=0-0")
                    .build()
                client.newCall(rangeReq).execute().use { response ->
                    if (!response.isSuccessful) {
                        return 0L
                    }
                    val contentRange = response.header("Content-Range")
                    val fromRange = contentRange?.substringAfter('/', "")?.toLongOrNull()
                    if (fromRange != null && fromRange > 0L) {
                        return fromRange
                    }
                    if (response.code == 200) {
                        response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L } ?: 0L
                    } else {
                        0L
                    }
                }
            } catch (_: IOException) {
                0L
            }
        }

        internal fun getStream(client: OkHttpClient, url: URL): InputStream? {
            val request: Request = Request.Builder()
                .url(url)
                .build()
            return try {
                val response = client.newCall(request).execute()
                if (!response.isSuccessful) {
                    response.close()
                    null
                } else {
                    object : FilterInputStream(response.body.byteStream()) {
                        override fun close() {
                            try {
                                super.close()
                            } finally {
                                response.close()
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                null
            }
        }

        internal fun checkProperty(line: String): Property? {
            val property = parseLine(line)
            if (property.type == "FILE") return property
            if (property.type == "EXT-X-STREAM-INF" && property.properties != null) {
                // #EXT-X-STREAM-INF:BANDWIDTH=1280000,CODECS="...",AUDIO="aac"
                if (property.properties?.get("BANDWIDTH") != null) {
                    try {
                        @Suppress("RETURN_VALUE_NOT_USED")
                        property.properties?.get("BANDWIDTH")?.toLong()
                    } catch (_: NumberFormatException) {
                        return null
                    }
                }
                return property
            }
            if (property.type == "EXTINF" && property.values != null) {
                // #EXTINF:10.23,
                try {
                    @Suppress("RETURN_VALUE_NOT_USED")
                    property.values?.get(0)?.toDouble()
                } catch (_: NumberFormatException) {
                    return null
                }
                return property
            }
            if (property.type == "EXT-X-KEY" && property.properties != null) {
                // #EXT-X-KEY:METHOD=AES-128,URI=\"(.*)\",IV=0[xX](.{32})
                val aes = "AES-128" == property.properties?.get("METHOD")
                if (!aes && "NONE" != property.properties?.get("METHOD")) {
                    return null
                }
                if (property.properties?.containsKey("URI") != true && aes) {
                    return null
                }
                return if (property.properties?.containsKey("IV") == true && property.properties?.get(
                        "IV"
                    )?.matches(
                        Regex("0[xX](.{32})")
                    ) != true
                ) {
                    null
                } else property
            }
            return null
        }

        private fun parseLine(line: String): Property {
            val ret = Property()
            if (!line.startsWith("#")) {
                ret.type = "FILE"
                ret.value = line
                return ret
            }
            val types = line.split(Regex(":"), 2).toTypedArray()
            ret.type = types[0].substring(1)
            if (types.size == 1) {
                return ret
            }
            ret.value = types[1]
            ret.values = splitProperty(types[1])
            ret.properties = HashMap()
            ret.values?.let {
                for (p in it) {
                    if (p.isNotEmpty()) {
                        val ps = p.split(Regex("="), 2).toTypedArray()
                        if (ps.size == 1) {
                            ret.properties?.put(p, null)
                        } else {
                            val k = ps[0]
                            var v = ps[1]
                            if (v[0] == '"' && v[v.length - 1] == '"') {
                                v = v.substring(1, v.length - 1)
                            }
                            ret.properties?.put(k, v)
                        }
                    }
                }
            }
            return ret
        }

        private fun splitProperty(line: String): Array<String> {
            val list = ArrayList<String>()
            var escape = false
            var quote = false
            val sb = StringBuilder()
            for (c in line.toCharArray()) {
                if (escape) {
                    escape = false
                } else if (quote) {
                    if (c == '"') quote = false
                } else {
                    if (c == ',') {
                        list.add(sb.toString())
                        sb.delete(0, sb.length)
                        continue
                    }
                    if (c == '\\') escape = true
                    if (c == '"') quote = true
                }
                sb.append(c)
            }
            list.add(sb.toString())
            return list.toArray(arrayOf())
        }
    }
}