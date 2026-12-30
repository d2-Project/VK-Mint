package com.vkmint.android.fragment.feedback.feedbackvkofficial

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.ActivityFeatures
import com.vkmint.android.activity.ActivityUtils.supportToolbarFor
import com.vkmint.android.fragment.base.BaseMvpFragment
import com.vkmint.android.link.LinkHelper
import com.vkmint.android.listener.EndlessRecyclerOnScrollListener
import com.vkmint.android.listener.OnSectionResumeCallback
import com.vkmint.android.listener.PicassoPauseOnScrollListener
import com.vkmint.android.model.FeedbackVKOfficial
import com.vkmint.android.model.FeedbackVKOfficial.ActionBrowserURL
import com.vkmint.android.model.FeedbackVKOfficial.ActionMessage
import com.vkmint.android.model.FeedbackVKOfficial.ActionURL
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.place.Place
import com.vkmint.android.place.PlaceFactory.getMessagesLookupPlace
import com.vkmint.android.place.PlaceFactory.getOwnerWallPlace
import com.vkmint.android.settings.Settings
import com.vkmint.common.util.MessagesReplyItemCallback
import com.vkmint.android.util.ViewUtils.setupSwipeRefreshLayoutWithCurrentTheme
import com.vkmint.common.util.toast.CustomSnackbars
import com.vkmint.android.view.navigation.AbsNavigationView

class FeedbackVKOfficialFragment :
    BaseMvpFragment<FeedbackVKOfficialPresenter, IFeedbackVKOfficialView>(),
    SwipeRefreshLayout.OnRefreshListener, IFeedbackVKOfficialView,
    FeedbackVKOfficialAdapter.ClickListener {
    private var mEmpty: TextView? = null
    private var mSwipeRefreshLayout: SwipeRefreshLayout? = null
    private var mAdapter: FeedbackVKOfficialAdapter? = null
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_feedback, container, false)
        (requireActivity() as AppCompatActivity).setSupportActionBar(root.findViewById(R.id.toolbar))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            val insets =
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            root.findViewById<View>(R.id.toolbar)?.setPadding(0, insets.top, 0, 0)
            WindowInsetsCompat.CONSUMED
        }

        mEmpty = root.findViewById(R.id.fragment_feedback_empty_text)
        val manager: RecyclerView.LayoutManager = LinearLayoutManager(requireActivity())
        val recyclerView: RecyclerView = root.findViewById(R.id.recycleView)
        recyclerView.layoutManager = manager
        PicassoPauseOnScrollListener.addListener(recyclerView)
        recyclerView.addOnScrollListener(object : EndlessRecyclerOnScrollListener() {
            override fun onScrollToLastElement() {
                presenter?.fireScrollToEnd()
            }
        })
        ItemTouchHelper(MessagesReplyItemCallback { o ->
            if (mAdapter?.checkPosition(o) == true) {
                MaterialAlertDialogBuilder(requireActivity())
                    .setMessage(R.string.remove_feedback)
                    .setTitle(R.string.confirmation)
                    .setCancelable(true)
                    .setPositiveButton(R.string.button_yes) { _, _ ->
                        val notification = mAdapter?.getByPosition(o)
                        if (notification != null && notification.hideQuery.nonNullNoEmpty()) {
                            presenter?.hideNotification(
                                o,
                                notification.hideQuery
                            )
                        } else {
                            CustomSnackbars.createCustomSnackbars(recyclerView)
                                ?.setDurationSnack(BaseTransientBottomBar.LENGTH_LONG)
                                ?.coloredSnack(R.string.error_hiding, Color.RED, false)
                                ?.show()
                        }
                    }
                    .setNegativeButton(R.string.button_cancel, null)
                    .show()
            }
        }).attachToRecyclerView(recyclerView)
        mSwipeRefreshLayout = root.findViewById(R.id.refresh)
        mSwipeRefreshLayout?.setOnRefreshListener(this)
        setupSwipeRefreshLayoutWithCurrentTheme(requireActivity(), mSwipeRefreshLayout)
        mAdapter = FeedbackVKOfficialAdapter(emptyList())
        mAdapter?.setClickListener(this)
        recyclerView.adapter = mAdapter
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

    override fun displayData(list: List<FeedbackVKOfficial>) {
        mAdapter?.setData(list)
    }

    override fun setEmptyTextVisible(visible: Boolean) {
        mEmpty?.visibility = if (visible) View.VISIBLE else View.GONE
    }

    override fun notifyDataAdded(position: Int, count: Int) {
        mAdapter?.notifyItemRangeInserted(position, count)
    }

    override fun notifyItemRemoved(position: Int) {
        mAdapter?.notifyItemRemoved(position)
    }

    override fun notifyDataSetChanges() {
        mAdapter?.notifyDataSetChanged()
    }

    override fun showRefreshing(refreshing: Boolean) {
        mSwipeRefreshLayout?.isRefreshing = refreshing
    }

    override fun notifyMarkViewedNotifications() {
        if (requireActivity() is OnSectionResumeCallback) {
            (requireActivity() as OnSectionResumeCallback).readAllNotifications()
        }
    }

    override fun openOwnerWall(ownerId: Long) {
        getOwnerWallPlace(Settings.get().accounts().current, ownerId, null).tryOpenWith(
            requireActivity()
        )
    }

    override fun openAction(action: FeedbackVKOfficial.Action) {
        when (action.getActionType()) {
            FeedbackVKOfficial.ActionTypes.BROWSER_URL -> {
                val url = (action as ActionBrowserURL).getUrl()
                if (url?.contains("reply=") == true || url?.contains("wall") == true) {
                    LinkHelper.openUrl(requireActivity(), Settings.get().accounts().current, url)
                } else {
                    LinkHelper.openLinkInBrowser(requireActivity(), url)
                }
            }

            FeedbackVKOfficial.ActionTypes.URL -> {
                LinkHelper.openUrl(
                    requireActivity(),
                    Settings.get().accounts().current,
                    (action as ActionURL).getUrl()
                )
            }

            FeedbackVKOfficial.ActionTypes.MESSAGE -> {
                val msg = action as ActionMessage
                getMessagesLookupPlace(
                    Settings.get().accounts().current,
                    msg.getPeerId(),
                    msg.getCmId(),
                    null
                ).tryOpenWith(requireActivity())
            }
        }
    }

    override fun onRefresh() {
        presenter?.fireRefresh()
    }

    override fun getPresenterFactory(saveInstanceState: Bundle?) = FeedbackVKOfficialPresenter(
        requireArguments().getLong(Extra.ACCOUNT_ID),
        saveInstanceState
    )

    companion object {
        fun newInstance(accountId: Long): FeedbackVKOfficialFragment {
            val args = Bundle()
            args.putLong(Extra.ACCOUNT_ID, accountId)
            val fragment = FeedbackVKOfficialFragment()
            fragment.arguments = args
            return fragment
        }
    }
}
