package com.vkmint.android.place

import android.net.Uri
import com.vkmint.android.Extra
import com.vkmint.android.activity.SinglePhotoActivity
import com.vkmint.android.activity.VideoPlayerActivity
import com.vkmint.android.activity.gifpager.GifPagerActivity
import com.vkmint.android.activity.photopager.PhotoPagerActivity.Companion.buildArgsForAlbum
import com.vkmint.android.activity.photopager.PhotoPagerActivity.Companion.buildArgsForFave
import com.vkmint.android.activity.photopager.PhotoPagerActivity.Companion.buildArgsForSimpleGallery
import com.vkmint.android.activity.shortvideopager.ShortVideoPagerActivity
import com.vkmint.android.activity.storypager.StoryPagerActivity
import com.vkmint.android.dialog.ResolveDomainDialog
import com.vkmint.android.fragment.BrowserFragment
import com.vkmint.android.fragment.DocPreviewFragment
import com.vkmint.android.fragment.PreferencesFragment
import com.vkmint.android.fragment.accounts.processauthcode.ProcessAuthCodeFragment
import com.vkmint.android.fragment.attachments.postcreate.PostCreateFragment
import com.vkmint.android.fragment.attachments.repost.RepostFragment
import com.vkmint.android.fragment.audio.audioplaylists.AudioPlaylistsFragment
import com.vkmint.android.fragment.audio.audios.AudiosFragment
import com.vkmint.android.fragment.audio.audiosbyartist.AudiosByArtistFragment
import com.vkmint.android.fragment.audio.catalog_v2.lists.CatalogV2ListFragment
import com.vkmint.android.fragment.audio.catalog_v2.sections.CatalogV2SectionFragment
import com.vkmint.android.fragment.audio.local.audioslocal.AudiosLocalFragment
import com.vkmint.android.fragment.audio.player.AudioPlayerFragment
import com.vkmint.android.fragment.comments.CommentsFragment
import com.vkmint.android.fragment.communities.communitycontrol.communitymembers.CommunityMembersFragment
import com.vkmint.android.fragment.communities.groupchats.GroupChatsFragment
import com.vkmint.android.fragment.docs.DocsFragment
import com.vkmint.android.fragment.fave.FaveTabsFragment
import com.vkmint.android.fragment.feed.FeedFragment
import com.vkmint.android.fragment.feed.feedbanned.FeedBannedFragment
import com.vkmint.android.fragment.feedback.FeedbackFragment
import com.vkmint.android.fragment.friends.birthday.BirthDayFragment
import com.vkmint.android.fragment.friends.friendsbyphones.FriendsByPhonesFragment
import com.vkmint.android.fragment.friends.friendstabs.FriendsTabsFragment
import com.vkmint.android.fragment.likes.likes.LikesFragment
import com.vkmint.android.fragment.likes.reactions.ReactedPeersFragment
import com.vkmint.android.fragment.likes.storiesview.StoriesViewFragment
import com.vkmint.android.fragment.messages.chatmembers.ChatMembersFragment
import com.vkmint.android.fragment.messages.conversationattachments.ConversationFragmentFactory
import com.vkmint.android.fragment.messages.fwds.FwdsFragment
import com.vkmint.android.fragment.messages.messageslook.MessagesLookFragment
import com.vkmint.android.fragment.messages.messagesread.MessagesReadPeersFragment
import com.vkmint.android.fragment.messages.notreadmessages.NotReadMessagesFragment
import com.vkmint.android.fragment.photos.createphotoalbum.CreatePhotoAlbumFragment
import com.vkmint.android.fragment.photos.vkphotos.VKPhotosFragment
import com.vkmint.android.fragment.poll.PollFragment
import com.vkmint.android.fragment.poll.createpoll.CreatePollFragment
import com.vkmint.android.fragment.poll.voters.VotersFragment
import com.vkmint.android.fragment.products.marketview.MarketViewFragment
import com.vkmint.android.fragment.search.AudioSearchTabsFragment
import com.vkmint.android.fragment.search.SearchContentType
import com.vkmint.android.fragment.search.SearchFragmentFactory
import com.vkmint.android.fragment.search.SearchTabsFragment
import com.vkmint.android.fragment.search.criteria.BaseSearchCriteria
import com.vkmint.android.fragment.topics.TopicsFragment
import com.vkmint.android.fragment.videos.VideosFragment
import com.vkmint.android.fragment.videos.VideosTabsFragment
import com.vkmint.android.fragment.videos.videoalbumsbyvideo.VideoAlbumsByVideoFragment
import com.vkmint.android.fragment.videos.videopreview.VideoPreviewFragment
import com.vkmint.android.fragment.wall.AbsWallFragment
import com.vkmint.android.fragment.wall.wallattachments.wallsearchcommentsattachments.WallSearchCommentsAttachmentsFragment
import com.vkmint.android.fragment.wall.wallpost.WallPostFragment
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.Banned
import com.vkmint.android.model.Comment
import com.vkmint.android.model.Commented
import com.vkmint.android.model.Community
import com.vkmint.android.model.Document
import com.vkmint.android.model.EditingPostType
import com.vkmint.android.model.FriendsCounters
import com.vkmint.android.model.GroupSettings
import com.vkmint.android.model.InternalVideoSize
import com.vkmint.android.model.LocalImageAlbum
import com.vkmint.android.model.Manager
import com.vkmint.android.model.Market
import com.vkmint.android.model.Message
import com.vkmint.android.model.ModelsBundle
import com.vkmint.android.model.Owner
import com.vkmint.android.model.ParcelableOwnerWrapper
import com.vkmint.android.model.Peer
import com.vkmint.android.model.Photo
import com.vkmint.android.model.PhotoAlbum
import com.vkmint.android.model.PhotoAlbumEditor
import com.vkmint.android.model.Poll
import com.vkmint.android.model.Post
import com.vkmint.android.model.Story
import com.vkmint.android.model.TmpSource
import com.vkmint.android.model.User
import com.vkmint.android.model.UserDetails
import com.vkmint.android.model.Video
import com.vkmint.android.model.WallEditorAttrs
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils

object PlaceFactory {

    fun getUserDetailsPlace(accountId: Long, user: User, details: UserDetails): Place {
        return Place(Place.USER_DETAILS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.USER, user)
            .withParcelableExtra("details", details)
    }

    val drawerEditPlace: Place
        get() = Place(Place.DRAWER_EDIT)
    val sideDrawerEditPlace: Place
        get() = Place(Place.SIDE_DRAWER_EDIT)
    val bottomDrawerEditPlace: Place
        get() = Place(Place.BOTTOM_DRAWER_EDIT)

    val catalogV2ListEditPlace: Place
        get() = Place(Place.CATALOG_V2_LIST_EDIT)

    val proxyAddPlace: Place
        get() = Place(Place.PROXY_ADD)


    fun getUserBlackListPlace(accountId: Long): Place {
        return Place(Place.USER_BLACKLIST)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getRequestExecutorPlace(accountId: Long): Place {
        return Place(Place.REQUEST_EXECUTOR)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getCommunityManagerEditPlace(accountId: Long, groupId: Long, manager: Manager?): Place {
        return Place(Place.COMMUNITY_MANAGER_EDIT)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.GROUP_ID, groupId)
            .withParcelableExtra(Extra.MANAGER, manager)
    }

    fun getCommunityManagerAddPlace(
        accountId: Long,
        groupId: Long,
        users: ArrayList<User>?
    ): Place {
        return Place(Place.COMMUNITY_MANAGER_ADD)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.GROUP_ID, groupId)
            .withParcelableArrayList(Extra.USERS, users)
    }

    fun getTmpSourceGalleryPlace(accountId: Long, source: TmpSource, index: Int): Place {
        return Place(Place.VK_PHOTO_TMP_SOURCE)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withIntExtra(Extra.INDEX, index)
            .withParcelableExtra(Extra.SOURCE, source)
    }

    fun getTmpSourceGalleryPlace(accountId: Long, ptr: Long, index: Int): Place {
        Utils.registerParcelNative(ptr)
        return Place(Place.VK_PHOTO_TMP_SOURCE)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withIntExtra(Extra.INDEX, index)
            .withLongExtra(Extra.SOURCE, ptr)
    }

    fun getCommunityAddBanPlace(accountId: Long, groupId: Long, users: ArrayList<User>?): Place {
        return Place(Place.COMMUNITY_ADD_BAN)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.GROUP_ID, groupId)
            .withParcelableArrayList(Extra.USERS, users)
    }

    fun getCommunityBanEditPlace(accountId: Long, groupId: Long, banned: Banned?): Place {
        return Place(Place.COMMUNITY_BAN_EDIT)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.GROUP_ID, groupId)
            .withParcelableExtra(Extra.BANNED, banned)
    }

    fun getCommunityControlPlace(
        accountId: Long,
        community: Community?,
        settings: GroupSettings?
    ): Place {
        return Place(Place.COMMUNITY_CONTROL)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.SETTINGS, settings)
            .withParcelableExtra(Extra.OWNER, community)
    }

    fun getShowCommunityInfoPlace(accountId: Long, community: Community?): Place {
        return Place(Place.COMMUNITY_INFO)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.OWNER, community)
    }

    fun getShowCommunityLinksInfoPlace(accountId: Long, community: Community?): Place {
        return Place(Place.COMMUNITY_INFO_LINKS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.OWNER, community)
    }

    fun getSingleTabSearchPlace(
        accountId: Long,
        @SearchContentType type: Int,
        criteria: BaseSearchCriteria?
    ): Place {
        return Place(Place.SINGLE_SEARCH)
            .setArguments(SearchFragmentFactory.buildArgs(accountId, type, criteria, false))
    }

    val logsPlace: Place
        get() = Place(Place.LOGS)


    fun getLocalImageAlbumPlace(album: LocalImageAlbum?): Place {
        return Place(Place.LOCAL_IMAGE_ALBUM)
            .withParcelableExtra(Extra.ALBUM, album)
    }

    fun getCommentCreatePlace(
        accountId: Long,
        commentId: Int,
        sourceOwnerId: Long,
        body: String?
    ): Place {
        return Place(Place.COMMENT_CREATE)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withIntExtra(Extra.COMMENT_ID, commentId)
            .withLongExtra(Extra.OWNER_ID, sourceOwnerId)
            .withStringExtra(Extra.BODY, body)
    }

    fun getPhotoAlbumGalleryPlace(
        accountId: Long,
        albumId: Int,
        ownerId: Long,
        parcelNativePointer: Long,
        position: Int,
        readOnly: Boolean,
        invert: Boolean
    ): Place {
        return Place(Place.VK_PHOTO_ALBUM_GALLERY_NATIVE)
            .setArguments(
                buildArgsForAlbum(
                    accountId,
                    albumId,
                    ownerId,
                    parcelNativePointer,
                    position,
                    readOnly,
                    invert
                )
            )
    }

    fun getPhotoAlbumGalleryPlace(
        accountId: Long,
        albumId: Int,
        ownerId: Long,
        photos: ArrayList<Photo>,
        position: Int,
        readOnly: Boolean,
        invert: Boolean
    ): Place {
        return Place(Place.VK_PHOTO_ALBUM_GALLERY)
            .setArguments(
                buildArgsForAlbum(
                    accountId,
                    albumId,
                    ownerId,
                    photos,
                    position,
                    readOnly,
                    invert
                )
            )
    }

    fun getPhotoAlbumGalleryPlace(
        accountId: Long,
        albumId: Int,
        ownerId: Long,
        source: TmpSource,
        position: Int,
        readOnly: Boolean,
        invert: Boolean
    ): Place {
        return Place(Place.VK_PHOTO_ALBUM_GALLERY_SAVED)
            .setArguments(
                buildArgsForAlbum(
                    accountId,
                    albumId,
                    ownerId,
                    source,
                    position,
                    readOnly,
                    invert
                )
            )
    }

    fun getSimpleGalleryPlace(
        accountId: Long,
        photos: ArrayList<Photo>,
        position: Int,
        needRefresh: Boolean
    ): Place {
        return Place(Place.SIMPLE_PHOTO_GALLERY)
            .setArguments(buildArgsForSimpleGallery(accountId, position, photos, needRefresh))
    }

    fun getSimpleGalleryPlace(
        accountId: Long,
        parcelNativePointer: Long,
        position: Int,
        needRefresh: Boolean
    ): Place {
        return Place(Place.SIMPLE_PHOTO_GALLERY_NATIVE)
            .setArguments(
                buildArgsForSimpleGallery(
                    accountId,
                    position,
                    parcelNativePointer,
                    needRefresh
                )
            )
    }

    fun getFavePhotosGallery(accountId: Long, photos: ArrayList<Photo>, position: Int): Place {
        return Place(Place.FAVE_PHOTOS_GALLERY)
            .setArguments(buildArgsForFave(accountId, photos, position))
    }

    fun getFavePhotosGallery(accountId: Long, photos: Long, position: Int): Place {
        Utils.registerParcelNative(photos)
        return Place(Place.FAVE_PHOTOS_GALLERY)
            .setArguments(buildArgsForFave(accountId, photos, position))
    }

    fun getCreatePollPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.CREATE_POLL).setArguments(
            CreatePollFragment.buildArgs(
                accountId,
                ownerId
            )
        )
    }

    val settingsThemePlace: Place
        get() = Place(Place.SETTINGS_THEME)


    fun getPollPlace(accountId: Long, poll: Poll): Place {
        return Place(Place.POLL).setArguments(PollFragment.buildArgs(accountId, poll))
    }

    fun getGifPagerPlace(accountId: Long, documents: ArrayList<Document>, index: Int): Place {
        val place = Place(Place.GIF_PAGER)
        place.setArguments(GifPagerActivity.buildArgs(accountId, documents, index))
        return place
    }

    fun getWallAttachmentsPlace(accountId: Long, ownerId: Long, type: String?): Place {
        return Place(Place.WALL_ATTACHMENTS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
            .withStringExtra(Extra.TYPE, type)
    }

    fun getMessagesLookupPlace(
        aid: Long,
        peerId: Long,
        focusCmId: Int,
        message: Message?
    ): Place {
        return Place(Place.MESSAGE_LOOKUP)
            .setArguments(MessagesLookFragment.buildArgs(aid, peerId, focusCmId, message))
    }

    fun getWallSearchCommentsAttachmentsPlace(
        accountId: Long,
        ownerId: Long,
        posts: ArrayList<Int>
    ): Place {
        return Place(Place.SEARCH_COMMENTS)
            .setArguments(
                WallSearchCommentsAttachmentsFragment.buildArgs(
                    accountId,
                    ownerId,
                    posts
                )
            )
    }

    fun getUnreadMessagesPlace(
        aid: Long,
        focusCmId: Int,
        incoming: Int,
        outgoing: Int,
        unreadCount: Int,
        peer: Peer
    ): Place {
        return Place(Place.UNREAD_MESSAGES)
            .setArguments(
                NotReadMessagesFragment.buildArgs(
                    aid,
                    focusCmId,
                    incoming,
                    outgoing,
                    unreadCount,
                    peer
                )
            )
    }

    fun getEditPhotoAlbumPlace(aid: Long, album: PhotoAlbum, editor: PhotoAlbumEditor): Place {
        return Place(Place.EDIT_PHOTO_ALBUM)
            .setArguments(CreatePhotoAlbumFragment.buildArgsForEdit(aid, album, editor))
    }

    fun getCreatePhotoAlbumPlace(aid: Long, ownerId: Long): Place {
        return Place(Place.CREATE_PHOTO_ALBUM)
            .setArguments(CreatePhotoAlbumFragment.buildArgsForCreate(aid, ownerId))
    }

    fun getMarketAlbumPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.MARKET_ALBUMS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
    }

    fun getNarrativesPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.NARRATIVES)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
    }

    fun getMarketPlace(accountId: Long, ownerId: Long, albumId: Int, isService: Boolean): Place {
        return Place(Place.MARKETS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
            .withIntExtra(Extra.ALBUM_ID, albumId)
            .withBoolExtra(Extra.SERVICE, isService)
    }

    fun getPhotoAllCommentsPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.PHOTO_ALL_COMMENT)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
    }

    fun getMarketViewPlace(accountId: Long, market: Market): Place {
        return Place(Place.MARKET_VIEW).setArguments(
            MarketViewFragment.buildArgs(
                accountId,
                market
            )
        )
    }

    val securitySettingsPlace: Place
        get() = Place(Place.SECURITY)


    fun getVkInternalPlayerPlace(
        video: Video?,
        @InternalVideoSize size: Int,
        isLocal: Boolean
    ): Place {
        return Place(Place.VK_INTERNAL_PLAYER).setArguments(
            VideoPlayerActivity.buildArgs(
                video,
                size,
                isLocal
            )
        )
    }

    fun getResolveDomainPlace(aid: Long, url: String?, domain: String?): Place {
        return Place(Place.RESOLVE_DOMAIN).setArguments(
            ResolveDomainDialog.buildArgs(
                aid,
                url,
                domain
            )
        )
    }

    fun getBookmarksPlace(aid: Long, tab: Int): Place {
        return Place(Place.BOOKMARKS).setArguments(FaveTabsFragment.buildArgs(aid, tab))
    }

    fun getNotificationsPlace(aid: Long): Place {
        return Place(Place.NOTIFICATIONS).setArguments(FeedbackFragment.buildArgs(aid))
    }

    fun getFeedPlace(aid: Long): Place {
        return Place(Place.FEED).setArguments(FeedFragment.buildArgs(aid))
    }

    fun getDocumentsPlace(aid: Long, ownerId: Long, action: String?): Place {
        return Place(Place.DOCS).setArguments(DocsFragment.buildArgs(aid, ownerId, action))
    }

    fun getPreferencesPlace(aid: Long): Place {
        return Place(Place.PREFERENCES).setArguments(PreferencesFragment.buildArgs(aid))
    }

    fun getDialogsPlace(accountId: Long, dialogsOwnerId: Long, subtitle: String?): Place {
        return Place(Place.DIALOGS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, dialogsOwnerId)
            .withStringExtra(Extra.SUBTITLE, subtitle)
    }

    fun getChatPlace(accountId: Long, messagesOwnerId: Long, peer: Peer): Place {
        return Place(Place.CHAT)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, messagesOwnerId)
            .withParcelableExtra(Extra.PEER, peer)
    }

    fun getLocalServerPhotosPlace(accountId: Long): Place {
        return Place(Place.LOCAL_SERVER_PHOTO)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getVKPhotosAlbumPlace(
        accountId: Long,
        ownerId: Long,
        albumId: Int,
        action: String?,
        selected: Int = -1
    ): Place {
        return Place(Place.VK_PHOTO_ALBUM).setArguments(
            VKPhotosFragment.buildArgs(
                accountId,
                ownerId,
                albumId,
                action,
                selected
            )
        )
    }

    fun getVKPhotoAlbumsPlace(
        accountId: Long,
        ownerId: Long,
        action: String?,
        ownerWrapper: ParcelableOwnerWrapper?
    ): Place {
        return Place(Place.VK_PHOTO_ALBUMS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
            .withStringExtra(Extra.ACTION, action)
            .withParcelableExtra(Extra.OWNER, ownerWrapper)
    }

    fun getExternalLinkPlace(
        accountId: Long,
        url: String,
        owner: String? = null,
        type: String? = null
    ): Place {
        return Place(Place.EXTERNAL_LINK).setArguments(
            BrowserFragment.buildArgs(
                accountId,
                url,
                owner,
                type
            )
        )
    }

    fun getRepostPlace(accountId: Long, gid: Long?, post: Post?): Place {
        return Place(Place.REPOST).setArguments(RepostFragment.buildArgs(accountId, gid, post))
    }

    fun getEditMessagePlace(accountId: Long, message: Message): Place {
        return Place(Place.EDIT_MESSAGE)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.MESSAGE, message)
    }

    fun getEditCommentPlace(accountId: Long, comment: Comment?, commentId: Int?): Place {
        val ret = Place(Place.EDIT_COMMENT)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.COMMENT, comment)
        if (commentId != null) ret.withIntExtra(Extra.COMMENT_ID, commentId)
        return ret
    }

    fun getAudiosPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.AUDIOS).withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
    }

    fun getAudiosLocalPlace(accountId: Long): Place {
        return Place(Place.AUDIOS_LOCAL).setArguments(AudiosLocalFragment.buildArgs(accountId))
    }

    fun getAudioPlaylistsPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.AUDIO_PLAYLISTS).setArguments(
            AudioPlaylistsFragment.buildArgs(
                accountId,
                ownerId
            )
        )
    }

    fun getShortLinks(accountId: Long): Place {
        return Place(Place.SHORT_LINKS).withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getImportantMessages(accountId: Long): Place {
        return Place(Place.IMPORTANT_MESSAGES).withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getRemoteFileManager(accountId: Long): Place {
        return Place(Place.REMOTE_FILE_MANAGER)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getOwnerArticles(accountId: Long, ownerId: Long): Place {
        return Place(Place.OWNER_ARTICLES).withLongExtra(Extra.ACCOUNT_ID, accountId).withLongExtra(
            Extra.OWNER_ID, ownerId
        )
    }

    fun getMentionsPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.MENTIONS).withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
    }

    fun getAudiosInAlbumPlace(
        accountId: Long,
        ownerId: Long,
        albumId: Int?,
        access_key: String?
    ): Place {
        return Place(Place.AUDIOS_IN_ALBUM).setArguments(
            AudiosFragment.buildArgs(
                accountId,
                ownerId,
                albumId,
                access_key
            )
        )
    }

    fun SearchByAudioPlace(accountId: Long, audio_ownerId: Long, audio_id: Int): Place {
        return Place(Place.SEARCH_BY_AUDIO).withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(
                Extra.OWNER_ID, audio_ownerId
            ).withIntExtra(Extra.ID, audio_id)
    }

    fun getPlayerPlace(accountId: Long): Place {
        return Place(Place.PLAYER).setArguments(AudioPlayerFragment.buildArgs(accountId))
    }

    fun getVideosPlace(
        accountId: Long,
        ownerId: Long,
        action: String?,
        canCommunityUpload: Boolean
    ): Place {
        return Place(Place.VIDEOS).setArguments(
            VideosTabsFragment.buildArgs(
                accountId,
                ownerId,
                action,
                canCommunityUpload
            )
        )
    }

    fun getVideoAlbumPlace(
        accountId: Long,
        ownerId: Long,
        albumId: Int,
        action: String?,
        albumTitle: String?,
        canCommunityUpload: Boolean
    ): Place {
        return Place(Place.VIDEO_ALBUM)
            .setArguments(
                VideosFragment.buildArgs(
                    accountId,
                    ownerId,
                    albumId,
                    action,
                    albumTitle,
                    canCommunityUpload
                )
            )
    }

    fun getVideoPreviewPlace(accountId: Long, video: Video): Place {
        return Place(Place.VIDEO_PREVIEW)
            .setArguments(
                VideoPreviewFragment.buildArgs(
                    accountId,
                    video.ownerId,
                    video.id,
                    video.accessKey,
                    video
                )
            )
    }

    fun getHistoryVideoPreviewPlace(accountId: Long, stories: ArrayList<Story>, index: Int): Place {
        return Place(Place.STORY_PLAYER)
            .setArguments(StoryPagerActivity.buildArgs(accountId, stories, index))
    }

    fun getShortVideoPlace(accountId: Long, ownerId: Long?): Place {
        return Place(Place.SHORT_VIDEOS)
            .setArguments(ShortVideoPagerActivity.buildArgs(accountId, ownerId))
    }

    fun getVideoPreviewPlace(
        accountId: Long,
        ownerId: Long,
        videoId: Int,
        accessKey: String?,
        video: Video?
    ): Place {
        return Place(Place.VIDEO_PREVIEW)
            .setArguments(
                VideoPreviewFragment.buildArgs(
                    accountId,
                    ownerId,
                    videoId,
                    accessKey,
                    video
                )
            )
    }

    fun getSingleURLPhotoPlace(url: String?, prefix: String?, photo_prefix: String?): Place {
        return Place(Place.SINGLE_PHOTO)
            .setArguments(SinglePhotoActivity.buildArgs(url, prefix, photo_prefix))
    }

    fun getLikesCopiesPlace(
        accountId: Long,
        type: String,
        ownerId: Long,
        itemId: Int,
        filter: String?
    ): Place {
        return Place(Place.LIKES_AND_COPIES)
            .setArguments(LikesFragment.buildArgs(accountId, type, ownerId, itemId, filter))
    }

    fun getMessagesReadPeersPlace(
        accountId: Long,
        peerId: Long,
        cmId: Int
    ): Place {
        return Place(Place.MESSAGES_READ_PEERS)
            .setArguments(MessagesReadPeersFragment.buildArgs(accountId, peerId, cmId))
    }

    fun getStoriesViewPlace(
        accountId: Long,
        ownerId: Long,
        storyId: Int
    ): Place {
        return Place(Place.STORIES_VIEWS)
            .setArguments(StoriesViewFragment.buildArgs(accountId, ownerId, storyId))
    }

    fun getCommunitiesPlace(accountId: Long, userId: Long): Place {
        return Place(Place.COMMUNITIES)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.USER_ID, userId)
    }

    fun getFriendsFollowersPlace(
        accountId: Long,
        userId: Long,
        tab: Int,
        counters: FriendsCounters?
    ): Place {
        return Place(Place.FRIENDS_AND_FOLLOWERS)
            .setArguments(FriendsTabsFragment.buildArgs(accountId, userId, tab, counters))
    }

    fun getChatMembersPlace(accountId: Long, chatId: Long): Place {
        return Place(Place.CHAT_MEMBERS).setArguments(
            ChatMembersFragment.buildArgs(
                accountId,
                chatId
            )
        )
    }

    fun getOwnerWallPlace(accountId: Long, owner: Owner): Place {
        val ownerId = owner.ownerId
        return getOwnerWallPlace(accountId, ownerId, owner)
    }

    fun getOwnerWallPlace(accountId: Long, ownerId: Long, owner: Owner?): Place {
        return Place(Place.WALL).setArguments(AbsWallFragment.buildArgs(accountId, ownerId, owner))
    }

    fun getTopicsPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.TOPICS).setArguments(TopicsFragment.buildArgs(accountId, ownerId))
    }

    fun getSearchPlace(accountId: Long, tab: Int): Place {
        return Place(Place.SEARCH).setArguments(SearchTabsFragment.buildArgs(accountId, tab))
    }

    fun getAudiosTabsSearchPlace(accountId: Long): Place {
        return Place(Place.AUDIOS_SEARCH_TABS).setArguments(
            AudioSearchTabsFragment.buildArgs(
                accountId
            )
        )
    }

    fun getGroupChatsPlace(accountId: Long, groupId: Long): Place {
        return Place(Place.GROUP_CHATS).setArguments(
            GroupChatsFragment.buildArgs(
                accountId,
                groupId
            )
        )
    }

    fun getCreatePostPlace(
        accountId: Long, ownerId: Long, @EditingPostType editingType: Int,
        input: List<AbsModel>?, attrs: WallEditorAttrs,
        streams: ArrayList<Uri>?, body: String?, mime: String?
    ): Place {
        val bundle = ModelsBundle(Utils.safeCountOf(input))
        if (input != null) {
            bundle.append(input)
        }
        return Place(Place.BUILD_NEW_POST)
            .setArguments(
                PostCreateFragment.buildArgs(
                    accountId,
                    ownerId,
                    editingType,
                    bundle,
                    attrs,
                    streams,
                    body,
                    mime
                )
            )
    }

    fun getForwardMessagesPlace(accountId: Long, messages: ArrayList<Message>): Place {
        return Place(Place.FORWARD_MESSAGES).setArguments(
            FwdsFragment.buildArgs(
                accountId,
                messages
            )
        )
    }

    fun getEditPostPlace(accountId: Long, post: Post, attrs: WallEditorAttrs): Place {
        return Place(Place.EDIT_POST)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withParcelableExtra(Extra.POST, post)
            .withParcelableExtra(Extra.ATTRS, attrs)
    }

    fun getPostPreviewPlace(accountId: Long, postId: Int, ownerId: Long): Place {
        return getPostPreviewPlace(accountId, postId, ownerId, null)
    }

    fun getPostPreviewPlace(accountId: Long, postId: Int, ownerId: Long, post: Post?): Place {
        return Place(Place.WALL_POST)
            .setArguments(WallPostFragment.buildArgs(accountId, postId, ownerId, post))
    }

    fun getCommunityMembersPlace(accountId: Long, groupId: Long): Place {
        return Place(Place.COMMUNITY_MEMBERS)
            .setArguments(CommunityMembersFragment.buildArgs(accountId, groupId))
    }

    fun getFriendsBirthdaysPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.FRIENDS_BIRTHDAYS)
            .setArguments(BirthDayFragment.buildArgs(accountId, ownerId))
    }

    fun getCatalogV2AudioCatalogPlace(
        accountId: Long,
        ownerId: Long,
        artistId: String?,
        query: String?,
        url: String?
    ): Place {
        return Place(Place.CATALOG_V2_AUDIO_CATALOG)
            .setArguments(CatalogV2ListFragment.buildArgs(accountId, ownerId, artistId, query, url))
    }

    fun getCatalogV2AudioSectionPlace(accountId: Long, sectionId: String): Place {
        return Place(Place.CATALOG_V2_AUDIO_SECTION)
            .setArguments(CatalogV2SectionFragment.buildArgs(accountId, sectionId))
    }

    fun getAlbumsByVideoPlace(
        accountId: Long,
        ownerId: Long,
        video_ownerId: Long,
        video_Id: Int
    ): Place {
        return Place(Place.ALBUMS_BY_VIDEO)
            .setArguments(
                VideoAlbumsByVideoFragment.buildArgs(
                    accountId,
                    ownerId,
                    video_ownerId,
                    video_Id
                )
            )
    }

    fun getDocPreviewPlace(
        accountId: Long,
        docId: Int,
        ownerId: Long,
        accessKey: String?,
        document: Document?
    ): Place {
        val place = Place(Place.DOC_PREVIEW)
        place.setArguments(
            DocPreviewFragment.buildArgs(
                accountId,
                docId,
                ownerId,
                accessKey,
                document
            )
        )
        return place
    }

    fun getDocPreviewPlace(accountId: Long, document: Document): Place {
        return getDocPreviewPlace(
            accountId,
            document.id,
            document.ownerId,
            document.accessKey,
            document
        )
    }

    fun getConversationAttachmentsPlace(accountId: Long, peerId: Long, type: String?): Place {
        return Place(Place.CONVERSATION_ATTACHMENTS)
            .setArguments(ConversationFragmentFactory.buildArgs(accountId, peerId, type))
    }

    fun getCommentsPlace(accountId: Long, commented: Commented?, focusToCommentId: Int?): Place {
        return Place(Place.COMMENTS)
            .setArguments(CommentsFragment.buildArgs(accountId, commented, focusToCommentId, null))
    }

    fun getFeedBanPlace(accountId: Long): Place {
        return Place(Place.FEED_BAN)
            .setArguments(FeedBannedFragment.buildArgs(accountId))
    }

    fun getCommentsThreadPlace(
        accountId: Long,
        commented: Commented?,
        focusToCommentId: Int?,
        commemtId: Int?
    ): Place {
        return Place(Place.COMMENTS)
            .setArguments(
                CommentsFragment.buildArgs(
                    accountId,
                    commented,
                    focusToCommentId,
                    commemtId
                )
            )
    }

    fun getArtistPlace(accountId: Long, id: String?): Place {
        return if (Settings.get().main().isAudio_catalog_v2) getCatalogV2AudioCatalogPlace(
            accountId,
            accountId,
            id, null, null
        ) else Place(Place.ARTIST).setArguments(
            AudiosByArtistFragment.buildArgs(
                accountId,
                id
            )
        )
    }

    fun getFriendsByPhonesPlace(accountId: Long): Place {
        return Place(Place.FRIENDS_BY_PHONES)
            .setArguments(FriendsByPhonesFragment.buildArgs(accountId))
    }

    fun getGiftsPlace(accountId: Long, ownerId: Long): Place {
        return Place(Place.GIFTS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.OWNER_ID, ownerId)
    }

    fun getShortcutsPlace(): Place {
        return Place(Place.SHORTCUTS)
    }

    fun getProcessAuthCodePlace(accountId: Long, code: String): Place {
        return Place(Place.AUTH_BY_CODE)
            .setArguments(ProcessAuthCodeFragment.buildArgs(accountId, code))
    }

    fun getVotersPlace(
        accountId: Long,
        ownerId: Long,
        pollId: Int,
        board: Boolean,
        answer: Long
    ): Place {
        return Place(Place.VOTERS)
            .setArguments(VotersFragment.buildArgs(accountId, ownerId, pollId, board, answer))
    }

    fun getFeedOwnerListPlace(
        accountId: Long
    ): Place {
        return Place(Place.FEED_OWNER_LIST)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
    }

    fun getFeedOwnersPlace(
        accountId: Long,
        listDbId: Long
    ): Place {
        return Place(Place.FEED_OWNERS)
            .withLongExtra(Extra.ACCOUNT_ID, accountId)
            .withLongExtra(Extra.DB_ID, listDbId)
    }

    fun getReactedPeersPlace(
        accountId: Long,
        peerId: Long,
        cmid: Int,
        reactionId: Int?
    ): Place {
        return Place(Place.REACTED_PEERS)
            .setArguments(ReactedPeersFragment.buildArgs(accountId, peerId, cmid, reactionId))
    }
}
