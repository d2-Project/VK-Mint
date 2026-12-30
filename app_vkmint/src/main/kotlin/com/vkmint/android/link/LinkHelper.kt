package com.vkmint.android.link

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import androidx.core.net.toUri
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vkmint.android.R
import com.vkmint.android.api.model.AccessIdPair
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.fragment.fave.FaveTabsFragment
import com.vkmint.android.fragment.photos.vkphotos.IVKPhotosView
import com.vkmint.android.fragment.search.SearchContentType
import com.vkmint.android.fragment.search.criteria.NewsFeedCriteria
import com.vkmint.android.link.types.AbsLink
import com.vkmint.android.link.types.AppLink
import com.vkmint.android.link.types.ArticleLink
import com.vkmint.android.link.types.ArtistsLink
import com.vkmint.android.link.types.AudioPlaylistLink
import com.vkmint.android.link.types.AudioTrackLink
import com.vkmint.android.link.types.AudiosLink
import com.vkmint.android.link.types.BoardLink
import com.vkmint.android.link.types.CatalogV2SectionLink
import com.vkmint.android.link.types.DialogLink
import com.vkmint.android.link.types.DocLink
import com.vkmint.android.link.types.DomainLink
import com.vkmint.android.link.types.FaveLink
import com.vkmint.android.link.types.FeedSearchLink
import com.vkmint.android.link.types.MarketLink
import com.vkmint.android.link.types.OwnerLink
import com.vkmint.android.link.types.PageLink
import com.vkmint.android.link.types.PhotoAlbumLink
import com.vkmint.android.link.types.PhotoAlbumsLink
import com.vkmint.android.link.types.PhotoLink
import com.vkmint.android.link.types.PollLink
import com.vkmint.android.link.types.StoryLink
import com.vkmint.android.link.types.TopicLink
import com.vkmint.android.link.types.VideoAlbumLink
import com.vkmint.android.link.types.VideoLink
import com.vkmint.android.link.types.VideosLink
import com.vkmint.android.link.types.WallCommentLink
import com.vkmint.android.link.types.WallCommentThreadLink
import com.vkmint.android.link.types.WallLink
import com.vkmint.android.link.types.WallPostLink
import com.vkmint.android.media.music.MusicPlaybackService.Companion.startForPlayList
import com.vkmint.android.model.Audio
import com.vkmint.android.model.Commented
import com.vkmint.android.model.CommentedType
import com.vkmint.android.model.Peer
import com.vkmint.android.model.Photo
import com.vkmint.android.model.Poll
import com.vkmint.android.place.PlaceFactory
import com.vkmint.android.place.PlaceFactory.getArtistPlace
import com.vkmint.android.place.PlaceFactory.getAudiosInAlbumPlace
import com.vkmint.android.place.PlaceFactory.getAudiosPlace
import com.vkmint.android.place.PlaceFactory.getBookmarksPlace
import com.vkmint.android.place.PlaceFactory.getCatalogV2AudioCatalogPlace
import com.vkmint.android.place.PlaceFactory.getChatPlace
import com.vkmint.android.place.PlaceFactory.getCommentsPlace
import com.vkmint.android.place.PlaceFactory.getCommentsThreadPlace
import com.vkmint.android.place.PlaceFactory.getDialogsPlace
import com.vkmint.android.place.PlaceFactory.getDocPreviewPlace
import com.vkmint.android.place.PlaceFactory.getExternalLinkPlace
import com.vkmint.android.place.PlaceFactory.getMarketAlbumPlace
import com.vkmint.android.place.PlaceFactory.getOwnerWallPlace
import com.vkmint.android.place.PlaceFactory.getPlayerPlace
import com.vkmint.android.place.PlaceFactory.getPollPlace
import com.vkmint.android.place.PlaceFactory.getPostPreviewPlace
import com.vkmint.android.place.PlaceFactory.getResolveDomainPlace
import com.vkmint.android.place.PlaceFactory.getSimpleGalleryPlace
import com.vkmint.android.place.PlaceFactory.getSingleTabSearchPlace
import com.vkmint.android.place.PlaceFactory.getTopicsPlace
import com.vkmint.android.place.PlaceFactory.getVKPhotoAlbumsPlace
import com.vkmint.android.place.PlaceFactory.getVKPhotosAlbumPlace
import com.vkmint.android.place.PlaceFactory.getVideoAlbumPlace
import com.vkmint.android.place.PlaceFactory.getVideoPreviewPlace
import com.vkmint.android.place.PlaceFactory.getVideosPlace
import com.vkmint.android.settings.CurrentTheme
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils.singletonArrayList
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.toast.CustomToast.Companion.createCustomToast
import kotlin.math.abs

object LinkHelper {
    private fun tryOpenCommentReplyLink(context: Context, accountId: Long, url: String): Boolean {
        if (!url.contains("reply=")) return false
        val reply = Regex("""[?&]reply=(\d+)""").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: return false
        if (reply <= 0) return false
        val thread =
            Regex("""[?&]thread=(\d+)""").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.takeIf { it > 0 }

        fun openCommented(commented: Commented) {
            if (thread != null) {
                getCommentsThreadPlace(accountId, commented, reply, thread).tryOpenWith(context)
            } else {
                getCommentsPlace(accountId, commented, reply).tryOpenWith(context)
            }
        }

        val wall = Regex("""wall(-?\d+)_(\d+)""").find(url)
        if (wall != null) {
            val owner = wall.groupValues[1].toLongOrNull() ?: return false
            val post = wall.groupValues[2].toIntOrNull() ?: return false
            openCommented(Commented(post, owner, CommentedType.POST, null))
            return true
        }
        val video = Regex("""(?:video|clip)(-?\d+)_(\d+)""").find(url)
        if (video != null) {
            val owner = video.groupValues[1].toLongOrNull() ?: return false
            val vid = video.groupValues[2].toIntOrNull() ?: return false
            val accessKey =
                Regex("""[?&]access_key=([^&=]+)""").find(url)?.groupValues?.getOrNull(1)
            openCommented(Commented(vid, owner, CommentedType.VIDEO, accessKey))
            return true
        }
        val photo = Regex("""photo(-?\d+)_(\d+)""").find(url)
        if (photo != null) {
            val owner = photo.groupValues[1].toLongOrNull() ?: return false
            val pid = photo.groupValues[2].toIntOrNull() ?: return false
            val accessKey =
                Regex("""[?&]access_key=([^&=]+)""").find(url)?.groupValues?.getOrNull(1)
            openCommented(Commented(pid, owner, CommentedType.PHOTO, accessKey))
            return true
        }
        return false
    }

    @SuppressLint("CheckResult")
    fun openUrl(
        context: Context,
        accountId: Long,
        link: String?,
        isMain: Boolean = false,
        actionOpen: Boolean = false
    ) {
        if (link.isNullOrEmpty()) {
            createCustomToast(context, null)?.showToastError(R.string.empty_clipboard_url)
            return
        }
        if (tryOpenCommentReplyLink(context, accountId, link)) {
            return
        }
        val appContext = context.applicationContext
        if (link.contains("vk.cc")) {
            InteractorFactory.utils.checkLink(accountId, link)
                .fromIOToMain({ t ->
                    if ("banned" == t.status) {
                        createCustomToast(appContext, null)?.showToastError(R.string.link_banned)
                    } else {
                        t.link?.let {
                            if (!openVKlink(appContext, accountId, it, isMain)) {
                                if (!actionOpen && Settings.get().main().isOpenUrlInternal > 0) {
                                    openLinkInBrowser(appContext, t.link)
                                } else {
                                    getExternalLinkPlace(accountId, it).tryOpenWith(appContext)
                                }
                            }
                        }
                    }
                }) { e -> createCustomToast(appContext, null)?.showToastThrowable(e) }
        } else if (link.contains("vk.me")) {
            InteractorFactory.utils.joinChatByInviteLink(accountId, link)
                .fromIOToMain({ t ->
                    getChatPlace(
                        accountId,
                        accountId,
                        Peer(Peer.fromChatId(t.chat_id))
                    ).tryOpenWith(appContext)
                }) { e -> createCustomToast(appContext, null)?.showToastThrowable(e) }
        } else {
            if (!openVKlink(context, accountId, link, isMain)) {
                if (!actionOpen && Settings.get().main().isOpenUrlInternal < 2) {
                    openLinkInBrowser(context, link)
                } else {
                    getExternalLinkPlace(accountId, link).tryOpenWith(context)
                }
            }
        }
    }

    @SuppressLint("CheckResult")
    fun openVKLink(context: Context, accountId: Long, link: AbsLink, isMain: Boolean): Boolean {
        when (link.type) {
            AbsLink.PLAYLIST -> {
                val plLink = link as AudioPlaylistLink
                getAudiosInAlbumPlace(
                    accountId,
                    plLink.ownerId,
                    plLink.playlistId,
                    plLink.access_key
                ).tryOpenWith(context)
            }

            AbsLink.POLL -> {
                val pollLink = link as PollLink
                getPollPlace(accountId, Poll(pollLink.Id, pollLink.ownerId)).tryOpenWith(context)
            }

            AbsLink.APP_LINK -> {
                val appLink = link as AppLink
                getExternalLinkPlace(accountId, appLink.url).tryOpenWith(context)
            }

            AbsLink.ARTICLE_LINK -> {
                val articleLink = link as ArticleLink
                InteractorFactory.fave
                    .getByLinksArticles(accountId, articleLink.url).fromIOToMain({
                        if (it.isEmpty()) {
                            getExternalLinkPlace(accountId, articleLink.url).tryOpenWith(context)
                        } else {
                            getExternalLinkPlace(
                                accountId,
                                articleLink.url,
                                it[0].ownerName,
                                "article_" + it[0].ownerId + "_" + it[0].id
                            ).tryOpenWith(context)
                        }
                    }, {
                        getExternalLinkPlace(accountId, articleLink.url).tryOpenWith(context)
                    })
            }

            AbsLink.WALL_COMMENT_THREAD -> {
                val wallCommentThreadLink = link as WallCommentThreadLink
                val commentedThread = Commented(
                    wallCommentThreadLink.postId,
                    wallCommentThreadLink.ownerId,
                    CommentedType.POST,
                    null
                )
                MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.info)
                    .setMessage(R.string.open_branch)
                    .setPositiveButton(R.string.button_yes) { _, _ ->
                        getCommentsThreadPlace(
                            accountId,
                            commentedThread,
                            wallCommentThreadLink.commentId,
                            wallCommentThreadLink.threadId
                        ).tryOpenWith(context)
                    }
                    .setNegativeButton(R.string.button_no) { _, _ ->
                        getCommentsPlace(
                            accountId,
                            commentedThread,
                            wallCommentThreadLink.threadId
                        ).tryOpenWith(context)
                    }
                    .show()
            }

            AbsLink.WALL_COMMENT -> {
                val wallCommentLink = link as WallCommentLink
                val commented = Commented(
                    wallCommentLink.postId,
                    wallCommentLink.ownerId,
                    CommentedType.POST,
                    null
                )
                getCommentsPlace(accountId, commented, wallCommentLink.commentId).tryOpenWith(
                    context
                )
            }

            AbsLink.DIALOGS -> getDialogsPlace(accountId, accountId, null).tryOpenWith(context)
            AbsLink.PHOTO -> {
                val photoLink = link as PhotoLink
                val photo = Photo()
                    .setId(photoLink.id)
                    .setOwnerId(photoLink.ownerId)
                    .setAccessKey(photoLink.access_key)
                getSimpleGalleryPlace(
                    accountId,
                    singletonArrayList(photo),
                    0,
                    true
                ).setNeedFinishMain(isMain).tryOpenWith(context)
            }

            AbsLink.PHOTO_ALBUM -> {
                val photoAlbumLink = link as PhotoAlbumLink
                getVKPhotosAlbumPlace(
                    accountId, photoAlbumLink.ownerId,
                    photoAlbumLink.albumId, null
                ).tryOpenWith(context)
            }

            AbsLink.PROFILE, AbsLink.GROUP -> {
                val ownerLink = link as OwnerLink
                var ownId = ownerLink.ownerId
                if (ownId == 0L) {
                    ownId = Settings.get().accounts().current
                }
                getOwnerWallPlace(accountId, ownId, null).tryOpenWith(context)
            }

            AbsLink.TOPIC -> {
                val topicLink = link as TopicLink
                getCommentsPlace(
                    accountId, Commented(
                        topicLink.topicId, topicLink.ownerId,
                        CommentedType.TOPIC, null
                    ), null
                ).tryOpenWith(context)
            }

            AbsLink.WALL_POST -> {
                val wallPostLink = link as WallPostLink
                getPostPreviewPlace(accountId, wallPostLink.postId, wallPostLink.ownerId)
                    .tryOpenWith(context)
            }

            AbsLink.ALBUMS -> {
                val photoAlbumsLink = link as PhotoAlbumsLink
                getVKPhotoAlbumsPlace(
                    accountId,
                    photoAlbumsLink.ownerId,
                    IVKPhotosView.ACTION_SHOW_PHOTOS,
                    null
                ).tryOpenWith(context)
            }

            AbsLink.DIALOG -> {
                val dialogLink = link as DialogLink
                val peer = Peer(dialogLink.peerId)
                getChatPlace(accountId, accountId, peer).setNeedFinishMain(isMain)
                    .tryOpenWith(context)
            }

            AbsLink.WALL -> {
                val wallLink = link as WallLink
                getOwnerWallPlace(accountId, wallLink.ownerId, null).tryOpenWith(context)
            }

            AbsLink.VIDEO -> {
                val videoLink = link as VideoLink
                getVideoPreviewPlace(
                    accountId,
                    videoLink.ownerId,
                    videoLink.videoId,
                    videoLink.access_key,
                    null
                )
                    .tryOpenWith(context)
            }

            AbsLink.VIDEO_ALBUM -> {
                val videoAlbumLink = link as VideoAlbumLink
                getVideoAlbumPlace(
                    accountId,
                    videoAlbumLink.ownerId,
                    videoAlbumLink.albumId,
                    null,
                    null,
                    false
                )
                    .tryOpenWith(context)
            }

            AbsLink.VIDEOS -> {
                val videosLink = link as VideosLink
                getVideosPlace(
                    accountId,
                    videosLink.ownerId,
                    null,
                    false
                )
                    .tryOpenWith(context)
            }

            AbsLink.AUDIOS -> {
                val audiosLink = link as AudiosLink
                getAudiosPlace(accountId, audiosLink.ownerId).tryOpenWith(context)
            }

            AbsLink.DOMAIN -> {
                val domainLink = link as DomainLink
                getResolveDomainPlace(accountId, domainLink.fullLink, domainLink.domain)
                    .tryOpenWith(context)
            }

            AbsLink.PAGE -> getExternalLinkPlace(accountId, (link as PageLink).link).tryOpenWith(
                context
            )

            AbsLink.DOC -> {
                val docLink = link as DocLink
                getDocPreviewPlace(
                    accountId,
                    docLink.docId,
                    docLink.ownerId,
                    docLink.access_key,
                    null
                ).setNeedFinishMain(isMain).tryOpenWith(context)
            }

            AbsLink.FAVE -> {
                val faveLink = link as FaveLink
                val targetTab = FaveTabsFragment.getTabByLinkSection(faveLink.section)
                if (targetTab == FaveTabsFragment.TAB_UNKNOWN) {
                    return false
                }
                getBookmarksPlace(accountId, targetTab).tryOpenWith(context)
            }

            AbsLink.BOARD -> {
                val boardLink = link as BoardLink
                getTopicsPlace(accountId, -abs(boardLink.groupId)).tryOpenWith(context)
            }

            AbsLink.CATALOG_V2_SECTION_LINK -> {
                val catalogLink = link as CatalogV2SectionLink
                getCatalogV2AudioCatalogPlace(
                    accountId,
                    accountId,
                    null,
                    null,
                    catalogLink.section
                ).tryOpenWith(context)
            }

            AbsLink.FEED_SEARCH -> {
                val feedSearchLink = link as FeedSearchLink
                val criteria = NewsFeedCriteria(feedSearchLink.q)
                getSingleTabSearchPlace(accountId, SearchContentType.NEWS, criteria).tryOpenWith(
                    context
                )
            }

            AbsLink.ARTISTS -> {
                val artistSearchLink = link as ArtistsLink
                getArtistPlace(accountId, artistSearchLink.Id).tryOpenWith(context)
            }

            AbsLink.AUDIO_TRACK -> {
                val audioLink = link as AudioTrackLink
                InteractorFactory.audio.getById(
                    accountId,
                    listOf(Audio().setId(audioLink.trackId).setOwnerId(audioLink.ownerId))
                )
                    .fromIOToMain({
                        startForPlayList(context, ArrayList(it), 0)
                        getPlayerPlace(Settings.get().accounts().current).tryOpenWith(context)
                    }) { e -> createCustomToast(context, null)?.showToastThrowable(e) }
            }

            AbsLink.STORY -> {
                val storyLink = link as StoryLink
                InteractorFactory.story.getStoryById(
                    accountId,
                    listOf(AccessIdPair(storyLink.storyId, storyLink.ownerId, storyLink.access_key))
                )
                    .fromIOToMain({
                        PlaceFactory.getHistoryVideoPreviewPlace(accountId, ArrayList(it), 0)
                            .tryOpenWith(context)
                    }) { e -> createCustomToast(context, null)?.showToastThrowable(e) }
            }

            AbsLink.MARKETS -> {
                val marketLink = link as MarketLink
                getMarketAlbumPlace(
                    accountId,
                    marketLink.ownerId
                ).tryOpenWith(context)
            }

            else -> return false
        }
        return true
    }

    private fun openVKlink(
        context: Context,
        accountId: Long,
        url: String,
        isMain: Boolean
    ): Boolean {
        val link = VKLinkParser.parse(url)
        return link != null && openVKLink(context, accountId, link, isMain)
    }

    private fun getCustomTabsPackages(context: Context): ArrayList<ResolveInfo> {
        val pm = context.packageManager
        val activityIntent = Intent(Intent.ACTION_VIEW, "http://www.example.com".toUri())
        val resolvedActivityList =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) pm.queryIntentActivities(
                activityIntent,
                PackageManager.ResolveInfoFlags.of(0)
            ) else pm.queryIntentActivities(activityIntent, 0)
        val packagesSupportingCustomTabs = ArrayList<ResolveInfo>()
        for (info in resolvedActivityList) {
            val serviceIntent = Intent()
            serviceIntent.action = CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION
            serviceIntent.setPackage(info.activityInfo.packageName)
            if ((if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) pm.resolveService(
                    serviceIntent,
                    PackageManager.ResolveInfoFlags.of(0)
                ) else pm.resolveService(serviceIntent, 0)) != null
            ) {
                packagesSupportingCustomTabs.add(info)
            }
        }
        return packagesSupportingCustomTabs
    }

    fun openLinkInBrowser(context: Context, url: String?) {
        val intentBuilder = CustomTabsIntent.Builder()
        intentBuilder.setDefaultColorSchemeParams(
            CustomTabColorSchemeParams.Builder()
                .setToolbarColor(CurrentTheme.getColorPrimary(context))
                .setSecondaryToolbarColor(CurrentTheme.getColorSecondary(context)).build()
        )
        val customTabsIntent = intentBuilder.build()
        getCustomTabsPackages(context)
        if (getCustomTabsPackages(context).isNotEmpty()) {
            customTabsIntent.intent.setPackage(getCustomTabsPackages(context)[0].resolvePackageName)
        }
        try {
            url?.toUri()?.let { customTabsIntent.launchUrl(context, it) }
        } catch (e: Exception) {
            e.printStackTrace()
            openLinkInBrowserInternal(context, Settings.get().accounts().current, url)
        }
    }

    private fun openLinkInBrowserInternal(context: Context, accountId: Long, url: String?) {
        if (url.isNullOrEmpty()) return
        getExternalLinkPlace(accountId, url).tryOpenWith(context)
    }

    fun findCommentedFrom(url: String): Commented? {
        val link = VKLinkParser.parse(url)
        var commented: Commented? = null
        if (link != null) {
            when (link.type) {
                AbsLink.WALL_POST -> {
                    val wallPostLink = link as WallPostLink
                    commented = Commented(
                        wallPostLink.postId,
                        wallPostLink.ownerId,
                        CommentedType.POST,
                        null
                    )
                }

                AbsLink.PHOTO -> {
                    val photoLink = link as PhotoLink
                    commented =
                        Commented(photoLink.id, photoLink.ownerId, CommentedType.PHOTO, null)
                }

                AbsLink.VIDEO -> {
                    val videoLink = link as VideoLink
                    commented =
                        Commented(videoLink.videoId, videoLink.ownerId, CommentedType.VIDEO, null)
                }

                AbsLink.TOPIC -> {
                    val topicLink = link as TopicLink
                    commented =
                        Commented(topicLink.topicId, topicLink.ownerId, CommentedType.TOPIC, null)
                }
            }
        }
        return commented
    }
}