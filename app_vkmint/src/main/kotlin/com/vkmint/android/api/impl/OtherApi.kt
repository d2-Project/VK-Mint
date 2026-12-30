package com.vkmint.android.api.impl

import com.vkmint.android.api.interfaces.IOtherApi
import com.vkmint.android.api.interfaces.providers.IVKRestProvider
import com.vkmint.android.api.rest.HttpException
import com.vkmint.android.settings.Settings
import com.vkmint.common.isMsgPack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import okhttp3.FormBody
import okhttp3.Request
import kotlin.coroutines.cancellation.CancellationException

class OtherApi(private val accountId: Long, private val provider: IVKRestProvider) : IOtherApi {
    override fun rawRequest(
        method: String,
        postParams: Map<String, String>
    ): Flow<IOtherApi.RawResponse?> {
        val bodyBuilder = FormBody.Builder()
        for ((key, value) in postParams) {
            bodyBuilder.add(key, value)
        }
        return provider.provideNormalHttpClient(accountId)
            .flatMapConcat { client ->
                flow {
                    val request: Request = Request.Builder()
                        .url(
                            "https://" + Settings.get()
                                .main().apiDomain + "/method/" + method
                        )
                        .post(bodyBuilder.build())
                        .build()
                    val call = client.build().newCall(request)
                    try {
                        val raw = call.execute().use { response ->
                            if (!response.isSuccessful) {
                                throw HttpException(response.code)
                            }
                            IOtherApi.RawResponse(
                                bytes = response.body.bytes(),
                                isMsgPack = response.body.isMsgPack()
                            )
                        }
                        emit(raw)
                    } catch (e: CancellationException) {
                        call.cancel()
                        throw e
                    }
                }
            }
    }
}
