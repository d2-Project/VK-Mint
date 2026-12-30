package com.vkmint.android.dialog.feedbacklink

import android.annotation.SuppressLint
import android.app.Dialog
import android.os.Bundle
import android.view.View
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.AbsModelType
import com.vkmint.android.model.Comment
import com.vkmint.android.model.Commented
import com.vkmint.android.model.Photo
import com.vkmint.android.model.Post
import com.vkmint.android.model.Topic
import com.vkmint.android.model.User
import com.vkmint.android.model.Video
import com.vkmint.android.model.feedback.CommentFeedback
import com.vkmint.android.model.feedback.CopyFeedback
import com.vkmint.android.model.feedback.Feedback
import com.vkmint.android.model.feedback.FeedbackModelType
import com.vkmint.android.model.feedback.LikeCommentFeedback
import com.vkmint.android.model.feedback.LikeFeedback
import com.vkmint.android.model.feedback.MentionCommentFeedback
import com.vkmint.android.model.feedback.MentionFeedback
import com.vkmint.android.model.feedback.ParcelableFeedbackWrapper
import com.vkmint.android.model.feedback.PostPublishFeedback
import com.vkmint.android.model.feedback.ReplyCommentFeedback
import com.vkmint.android.model.feedback.UsersFeedback
import com.vkmint.android.place.PlaceFactory.getCommentsPlace
import com.vkmint.android.place.PlaceFactory.getOwnerWallPlace
import com.vkmint.android.place.PlaceFactory.getPostPreviewPlace
import com.vkmint.android.place.PlaceFactory.getSimpleGalleryPlace
import com.vkmint.android.place.PlaceFactory.getVideoPreviewPlace
import com.vkmint.android.util.Utils.singletonArrayList

class FeedbackLinkDialog : DialogFragment(), FeedbackLinkAdapter.ActionListener {
    private var mFeedback: Feedback? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wrapper: ParcelableFeedbackWrapper? = requireArguments().getParcelableCompat("feedback")
        mFeedback = wrapper?.get()
    }

    @SuppressLint("SwitchIntDef")
    private fun getAllModels(notification: Feedback?): List<AbsModel> {
        notification ?: return emptyList()
        val models: MutableList<AbsModel> = ArrayList()
        when (notification.getModelType()) {
            FeedbackModelType.MODEL_COMMENT_FEEDBACK -> {
                addSupport(models, (notification as CommentFeedback).commentOf)
                addSupport(models, notification.comment)
            }

            FeedbackModelType.MODEL_COPY_FEEDBACK -> {
                addSupport(models, (notification as CopyFeedback).what)
                addListSupport(models, notification.owners)
            }

            FeedbackModelType.MODEL_LIKECOMMENT_FEEDBACK -> {
                addSupport(models, (notification as LikeCommentFeedback).liked)
                addSupport(models, notification.commented)
                addListSupport(models, notification.owners)
            }

            FeedbackModelType.MODEL_LIKE_FEEDBACK -> {
                addSupport(models, (notification as LikeFeedback).liked)
                addListSupport(models, notification.owners)
            }

            FeedbackModelType.MODEL_MENTIONCOMMENT_FEEDBACK -> {
                addSupport(models, (notification as MentionCommentFeedback).where)
                addSupport(models, notification.commentOf)
            }

            FeedbackModelType.MODEL_MENTION_FEEDBACK -> {
                addSupport(models, (notification as MentionFeedback).where)
            }

            FeedbackModelType.MODEL_POSTPUBLISH_FEEDBACK -> {
                addSupport(models, (notification as PostPublishFeedback).post)
            }

            FeedbackModelType.MODEL_REPLYCOMMENT_FEEDBACK -> {
                addSupport(models, (notification as ReplyCommentFeedback).commentsOf)
                addSupport(models, notification.ownComment)
                addSupport(models, notification.feedbackComment)
            }

            FeedbackModelType.MODEL_USERS_FEEDBACK -> {
                addListSupport(models, (notification as UsersFeedback).owners)
            }
        }
        return models
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = View.inflate(requireActivity(), R.layout.fragment_feedback_links, null)
        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)
        recyclerView.layoutManager = LinearLayoutManager(requireActivity())
        val adapter = FeedbackLinkAdapter(getAllModels(mFeedback), this)
        recyclerView.adapter = adapter
        val builder = MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.choose_action)
            .setNegativeButton(R.string.button_cancel, null)
            .setView(view)
        return builder.create()
    }

    private val accountId: Long
        get() = requireArguments().getLong(Extra.ACCOUNT_ID)

    private fun close() {
        dismiss()
    }

    override fun onPostClick(post: Post) {
        close()
        val fb = mFeedback
        when (fb?.getModelType()) {
            FeedbackModelType.MODEL_LIKECOMMENT_FEEDBACK -> {
                val comment = (fb as LikeCommentFeedback).liked
                if (comment != null) {
                    getCommentsPlace(
                        accountId,
                        comment.commented,
                        comment.getObjectId()
                    ).tryOpenWith(requireActivity())
                    return
                }
            }

            FeedbackModelType.MODEL_COMMENT_FEEDBACK -> {
                val comment = (fb as CommentFeedback).comment
                if (comment != null) {
                    getCommentsPlace(
                        accountId,
                        comment.commented,
                        comment.getObjectId()
                    ).tryOpenWith(requireActivity())
                    return
                }
            }

            FeedbackModelType.MODEL_MENTIONCOMMENT_FEEDBACK -> {
                val comment = (fb as MentionCommentFeedback).where
                if (comment != null) {
                    getCommentsPlace(
                        accountId,
                        comment.commented,
                        comment.getObjectId()
                    ).tryOpenWith(requireActivity())
                    return
                }
            }

            FeedbackModelType.MODEL_REPLYCOMMENT_FEEDBACK -> {
                val comment = (fb as ReplyCommentFeedback).feedbackComment ?: fb.ownComment
                if (comment != null) {
                    getCommentsPlace(
                        accountId,
                        comment.commented,
                        comment.getObjectId()
                    ).tryOpenWith(requireActivity())
                    return
                }
            }

            else -> {}
        }
        getPostPreviewPlace(accountId, post.vkid, post.ownerId, post).tryOpenWith(requireActivity())
    }

    override fun onCommentClick(comment: Comment) {
        close()
        getCommentsPlace(accountId, comment.commented, comment.getObjectId()).tryOpenWith(
            requireActivity()
        )
    }

    override fun onTopicClick(topic: Topic) {
        close()
        val fb = mFeedback
        if (fb?.getModelType() == FeedbackModelType.MODEL_LIKECOMMENT_FEEDBACK) {
            val comment = (fb as LikeCommentFeedback).liked
            if (comment != null) {
                getCommentsPlace(accountId, comment.commented, comment.getObjectId()).tryOpenWith(
                    requireActivity()
                )
                return
            }
        }
        getCommentsPlace(accountId, Commented.from(topic), null).tryOpenWith(requireActivity())
    }

    override fun onPhotoClick(photo: Photo) {
        close()
        val fb = mFeedback
        if (fb?.getModelType() == FeedbackModelType.MODEL_LIKECOMMENT_FEEDBACK) {
            val comment = (fb as LikeCommentFeedback).liked
            if (comment != null) {
                getCommentsPlace(accountId, comment.commented, comment.getObjectId()).tryOpenWith(
                    requireActivity()
                )
                return
            }
        }
        getSimpleGalleryPlace(accountId, singletonArrayList(photo), 0, true).tryOpenWith(
            requireActivity()
        )
    }

    override fun onVideoClick(video: Video) {
        close()
        val fb = mFeedback
        if (fb?.getModelType() == FeedbackModelType.MODEL_LIKECOMMENT_FEEDBACK) {
            val comment = (fb as LikeCommentFeedback).liked
            if (comment != null) {
                getCommentsPlace(accountId, comment.commented, comment.getObjectId()).tryOpenWith(
                    requireActivity()
                )
                return
            }
        }
        getVideoPreviewPlace(accountId, video).tryOpenWith(requireActivity())
    }

    override fun onUserClick(user: User) {
        close()
        getOwnerWallPlace(accountId, user).tryOpenWith(requireActivity())
    }

    companion object {
        fun newInstance(accountId: Long, feedback: Feedback?): FeedbackLinkDialog {
            val bundle = Bundle()
            bundle.putLong(Extra.ACCOUNT_ID, accountId)
            bundle.putParcelable("feedback", ParcelableFeedbackWrapper(feedback))
            val feedbackLinkDialog = FeedbackLinkDialog()
            feedbackLinkDialog.arguments = bundle
            return feedbackLinkDialog
        }

        internal fun addSupport(models: MutableList<AbsModel>, o: AbsModel?) {
            if (o == null) {
                return
            }
            if (o.getModelType() == AbsModelType.MODEL_USER ||
                o.getModelType() == AbsModelType.MODEL_POST ||
                o.getModelType() == AbsModelType.MODEL_PHOTO ||
                o.getModelType() == AbsModelType.MODEL_COMMENT ||
                o.getModelType() == AbsModelType.MODEL_VIDEO ||
                o.getModelType() == AbsModelType.MODEL_TOPIC
            ) {
                if (!models.contains(o)) {
                    models.add(o)
                }
            }
        }

        internal inline fun <reified T : AbsModel> addListSupport(
            models: MutableList<AbsModel>,
            o: List<T>?
        ) {
            for (i in o.orEmpty()) {
                if (i.getModelType() == AbsModelType.MODEL_USER ||
                    i.getModelType() == AbsModelType.MODEL_POST ||
                    i.getModelType() == AbsModelType.MODEL_PHOTO ||
                    i.getModelType() == AbsModelType.MODEL_COMMENT ||
                    i.getModelType() == AbsModelType.MODEL_VIDEO ||
                    i.getModelType() == AbsModelType.MODEL_TOPIC
                ) {
                    if (!models.contains(i)) {
                        models.add(i)
                    }
                }
            }
        }
    }
}