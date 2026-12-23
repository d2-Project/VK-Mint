package com.vkmint.android.util

import android.content.Context
import com.vkmint.android.Constants
import com.vkmint.android.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.Request
import kotlin.coroutines.cancellation.CancellationException

object Mp3InfoHelper {
    fun getLength(url: String): Flow<Long> {
        return flow {
            val client = Utils.createOkHttp(Constants.API_TIMEOUT, false).build()
            val headRequest: Request = Request.Builder()
                .url(url)
                .head()
                .build()
            val headCall = client.newCall(headRequest)
            try {
                val headLength = headCall.execute().use { response ->
                    if (response.isSuccessful) {
                        response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                    } else if (response.code == 405 || response.code == 403 || response.code == 501) {
                        null
                    } else {
                        throw Exception(
                            "Server return " + response.code +
                                    " " + response.message
                        )
                    }
                }
                if (headLength != null) {
                    emit(headLength)
                    return@flow
                }
            } catch (e: CancellationException) {
                headCall.cancel()
                throw e
            }

            val rangeRequest: Request = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-0")
                .build()
            val rangeCall = client.newCall(rangeRequest)
            try {
                val totalLength = rangeCall.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw Exception(
                            "Server return " + response.code +
                                    " " + response.message
                        )
                    }
                    val fromRange = response.header("Content-Range")
                        ?.substringAfter('/', "")
                        ?.toLongOrNull()
                    if (fromRange != null && fromRange > 0L) {
                        fromRange
                    } else if (response.code == 200) {
                        response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                    } else {
                        null
                    }
                }
                if (totalLength == null || totalLength <= 0L) {
                    throw Exception("Empty content length!")
                }
                emit(totalLength)
            } catch (e: CancellationException) {
                rangeCall.cancel()
                throw e
            }
        }
    }

    fun getBitrate(duration: Int, size: Long): Int {
        if (duration <= 0 || size <= 0L) {
            return 0
        }
        return ((((size / duration) * 8)) / 1000).toInt()
    }

    fun getBitrate(context: Context, duration: Int, size: Long): String {
        return context.getString(
            R.string.bitrate,
            getBitrate(duration, size),
            Utils.BytesToSize(size)
        )
    }
}