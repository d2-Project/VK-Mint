package com.vkmint.android.fragment.base

import android.os.Bundle
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.ILikesInteractor
import com.vkmint.android.fragment.base.core.IMvpView
import com.vkmint.android.fragment.search.SearchContentType
import com.vkmint.android.fragment.search.criteria.NewsFeedCriteria
import com.vkmint.android.model.Article
import com.vkmint.android.model.Audio
import com.vkmint.android.model.AudioArtist
import com.vkmint.android.model.AudioPlaylist
import com.vkmint.android.model.Commented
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
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO

abstract class PlaceSupportPresenter<V>(accountId: Long, savedInstanceState: Bundle?) :
    AccountDependencyPresenter<V>(
        accountId,
        savedInstanceState
    ) where V : IMvpView, V : IAttachmentsPlacesView {
    fun fireLinkClick(link: Link) {
        view?.openLink(accountId, link)
    }

    fun fireUrlClick(url: String) {
        view?.openUrl(accountId, url)
    }

    fun fireWikiPageClick(page: WikiPage) {
        view?.openWikiPage(accountId, page)
    }

    fun fireStoryClick(story: Story) {
        view?.openStory(accountId, story)
    }

    fun fireNarrativeClick(narratives: Narratives) {
        appendJob(
            InteractorFactory.story
                .getStoryById(accountId, narratives.getStoriesIds())
                .fromIOToMain {
                    if (it.nonNullNoEmpty()) {
                        view?.openHistoryVideo(accountId, ArrayList(it), 0)
                    }
                }
        )
    }

    fun firePhotoClick(photos: ArrayList<Photo>, index: Int, refresh: Boolean) {
        view?.openSimplePhotoGallery(
            accountId,
            photos,
            index,
            refresh
        )
    }

    open fun firePostClick(post: Post) {
        view?.openPost(accountId, post)
    }

    fun fireDocClick(document: Document) {
        view?.openDocPreview(accountId, document)
    }

    fun fireOwnerClick(ownerId: Long) {
        view?.openOwnerWall(accountId, ownerId)
    }

    fun fireGoToMessagesLookup(message: Message) {
        view?.goToMessagesLookupFWD(
            accountId,
            message.peerId,
            message.cmId
        )
    }

    fun fireGoToMessagesLookup(peerId: Long, cmId: Int) {
        view?.goToMessagesLookupFWD(accountId, peerId, cmId)
    }

    fun fireForwardMessagesClick(messages: ArrayList<Message>) {
        view?.openForwardMessages(accountId, messages)
    }

    fun fireAudioPlayClick(position: Int, apiAudio: ArrayList<Audio>) {
        view?.playAudioList(accountId, position, apiAudio)
    }

    fun fireVideoOpen(apiVideo: Video) {
        view?.openVideo(accountId, apiVideo)
    }

    fun fireVideoPlay(apiVideo: Video) {
        appendJob(
            InteractorFactory.video
                .getById(accountId, apiVideo.ownerId, apiVideo.id, apiVideo.accessKey, false)
                .fromIOToMain({
                    view?.playVideo(accountId, it)
                }) {
                    view?.openVideo(accountId, apiVideo)
                })
    }

    fun fireAudioPlaylistClick(playlist: AudioPlaylist) {
        view?.openAudioPlaylist(accountId, playlist)
    }

    fun fireWallReplyOpen(reply: WallReply) {
        view?.goWallReplyOpen(accountId, reply)
    }

    fun firePollClick(poll: Poll) {
        view?.openPoll(accountId, poll)
    }

    fun fireHashtagClick(hashTag: String) {
        view?.openSearch(
            accountId,
            SearchContentType.NEWS,
            NewsFeedCriteria(hashTag)
        )
    }

    fun fireShareClick(post: Post?) {
        view?.repostPost(accountId, post ?: return)
    }

    fun fireCommentsClick(post: Post?) {
        view?.openComments(
            accountId,
            Commented.from(post ?: return),
            null
        )
    }

    fun firePhotoAlbumClick(album: PhotoAlbum) {
        view?.openPhotoAlbum(accountId, album)
    }

    fun fireMarketAlbumClick(market_album: MarketAlbum) {
        view?.toMarketAlbumOpen(accountId, market_album)
    }

    fun fireMarketClick(market: Market) {
        view?.toMarketOpen(accountId, market)
    }

    fun fireArtistClick(artist: AudioArtist) {
        view?.toArtistOpen(accountId, artist)
    }

    fun fireFaveArticleClick(article: Article) {
        if (!article.isFavorite) {
            appendJob(
                InteractorFactory.fave
                    .addArticle(accountId, article.uRL)
                    .hiddenIO()
            )
        } else {
            appendJob(
                InteractorFactory.fave
                    .removeArticle(accountId, article.ownerId, article.id)
                    .hiddenIO()
            )
        }
    }

    fun fireCopiesLikesClick(type: String, ownerId: Long, itemId: Int, filter: String?) {
        if (ILikesInteractor.FILTER_LIKES == filter) {
            view?.goToLikes(accountId, type, ownerId, itemId)
        } else if (ILikesInteractor.FILTER_COPIES == filter) {
            view?.goToReposts(accountId, type, ownerId, itemId)
        }
    }
}