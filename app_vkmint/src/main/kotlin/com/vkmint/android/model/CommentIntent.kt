package com.vkmint.android.model

class CommentIntent(val authorId: Long) {
    var message: String? = null
        private set
    var replyToComment: Int? = null
        private set
    var replyToUser: Long = 0L
        private set
    var draftMessageId: Int? = null
        private set
    var stickerId: Int? = null
        private set
    var attachmentCounts: Int = 0
        private set

    fun setAttachmentCounts(counts: Int): CommentIntent {
        attachmentCounts = counts
        return this
    }

    fun setDraftMessageId(draftMessageId: Int?): CommentIntent {
        this.draftMessageId = draftMessageId
        return this
    }

    fun setReplyToComment(replyToComment: Int?): CommentIntent {
        this.replyToComment = replyToComment
        return this
    }

    fun setReplyToUser(replyToUser: Long): CommentIntent {
        this.replyToUser = replyToUser
        return this
    }

    fun setStickerId(stickerId: Int?): CommentIntent {
        this.stickerId = stickerId
        return this
    }

    fun setMessage(message: String?): CommentIntent {
        this.message = message
        return this
    }
}
