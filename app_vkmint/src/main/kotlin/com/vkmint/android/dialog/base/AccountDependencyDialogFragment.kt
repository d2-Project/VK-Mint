package com.vkmint.android.dialog.base

import android.Manifest
import android.os.Bundle
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.SendAttachmentsActivity.Companion.startForSendAttachments
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.fragment.base.AttachmentsViewBinder.OnAttachmentsActionCallback
import com.vkmint.android.link.LinkHelper
import com.vkmint.android.media.music.MusicPlaybackService.Companion.startForPlayList
import com.vkmint.android.model.Article
import com.vkmint.android.model.Audio
import com.vkmint.android.model.AudioArtist
import com.vkmint.android.model.AudioPlaylist
import com.vkmint.android.model.Commented
import com.vkmint.android.model.CommentedType
import com.vkmint.android.model.Document
import com.vkmint.android.model.Link
import com.vkmint.android.model.Market
import com.vkmint.android.model.MarketAlbum
import com.vkmint.android.model.Message
import com.vkmint.android.model.Narratives
import com.vkmint.android.model.Photo
import com.vkmint.android.model.PhotoAlbum
import com.vkmint.android.model.Poll
import com.vkmint.android.model.Post
import com.vkmint.android.model.Story
import com.vkmint.android.model.Video
import com.vkmint.android.model.WallReply
import com.vkmint.android.model.WikiPage
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.place.PlaceFactory.getArtistPlace
import com.vkmint.android.place.PlaceFactory.getAudiosInAlbumPlace
import com.vkmint.android.place.PlaceFactory.getCommentsPlace
import com.vkmint.android.place.PlaceFactory.getDocPreviewPlace
import com.vkmint.android.place.PlaceFactory.getExternalLinkPlace
import com.vkmint.android.place.PlaceFactory.getForwardMessagesPlace
import com.vkmint.android.place.PlaceFactory.getHistoryVideoPreviewPlace
import com.vkmint.android.place.PlaceFactory.getMarketPlace
import com.vkmint.android.place.PlaceFactory.getMarketViewPlace
import com.vkmint.android.place.PlaceFactory.getMessagesLookupPlace
import com.vkmint.android.place.PlaceFactory.getOwnerWallPlace
import com.vkmint.android.place.PlaceFactory.getPlayerPlace
import com.vkmint.android.place.PlaceFactory.getPostPreviewPlace
import com.vkmint.android.place.PlaceFactory.getSimpleGalleryPlace
import com.vkmint.android.place.PlaceFactory.getSingleURLPhotoPlace
import com.vkmint.android.place.PlaceFactory.getVKPhotosAlbumPlace
import com.vkmint.android.place.PlaceFactory.getVideoPreviewPlace
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.AppPerms.requestPermissionsAbs
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import com.vkmint.common.util.toast.CustomToast.Companion.createCustomToast
import kotlinx.coroutines.Job

abstract class AccountDependencyDialogFragment : BaseDialogFragment(), OnAttachmentsActionCallback {
    private val mCompositeJob = CompositeJob()
    private val requestWritePermission = requestPermissionsAbs(
        arrayOf(
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    ) {
        createCustomToast(requireActivity(), view)?.showToast(R.string.permission_all_granted_text)
    }
    protected var accountId = 0L
        private set
    open var isSupportAccountHotSwap = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        require(requireArguments().containsKey(Extra.ACCOUNT_ID)) { "Fragments args does not contains Extra.ACCOUNT_ID" }
        accountId = requireArguments().getLong(Extra.ACCOUNT_ID)
        mCompositeJob.add(
            Settings.get()
                .accounts()
                .observeChanges
                .sharedFlowToMain { fireAccountChange(it) })
    }

    private fun fireAccountChange(newAid: Long) {
        val oldAid = accountId
        if (!isSupportAccountHotSwap) {
            if (newAid != oldAid) {
                isInvalidAccountContext = true
                onAccountContextInvalidState()
            } else {
                isInvalidAccountContext = false
            }
            return
        }
        if (newAid == oldAid) return
        beforeAccountChange(oldAid, newAid)
        accountId = newAid
        requireArguments().putLong(Extra.ACCOUNT_ID, newAid)
        afterAccountChange(oldAid, newAid)
    }

    override fun onDestroy() {
        mCompositeJob.cancel()
        super.onDestroy()
    }

    protected fun appendJob(job: Job) {
        mCompositeJob.add(job)
    }

    protected open fun afterAccountChange(oldAid: Long, newAid: Long) {}
    protected open fun beforeAccountChange(oldAid: Long, newAid: Long) {}
    override fun onPollOpen(poll: Poll) {
        ///PlaceManager.withContext(getContext())
        //        .toPoll()
        //        .withArguments(PollDialog.buildArgs(getAccountId(), poll, true))
        //       .open();
    }

    override fun onVideoOpen(video: Video) {
        getVideoPreviewPlace(accountId, video).tryOpenWith(requireActivity())
    }

    override fun onVideoPlay(video: Video) {
        appendJob(
            InteractorFactory.video
                .getById(accountId, video.ownerId, video.id, video.accessKey, false)
                .fromIOToMain({
                    Utils.doAutoPlayVideo(
                        requireActivity(),
                        createCustomToast(requireActivity(), null), video
                    )
                }) {
                    getVideoPreviewPlace(accountId, video).tryOpenWith(requireActivity())
                })
    }

    override fun onAudioPlay(position: Int, audios: ArrayList<Audio>, holderPosition: Int?) {
        startForPlayList(requireActivity(), audios, position)
        if (!Settings.get().main().isShow_mini_player) getPlayerPlace(
            accountId
        ).tryOpenWith(requireActivity())
    }

    override fun onForwardMessagesOpen(messages: ArrayList<Message>) {
        getForwardMessagesPlace(accountId, messages).tryOpenWith(requireActivity())
    }

    override fun onOpenOwner(ownerId: Long) {
        getOwnerWallPlace(accountId, ownerId, null).tryOpenWith(requireActivity())
    }

    override fun onGoToMessagesLookup(message: Message) {
        getMessagesLookupPlace(accountId, message.peerId, message.cmId, null).tryOpenWith(
            requireActivity()
        )
    }

    override fun onDocPreviewOpen(document: Document) {
        getDocPreviewPlace(accountId, document).tryOpenWith(requireActivity())
    }

    override fun onPostOpen(post: Post) {
        getPostPreviewPlace(accountId, post.vkid, post.ownerId, post).tryOpenWith(requireActivity())
    }

    override fun onLinkOpen(link: Link) {
        LinkHelper.openUrl(requireActivity(), accountId, link.url)
    }

    override fun onUrlOpen(url: String) {
        LinkHelper.openUrl(requireActivity(), accountId, url)
    }

    override fun onWikiPageOpen(page: WikiPage) {
        page.viewUrl?.let { getExternalLinkPlace(accountId, it).tryOpenWith(requireActivity()) }
    }

    override fun onPhotosOpen(photos: ArrayList<Photo>, index: Int, refresh: Boolean) {
        getSimpleGalleryPlace(accountId, photos, index, refresh).tryOpenWith(requireActivity())
    }

    override fun onStoryOpen(story: Story) {
        getHistoryVideoPreviewPlace(accountId, ArrayList(setOf(story)), 0).tryOpenWith(
            requireActivity()
        )
    }

    override fun onNarrativeOpen(narratives: Narratives) {
        appendJob(
            InteractorFactory.story
                .getStoryById(accountId, narratives.getStoriesIds())
                .fromIOToMain {
                    if (it.nonNullNoEmpty()) {
                        getHistoryVideoPreviewPlace(accountId, ArrayList(it), 0).tryOpenWith(
                            requireActivity()
                        )
                    }
                })
    }

    override fun onUrlPhotoOpen(url: String, prefix: String, photo_prefix: String) {
        getSingleURLPhotoPlace(url, prefix, photo_prefix).tryOpenWith(requireActivity())
    }

    override fun onAudioPlaylistOpen(playlist: AudioPlaylist) {
        getAudiosInAlbumPlace(
            accountId,
            playlist.owner_id,
            playlist.id,
            playlist.access_key
        ).tryOpenWith(requireActivity())
    }

    override fun onWallReplyOpen(reply: WallReply) {
        getCommentsPlace(
            accountId,
            Commented(reply.postId, reply.ownerId, CommentedType.POST, null),
            reply.getObjectId()
        )
            .tryOpenWith(requireActivity())
    }

    override fun onPhotoAlbumOpen(album: PhotoAlbum) {
        getVKPhotosAlbumPlace(
            accountId,
            album.ownerId,
            album.getObjectId(),
            null
        ).tryOpenWith(requireActivity())
    }

    override fun onMarketAlbumOpen(market_album: MarketAlbum) {
        getMarketPlace(
            accountId,
            market_album.owner_id,
            market_album.id,
            false
        ).tryOpenWith(
            requireActivity()
        )
    }

    override fun onMarketOpen(market: Market) {
        getMarketViewPlace(accountId, market).tryOpenWith(requireActivity())
    }

    override fun onArtistOpen(artist: AudioArtist) {
        getArtistPlace(accountId, artist.id).tryOpenWith(requireActivity())
    }

    override fun onFaveArticle(article: Article) {}
    override fun onShareArticle(article: Article) {
        startForSendAttachments(requireActivity(), Settings.get().accounts().current, article)
    }

    override fun onRequestWritePermissions() {
        requestWritePermission.launch()
    }

    protected open fun onAccountContextInvalidState() {
        if (isAdded && isResumed) {
            parentFragmentManager.popBackStack()
        }
    }

    override fun onResume() {
        super.onResume()
        if (isInvalidAccountContext) {
            parentFragmentManager.popBackStack()
        }
    }

    open var isInvalidAccountContext: Boolean
        get() = requireArguments().getBoolean(ARGUMENT_INVALID_ACCOUNT_CONTEXT)
        protected set(invalidAccountContext) {
            requireArguments().putBoolean(ARGUMENT_INVALID_ACCOUNT_CONTEXT, invalidAccountContext)
        }

    companion object {
        private const val ARGUMENT_INVALID_ACCOUNT_CONTEXT = "invalid_account_context"
    }
}
