package com.vkmint.android.api.interfaces

import kotlinx.coroutines.flow.Flow

interface IOtherApi {
    class RawResponse(val bytes: ByteArray, val isMsgPack: Boolean)

    fun rawRequest(method: String, postParams: Map<String, String>): Flow<RawResponse?>
}
