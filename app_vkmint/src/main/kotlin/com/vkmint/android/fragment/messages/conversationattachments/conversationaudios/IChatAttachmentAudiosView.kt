package com.vkmint.android.fragment.messages.conversationattachments.conversationaudios

import com.vkmint.android.fragment.messages.conversationattachments.abschatattachments.IBaseChatAttachmentsView
import com.vkmint.android.media.music.PlayerStatus
import com.vkmint.android.model.Audio

interface IChatAttachmentAudiosView : IBaseChatAttachmentsView<Audio> {
    fun onOpenMenu(accountId: Long, position: Int, audio: Audio)
    fun onDownloadAudioNextStage()
    fun onStartAudioDownload(accountId: Long, position: Int, audio: Audio)
    fun onShowBitrate(duration: Int, size: Long)
    fun onSelectToSendAttachment(audios: ArrayList<Audio>)
    fun onServiceBindEvent(@PlayerStatus status: Int)
}