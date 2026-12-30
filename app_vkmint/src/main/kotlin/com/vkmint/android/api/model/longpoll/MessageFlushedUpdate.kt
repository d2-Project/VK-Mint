package com.vkmint.android.api.model.longpoll

class MessageFlushedUpdate :
    AbsLongpollEvent(ACTION_MESSAGE_FLUSHED) {
    var cmId = 0
    var peerId = 0L
}