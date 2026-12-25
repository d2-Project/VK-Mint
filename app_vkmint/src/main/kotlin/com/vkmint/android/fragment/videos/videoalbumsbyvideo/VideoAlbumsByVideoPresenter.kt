package com.vkmint.android.fragment.videos.videoalbumsbyvideo

import android.os.Bundle
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IVideosInteractor
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.model.VideoAlbum
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class VideoAlbumsByVideoPresenter(
    accountId: Long,
    private val ownerId: Long,
    owner: Long,
    video: Int,
    savedInstanceState: Bundle?
) : AccountDependencyPresenter<IVideoAlbumsByVideoView>(accountId, savedInstanceState) {
    private val videoOwnerId: Long = owner
    private val videoId: Int = video
    private val data: MutableList<VideoAlbum> = ArrayList()
    private val videosInteractor: IVideosInteractor = InteractorFactory.video
    private var netLoadingNow = false
    private fun resolveRefreshingView() {
        view?.displayLoading(
            netLoadingNow
        )
    }

    private fun requestActualData() {
        netLoadingNow = true
        resolveRefreshingView()
        appendJob(
            videosInteractor.getAlbumsByVideo(
                accountId,
                ownerId,
                videoOwnerId,
                videoId
            )
                .fromIOToMain({ albums -> onActualDataReceived(albums) }) { t ->
                    onActualDataGetError(
                        t
                    )
                })
    }

    private fun onActualDataGetError(t: Throwable) {
        netLoadingNow = false
        resolveRefreshingView()
        showError(
            t
        )
    }

    private fun onActualDataReceived(albums: List<VideoAlbum>) {
        netLoadingNow = false
        resolveRefreshingView()
        data.clear()
        data.addAll(albums)
        view?.notifyDataSetChanged()
    }

    override fun onGuiCreated(viewHost: IVideoAlbumsByVideoView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(data)
        resolveRefreshingView()
    }

    fun fireItemClick(album: VideoAlbum) {
        view?.openAlbum(
            accountId,
            ownerId,
            album.id,
            null,
            album.title
        )
    }

    fun fireRefresh() {
        requestActualData()
    }

    init {
        requestActualData()
    }
}