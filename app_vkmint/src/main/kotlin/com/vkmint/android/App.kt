package com.vkmint.android

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Handler
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatDelegate
import androidx.camera.core.ImageProcessingUtil
import androidx.camera.core.impl.utils.SurfaceUtil
import com.squareup.picasso3.Picasso
import com.squareup.picasso3.RequestCreator
import com.vkmint.android.activity.crash.CrashUtils
import com.vkmint.android.db.Stores
import com.vkmint.android.domain.Repository.messages
import com.vkmint.android.longpoll.NotificationHelper
import com.vkmint.android.media.music.MusicPlaybackController
import dev.ragnarok.fenrir.module.FFmpegOkhttp
import dev.ragnarok.fenrir.module.FenrirNative
import com.vkmint.android.picasso.PicassoInstance
import com.vkmint.android.picasso.transforms.PolyTransformation
import com.vkmint.android.service.ErrorLocalizer
import com.vkmint.android.service.KeepLongpollService
import com.vkmint.android.settings.CurrentTheme
import com.vkmint.android.settings.Settings
import com.vkmint.android.settings.theme.ThemesController
import com.vkmint.common.Common
import com.vkmint.common.CommonSlidrSettings
import com.vkmint.common.CommonUiBridge
import com.vkmint.common.util.Camera2ImageProcessingUtil
import com.vkmint.common.util.Camera2SurfaceUtil
import com.vkmint.common.util.coroutines.CoroutinesUtils
import com.vkmint.android.util.PersistentLogger
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import com.vkmint.android.util.existfile.FileExistJVM
import com.vkmint.android.util.existfile.FileExistNative
import com.vkmint.common.util.toast.CustomToast.Companion.createCustomToast
import com.vkmint.common.view.natives.animation.AnimationNetworkCache
import com.vkmint.common.view.natives.animation.ThorVGLottieNetworkCache
import com.vkmint.android.view.zoomhelper.ZoomHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapConcat

class App : Application() {
    override fun onCreate() {
        sInstanse = this

        super.onCreate()
        Common.isDebug = Constants.IS_DEBUG
        Common.uiBridge = createCommonUiBridge(this)
        CoroutinesUtils.toastErrorHandler = { throwable ->
            Handler(mainLooper).post {
                if (Settings.get().main().isDeveloper_mode) {
                    createCustomToast(this, null)?.showToastError(
                        ErrorLocalizer.localizeThrowable(this, throwable)
                    )
                }
            }
        }

        AppCompatDelegate.setDefaultNightMode(Settings.get().ui().nightMode)
        if (Settings.get().main().isDeveloper_mode) {
            CrashUtils.install(this)
        }

        if (Settings.get().main().isEnable_native) {
            FenrirNative.loadNativeLibrary(object : FenrirNative.NativeOnException {
                override fun onException(e: Error) {
                    PersistentLogger.logThrowable("NativeError", e)
                }
            })
        }
        FenrirNative.updateAppContext(this)
        FenrirNative.updateDensity(object : FenrirNative.OnGetDensity {
            override fun get(): Float {
                return Utils.density
            }
        })

        if (FenrirNative.isNativeLoaded) {
            MusicPlaybackController.tracksExist = FileExistNative()
            ImageProcessingUtil.setProcessingUtil(Camera2ImageProcessingUtil)
            SurfaceUtil.setSurfaceUtil(Camera2SurfaceUtil)
            FFmpegOkhttp.setOnFFmpegOkhttpCreate {
                Utils.createOkHttp(Constants.EXO_PLAYER_TIMEOUT, false)
            }
        } else {
            MusicPlaybackController.tracksExist = FileExistJVM()
        }
        AnimationNetworkCache.setOnOkhttpCreate {
            Utils.createOkHttp(Constants.GIF_TIMEOUT, false)
        }
        ThorVGLottieNetworkCache.setOnOkhttpCreate {
            Utils.createOkHttp(Constants.GIF_TIMEOUT, false)
        }
        Utils.isCompressIncomingTraffic = Settings.get().main().isCompress_incoming_traffic
        Utils.isCompressOutgoingTraffic = Settings.get().main().isCompress_outgoing_traffic
        Utils.currentParser = Settings.get().main().currentParser
        PicassoInstance.init(this, Includes.proxySettings)
        if (Settings.get().main().isKeepLongpoll) {
            KeepLongpollService.start(this)
        }

        messages
            .observePeerUpdates()
            .flatMapConcat {
                it.asFlow()
            }
            .sharedFlowToMain { update ->
                update.readIn?.let {
                    NotificationHelper.tryCancelNotificationForPeer(
                        this@App,
                        update.accountId,
                        update.peerId
                    )
                }
            }

        messages
            .observeSentMessages()
            .sharedFlowToMain {
                NotificationHelper.tryCancelNotificationForPeer(
                    this@App,
                    it.accountId,
                    it.peerId
                )
            }

        messages
            .observeMessagesSendErrors()
            .sharedFlowToMain {
                createCustomToast(this@App, null)?.showToastError(
                    ErrorLocalizer.localizeThrowable(this@App, it)
                )
                it.printStackTrace()
            }
    }

    companion object {
        @Volatile
        private var sInstanse: App? = null

        val instance: App
            get() {
                return sInstanse ?: throw IllegalStateException("App instance is null!!!")
            }

        private fun createCommonUiBridge(app: App): CommonUiBridge = object : CommonUiBridge {
            override val applicationContext: Context get() = app
            override val userAgent: String get() = UserAgentTool.USER_AGENT_CURRENT_ACCOUNT
            override val appIconRoundRes: Int get() = R.mipmap.ic_launcher_round
            override val copyButtonTextRes: Int get() = R.string.copy_data
            override val moreInfoTextRes: Int get() = R.string.more_info
            override val okButtonTextRes: Int get() = R.string.button_ok
            override val detailsCopiedTextRes: Int
                get() = R.string.crash_error_activity_error_details_copied
            override val customSearchViewLayoutRes: Int get() = R.layout.custom_searchview
            override fun currentStyle(): Int = ThemesController.currentStyle()
            override fun prepareDensity(context: Context) = Utils.prepareDensity(context)
            override fun updateActivityContext(base: Context): Context =
                Utils.updateActivityContext(base)

            override fun registerColorsThorVG(context: Context) = Utils.registerColorsThorVG(context)
            override fun getColorPrimary(context: Context): Int =
                CurrentTheme.getColorPrimary(context)

            override fun getColorSecondary(context: Context): Int =
                CurrentTheme.getColorSecondary(context)

            override fun getColorBackground(context: Context): Int =
                CurrentTheme.getColorBackground(context)

            override fun getColorToast(context: Context): Int = CurrentTheme.getColorToast(context)
            override fun getColorDivider(context: Context): Int =
                CurrentTheme.getDividerColorColor(context)

            override fun localizeThrowable(context: Context?, throwable: Throwable?): String =
                ErrorLocalizer.localizeThrowable(context ?: app, throwable)

            override fun isDoZoomPhoto(): Boolean = Settings.get().main().isDo_zoom_photo
            override fun dispatchZoomTouch(event: MotionEvent, activity: Activity): Boolean =
                ZoomHelper.getInstance()?.dispatchTouchEvent(event, activity) == true

            override fun dismissZoomForActivity(activity: Activity) {
                ZoomHelper.getInstance()?.dismissForActivity(activity)
            }

            override fun getSlidrSettings(): CommonSlidrSettings {
                val s = Settings.get().main().slidrSettings
                return CommonSlidrSettings(
                    horizontalSensitive = s.horizontal_sensitive,
                    verticalSensitive = s.vertical_sensitive,
                    horizontalVelocityThreshold = s.horizontal_velocity_threshold,
                    verticalVelocityThreshold = s.vertical_velocity_threshold,
                    horizontalDistanceThreshold = s.horizontal_distance_threshold,
                    verticalDistanceThreshold = s.vertical_distance_threshold
                )
            }

            override fun picasso(): Picasso = PicassoInstance.with()
            override fun applyPolyTransformation(creator: RequestCreator): RequestCreator =
                creator.transform(PolyTransformation())

            override fun getSearchQueries(sourceId: Int): Flow<List<String>> =
                Stores.instance.tempStore().getSearchQueries(sourceId)

            override fun insertSearchQuery(sourceId: Int, query: String): Flow<Boolean> =
                Stores.instance.tempStore().insertSearchQuery(sourceId, query)
        }
    }
}
