package com.vkmint.android.push.message

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.RemoteMessage
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.MainActivity
import com.vkmint.android.link.VKLinkParser.parse
import com.vkmint.android.link.types.WallPostLink
import com.vkmint.android.longpoll.AppNotificationChannels.getNewPostChannel
import com.vkmint.android.longpoll.AppNotificationChannels.newPostChannelId
import com.vkmint.android.longpoll.NotificationHelper
import com.vkmint.android.model.Community
import com.vkmint.android.place.PlaceFactory.getPostPreviewPlace
import com.vkmint.android.push.NotificationScheduler.INSTANCE
import com.vkmint.android.push.OwnerInfo.Companion.getRx
import com.vkmint.android.settings.Settings.get
import com.vkmint.android.util.AppPerms
import com.vkmint.android.util.PersistentLogger.logThrowable
import com.vkmint.android.util.Utils.makeImmutablePendingIntent
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromScopeToMain
import kotlin.math.abs

class WallPublishFCMMessage {
    // collapseKey: wall_publish, extras: Bundle[{from=376771982493, name=Fenrir for VK,
    // text=Тестирование уведомлений, type=wall_publish, place=wall-72124992_4914,
    // group_id=72124992, sandbox=0, collapse_key=wall_publish}]
    //public long from;
    //public String name;
    private var text: String? = null

    //public String type;
    private var place: String? = null
    private var group_id = 0L

    @SuppressLint("CheckResult")
    fun notify(context: Context, accountId: Long) {
        val app = context.applicationContext
        getRx(app, accountId, -abs(group_id))
            .fromScopeToMain(INSTANCE) { ownerInfo ->
                notifyImpl(
                    app,
                    ownerInfo.community,
                    ownerInfo.avatar
                )
            }
    }

    private fun notifyImpl(context: Context, community: Community, bitmap: Bitmap?) {
        val url = "${get().main().domain}/$place"
        val link = parse(url)
        if (link !is WallPostLink) {
            logThrowable("Push issues", Exception("Unknown place: $place"))
            return
        }
        val nManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager?
        nManager?.createNotificationChannel(getNewPostChannel(context))
        val builder = NotificationCompat.Builder(context, newPostChannelId)
            .setSmallIcon(R.drawable.pencil)
            .setLargeIcon(bitmap)
            .setContentTitle(community.fullName)
            .setContentText(context.getString(R.string.postings_you_the_news))
            .setSubText(text)
            .setAutoCancel(true)
        builder.priority = NotificationCompat.PRIORITY_HIGH
        val aid = get()
            .accounts()
            .current
        val intent = Intent(context, MainActivity::class.java)
        intent.putExtra(
            Extra.PLACE,
            getPostPreviewPlace(aid, link.postId, link.ownerId)
        )
        intent.action = MainActivity.ACTION_OPEN_PLACE
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        val contentIntent = PendingIntent.getActivity(
            context,
            link.postId,
            intent,
            makeImmutablePendingIntent(PendingIntent.FLAG_CANCEL_CURRENT)
        )
        builder.setContentIntent(contentIntent)
        val notification = builder.build()
        if (AppPerms.hasNotificationPermissionSimple(context)) {
            nManager?.notify(place, NotificationHelper.NOTIFICATION_WALL_PUBLISH_ID, notification)
        }
    }

    companion object {
        fun fromRemoteMessage(remote: RemoteMessage): WallPublishFCMMessage? {
            val message = WallPublishFCMMessage()
            //message.name = bundle.getString("name");
            //message.from = optLong(bundle, "from");
            message.group_id = remote.data["group_id"]?.toLong() ?: return null
            message.text = remote.data["text"]
            //message.type = bundle.getString("type");
            message.place = remote.data["place"]
            return message
        }
    }
}