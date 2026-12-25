package dev.ragnarok.filegallery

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
import dev.ragnarok.fenrir.module.FFmpegOkhttp
import dev.ragnarok.fenrir.module.FenrirNative
import dev.ragnarok.filegallery.Includes.stores
import dev.ragnarok.filegallery.activity.crash.CrashUtils
import dev.ragnarok.filegallery.media.music.MusicPlaybackController
import dev.ragnarok.filegallery.picasso.PicassoInstance
import dev.ragnarok.filegallery.picasso.transforms.PolyTransformation
import dev.ragnarok.filegallery.settings.CurrentTheme
import dev.ragnarok.filegallery.settings.Settings
import dev.ragnarok.filegallery.settings.theme.ThemesController
import com.vkmint.common.Common
import com.vkmint.common.CommonSlidrSettings
import com.vkmint.common.CommonUiBridge
import com.vkmint.common.util.Camera2ImageProcessingUtil
import com.vkmint.common.util.Camera2SurfaceUtil
import com.vkmint.common.util.coroutines.CoroutinesUtils
import com.vkmint.common.util.toast.CustomToast.Companion.createCustomToast
import dev.ragnarok.filegallery.util.ErrorLocalizer
import dev.ragnarok.filegallery.util.Utils
import dev.ragnarok.filegallery.util.existfile.FileExistJVM
import dev.ragnarok.filegallery.util.existfile.FileExistNative
import com.vkmint.common.view.natives.animation.AnimationNetworkCache
import com.vkmint.common.view.natives.animation.ThorVGLottieNetworkCache
import kotlinx.coroutines.flow.Flow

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
        AppCompatDelegate.setDefaultNightMode(Settings.get().main().nightMode)
        if (Settings.get().main().isDeveloper_mode) {
            CrashUtils.install(this)
        }

        FenrirNative.loadNativeLibrary(object : FenrirNative.NativeOnException {
            override fun onException(e: Error) {
                e.printStackTrace()
            }
        })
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
                Utils.createOkHttp(Constants.EXO_PLAYER_TIMEOUT)
            }
        } else {
            MusicPlaybackController.tracksExist = FileExistJVM()
        }
        AnimationNetworkCache.setOnOkhttpCreate {
            Utils.createOkHttp(Constants.PICASSO_TIMEOUT)
        }
        ThorVGLottieNetworkCache.setOnOkhttpCreate {
            Utils.createOkHttp(Constants.PICASSO_TIMEOUT)
        }
        Utils.isCompressIncomingTraffic = Settings.get().main().isCompress_incoming_traffic
        Utils.currentParser = Settings.get().main().currentParser
        PicassoInstance.init(this)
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
            override val userAgent: String get() = Constants.USER_AGENT
            override val appIconRoundRes: Int get() = R.mipmap.ic_launcher_round
            override val copyButtonTextRes: Int get() = R.string.button_copy
            override val moreInfoTextRes: Int get() = R.string.more_info
            override val okButtonTextRes: Int get() = R.string.button_ok
            override val detailsCopiedTextRes: Int
                get() = R.string.crash_error_activity_error_details_copied
            override val customSearchViewLayoutRes: Int get() = R.layout.custom_searchview
            override fun currentStyle(): Int = ThemesController.currentStyle()
            override fun prepareDensity(context: Context) = Utils.prepareDensity(context)
            override fun updateActivityContext(base: Context): Context =
                Utils.updateActivityContext(base)

            override fun registerColorsThorVG(context: Context) {}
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

            override fun isDoZoomPhoto(): Boolean = false
            override fun dispatchZoomTouch(event: MotionEvent, activity: Activity): Boolean = false
            override fun dismissZoomForActivity(activity: Activity) {}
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
                stores.searchQueriesStore().getQueries(sourceId)

            override fun insertSearchQuery(sourceId: Int, query: String): Flow<Boolean> =
                stores.searchQueriesStore().insertQuery(sourceId, query)
        }
    }
}
