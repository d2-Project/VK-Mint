package com.vkmint.android.longpoll

import android.os.Handler
import android.os.Looper
import android.os.Message
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.longpoll.AddMessageUpdate
import com.vkmint.android.api.model.longpoll.ReactionMessageChangeUpdate
import com.vkmint.android.api.model.longpoll.VKApiLongpollUpdates
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.realtime.IRealtimeMessagesProcessor
import com.vkmint.common.util.Logger.d
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.android.util.coroutines.CoroutinesUtils.coroutineExceptionHandlerEmpty
import com.vkmint.android.util.coroutines.CoroutinesUtils.createPublishSubject
import com.vkmint.android.util.coroutines.CoroutinesUtils.fromScopeToMain
import com.vkmint.android.util.coroutines.CoroutinesUtils.myEmit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.SharedFlow
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

class AndroidLongpollManager internal constructor(
    private val networker: INetworker,
    private val messagesProcessor: IRealtimeMessagesProcessor
) : ILongpollManager, UserLongpoll.Callback {
    private val map: HashMap<Long, LongpollEntry> = HashMap(1)
    private val keepAlivePublisher = createPublishSubject<Long>()
    private val actionsPublisher = createPublishSubject<VKApiLongpollUpdates>()
    private val lock = Any()
    private val compositeJob = CompositeJob()
    override fun observe(): SharedFlow<VKApiLongpollUpdates> {
        return actionsPublisher
    }

    override fun observeKeepAlive(): SharedFlow<Long> {
        return keepAlivePublisher
    }

    private fun createLongpoll(accountId: Long): ILongpoll {
        return UserLongpoll(networker, accountId, this)
    }

    override fun forceDestroy(accountId: Long) {
        d(TAG, "forceDestroy, accountId: $accountId")
        synchronized(lock) {
            val entry = map[accountId]
            entry?.destroy()
        }
    }

    override fun keepAlive(accountId: Long) {
        d(TAG, "keepAlive, accountId: $accountId")
        synchronized(lock) {
            var entry = map[accountId]
            if (entry != null) {
                entry.deferDestroy()
            } else {
                entry = LongpollEntry(createLongpoll(accountId), this)
                map[accountId] = entry
                entry.connect()
            }
        }
    }

    internal fun notifyDestroy(entry: LongpollEntry) {
        d(TAG, "destroyed, accountId: " + entry.accountId)
        synchronized(lock) { map.remove(entry.accountId) }
    }

    internal fun notifyPreDestroy(entry: LongpollEntry) {
        d(TAG, "pre-destroy, accountId: " + entry.accountId)
        keepAlivePublisher.myEmit(entry.accountId)
    }

    override fun onUpdates(aid: Long, updates: VKApiLongpollUpdates) {
        d(TAG, "updates, accountId: $aid")
        updates.addMessageUpdates.nonNullNoEmpty {
            updates.messageReactionChangedUpdates.nonNullNoEmpty { st ->
                removeReactionMessageDuplicates(it, st)
            }

            messagesProcessor.process(aid, it)
        }
        if (!updates.isOnlyAddMessages()) {
            compositeJob.add(
                LongPollEventSaver()
                    .save(aid, updates)
                    .fromScopeToMain(MONO_SCHEDULER) {
                        onUpdatesSaved(updates)
                    }
            )
        }
    }

    private fun onUpdatesSaved(updates: VKApiLongpollUpdates) {
        actionsPublisher.myEmit(updates)
    }

    class LongpollEntry(
        val longpoll: ILongpoll,
        manager: AndroidLongpollManager
    ) {
        val handler: SocketHandler = SocketHandler(this)
        val managerReference: WeakReference<AndroidLongpollManager> = WeakReference(manager)
        val accountId: Long = longpoll.accountId
        var released = false
        fun connect() {
            longpoll.connect()
            handler.restartPreDestroy()
        }

        fun destroy() {
            handler.release()
            longpoll.shutdown()
            released = true
            val manager = managerReference.get()
            manager?.notifyDestroy(this)
        }

        fun deferDestroy() {
            handler.restartPreDestroy()
        }

        fun firePreDestroy() {
            val manager = managerReference.get()
            manager?.notifyPreDestroy(this)
        }

    }

    class SocketHandler(holder: LongpollEntry) :
        Handler(Looper.getMainLooper()) {
        val reference: WeakReference<LongpollEntry> = WeakReference(holder)
        fun restartPreDestroy() {
            removeMessages(PRE_DESTROY)
            removeMessages(DESTROY)
            sendEmptyMessageDelayed(PRE_DESTROY, 30000L)
        }

        fun postDestroy() {
            sendEmptyMessageDelayed(DESTROY, 30000L)
        }

        fun release() {
            removeMessages(PRE_DESTROY)
            removeMessages(DESTROY)
        }

        override fun handleMessage(msg: Message) {
            val holder = reference.get()
            if (holder != null && !holder.released) {
                when (msg.what) {
                    PRE_DESTROY -> {
                        postDestroy()
                        holder.firePreDestroy()
                    }

                    DESTROY -> holder.destroy()
                }
            }
        }

        companion object {
            const val PRE_DESTROY = 2
            const val DESTROY = 3
        }
    }

    companion object {
        internal fun removeReactionMessageDuplicates(
            addMessages: MutableList<AddMessageUpdate>,
            reactionUpdates: List<ReactionMessageChangeUpdate>
        ) {
            addMessages.removeAll { msg ->
                reactionUpdates.any { r -> msg.cmId == r.cmId && msg.peerId == r.peerId }
            }
        }

        private val TAG = AndroidLongpollManager::class.simpleName.orEmpty()
        private val MONO_SCHEDULER =
            CoroutineScope(
                SupervisorJob() +
                    Executors.newSingleThreadExecutor().asCoroutineDispatcher() +
                    coroutineExceptionHandlerEmpty
            )
    }
}