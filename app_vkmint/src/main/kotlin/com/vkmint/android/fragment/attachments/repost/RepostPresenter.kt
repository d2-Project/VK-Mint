package com.vkmint.android.fragment.attachments.repost

import android.os.Bundle
import com.vkmint.android.R
import com.vkmint.android.domain.Repository
import com.vkmint.android.domain.interfaces.IWallsRepository
import com.vkmint.android.fragment.attachments.absattachmentsedit.AbsAttachmentsEditPresenter
import com.vkmint.android.model.AttachmentEntry
import com.vkmint.android.model.Post
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class RepostPresenter(
    accountId: Long, private val post: Post,
    private val targetGroupId: Long?, savedInstanceState: Bundle?
) :
    AbsAttachmentsEditPresenter<IRepostView>(accountId, savedInstanceState) {
    private val walls: IWallsRepository = Repository.walls
    private var publishingNow = false
    override fun onGuiCreated(viewHost: IRepostView) {
        super.onGuiCreated(viewHost)
        viewHost.setSupportedButtons(
            photo = false,
            audio = false,
            video = false,
            doc = false,
            poll = false,
            timer = false
        )
        resolveProgressDialog()
    }

    private fun resolveProgressDialog() {
        if (publishingNow) {
            view?.displayProgressDialog(
                R.string.please_wait,
                R.string.publication,
                false
            )
        } else {
            view?.dismissProgressDialog()
        }
    }

    private fun setPublishingNow(publishingNow: Boolean) {
        this.publishingNow = publishingNow
        resolveProgressDialog()
    }

    private fun onPublishError(throwable: Throwable) {
        setPublishingNow(false)
        showError(throwable)
    }

    private fun onPublishComplete() {
        setPublishingNow(false)
        view?.goBack()
    }

    fun fireReadyClick() {
        setPublishingNow(true)
        val body = getTextBody()
        appendJob(
            walls.repost(accountId, post.vkid, post.ownerId, targetGroupId, body)
                .fromIOToMain({ onPublishComplete() }) { throwable ->
                    onPublishError(
                        throwable
                    )
                })
    }

    init {
        data.add(AttachmentEntry(false, post))
    }
}