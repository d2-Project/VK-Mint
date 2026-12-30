package com.vkmint.android.fragment.search.videosearch

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.fragment.search.abssearch.AbsSearchFragment
import com.vkmint.android.fragment.search.criteria.VideoSearchCriteria
import com.vkmint.android.fragment.videos.VideosAdapter
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.Video
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils

class VideoSearchFragment :
    AbsSearchFragment<VideosSearchPresenter, IVideosSearchView, Video, VideosAdapter>(),
    VideosAdapter.VideoOnClickListener, IVideosSearchView {
    override fun setAdapterData(adapter: VideosAdapter, data: MutableList<Video>) {
        adapter.setData(data)
    }

    override fun postCreate(root: View) {}
    override fun createAdapter(data: MutableList<Video>): VideosAdapter {
        val adapter = VideosAdapter(data)
        adapter.setVideoOnClickListener(this)
        return adapter
    }

    override fun createLayoutManager(): RecyclerView.LayoutManager {
        if (Settings.get().main().single_line_videos) {
            return Utils.getSingleElementsLayoutManager(
                requireActivity()
            )
        }
        val columns = resources.getInteger(R.integer.videos_column_count)
        return StaggeredGridLayoutManager(columns, StaggeredGridLayoutManager.VERTICAL)
    }

    override fun returnSelectionToParent(video: Video) {
        val intent = Intent()
        intent.putParcelableArrayListExtra(Extra.ATTACHMENTS, Utils.singletonArrayList(video))
        requireActivity().setResult(Activity.RESULT_OK, intent)
        requireActivity().finish()
    }

    override fun onVideoClick(position: Int, video: Video) {
        presenter?.fireVideoClicked(
            video
        )
    }

    override fun onVideoLongClick(position: Int, video: Video): Boolean {
        if (Settings.get().main().isDo_auto_play_video) {
            presenter?.fireVideoOpen(video)
        } else {
            presenter?.fireVideoPlay(video)
        }
        return true
    }

    override fun getPresenterFactory(saveInstanceState: Bundle?): VideosSearchPresenter {
        val criteria = requireArguments().getParcelableCompat<VideoSearchCriteria>(Extra.CRITERIA)
        return VideosSearchPresenter(
            requireArguments().getLong(Extra.ACCOUNT_ID),
            criteria,
            requireArguments().getString(Extra.ACTION) ?: criteria?.action,
            saveInstanceState
        )
    }

    companion object {
        fun newInstance(
            accountId: Long,
            initialCriteria: VideoSearchCriteria?,
            hideToolbar: Boolean
        ): VideoSearchFragment {
            val args = Bundle()
            args.putLong(Extra.ACCOUNT_ID, accountId)
            args.putParcelable(Extra.CRITERIA, initialCriteria)
            args.putBoolean(Extra.IN_TABS_CONTAINER, hideToolbar)
            val fragment = VideoSearchFragment()
            fragment.arguments = args
            return fragment
        }
    }
}
