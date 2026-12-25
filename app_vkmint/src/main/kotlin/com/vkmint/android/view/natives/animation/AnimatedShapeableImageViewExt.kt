package com.vkmint.android.view.natives.animation

import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.model.Video
import com.vkmint.android.settings.Settings
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.view.natives.animation.AnimatedShapeableImageView
import dev.ragnarok.fenrir.module.FenrirNative

fun AnimatedShapeableImageView.fromVKVideo(video: Video, autoPlay: Boolean) {
    if (!FenrirNative.isNativeLoaded) {
        notifyDecoderLoaded(false)
        return
    }
    val url = video.urlForPreviewInternal
    if (url.nonNullNoEmpty()) {
        fromFile(url, autoPlay)
        return
    }
    setExternalLoadJob(
        InteractorFactory.video.getById(
            Settings.get().accounts().current,
            video.ownerId,
            video.id,
            video.accessKey,
            false
        ).fromIOToMain({
            video.setHls(it.hls).setMp4link1080(it.mp4link1080)
                .setMp4link1440(it.mp4link1440).setMp4link2160(it.mp4link2160)
                .setMp4link720(it.mp4link720).setMp4link480(it.mp4link480)
                .setMp4link360(it.mp4link360).setMp4link240(it.mp4link240)
                .setTrailer(it.trailer)
            val url2 = it.urlForPreviewInternal
            if (url2.nonNullNoEmpty()) {
                fromFile(url2, autoPlay)
            } else {
                notifyDecoderLoaded(false)
            }
        }, {
            notifyDecoderLoaded(false)
        })
    )
}
