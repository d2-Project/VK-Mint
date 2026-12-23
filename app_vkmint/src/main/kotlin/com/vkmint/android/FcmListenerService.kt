package com.vkmint.android

import com.vkmint.common.kJsonPretty

import android.annotation.SuppressLint
import androidx.annotation.WorkerThread
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.vkmint.android.Includes.pushRegistrationResolver
import com.vkmint.android.longpoll.NotificationHelper
import com.vkmint.android.push.PushType
import com.vkmint.android.push.message.BirthdayFCMMessage
import com.vkmint.android.push.message.CommentFCMMessage
import com.vkmint.android.push.message.FCMMessage
import com.vkmint.android.push.message.FriendAcceptedFCMMessage
import com.vkmint.android.push.message.FriendFCMMessage
import com.vkmint.android.push.message.GroupInviteFCMMessage
import com.vkmint.android.push.message.LikeFCMMessage
import com.vkmint.android.push.message.MentionMessage
import com.vkmint.android.push.message.NewPostPushMessage
import com.vkmint.android.push.message.ReplyFCMMessage
import com.vkmint.android.push.message.WallPostFCMMessage
import com.vkmint.android.push.message.WallPublishFCMMessage
import com.vkmint.android.settings.ISettings
import com.vkmint.android.settings.Settings
import com.vkmint.common.util.Logger
import com.vkmint.android.util.PersistentLogger
import com.vkmint.android.util.coroutines.CoroutinesUtils.hiddenIO
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class FcmListenerService : FirebaseMessagingService() {
    @SuppressLint("CheckResult")
    @WorkerThread
    override fun onRegistered(installationId: String) {
        super.onRegistered(installationId)

        pushRegistrationResolver
            .resolvePushRegistration(
                installationId,
                applicationContext
            )
            .hiddenIO()
    }

    @WorkerThread
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val context = applicationContext
        val pushType = message.data["type"]
        val accountId = Settings.get()
            .accounts()
            .current
        if (accountId == ISettings.IAccountsSettings.INVALID_ID || pushType.isNullOrEmpty() || Settings.get()
                .main().isSettings_no_push
        ) {
            return
        }
        val registrationResolver = pushRegistrationResolver
        if (!registrationResolver.canReceivePushNotification(accountId)) {
            Logger.d(TAG, "Invalid push registration on VK")
            return
        }
        if (Constants.IS_DEBUG) {
            Logger.d(
                TAG,
                "onMessage, from: ${message.from}, pushType: $pushType, keys: ${message.data.keys}"
            )
        }
        if (Settings.get().main().isDump_fcm && PushType.ERASE != pushType) {
            PersistentLogger.logThrowable(
                "Push received",
                Exception(
                    "Key: $pushType, Dump: " + kJsonPretty.encodeToString(
                        MapSerializer(String.serializer(), String.serializer()),
                        message.data
                    )
                )
            )
        }
        try {
            when (pushType) {
                PushType.MSG, PushType.CHAT -> FCMMessage.fromRemoteMessage(message)
                    ?.notify(accountId)

                PushType.POST -> WallPostFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.COMMENT -> CommentFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.FRIEND -> FriendFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.NEW_POST -> NewPostPushMessage.fromRemoteMessage(accountId, message)
                    .notify(context)

                PushType.LIKE -> LikeFCMMessage.fromRemoteMessage(accountId, message)
                    ?.notify(context)

                PushType.REPLY -> ReplyFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.WALL_PUBLISH -> WallPublishFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.FRIEND_ACCEPTED -> FriendAcceptedFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.GROUP_INVITE -> GroupInviteFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.BIRTHDAY -> BirthdayFCMMessage.fromRemoteMessage(message)
                    ?.notify(context, accountId)

                PushType.SHOW_MESSAGE, PushType.VALIDATE_DEVICE, PushType.VALIDATE_ACTION -> NotificationHelper.showSimpleNotification(
                    context,
                    message
                )

                PushType.MENTION -> MentionMessage.fromRemoteMessage(message)
                    .notify(context, accountId)

                else -> {}
            }
        } catch (e: Exception) {
            PersistentLogger.logThrowable("Push issues", e)
            e.printStackTrace()
        }
    }

    companion object {
        private const val TAG = "FcmListenerService"
    }
}