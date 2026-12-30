package com.vkmint.android.fragment.feedback

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.ActivityFeatures
import com.vkmint.android.activity.ActivityUtils.supportToolbarFor
import com.vkmint.android.dialog.feedbacklink.FeedbackLinkDialog
import com.vkmint.android.fragment.base.PlaceSupportMvpFragment
import com.vkmint.android.listener.EndlessRecyclerOnScrollListener
import com.vkmint.android.listener.OnSectionResumeCallback
import com.vkmint.android.listener.PicassoPauseOnScrollListener
import com.vkmint.android.model.LoadMoreState
import com.vkmint.android.model.feedback.CommentFeedback
import com.vkmint.android.model.feedback.Feedback
import com.vkmint.android.model.feedback.FeedbackModelType
import com.vkmint.android.model.feedback.LikeCommentFeedback
import com.vkmint.android.model.feedback.MentionCommentFeedback
import com.vkmint.android.model.feedback.ReplyCommentFeedback
import com.vkmint.android.place.Place
import com.vkmint.android.place.PlaceFactory
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.ViewUtils.setupSwipeRefreshLayoutWithCurrentTheme
import com.vkmint.android.view.LoadMoreFooterHelper
import com.vkmint.android.view.LoadMoreFooterHelper.Companion.createFrom
import com.vkmint.android.view.navigation.AbsNavigationView

class FeedbackFragment : PlaceSupportMvpFragment<FeedbackPresenter, IFeedbackView>(),
    SwipeRefreshLayout.OnRefreshListener, IFeedbackView, FeedbackAdapter.ClickListener {
    private var mAdapter: FeedbackAdapter? = null
    private var mSwipeRefreshLayout: SwipeRefreshLayout? = null
    private var mEmptyText: TextView? = null
    private var mLoadMoreHelper: LoadMoreFooterHelper? = null
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.fragment_feedback, container, false) as ViewGroup
        (requireActivity() as AppCompatActivity).setSupportActionBar(root.findViewById(R.id.toolbar))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            val insets =
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            root.findViewById<View>(R.id.toolbar)?.setPadding(0, insets.top, 0, 0)
            WindowInsetsCompat.CONSUMED
        }

        mEmptyText = root.findViewById(R.id.fragment_feedback_empty_text)
        mSwipeRefreshLayout = root.findViewById(R.id.refresh)
        mSwipeRefreshLayout?.setOnRefreshListener(this)
        setupSwipeRefreshLayoutWithCurrentTheme(requireActivity(), mSwipeRefreshLayout)
        val manager: RecyclerView.LayoutManager = LinearLayoutManager(requireActivity())
        val recyclerView: RecyclerView = root.findViewById(R.id.recycleView)
        recyclerView.layoutManager = manager
        PicassoPauseOnScrollListener.addListener(recyclerView)
        recyclerView.addOnScrollListener(object : EndlessRecyclerOnScrollListener() {
            override fun onScrollToLastElement() {
                presenter?.fireScrollToLast()
            }
        })
        val footerView = inflater.inflate(R.layout.footer_load_more, recyclerView, false)
        mLoadMoreHelper = createFrom(footerView, object : LoadMoreFooterHelper.Callback {
            override fun onLoadMoreClick() {
                presenter?.fireLoadMoreClick()
            }
        })
        mLoadMoreHelper?.switchToState(LoadMoreState.INVISIBLE)
        mAdapter = FeedbackAdapter(requireActivity(), mutableListOf(), this)
        mAdapter?.addFooter(footerView)
        mAdapter?.setClickListener(this)
        recyclerView.adapter = mAdapter
        resolveEmptyTextVisibility()
        return root
    }

    override fun onResume() {
        super.onResume()
        Settings.get().ui().notifyPlaceResumed(Place.NOTIFICATIONS)
        val actionBar = supportToolbarFor(this)
        if (actionBar != null) {
            actionBar.setTitle(R.string.drawer_feedback)
            actionBar.subtitle = null
        }
        if (requireActivity() is OnSectionResumeCallback) {
            (requireActivity() as OnSectionResumeCallback).onSectionResume(AbsNavigationView.SECTION_ITEM_FEEDBACK)
        }
        ActivityFeatures.Builder()
            .begin()
            .setHideNavigationMenu(false)
            .build()
            .apply(requireActivity())
    }

    override fun displayData(data: MutableList<Feedback>) {
        if (mAdapter != null) {
            mAdapter?.setItems(data)
            resolveEmptyTextVisibility()
        }
    }

    override fun showLoading(loading: Boolean) {
        mSwipeRefreshLayout?.post { mSwipeRefreshLayout?.isRefreshing = loading }
    }

    private fun resolveEmptyTextVisibility() {
        if (mEmptyText != null && mAdapter != null) {
            mEmptyText?.visibility =
                if (mAdapter?.realItemCount == 0) View.VISIBLE else View.GONE
        }
    }

    override fun notifyDataAdding(position: Int, count: Int) {
        if (mAdapter != null) {
            mAdapter?.notifyItemRangeInserted(position, count)
            resolveEmptyTextVisibility()
        }
    }

    override fun notifyFirstListReceived() {
        if (mAdapter != null) {
            mAdapter?.notifyDataSetChanged()
            resolveEmptyTextVisibility()
        }
        if (requireActivity() is OnSectionResumeCallback) {
            (requireActivity() as OnSectionResumeCallback).readAllNotifications()
        }
    }

    override fun notifyDataSetChanged() {
        if (mAdapter != null) {
            mAdapter?.notifyDataSetChanged()
            resolveEmptyTextVisibility()
        }
    }

    override fun configLoadMore(@LoadMoreState loadmoreState: Int) {
        mLoadMoreHelper?.switchToState(loadmoreState)
    }

    override fun showLinksDialog(accountId: Long, notification: Feedback) {
        FeedbackLinkDialog.newInstance(accountId, notification)
            .show(parentFragmentManager, "feedback_links")
    }

    override fun getPresenterFactory(saveInstanceState: Bundle?) = FeedbackPresenter(
        requireArguments().getLong(
            Extra.ACCOUNT_ID
        ), saveInstanceState
    )

    override fun onNotificationClick(notification: Feedback) {
        val accountId = requireArguments().getLong(Extra.ACCOUNT_ID)
        when (notification.getModelType()) {
            FeedbackModelType.MODEL_LIKECOMMENT_FEEDBACK -> {
                val comment = (notification as LikeCommentFeedback).liked
                val commented = comment?.commented
                if (comment != null) {
                    PlaceFactory.getCommentsPlace(accountId, commented, comment.getObjectId())
                        .tryOpenWith(requireActivity())
                    return
                }
            }

            FeedbackModelType.MODEL_REPLYCOMMENT_FEEDBACK -> {
                val comment = (notification as ReplyCommentFeedback).feedbackComment
                    ?: notification.ownComment
                val commented = comment?.commented
                if (comment != null) {
                    PlaceFactory.getCommentsPlace(accountId, commented, comment.getObjectId())
                        .tryOpenWith(requireActivity())
                    return
                }
            }

            FeedbackModelType.MODEL_MENTIONCOMMENT_FEEDBACK -> {
                val comment = (notification as MentionCommentFeedback).where
                val commented = comment?.commented
                if (comment != null) {
                    PlaceFactory.getCommentsPlace(accountId, commented, comment.getObjectId())
                        .tryOpenWith(requireActivity())
                    return
                }
            }

            FeedbackModelType.MODEL_COMMENT_FEEDBACK -> {
                val comment = (notification as CommentFeedback).comment
                val commented = comment?.commented
                if (comment != null) {
                    PlaceFactory.getCommentsPlace(accountId, commented, comment.getObjectId())
                        .tryOpenWith(requireActivity())
                    return
                }
            }

            else -> {}
        }
        presenter?.fireItemClick(
            notification
        )
    }

    override fun onRefresh() {
        presenter?.fireRefresh()
    }

    companion object {
        fun buildArgs(accountId: Long): Bundle {
            val args = Bundle()
            args.putLong(Extra.ACCOUNT_ID, accountId)
            return args
        }

        fun newInstance(accountId: Long): FeedbackFragment {
            return newInstance(buildArgs(accountId))
        }

        fun newInstance(args: Bundle?): FeedbackFragment {
            val feedsFragment = FeedbackFragment()
            feedsFragment.arguments = args
            return feedsFragment
        }
    }
}