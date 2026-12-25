package com.vkmint.android.fragment.photos.photoallcomment

import android.content.Context
import android.os.Bundle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vkmint.android.Includes.networkInterfaces
import com.vkmint.android.Includes.stores
import com.vkmint.android.R
import com.vkmint.android.activity.SendAttachmentsActivity.Companion.startForSendAttachments
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.Repository.owners
import com.vkmint.android.domain.impl.CommentsInteractor
import com.vkmint.android.domain.interfaces.ICommentsInteractor
import com.vkmint.android.domain.interfaces.IPhotosInteractor
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.fragment.base.PlaceSupportPresenter
import com.vkmint.android.model.AccessIdPairModel
import com.vkmint.android.model.Comment
import com.vkmint.android.model.WallReply
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.dummy
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class PhotoAllCommentPresenter(
    accountId: Long,
    private val owner_id: Long,
    savedInstanceState: Bundle?
) : PlaceSupportPresenter<IPhotoAllCommentView>(accountId, savedInstanceState) {
    private val photosInteractor: IPhotosInteractor = InteractorFactory.photo
    private val interactor: ICommentsInteractor =
        CommentsInteractor(networkInterfaces, stores, owners)
    private val mComments: ArrayList<Comment> = ArrayList()
    private val netDisposable = CompositeJob()
    private val deepLookingHolder = CompositeJob()
    private var mEndOfContent = false
    private var cacheLoadingNow = false
    private var netLoadingNow = false
    private fun resolveRefreshingView() {
        view?.showRefreshing(
            netLoadingNow
        )
    }

    override fun onDestroyed() {
        netDisposable.cancel()
        deepLookingHolder.cancel()
        super.onDestroyed()
    }

    private fun request(offset: Int) {
        netLoadingNow = true
        resolveRefreshingView()
        netDisposable.add(
            photosInteractor.getAllComments(
                accountId,
                owner_id,
                null,
                offset,
                COUNT_PER_REQUEST
            )
                .fromIOToMain({
                    onNetDataReceived(
                        offset,
                        it
                    )
                }) { t -> onNetDataGetError(t) })
    }

    private fun onNetDataGetError(t: Throwable) {
        netLoadingNow = false
        resolveRefreshingView()
        showError(t)
    }

    private fun onNetDataReceived(offset: Int, comments: List<Comment>) {
        cacheLoadingNow = false
        mEndOfContent = comments.isEmpty()
        netLoadingNow = false
        if (offset == 0) {
            mComments.clear()
            mComments.addAll(comments)
            view?.notifyDataSetChanged()
        } else {
            val startSize = mComments.size
            mComments.addAll(comments)
            view?.notifyDataAdded(
                startSize,
                comments.size
            )
        }
        resolveRefreshingView()
    }

    private fun requestAtLast() {
        request(0)
    }

    private fun requestNext() {
        request(mComments.size)
    }

    override fun onGuiCreated(viewHost: IPhotoAllCommentView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(mComments)
        resolveRefreshingView()
    }

    private fun canLoadMore(): Boolean {
        return mComments.isNotEmpty() && !cacheLoadingNow && !netLoadingNow && !mEndOfContent
    }

    fun fireRefresh() {
        netDisposable.clear()
        netLoadingNow = false
        requestAtLast()
    }

    fun fireScrollToEnd() {
        if (canLoadMore()) {
            requestNext()
        }
    }

    fun fireCommentLikeClick(comment: Comment, add: Boolean) {
        likeInternal(add, comment)
    }

    fun fireGoPhotoClick(comment: Comment) {
        appendJob(
            photosInteractor.getPhotosByIds(
                accountId,
                listOf(AccessIdPairModel(comment.commented.sourceId, owner_id, null))
            )
                .fromIOToMain({
                    view?.openSimplePhotoGallery(
                        accountId,
                        ArrayList(it),
                        0,
                        false
                    )
                }) { t ->
                    showError(t)
                })
    }

    private fun likeInternal(add: Boolean, comment: Comment) {
        if (Settings.get().main().isDisable_likes || Utils.isHiddenAccount(
                accountId
            )
        ) {
            return
        }
        appendJob(
            interactor.like(accountId, comment.commented, comment.getObjectId(), add)
                .fromIOToMain(dummy()) { t ->
                    showError(t)
                })
    }

    fun fireReport(comment: Comment, context: Context) {
        val items = arrayOf<CharSequence>(
            "Спам",
            "Детская порнография",
            "Экстремизм",
            "Насилие",
            "Пропаганда наркотиков",
            "Материал для взрослых",
            "Оскорбление",
            "Призывы к суициду"
        )
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.report)
            .setItems(items) { dialog, item ->
                appendJob(
                    interactor.reportComment(
                        accountId,
                        comment.fromId,
                        comment.getObjectId(),
                        item
                    )
                        .fromIOToMain({ p ->
                            if (p == 1) view?.customToast?.showToast(
                                R.string.success
                            )
                            else view?.customToast?.showToast(R.string.error)
                        }, { t ->
                            showError(t)
                        })
                )
                dialog.dismiss()
            }
            .show()
    }

    fun fireWhoLikesClick(comment: Comment) {
        view?.goToLikes(
            accountId,
            "photo_comment",
            comment.commented.sourceOwnerId,
            comment.getObjectId()
        )
    }

    fun fireReplyToChat(comment: Comment, context: Context) {
        startForSendAttachments(
            context,
            accountId,
            WallReply().buildFromComment(comment, comment.commented)
        )
    }

    fun fireReplyToOwnerClick(commentId: Int) {
        for (y in mComments.indices) {
            val comment = mComments[y]
            if (comment.getObjectId() == commentId) {
                comment.setAnimationNow(true)
                view?.let {
                    it.notifyItemChanged(y)
                    it.moveFocusTo(y, true)
                }
                return
            }
        }

        //safeShowToast(getView(), R.string.the_comment_is_not_in_the_list, false);
        startDeepCommentFinding(commentId)
    }

    private val firstCommentInList: Comment?
        get() = if (mComments.nonNullNoEmpty()) mComments[mComments.size - 1] else null

    private fun startDeepCommentFinding(commentId: Int) {
        if (netLoadingNow || cacheLoadingNow) {
            // не грузить, если сейчас что-то грузится
            return
        }
        val older = firstCommentInList
        view?.displayDeepLookingCommentProgress()
        older?.getObjectId()?.let { it1 ->
            interactor.getAllCommentsRange(
                accountId,
                older.commented,
                it1,
                commentId
            )
                .fromIOToMain({
                    onDeepCommentLoadingResponse(
                        commentId,
                        it
                    )
                }) { throwable -> onDeepCommentLoadingError(throwable) }
        }?.let { deepLookingHolder.add(it) }
    }

    private fun onDeepCommentLoadingError(throwable: Throwable) {
        view?.dismissDeepLookingCommentProgress()
        if (throwable is NotFoundException) {
            view?.customToast?.showToast(
                R.string.the_comment_is_not_in_the_list
            )
        } else {
            showError(throwable)
        }
    }

    private fun onDeepCommentLoadingResponse(commentId: Int, comments: List<Comment>) {
        view?.dismissDeepLookingCommentProgress()
        mComments.addAll(comments)
        var index = -1
        for (i in mComments.indices) {
            val comment = mComments[i]
            if (comment.getObjectId() == commentId) {
                index = i
                comment.setAnimationNow(true)
                break
            }
        }
        if (index == -1) {
            return
        }
        view?.notifyDataAddedToTop(
            comments.size
        )
        val finalIndex = index
        view?.moveFocusTo(
            finalIndex,
            false
        )
    }

    override fun onGuiDestroyed() {
        deepLookingHolder.clear()
        super.onGuiDestroyed()
    }

    fun fireDeepLookingCancelledByUser() {
        deepLookingHolder.clear()
    }

    companion object {
        private const val COUNT_PER_REQUEST = 25
    }

    init {
        requestAtLast()
    }
}