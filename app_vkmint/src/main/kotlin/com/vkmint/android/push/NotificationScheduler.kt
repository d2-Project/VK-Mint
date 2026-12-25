package com.vkmint.android.push

import com.vkmint.common.util.coroutines.CoroutinesUtils.coroutineExceptionHandlerEmpty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

object NotificationScheduler {
    val INSTANCE = CoroutineScope(
        SupervisorJob() +
            Executors.newSingleThreadExecutor().asCoroutineDispatcher() +
            coroutineExceptionHandlerEmpty
    )
}