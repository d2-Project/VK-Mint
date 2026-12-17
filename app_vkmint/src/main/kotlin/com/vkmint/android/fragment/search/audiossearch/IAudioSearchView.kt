package com.vkmint.android.fragment.search.audiossearch

import com.vkmint.android.fragment.search.abssearch.IBaseSearchView
import com.vkmint.android.media.music.PlayerStatus
import com.vkmint.android.model.Audio

interface IAudioSearchView : IBaseSearchView<Audio> {
    fun notifyAudioChanged(index: Int)
    fun notifyAudioRemoved(index: Int)

    fun onOpenMenu(accountId: Long, position: Int, audio: Audio)
    fun onDownloadAudioNextStage()
    fun onStartAudioDownload(accountId: Long, position: Int, audio: Audio)
    fun onShowBitrate(duration: Int, size: Long)
    fun onSelectToSendAttachment(audios: ArrayList<Audio>)
    fun onServiceBindEvent(@PlayerStatus status: Int)
}