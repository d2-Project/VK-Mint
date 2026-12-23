package com.vkmint.android.longpoll

import com.vkmint.android.Constants
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.VKApiLongpollServer
import com.vkmint.android.api.model.longpoll.VKApiLongpollUpdates
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.util.Logger.d
import com.vkmint.android.util.PersistentLogger.logThrowable
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.android.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.android.util.coroutines.CoroutinesUtils.isActive
import com.vkmint.android.util.coroutines.CoroutinesUtils.toMain
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration.Companion.milliseconds

internal class UserLongpoll(
    private val networker: INetworker,
    override val accountId: Long,
    private val callback: Callback
) : ILongpoll {
    private val compositeJob = CompositeJob()
    private var key: String? = null
    private var server: String? = null
    private var ts: Long? = null
    private var retryAttempt: Int = 0

    private fun nextRetryDelayMs(): Long {
        val index = retryAttempt.coerceAtMost(BACKOFF_DELAYS_MS.lastIndex)
        retryAttempt = (retryAttempt + 1).coerceAtMost(BACKOFF_DELAYS_MS.lastIndex)
        return BACKOFF_DELAYS_MS[index]
    }

    private fun resetServerAttrs() {
        server = null
        key = null
        ts = null
    }

    override fun shutdown() {
        d(TAG, "shutdown, aid: $accountId")
        compositeJob.cancel()
    }

    override fun connect() {
        d(TAG, "connect, aid: $accountId")
        if (!isListeningNow) {
            retryAttempt = 0
            get()
        }
    }

    private val isListeningNow: Boolean
        get() = compositeJob.size() > 0

    private fun onServerInfoReceived(info: VKApiLongpollServer) {
        d(TAG, "onResponse, info: $info")
        retryAttempt = 0
        ts = info.ts
        key = info.key
        server = info.server
        get()
    }

    private fun onServerGetError(throwable: Throwable) {
        logThrowable("Longpoll, ServerGet", throwable)
        if (throwable is com.vkmint.android.api.exceptions.ApiException &&
            throwable.error.errorCode == com.vkmint.android.service.ApiErrorCodes.USER_AUTHORIZATION_FAILED
        ) {
            return
        }
        scheduleRetry()
    }

    private fun get() {
        compositeJob.clear()
        val serverIsValid = server.nonNullNoEmpty() && key.nonNullNoEmpty() && ts != null
        if (!serverIsValid) {
            compositeJob.add(
                networker.vkDefault(accountId)
                    .messages()
                    .getLongpollServer(true, V)
                    .fromIOToMain({ onServerInfoReceived(it) }) {
                        onServerGetError(
                            it
                        )
                    })
            return
        }
        compositeJob.add(
            networker.longpoll()
                .getUpdates(
                    "https://$server",
                    key,
                    ts ?: return,
                    Constants.LONGPOLL_WAIT,
                    MODE,
                    V
                )
                .fromIOToMain({ onUpdates(it) }) {
                    onUpdatesGetError(
                        it
                    )
                })
    }

    private fun onUpdates(updates: VKApiLongpollUpdates) {
        d(TAG, "onUpdates, updates: $updates")
        if (updates.failed == 1 && updates.ts > 0L) {
            retryAttempt = 0
            ts = updates.ts
            get()
        } else if (updates.failed > 0) {
            resetServerAttrs()
            scheduleRetry()
        } else {
            retryAttempt = 0
            ts = updates.ts
            if (updates.updatesCount > 0) {
                fixUpdates(updates)
                callback.onUpdates(accountId, updates)
            }
            get()
        }
    }

    private fun fixUpdates(updates: VKApiLongpollUpdates) {
        updates.addMessageUpdates.nonNullNoEmpty {
            for (update in it) {
                if (update.peerId == accountId) {
                    update.isOut = true
                }
                if (update.isOut) {
                    update.from = accountId
                }
            }
        }
    }

    private fun onUpdatesGetError(throwable: Throwable) {
        logThrowable("Longpoll, UpdatesGet", throwable)
        scheduleRetry()
    }

    private fun scheduleRetry() {
        val waitMs = nextRetryDelayMs()
        compositeJob.add(
            flow {
                delay(waitMs.milliseconds)
                emit(true)
            }.toMain { get() }
        )
    }

    interface Callback {
        fun onUpdates(aid: Long, updates: VKApiLongpollUpdates)
    }

    companion object {
        private const val TAG = "Longpoll_TAG"
        private val BACKOFF_DELAYS_MS = longArrayOf(2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 60_000L)
        private const val V = 21
        private const val MODE = (1 shl 1) or  //получать вложения;
                (1 shl 3) or // возвращать расширенный набор событий;
                (1 shl 7) //возвращать с сообщением параметр random_id (random_id может быть передан при отправке сообщения методом messages.send).
    }
}
