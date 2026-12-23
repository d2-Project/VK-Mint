package com.vkmint.android.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vkmint.android.R
import com.vkmint.android.longpoll.ILongpollManager
import com.vkmint.android.longpoll.LongpollInstance
import com.vkmint.android.settings.ISettings
import com.vkmint.android.settings.Settings
import com.vkmint.common.toColor
import com.vkmint.android.util.AppPerms
import com.vkmint.android.util.Utils.makeImmutablePendingIntent
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.android.util.coroutines.CoroutinesUtils.sharedFlowToMain

class KeepLongpollService : Service() {
    private val compositeJob = CompositeJob()
    private lateinit var longpollManager: ILongpollManager
    override fun onCreate() {
        super.onCreate()
        startWithNotification()
        longpollManager = LongpollInstance.longpollManager
        sendKeepAlive()
        compositeJob.add(
            longpollManager.observeKeepAlive()
                .sharedFlowToMain { sendKeepAlive() }
        )
        compositeJob.add(
            Settings.get().accounts()
                .observeChanges
                .sharedFlowToMain { sendKeepAlive() }
        )
    }

    private fun sendKeepAlive() {
        val accountId = Settings.get().accounts().current
        if (accountId != ISettings.IAccountsSettings.INVALID_ID) {
            longpollManager.keepAlive(accountId)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && ACTION_STOP == intent.action) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun cancelNotification() {
        if (AppPerms.hasNotificationPermissionSimple(this)) {
            NotificationManagerCompat.from(this).cancel(FOREGROUND_SERVICE)
        }
    }

    override fun onDestroy() {
        compositeJob.cancel()
        cancelNotification()
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        return null
    }

    private fun startWithNotification() {
        val notificationIntent = Intent(this, KeepLongpollService::class.java)
        notificationIntent.action = ACTION_STOP
        notificationIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        val pendingIntent =
            PendingIntent.getService(
                this, 0, notificationIntent, makeImmutablePendingIntent(
                    PendingIntent.FLAG_CANCEL_CURRENT
                )
            )

        val channel = NotificationChannel(
            KEEP_LONGPOLL_CHANNEL,
            getString(R.string.channel_keep_longpoll),
            NotificationManager.IMPORTANCE_NONE
        )
        val nManager =
            NotificationManagerCompat.from(this)
        nManager.createNotificationChannel(channel)
        val builder = NotificationCompat.Builder(this, channel.id)
        val action_stop = NotificationCompat.Action.Builder(
            R.drawable.ic_arrow_down,
            getString(R.string.stop_action), pendingIntent
        )
            .build()
        builder.setContentTitle(getString(R.string.keep_longpoll_notification_title))
            .setContentText(getString(R.string.may_down_charge))
            .setSmallIcon(R.drawable.client_round)
            .addAction(action_stop)
            .setColor("#dd0000".toColor())
            .setOngoing(true)
        val War = NotificationCompat.WearableExtender()
        War.addAction(action_stop)
        War.startScrollBottom = true
        builder.extend(War)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                FOREGROUND_SERVICE,
                builder.build(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(FOREGROUND_SERVICE, builder.build())
        }
    }

    companion object {
        private const val ACTION_STOP = "KeepLongpollService.ACTION_STOP"
        private const val KEEP_LONGPOLL_CHANNEL = "keep_longpoll"
        private const val FOREGROUND_SERVICE = 120
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, KeepLongpollService::class.java)
                )
            } catch (e: IllegalStateException) {
                e.printStackTrace()
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, KeepLongpollService::class.java)
                context.stopService(intent)
            } catch (e: IllegalStateException) {
                e.printStackTrace()
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
        }
    }
}