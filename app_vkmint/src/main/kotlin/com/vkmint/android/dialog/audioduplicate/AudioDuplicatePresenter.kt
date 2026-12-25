package com.vkmint.android.dialog.audioduplicate

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.provider.BaseColumns
import android.provider.MediaStore
import androidx.core.net.toUri
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.fragment.base.RxSupportPresenter
import com.vkmint.common.getString
import com.vkmint.android.media.music.MusicPlaybackController.observeServiceBinding
import com.vkmint.android.media.music.PlayerStatus
import com.vkmint.android.model.Audio
import com.vkmint.android.util.Mp3InfoHelper.getBitrate
import com.vkmint.android.util.Mp3InfoHelper.getLength
import com.vkmint.common.util.coroutines.CancelableJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import com.vkmint.android.util.hls.M3U8
import com.vkmint.common.util.useCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class AudioDuplicatePresenter(
    private val accountId: Long,
    private val new_audio: Audio,
    private val old_audio: Audio,
    savedInstanceState: Bundle?
) : RxSupportPresenter<IAudioDuplicateView>(savedInstanceState) {
    private val mAudioInteractor = InteractorFactory.audio
    private val mPlayerDisposable = CancelableJob()
    private var audioListDisposable = CancelableJob()
    private var oldBitrate: Int? = null
    private var newBitrate: Int? = null
    private var needShowBitrateButton = true
    private val mp3AndBitrate: Unit
        get() {
            if (new_audio.needRefresh()) {
                audioListDisposable +=
                    mAudioInteractor.getById(accountId, listOf(new_audio))
                        .fromIOToMain({ t -> getBitrate(t[0]) }) {
                            getBitrate(
                                new_audio
                            )
                        }
            } else {
                getBitrate(new_audio)
            }
        }

    private fun doBitrate(url: String): Flow<Int> {
        return flow {
            val bitrate = MediaMetadataRetriever().useCompat { retriever ->
                retriever.setDataSource(url, HashMap())
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            }
            if (bitrate != null) {
                emit((bitrate.toLong() / 1000).toInt())
            } else {
                throw Throwable("Can't receipt bitrate!")
            }
        }
    }

    private fun getBitrate(audio: Audio) {
        val pUrl = audio.url
        if (pUrl.isNullOrEmpty()) {
            return
        }
        if (audio.isHLS) {
            audioListDisposable += M3U8(pUrl).length.fromIOToMain({ r ->
                newBitrate = getBitrate(audio.duration, r)
                view?.setNewBitrate(
                    newBitrate
                )
            }) { t -> onDataGetError(t) }
        } else if (!audio.isLocalServer) {
            audioListDisposable += getLength(pUrl).fromIOToMain({ r ->
                newBitrate = getBitrate(audio.duration, r)
                view?.setNewBitrate(
                    newBitrate
                )
            }) { t -> onDataGetError(t) }
        } else {
            audioListDisposable += doBitrate(pUrl).fromIOToMain({ r ->
                newBitrate = r
                view?.setNewBitrate(
                    newBitrate
                )
            }) { t -> onDataGetError(t) }
        }
    }

    private fun doLocalBitrate(context: Context, url: String): Flow<Int> {
        return flow {
            val fl = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns.DATA),
                BaseColumns._ID + "=? ",
                arrayOf(url.toUri().lastPathSegment),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(MediaStore.MediaColumns.DATA) else null
            }
            if (fl != null) {
                val bitrate = MediaMetadataRetriever().useCompat { retriever ->
                    retriever.setDataSource(fl)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                }
                if (bitrate != null) {
                    emit((bitrate.toLong() / 1000).toInt())
                } else {
                    throw Throwable("Can't receipt bitrate!")
                }
            } else {
                throw Throwable("Can't receipt bitrate!")
            }
        }
    }

    fun getBitrateAll(context: Context) {
        val pUrl = old_audio.url
        if (pUrl.isNullOrEmpty()) {
            return
        }
        needShowBitrateButton = false
        view?.updateShowBitrate(
            needShowBitrateButton
        )
        audioListDisposable += doLocalBitrate(context, pUrl).fromIOToMain({ r ->
            oldBitrate = r
            view?.setOldBitrate(
                oldBitrate
            )
            mp3AndBitrate
        }) { t -> onDataGetError(t) }
    }

    private fun onServiceBindEvent(@PlayerStatus status: Int) {
        when (status) {
            PlayerStatus.UPDATE_METADATA, PlayerStatus.SERVICE_KILLED, PlayerStatus.UPDATE_PLAY_PAUSE ->
                view?.displayData(
                    new_audio,
                    old_audio
                )

            PlayerStatus.REPEAT_MODE_CHANGED, PlayerStatus.SHUFFLE_MODE_CHANGED, PlayerStatus.UPDATE_PLAY_LIST, PlayerStatus.UPDATE_TRACK_INFO -> {}
        }
    }

    override fun onDestroyed() {
        mPlayerDisposable.cancel()
        audioListDisposable.cancel()
        super.onDestroyed()
    }

    override fun onGuiCreated(viewHost: IAudioDuplicateView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(new_audio, old_audio)
        viewHost.setNewBitrate(newBitrate)
        viewHost.setOldBitrate(oldBitrate)
        viewHost.updateShowBitrate(needShowBitrateButton)
    }

    private fun onDataGetError(t: Throwable) {
        view?.let {
            showError(
                it,
                t
            )
        }
    }

    init {
        mPlayerDisposable += observeServiceBinding()
            .sharedFlowToMain { onServiceBindEvent(it) }
    }
}