package com.vkmint.android.fragment.messages.fwds

import android.os.Bundle
import com.vkmint.android.domain.Repository.messages
import com.vkmint.android.fragment.messages.AbsMessageListPresenter
import com.vkmint.android.model.Message
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO

class FwdsPresenter(accountId: Long, messages: List<Message>, savedInstanceState: Bundle?) :
    AbsMessageListPresenter<IFwdsView>(accountId, savedInstanceState) {
    fun fireTranscript(voiceMessageId: String?, peerId: Long, cmId: Int) {
        appendJob(
            messages.recogniseAudioMessage(accountId, voiceMessageId, cmId, peerId)
                .hiddenIO()
        )
    }

    init {
        if (messages.isNotEmpty()) {
            data.addAll(messages)
        }
    }
}