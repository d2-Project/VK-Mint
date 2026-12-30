package com.vkmint.android.api.impl

import android.util.Log
import com.vkmint.android.Constants
import com.vkmint.android.Includes
import com.vkmint.android.api.TokenType
import com.vkmint.android.api.exceptions.ApiException
import com.vkmint.android.api.exceptions.OutOfDateException
import com.vkmint.android.api.interfaces.providers.IServiceProvider
import com.vkmint.android.api.model.Error
import com.vkmint.android.api.model.Params
import com.vkmint.android.api.model.interfaces.IAttachmentToken
import com.vkmint.android.api.model.response.BaseResponse
import com.vkmint.android.api.model.response.VKResponse
import com.vkmint.android.api.rest.HttpException
import com.vkmint.android.api.rest.IServiceRest
import com.vkmint.common.isMsgPack
import com.vkmint.common.kJson
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.nullOrEmpty
import com.vkmint.common.requireNonNull
import com.vkmint.android.service.ApiErrorCodes
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.refresh.RefreshToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.decodeFromBufferedSource
import kotlinx.serialization.msgpack.MsgPack
import okhttp3.FormBody
import okhttp3.Request
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

internal open class AbsApi(val accountId: Long, private val restProvider: IServiceProvider) {
    fun <T : IServiceRest> provideService(
        serviceClass: T,
        @TokenType vararg tokenTypes: Int
    ): Flow<T> {
        var pTokenTypes: IntArray = tokenTypes
        if (pTokenTypes.nullOrEmpty()) {
            pTokenTypes = intArrayOf(TokenType.USER) // user by default
        }
        return restProvider.provideService(accountId, serviceClass, *pTokenTypes)
    }

    @Suppress("unchecked_cast")
    private fun <T : Any> rawVKRequest(
        method: String,
        postParams: Map<String, String>,
        serializerType: KSerializer<*>
    ): Flow<BaseResponse<T>> {
        val bodyBuilder = FormBody.Builder()
        for ((key, value) in postParams) {
            bodyBuilder.add(key, value)
        }
        return Includes.networkInterfaces.getVkRestProvider().provideNormalHttpClient(accountId)
            .flatMapConcat { client ->
                flow {
                    val request: Request = Request.Builder()
                        .url(
                            method
                        )
                        .post(bodyBuilder.build())
                        .build()
                    val call = client.build().newCall(request)
                    try {
                        val k = call.execute().use { response ->
                            if (!response.isSuccessful) {
                                throw HttpException(response.code)
                            }
                            val decoded = if (response.body.isMsgPack()) MsgPack().decodeFromOkioStream(
                                serializerType, response.body.source()
                            ) as BaseResponse<T> else kJson.decodeFromBufferedSource(
                                serializerType, response.body.source()
                            ) as BaseResponse<T>
                            decoded.error?.let {
                                it.serializer = serializerType
                                val o = ArrayList<Params>()
                                for ((key, value) in postParams) {
                                    val tmp = Params()
                                    tmp.key = key
                                    tmp.value = value
                                    o.add(tmp)
                                }
                                val tmp = Params()
                                tmp.key = "post_url"
                                tmp.value = method
                                o.add(tmp)
                                var authHeader = response.request.header("Authorization")
                                if (authHeader.nonNullNoEmpty()) {
                                    authHeader = authHeader.removePrefix("Bearer ")
                                    it.replayAccessToken = authHeader
                                }
                                it.requestParams = o
                            }
                            decoded
                        }
                        emit(k)
                    } catch (e: CancellationException) {
                        call.cancel()
                        throw e
                    }
                }
            }
    }

    private fun rawVKRequestOnly(
        method: String,
        postParams: Map<String, String>
    ): Flow<VKResponse> {
        val bodyBuilder = FormBody.Builder()
        for ((key, value) in postParams) {
            bodyBuilder.add(key, value)
        }
        return Includes.networkInterfaces.getVkRestProvider().provideNormalHttpClient(accountId)
            .flatMapConcat { client ->
                flow {
                    val request: Request = Request.Builder()
                        .url(
                            method
                        )
                        .post(bodyBuilder.build())
                        .build()
                    val call = client.build().newCall(request)
                    try {
                        val decoded = call.execute().use { response ->
                            if (!response.isSuccessful) {
                                throw HttpException(response.code)
                            }
                            if (response.body.isMsgPack()) MsgPack().decodeFromOkioStream(
                                VKResponse.serializer(),
                                response.body.source()
                            ) else kJson.decodeFromBufferedSource(
                                VKResponse.serializer(),
                                response.body.source()
                            )
                        }
                        emit(decoded)
                    } catch (e: CancellationException) {
                        call.cancel()
                        throw e
                    }
                }
            }
    }

    private suspend fun handleError(error: Error, params: HashMap<String, String>): Boolean {
        var handle = true
        when (error.errorCode) {
            ApiErrorCodes.TOO_MANY_REQUESTS_PER_SECOND, ApiErrorCodes.API_QUOTA_EXCEEDED -> {
                mutex.withLock {
                    delay((1000 + RANDOM.nextInt(500)).milliseconds)
                }
            }

            ApiErrorCodes.REFRESH_TOKEN, ApiErrorCodes.CLIENT_VERSION_DEPRECATED -> {
                val token = error.replayAccessToken ?: error.requests()["access_token"]
                    ?: Settings.get().accounts().getAccessToken(accountId)
                if (token.isNullOrEmpty() || !RefreshToken.upgradeToken(
                        accountId,
                        token
                    )
                ) {
                    handle = false
                } else {
                    params["access_token"] =
                        Settings.get().accounts().getAccessToken(accountId).orEmpty()
                }
            }

            ApiErrorCodes.VALIDATE_NEED -> {
                val redirectUri = error.redirectUri
                if (redirectUri.isNullOrEmpty()) {
                    return false
                }
                val provider = Includes.validationProvider
                provider.requestValidate(redirectUri, accountId)
                var code = false
                for (attempt in 0 until 120) {
                    try {
                        code = provider.lookupState(redirectUri)
                        if (code) {
                            break
                        } else {
                            delay(1000.milliseconds)
                        }
                    } catch (_: OutOfDateException) {
                        break
                    }
                }
                handle = code
                if (handle) {
                    params["access_token"] =
                        Settings.get().accounts().getAccessToken(accountId).orEmpty()
                }
            }

            ApiErrorCodes.CAPTCHA_NEED -> {
                val redirectUri = error.redirectUri
                if (redirectUri.nonNullNoEmpty()) {
                    val provider = Includes.vkIdCaptchaProvider
                    provider.requestCaptcha(
                        redirectUri,
                        "https://" + Settings.get().main().apiDomain
                    )
                    var successToken: String? = null
                    for (attempt in 0 until 120) {
                        try {
                            successToken = provider.lookupSuccessToken(redirectUri)
                            if (successToken != null) {
                                break
                            } else {
                                delay(1000.milliseconds)
                            }
                        } catch (_: OutOfDateException) {
                            break
                        }
                    }
                    if (successToken.nonNullNoEmpty()) {
                        params["success_token"] = successToken
                    } else {
                        handle = false
                    }
                }
            }

            else -> {
                handle = false
            }
        }
        return handle
    }

    fun <T : Any> extractResponseWithErrorHandling(): suspend (BaseResponse<T>) -> T = {
        val err = it.error
        if (err != null) {
            if (Constants.IS_DEBUG) {
                Log.w(
                    "FenrirVKError",
                    "code=${err.errorCode} msg=${err.errorMsg} method=${err["method"]}"
                )
            }
            val params = err.requests()

            if (!handleError(err, params)) {
                throw ApiException(err)
            } else {
                var method = err["post_url"]
                if ("empty" == method) {
                    method = "https://" + Settings.get()
                        .main().apiDomain + "/method/" + err["method"]
                }
                rawVKRequest<T>(
                    method,
                    params,
                    err.serializer ?: throw UnsupportedOperationException()
                ).map(extractResponseWithErrorHandling()).single()
            }
        } else {
            it.response ?: throw NullPointerException("VK return null response")
        }
    }

    fun checkResponseWithErrorHandling(): suspend (VKResponse) -> Boolean = {
        var resp = true
        it.error.requireNonNull { err ->
            val params = err.requests()
            if (!handleError(err, params)) {
                throw ApiException(err)
            } else {
                var method = err["post_url"]
                if ("empty" == method) {
                    method = "https://" + Settings.get()
                        .main().apiDomain + "/method/" + err["method"]
                }
                resp = rawVKRequestOnly(
                    method,
                    params
                ).map(checkResponseWithErrorHandling()).single()
            }
        }
        /*
        it.executeErrors.nonNullNoEmpty {
            it[0].requireNonNull { sit ->
                throw ApiException(sit)
            }
        }
         */
        resp
    }

    companion object {
        val mutex = Mutex()
        val RANDOM = Random(System.nanoTime())
        inline fun <reified T> join(
            tokens: Iterable<T>?,
            delimiter: String?,
            crossinline function: (T) -> String
        ): String? {
            if (tokens == null) {
                return null
            }
            val sb = StringBuilder()
            var firstTime = true
            for (token in tokens) {
                if (firstTime) {
                    firstTime = false
                } else {
                    sb.append(delimiter)
                }
                sb.append(function.invoke(token))
            }
            return sb.toString()
        }

        fun join(tokens: Iterable<*>?, delimiter: String): String? {
            if (tokens == null) {
                return null
            }
            val sb = StringBuilder()
            var firstTime = true
            for (token in tokens) {
                if (firstTime) {
                    firstTime = false
                } else {
                    sb.append(delimiter)
                }
                sb.append(token)
            }
            return sb.toString()
        }

        fun formatAttachmentToken(token: IAttachmentToken): String {
            return token.format()
        }

        fun toQuotes(word: String?): String? {
            return if (word == null) {
                null
            } else "\"" + word + "\""
        }

        fun integerFromBoolean(value: Boolean?): Int? {
            return if (value == null) null else if (value) 1 else 0
        }
    }
}
