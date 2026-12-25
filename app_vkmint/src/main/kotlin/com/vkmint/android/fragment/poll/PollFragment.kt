package com.vkmint.android.fragment.poll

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
import com.vkmint.android.Constants
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.ActivityFeatures
import com.vkmint.android.activity.ActivityUtils.supportToolbarFor
import com.vkmint.android.fragment.base.BaseMvpFragment
import com.vkmint.android.fragment.poll.PollAnswersAdapter.OnAnswerChangedCallback
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.Poll
import com.vkmint.android.picasso.PicassoInstance.Companion.with
import com.vkmint.android.place.PlaceFactory
import com.vkmint.android.util.Utils.appLocale
import com.vkmint.android.util.ViewUtils.displayAvatar
import com.vkmint.common.view.AspectRatioImageView
import com.vkmint.android.view.PollGradientDrawable
import com.vkmint.android.view.ProgressButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PollFragment : BaseMvpFragment<PollPresenter, IPollView>(), IPollView,
    OnAnswerChangedCallback {
    private var mQuestion: TextView? = null
    private var mVotesCount: TextView? = null
    private var mAnswersAdapter: PollAnswersAdapter? = null
    private var mButton: ProgressButton? = null
    private var photo: AspectRatioImageView? = null
    private var recyclerView: RecyclerView? = null
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_poll, container, false)
        (requireActivity() as AppCompatActivity).setSupportActionBar(root.findViewById(R.id.toolbar))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            val insets =
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            root.findViewById<View>(R.id.toolbar)?.setPadding(0, insets.top, 0, 0)
            WindowInsetsCompat.CONSUMED
        }

        recyclerView = root.findViewById(R.id.recycler_view)
        recyclerView?.layoutManager = LinearLayoutManager(requireActivity())
        mAnswersAdapter = PollAnswersAdapter(mutableListOf())
        mAnswersAdapter?.setListener(this)
        val header = LayoutInflater.from(requireActivity())
            .inflate(R.layout.header_poll, recyclerView, false)
        mAnswersAdapter?.addHeader(header)
        mQuestion = header.findViewById(R.id.title)
        mVotesCount = header.findViewById(R.id.votes_count)
        photo = root.findViewById(R.id.item_poll_image)
        mButton = root.findViewById(R.id.vote)
        mButton?.onButtonClick {
            presenter?.fireButtonClick()
        }
        recyclerView?.adapter = mAnswersAdapter
        return root
    }

    override fun displayQuestion(title: String?) {
        mQuestion?.text = title
    }

    override fun displayPhoto(photo_url: String?) {
        if (photo_url != null) {
            photo?.visibility = View.VISIBLE
            displayAvatar(photo, null, photo_url, Constants.PICASSO_TAG)
        } else {
            photo?.let { with().cancelRequest(it) }
            photo?.visibility = View.GONE
        }
    }

    override fun displayType(anonymous: Boolean) {
        val actionBar = supportToolbarFor(this)
        actionBar?.setTitle(if (anonymous) R.string.anonymous_poll else R.string.open_poll)
    }

    override fun setupGradientBackground(background: Poll.PollBackground?) {
        recyclerView?.background =
            if (background == null) null else PollGradientDrawable(background)
    }

    override fun displayCreationTime(unixTime: Long) {
        val actionBar = supportToolbarFor(this)
        if (actionBar != null) {
            if (unixTime <= 0) {
                actionBar.setSubtitle(R.string.unknown_error)
                return
            }
            val formattedDate = Instant.ofEpochSecond(unixTime)
                .atZone(ZoneId.systemDefault())
                .format(CREATION_DATE_FORMAT.withLocale(appLocale))
            actionBar.subtitle = formattedDate
        }
    }

    override fun displayVoteCount(count: Int) {
        mVotesCount?.text = getString(R.string.votes_count, count)
    }

    override fun displayVotesList(
        answers: MutableList<Poll.Answer>?,
        canCheck: Boolean,
        multiply: Boolean,
        checked: MutableSet<Long>
    ) {
        mAnswersAdapter?.setData(answers, canCheck, multiply, checked)
    }

    override fun displayLoading(loading: Boolean) {
        if (mButton != null) {
            (mButton ?: return).changeState(loading)
        }
    }

    override fun setupButton(voted: Boolean) {
        if (mButton != null) {
            (mButton
                ?: return).setText(getString(if (voted) R.string.remove_vote else R.string.add_vote))
        }
    }

    override fun openVoters(
        accountId: Long,
        ownerId: Long,
        pollId: Int,
        board: Boolean,
        answer: Long
    ) {
        PlaceFactory.getVotersPlace(accountId, ownerId, pollId, board, answer)
            .tryOpenWith(requireActivity())
    }

    override fun onResume() {
        super.onResume()
        ActivityFeatures.Builder()
            .begin()
            .setHideNavigationMenu(false)
            .build()
            .apply(requireActivity())
    }

    override fun getPresenterFactory(saveInstanceState: Bundle?): PollPresenter {
        val aid = requireArguments().getLong(Extra.ACCOUNT_ID)
        val poll: Poll = requireArguments().getParcelableCompat(Extra.POLL)!!
        return PollPresenter(aid, poll, saveInstanceState)
    }

    override fun onAnswerChanged(checked: MutableSet<Long>) {
        presenter?.fireVoteChecked(
            checked
        )
    }

    override fun onAnswerClick(id: Long) {
        presenter?.fireVoteClicked(
            id
        )
    }

    companion object {
        private val CREATION_DATE_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
        fun buildArgs(aid: Long, poll: Poll?): Bundle {
            val bundle = Bundle()
            bundle.putParcelable(Extra.POLL, poll)
            bundle.putLong(Extra.ACCOUNT_ID, aid)
            return bundle
        }

        fun newInstance(bundle: Bundle?): PollFragment {
            val fragment = PollFragment()
            fragment.arguments = bundle
            return fragment
        }
    }
}