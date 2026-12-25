package dev.ragnarok.filegallery.api.rest

import com.vkmint.common.ifNonNull
import com.vkmint.common.isMsgPack
import com.vkmint.common.kJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.decodeFromBufferedSource
import kotlinx.serialization.msgpack.MsgPack
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import kotlin.coroutines.cancellation.CancellationException

class SimplePostHttp(
    private val baseUrl: String?,
    okHttpClient: OkHttpClient.Builder
) {
    private class ClientTag(val owner: SimplePostHttp)

    private val client = okHttpClient.build()
    private val clientTag = ClientTag(this)

    fun stop() {
        for (call in client.dispatcher.queuedCalls()) {
            if (call.request().tag(ClientTag::class.java)?.owner === this) {
                call.cancel()
            }
        }
        for (call in client.dispatcher.runningCalls()) {
            if (call.request().tag(ClientTag::class.java)?.owner === this) {
                call.cancel()
            }
        }
    }

    fun <T : Any> requestFullUrl(
        url: String,
        body: RequestBody?,
        serial: KSerializer<T>,
        onlySuccessful: Boolean = true
    ): Flow<T> {
        return requestInternal(
            url,
            body,
            serial, onlySuccessful
        )
    }

    fun <T : Any> request(
        methodOrFullUrl: String,
        body: RequestBody?,
        serial: KSerializer<T>,
        onlySuccessful: Boolean = true
    ): Flow<T> {
        return requestInternal(
            if (baseUrl.isNullOrEmpty()) methodOrFullUrl else "$baseUrl/$methodOrFullUrl",
            body,
            serial, onlySuccessful
        )
    }

    private fun <T : Any> requestInternal(
        url: String,
        body: RequestBody?,
        serial: KSerializer<T>,
        onlySuccessful: Boolean
    ): Flow<T> {
        return flow {
            val request = Request.Builder()
                .tag(ClientTag::class.java, clientTag)
                .url(
                    url
                )
            body.ifNonNull(
                { request.post(it) }, { request.get() }
            )
            val call = client.newCall(request.build())
            try {
                val response = call.execute()
                if (!response.isSuccessful && onlySuccessful) {
                    throw HttpException(response.code)
                } else {
                    val ret = if (response.body.isMsgPack()) MsgPack().decodeFromOkioStream(
                        serial, response.body.source()
                    ) else kJson.decodeFromBufferedSource(
                        serial, response.body.source()
                    )
                    emit(ret)
                }
                response.close()
            } catch (e: CancellationException) {
                call.cancel()
                throw e
            }
        }
    }

    fun <T : Any> doMultipartForm(
        methodOrFullUrl: String,
        part: MultipartBody.Part,
        serial: KSerializer<T>, onlySuccessful: Boolean = true
    ): Flow<T> {
        val requestBodyMultipart: RequestBody =
            MultipartBody.Builder().setType(MultipartBody.FORM).addPart(part).build()
        return request(methodOrFullUrl, requestBodyMultipart, serial, onlySuccessful)
    }

    fun <T : Any> doMultipartFormFullUrl(
        url: String,
        part: MultipartBody.Part,
        serial: KSerializer<T>, onlySuccessful: Boolean = true
    ): Flow<T> {
        val requestBodyMultipart: RequestBody =
            MultipartBody.Builder().setType(MultipartBody.FORM).addPart(part).build()
        return requestFullUrl(url, requestBodyMultipart, serial, onlySuccessful)
    }
}
