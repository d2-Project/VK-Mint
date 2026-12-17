package com.vkmint.android.fragment.messages.conversationattachments.conversationmultiattachments

import com.vkmint.android.fragment.base.IAttachmentsPlacesView
import com.vkmint.android.fragment.base.core.IErrorView
import com.vkmint.android.fragment.base.core.IMvpView
import com.vkmint.android.fragment.base.core.IToastView
import com.vkmint.android.media.music.PlayerStatus
import com.vkmint.android.model.Audio
import com.vkmint.android.model.Document
import com.vkmint.android.model.Link
import com.vkmint.android.model.Photo
import com.vkmint.android.model.PhotoAlbum
import com.vkmint.android.model.Post
import com.vkmint.android.model.TmpSource
import com.vkmint.android.model.Video

interface IConversationMultiAttachmentsView : IMvpView, IErrorView, IToastView,
    IAttachmentsPlacesView {
    fun notifyDataRemoved(@AttachmentConversationType type: Int, position: Int, count: Int)
    fun notifyDataChanged(@AttachmentConversationType type: Int, position: Int, count: Int)
    fun notifyDataAdded(@AttachmentConversationType type: Int, position: Int, count: Int)
    fun showRefreshing(refreshing: Boolean)
    fun toolbarTitle(title: String)
    fun toolbarSubtitle(subtitle: String)
    fun onSetLoadingStatus(isLoad: Int)
    fun openPostEditor(accountId: Long, post: Post)

    fun goToTempPhotosGallery(accountId: Long, source: TmpSource, index: Int)
    fun goToTempPhotosGallery(accountId: Long, ptr: Long, index: Int)

    fun resolveEmptyText(@AttachmentConversationType type: Int)

    fun displayAudioData(posts: MutableList<Audio>)
    fun displayDocsData(docs: MutableList<Document>)
    fun displayLinksData(links: MutableList<Link>)
    fun displayPhotoAlbumsData(photoAlbums: MutableList<PhotoAlbum>)
    fun displayPhotoData(photos: MutableList<Photo>)
    fun displayVideoData(videos: MutableList<Video>)
    fun displayPostsData(posts: MutableList<Post>)

    fun onOpenMenu(accountId: Long, position: Int, audio: Audio)
    fun onDownloadAudioNextStage()
    fun onStartAudioDownload(accountId: Long, position: Int, audio: Audio)
    fun onShowBitrate(duration: Int, size: Long)
    fun onSelectToSendAttachment(audios: ArrayList<Audio>)
    fun onServiceBindEvent(@PlayerStatus status: Int)
    fun notifyAudioItemRemoved(index: Int)
    fun notifyAudioItemChanged(index: Int)
}
