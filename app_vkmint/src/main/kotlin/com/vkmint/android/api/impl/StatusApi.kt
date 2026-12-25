package com.vkmint.android.api.impl

import com.vkmint.android.api.TokenType
import com.vkmint.android.api.interfaces.IStatusApi
import com.vkmint.android.api.interfaces.providers.IServiceProvider
import com.vkmint.android.api.services.IStatusService
import com.vkmint.common.util.coroutines.CoroutinesUtils.checkInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map

internal class StatusApi(accountId: Long, provider: IServiceProvider) :
    AbsApi(accountId, provider), IStatusApi {
    override fun set(text: String?, groupId: Long?): Flow<Boolean> {
        return provideService(IStatusService(), TokenType.USER)
            .flatMapConcat {
                it.set(text, groupId)
                    .map(extractResponseWithErrorHandling())
                    .checkInt()
            }
    }
}