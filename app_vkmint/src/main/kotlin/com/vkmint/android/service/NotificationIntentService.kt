package com.vkmint.android.service

import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.vkmint.android.Extra
import com.vkmint.android.Includes
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.Repository.messages
import com.vkmint.common.ifNonNullNoEmpty
import com.vkmint.android.model.Message
import com.vkmint.android.model.SaveMessageBuilder
import com.vkmint.android.util.AppPerms
import com.vkmint.common.util.IntentService
import com.vkmint.common.util.coroutines.CoroutinesUtils.syncSingleSafe
import java.io.File

class NotificationIntentService : IntentService(NotificationIntentService::class.java.name) {
    override fun onHandleIntent(intent: Intent?) {
        intent ?: return

        if (intent.action == ACTION_RETRY_UPLOAD) {
            Includes.uploadManager.retryAll()
            return
        }

        val extras = intent.extras ?: return
        when {
            ACTION_ADD_MESSAGE == intent.action -> {
                val accountId = extras.getLong(Extra.ACCOUNT_ID)
                val peerId = extras.getLong(Extra.PEER_ID)
                val msg = RemoteInput.getResultsFromIntent(intent)
                msg?.getCharSequence(Extra.BODY).ifNonNullNoEmpty({
                    addMessage(accountId, peerId, it.toString())
                }, {})
            }

            ACTION_MARK_AS_READ == intent.action -> {
                val accountId = extras.getLong(Extra.ACCOUNT_ID)
                val peerId = extras.getLong(Extra.PEER_ID)
                val msgId = extras.getInt(Extra.MESSAGE_ID)
                messages.markAsRead(accountId, peerId, msgId).syncSingleSafe()
            }

            ACTION_DELETE_FILE == intent.action -> {
                if (AppPerms.hasNotificationPermissionSimple(this)) {
                    NotificationManagerCompat.from(this).cancel(
                        extras.getString(Extra.TYPE), extras.getInt(Extra.ID)
                    )
                }
                File(extras.getString(Extra.DOC) ?: return).delete()
            }

            ACTION_VALIDATE == intent.action -> {
                val accountId = extras.getLong(Extra.ACCOUNT_ID)
                val hash = extras.getString(Extra.HASH)
                hash.ifNonNullNoEmpty({
                    InteractorFactory.account
                        .validateAction(accountId, true, it).syncSingleSafe()
                }, {})
            }
        }
    }

    private fun addMessage(accountId: Long, peerId: Long, text: String) {
        try {
            val messagesInteractor = messages
            val builder = SaveMessageBuilder(accountId, peerId).setText(text)
            messagesInteractor.put(builder).syncSingleSafe()
        } catch (_: Throwable) {
            // не падаем в фоне уведомления; повторная отправка/очередь обработает позже
        } finally {
            try {
                messages.runSendingQueue()
            } catch (_: Throwable) {
            }
        }
    }

    companion object {
        const val ACTION_ADD_MESSAGE = "NotificationIntentService.ACTION_ADD_MESSAGE"
        const val ACTION_MARK_AS_READ = "NotificationIntentService.ACTION_MARK_AS_READ"
        const val ACTION_DELETE_FILE = "NotificationIntentService.ACTION_DELETE_FILE"
        const val ACTION_VALIDATE = "NotificationIntentService.ACTION_VALIDATE"
        const val ACTION_RETRY_UPLOAD = "NotificationIntentService.ACTION_RETRY_UPLOAD"

        fun intentForAddMessage(
            context: Context,
            accountId: Long,
            peerId: Long,
            msg: Message
        ): Intent {
            val intent = Intent(context, NotificationIntentService::class.java)
            intent.action = ACTION_ADD_MESSAGE
            intent.putExtra(Extra.ACCOUNT_ID, accountId)
            intent.putExtra(Extra.PEER_ID, peerId)
            intent.putExtra(Extra.MESSAGE, msg)
            return intent
        }

        fun intentForDeleteFile(
            context: Context,
            path: String,
            notificationId: Int,
            notificationTag: String
        ): Intent {
            val intent = Intent(context, NotificationIntentService::class.java)
            intent.action = ACTION_DELETE_FILE
            intent.putExtra(Extra.DOC, path)
            intent.putExtra(Extra.ID, notificationId)
            intent.putExtra(Extra.TYPE, notificationTag)
            return intent
        }

        fun intentForReadMessage(
            context: Context,
            accountId: Long,
            peerId: Long,
            msgId: Int
        ): Intent {
            val intent = Intent(context, NotificationIntentService::class.java)
            intent.action = ACTION_MARK_AS_READ
            intent.putExtra(Extra.ACCOUNT_ID, accountId)
            intent.putExtra(Extra.PEER_ID, peerId)
            intent.putExtra(Extra.MESSAGE_ID, msgId)
            return intent
        }

        fun intentForAccountValidate(
            context: Context,
            accountId: Long,
            hash: String
        ): Intent {
            val intent = Intent(context, NotificationIntentService::class.java)
            intent.action = ACTION_VALIDATE
            intent.putExtra(Extra.ACCOUNT_ID, accountId)
            intent.putExtra(Extra.HASH, hash)
            return intent
        }

        fun intentForRetryUpload(
            context: Context
        ): Intent {
            val intent = Intent(context, NotificationIntentService::class.java)
            intent.action = ACTION_RETRY_UPLOAD
            return intent
        }
    }
}
