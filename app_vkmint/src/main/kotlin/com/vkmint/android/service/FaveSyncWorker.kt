package com.vkmint.android.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.vkmint.android.Includes
import com.vkmint.android.R
import com.vkmint.android.db.interfaces.ITempDataStorage
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.Repository
import com.vkmint.android.domain.interfaces.IBoardInteractor
import com.vkmint.android.domain.interfaces.ICommunitiesInteractor
import com.vkmint.android.domain.interfaces.IDocsInteractor
import com.vkmint.android.domain.interfaces.IFaveInteractor
import com.vkmint.android.domain.interfaces.IOwnersRepository
import com.vkmint.android.domain.interfaces.IPhotosInteractor
import com.vkmint.android.domain.interfaces.IRelationshipInteractor
import com.vkmint.android.domain.interfaces.IVideosInteractor
import com.vkmint.android.domain.interfaces.IWallsRepository
import com.vkmint.android.longpoll.AppNotificationChannels
import com.vkmint.android.longpoll.NotificationHelper
import com.vkmint.android.model.DocFilter
import com.vkmint.android.model.FavePage
import com.vkmint.android.model.ShortcutStored
import com.vkmint.android.model.criteria.WallCriteria
import com.vkmint.android.settings.Settings
import com.vkmint.android.settings.theme.ThemesController
import com.vkmint.common.toColor
import com.vkmint.android.util.AppPerms
import com.vkmint.android.util.DownloadWorkUtils
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.inMainThread
import com.vkmint.common.util.toast.CustomToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.single
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

class FaveSyncWorker(context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {
    private val ownersRepository: IOwnersRepository = Repository.owners
    private val relationshipInteractor: IRelationshipInteractor =
        InteractorFactory.relationship
    private val wallRepository: IWallsRepository = Repository.walls
    private val communitiesInteractor: ICommunitiesInteractor =
        InteractorFactory.community
    private val faves: IFaveInteractor = InteractorFactory.fave
    private val shortcuts: ITempDataStorage = Includes.stores.tempStore()
    private val board: IBoardInteractor = InteractorFactory.board
    private val mNotifyManager = createNotificationManager(applicationContext)
    private val photosInteractor: IPhotosInteractor = InteractorFactory.photo
    private val videointeractor: IVideosInteractor = InteractorFactory.video
    private val docsInteractor: IDocsInteractor = InteractorFactory.doc
    private fun createNotificationManager(context: Context): NotificationManagerCompat {
        val mNotifyManager = NotificationManagerCompat.from(context)
        mNotifyManager.createNotificationChannel(
            AppNotificationChannels.getDownloadChannel(
                context
            )
        )
        return mNotifyManager
    }

    private suspend fun createForeground() {
        val channel = NotificationChannel(
            "worker_channel",
            applicationContext.getString(R.string.channel_keep_work_manager),
            NotificationManager.IMPORTANCE_NONE
        )
        mNotifyManager.createNotificationChannel(channel)
        val builder = NotificationCompat.Builder(applicationContext, channel.id)
        builder.setContentTitle(applicationContext.getString(R.string.work_manager))
            .setContentText(applicationContext.getString(R.string.foreground_downloader))
            .setSmallIcon(com.vkmint.common.R.drawable.web)
            .setColor("#dd0000".toColor())
            .setOngoing(true)
        setForeground(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ForegroundInfo(
                    NotificationHelper.NOTIFICATION_DOWNLOAD_MANAGER,
                    builder.build(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                ForegroundInfo(
                    NotificationHelper.NOTIFICATION_DOWNLOAD_MANAGER,
                    builder.build()
                )
            }
        )
    }

    private val FAVE_GET_COUNT = 500
    private val PATTERN_WALL: Regex = Regex("vkmint_wall_(-?\\d*)_aid_(-?\\d*)")

    @SuppressLint("CheckResult")
    private suspend fun fetchInfo(id: Long, accountId: Long, log: StringBuilder) {
        log.append("###$accountId###$id\r\n")

        try {
            if (id >= 0) {
                ownersRepository.getFullUserInfo(
                    accountId,
                    id,
                    FetchMode.NET
                ).single()
            } else {
                ownersRepository.getFullCommunityInfo(
                    accountId,
                    abs(id),
                    FetchMode.NET
                ).single()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++FULL_OWNER_INFO++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------")
        }
        delay(500)
        try {
            wallRepository.getWall(accountId, id, 0, 20, WallCriteria.MODE_ALL, true).single()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++WALL++++++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
        delay(500)
        if (Settings.get().main().isOwnerInChangesMonitor(id)) {
            if (id >= 0) {
                try {
                    relationshipInteractor.getActualFriendsList(
                        accountId,
                        id,
                        null,
                        0
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++ACTUAL_FRIENDS++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
                delay(500)
                try {
                    relationshipInteractor.getFollowers(
                        accountId,
                        id,
                        1000,
                        0
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++FOLLOWERS++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
                delay(500)
                try {
                    relationshipInteractor.getMutualFriends(
                        accountId,
                        id,
                        1000,
                        0
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++MUTUAL++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
                delay(500)
                try {
                    communitiesInteractor.getActual(
                        accountId,
                        id,
                        1000,
                        0,
                        true
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++COMMUNITIES++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
            } else {
                try {
                    relationshipInteractor.getGroupMembers(
                        accountId,
                        abs(id),
                        0,
                        1000, null
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++MEMBERS++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
                delay(500)
                try {
                    board.getActualTopics(
                        accountId,
                        id,
                        20,
                        0
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++TOPICS++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
                delay(500)
                try {
                    faves.getOwnerPublishedArticles(
                        accountId,
                        id,
                        25,
                        0
                    ).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++ARTICLES++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------")
                }
                delay(500)
                try {
                    docsInteractor.request(accountId, id, DocFilter.Type.ALL).single()
                } catch (e: Exception) {
            if (e is CancellationException) throw e
                    log.append("+++++++++++++++DOCS++++++++++++++++++++++++++++\r\n")
                    log.append(
                        ErrorLocalizer.localizeThrowable(
                            applicationContext,
                            Utils.getCauseIfRuntime(e)
                        )
                    )
                    log.append("\r\n-----------------------------------------------\r\n")
                }
            }
        }
        delay(500)
        try {
            photosInteractor.getActualAlbums(accountId, id, 50, 0).single()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++PHOTO_ALBUMS++++++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
        delay(500)
        try {
            photosInteractor.get(
                accountId, id, -7, 100, 0, !Settings.get()
                    .main().isInvertPhotoRev
            ).single()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++PHOTO_FROM_WALL++++++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
        delay(500)
        try {
            photosInteractor.getAll(
                accountId,
                id,
                1,
                1,
                0,
                100
            ).single()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++PHOTO_ALL++++++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
        delay(500)
        try {
            photosInteractor.getUsersPhoto(
                accountId,
                id,
                1,
                if (Settings.get().main().isInvertPhotoRev) 1 else 0,
                0,
                100
            ).single()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        delay(500)
        try {
            videointeractor.get(accountId, id, -1, 50, 0).single()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++VIDEOS-1++++++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
        delay(500)
        try {
            videointeractor.get(accountId, id, -2, 50, 0).single()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++VIDEOS-2++++++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
    }

    @SuppressLint("MissingPermission")
    private fun createGroupNotification() {
        val notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager?
                ?: return
        val barNotifications = notificationManager.activeNotifications
        for (notification in barNotifications) {
            if (notification.id == NotificationHelper.NOTIFICATION_DOWNLOADING_GROUP) {
                return
            }
        }
        if (AppPerms.hasNotificationPermissionSimple(applicationContext)) {
            mNotifyManager.notify(
                NotificationHelper.NOTIFICATION_DOWNLOADING_GROUP,
                NotificationCompat.Builder(
                    applicationContext,
                    AppNotificationChannels.DOWNLOAD_CHANNEL_ID
                )
                    .setSmallIcon(com.vkmint.common.R.drawable.save)
                    .setCategory(NotificationCompat.CATEGORY_EVENT)
                    .setGroup("DOWNLOADING_OPERATION").setGroupSummary(true).build()
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun show_notification(
        notification: NotificationCompat.Builder,
        id: Int,
        cancel_id: Int?
    ) {
        if (cancel_id != null) {
            if (AppPerms.hasNotificationPermissionSimple(applicationContext)) {
                mNotifyManager.cancel(getId().toString(), cancel_id)
            }
        }
        if (id == NotificationHelper.NOTIFICATION_DOWNLOAD) {
            createGroupNotification()
        }
        if (AppPerms.hasNotificationPermissionSimple(applicationContext)) {
            mNotifyManager.notify(getId().toString(), id, notification.build())
        }
    }

    override suspend fun doWork(): Result {
        createForeground()

        var mBuilder = DownloadWorkUtils.createNotification(
            applicationContext,
            applicationContext.getString(R.string.sync),
            applicationContext.getString(R.string.bookmarks),
            com.vkmint.common.R.drawable.save,
            false
        )

        show_notification(mBuilder, NotificationHelper.NOTIFICATION_DOWNLOADING, null)

        val log = StringBuilder()
        val accountId = Settings.get().accounts().current

        val favesList: ArrayList<FavePage> = ArrayList()
        val shortcutList: ArrayList<ShortcutStored> = ArrayList()
        var tmpOffset = 0

        while (true) {
            try {
                delay(500)
                val pdg = faves.getPages(accountId, FAVE_GET_COUNT, tmpOffset, true).single()
                tmpOffset += FAVE_GET_COUNT
                favesList.addAll(pdg)
                if (Utils.safeCountOf(pdg) < FAVE_GET_COUNT) {
                    break
                }
            } catch (e: Exception) {
            if (e is CancellationException) throw e
                log.append("+++++++++++++++FAVE_USERS++++++++++++++++++++++++++++\r\n")
                log.append(
                    ErrorLocalizer.localizeThrowable(
                        applicationContext,
                        Utils.getCauseIfRuntime(e)
                    )
                )
                log.append("\r\n-----------------------------------------------\r\n")
                break
            }
        }
        tmpOffset = 0
        while (true) {
            try {
                delay(500)
                val pdg = faves.getPages(accountId, FAVE_GET_COUNT, tmpOffset, false).single()
                tmpOffset += FAVE_GET_COUNT
                favesList.addAll(pdg)
                if (Utils.safeCountOf(pdg) < FAVE_GET_COUNT) {
                    break
                }
            } catch (e: Exception) {
            if (e is CancellationException) throw e
                log.append("+++++++++++++++FAVE_GROUPS++++++++++++++++++++++++++++\r\n")
                log.append(
                    ErrorLocalizer.localizeThrowable(
                        applicationContext,
                        Utils.getCauseIfRuntime(e)
                    )
                )
                log.append("\r\n-----------------------------------------------\r\n")
                break
            }
        }
        try {
            shortcutList.addAll(shortcuts.getShortcutAll().single())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.append("+++++++++++++++SHORTCUT++++++++++++++++++++++++\r\n")
            log.append(
                ErrorLocalizer.localizeThrowable(
                    applicationContext,
                    Utils.getCauseIfRuntime(e)
                )
            )
            log.append("\r\n-----------------------------------------------\r\n")
        }
        val alls = (favesList.size + shortcutList.size).coerceAtLeast(1)
        var curr = 0

        for (i in favesList) {
            curr++
            val id = i.owner?.ownerId ?: continue
            fetchInfo(id, accountId, log)
            mBuilder.setContentTitle(
                applicationContext.getString(R.string.sync) + " " + (curr.toDouble() / alls * 100).toInt()
                    .toString() + "%"
            )
            mBuilder.setProgress(
                100,
                (curr.toDouble() / alls * 100).toInt(),
                false
            )
            show_notification(
                mBuilder,
                NotificationHelper.NOTIFICATION_DOWNLOADING,
                null
            )
        }
        for (i in shortcutList) {
            curr++
            var regexSuccess = false
            var sid = 0L
            var saccount_id = 0L
            try {
                val matcher = PATTERN_WALL.find(i.action)
                if (matcher != null) {
                    sid = matcher.groupValues.getOrNull(1)?.toLong()
                        ?: throw NumberFormatException("sid")
                    saccount_id = matcher.groupValues.getOrNull(2)?.toLong()
                        ?: throw NumberFormatException("account_id")
                    regexSuccess = true
                }
            } catch (e: Exception) {
            if (e is CancellationException) throw e
                log.append("+++++++++++++++REGEX_SHORTCUT++++++++++++++++++++++++\r\n")
                log.append(
                    ErrorLocalizer.localizeThrowable(
                        applicationContext,
                        Utils.getCauseIfRuntime(e)
                    )
                )
                log.append("\r\n-----------------------------------------------\r\n")
            }
            if (regexSuccess) {
                fetchInfo(sid, saccount_id, log)
            }
            mBuilder.setContentTitle(
                applicationContext.getString(R.string.sync) + " " + (curr.toDouble() / alls * 100).toInt()
                    .toString() + "%"
            )
            mBuilder.setProgress(
                100,
                (curr.toDouble() / alls * 100).toInt(),
                false
            )
            show_notification(
                mBuilder,
                NotificationHelper.NOTIFICATION_DOWNLOADING,
                null
            )
        }
        mBuilder = DownloadWorkUtils.createNotification(
            applicationContext,
            applicationContext.getString(R.string.sync),
            applicationContext.getString(R.string.success),
            com.vkmint.common.R.drawable.save,
            true
        )
        mBuilder.color = ThemesController.toastColor(false)

        show_notification(
            mBuilder,
            NotificationHelper.NOTIFICATION_DOWNLOAD,
            NotificationHelper.NOTIFICATION_DOWNLOADING
        )
        inMainThread {
            CustomToast.createCustomToast(applicationContext, null)
                ?.showToastBottom(R.string.success)
        }
        try {
            val file = File(Environment.getExternalStorageDirectory(), "vkmint_fave_sync_log.txt")
            FileOutputStream(file).use { out ->
                out.write(log.toString().toByteArray(Charsets.UTF_8))
            }
            applicationContext.sendBroadcast(
                @Suppress("deprecation")
                Intent(
                    Intent.ACTION_MEDIA_SCANNER_SCAN_FILE,
                    Uri.fromFile(file)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        return Result.success()
    }
}