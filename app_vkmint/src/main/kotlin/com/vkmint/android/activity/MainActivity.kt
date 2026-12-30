package com.vkmint.android.activity

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.RelativeLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentManager
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.drawerlayout.DrawerLayout
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.vkmint.android.Extra
import com.vkmint.android.FCMRegistrationUtils
import com.vkmint.android.Includes
import com.vkmint.android.Includes.networkInterfaces
import com.vkmint.android.Includes.proxySettings
import com.vkmint.android.R
import com.vkmint.android.activity.ActivityUtils.checkInputExist
import com.vkmint.android.activity.ActivityUtils.isMimeAudio
import com.vkmint.android.activity.gifpager.GifPagerActivity
import com.vkmint.android.activity.photopager.PhotoPagerActivity.Companion.newInstance
import com.vkmint.android.activity.shortvideopager.ShortVideoPagerActivity
import com.vkmint.android.activity.storypager.StoryPagerActivity
import com.vkmint.android.db.Stores
import com.vkmint.android.dialog.ResolveDomainDialog
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.impl.CountersInteractor
import com.vkmint.android.fragment.BrowserFragment
import com.vkmint.android.fragment.DocPreviewFragment
import com.vkmint.android.fragment.PreferencesFragment
import com.vkmint.android.fragment.PreferencesFragment.Companion.cleanTmpFileCache
import com.vkmint.android.fragment.SecurityPreferencesFragment
import com.vkmint.android.fragment.accounts.processauthcode.ProcessAuthCodeFragment
import com.vkmint.android.fragment.attachments.commentcreate.CommentCreateFragment
import com.vkmint.android.fragment.attachments.commentedit.CommentEditFragment
import com.vkmint.android.fragment.attachments.messageedit.MessageEditFragment
import com.vkmint.android.fragment.attachments.postcreate.PostCreateFragment
import com.vkmint.android.fragment.attachments.postedit.PostEditFragment
import com.vkmint.android.fragment.attachments.repost.RepostFragment
import com.vkmint.android.fragment.audio.AudiosTabsFragment
import com.vkmint.android.fragment.audio.audioplaylists.AudioPlaylistsFragment
import com.vkmint.android.fragment.audio.audios.AudiosFragment
import com.vkmint.android.fragment.audio.audiosbyartist.AudiosByArtistFragment
import com.vkmint.android.fragment.audio.audiosrecommendation.AudiosRecommendationFragment
import com.vkmint.android.fragment.audio.catalog_v2.listedit.CatalogV2ListEditFragment
import com.vkmint.android.fragment.audio.catalog_v2.lists.CatalogV2ListFragment
import com.vkmint.android.fragment.audio.catalog_v2.sections.CatalogV2SectionFragment
import com.vkmint.android.fragment.audio.local.audioslocal.AudiosLocalFragment
import com.vkmint.android.fragment.audio.player.AudioPlayerFragment
import com.vkmint.android.fragment.comments.CommentsFragment
import com.vkmint.android.fragment.communities.CommunitiesFragment
import com.vkmint.android.fragment.communities.communitycontrol.CommunityControlFragment
import com.vkmint.android.fragment.communities.communitycontrol.communityban.CommunityBanEditFragment
import com.vkmint.android.fragment.communities.communitycontrol.communityinfocontacts.CommunityInfoContactsFragment
import com.vkmint.android.fragment.communities.communitycontrol.communityinfolinks.CommunityInfoLinksFragment
import com.vkmint.android.fragment.communities.communitycontrol.communitymanageredit.CommunityManagerEditFragment
import com.vkmint.android.fragment.communities.communitycontrol.communitymembers.CommunityMembersFragment
import com.vkmint.android.fragment.communities.groupchats.GroupChatsFragment
import com.vkmint.android.fragment.docs.DocsFragment
import com.vkmint.android.fragment.docs.DocsListPresenter
import com.vkmint.android.fragment.fave.FaveTabsFragment
import com.vkmint.android.fragment.feed.FeedFragment
import com.vkmint.android.fragment.feed.feedbanned.FeedBannedFragment
import com.vkmint.android.fragment.feed.newsfeedmentions.NewsfeedMentionsFragment
import com.vkmint.android.fragment.feed.ownerlist.FeedOwnerListFragment
import com.vkmint.android.fragment.feed.ownerlist.owners.FeedOwnersFragment
import com.vkmint.android.fragment.feedback.FeedbackFragment
import com.vkmint.android.fragment.feedback.feedbackvkofficial.FeedbackVKOfficialFragment
import com.vkmint.android.fragment.friends.birthday.BirthDayFragment
import com.vkmint.android.fragment.friends.friendsbyphones.FriendsByPhonesFragment
import com.vkmint.android.fragment.friends.friendstabs.FriendsTabsFragment
import com.vkmint.android.fragment.gifts.GiftsFragment
import com.vkmint.android.fragment.likes.likes.LikesFragment
import com.vkmint.android.fragment.likes.reactions.ReactedPeersFragment
import com.vkmint.android.fragment.likes.storiesview.StoriesViewFragment
import com.vkmint.android.fragment.localserver.filemanagerremote.FileManagerRemoteFragment
import com.vkmint.android.fragment.localserver.photoslocalserver.PhotosLocalServerFragment
import com.vkmint.android.fragment.logs.LogsFragment
import com.vkmint.android.fragment.messages.chat.ChatFragment
import com.vkmint.android.fragment.messages.chat.ChatFragment.Companion.newInstance
import com.vkmint.android.fragment.messages.chatmembers.ChatMembersFragment
import com.vkmint.android.fragment.messages.conversationattachments.ConversationFragmentFactory
import com.vkmint.android.fragment.messages.dialogs.DialogsFragment
import com.vkmint.android.fragment.messages.fwds.FwdsFragment
import com.vkmint.android.fragment.messages.importantmessages.ImportantMessagesFragment
import com.vkmint.android.fragment.messages.messageslook.MessagesLookFragment
import com.vkmint.android.fragment.messages.messagesread.MessagesReadPeersFragment
import com.vkmint.android.fragment.messages.notreadmessages.NotReadMessagesFragment
import com.vkmint.android.fragment.narratives.NarrativesFragment
import com.vkmint.android.fragment.navigationedit.DrawerEditFragment
import com.vkmint.android.fragment.ownerarticles.OwnerArticlesFragment
import com.vkmint.android.fragment.photos.createphotoalbum.CreatePhotoAlbumFragment
import com.vkmint.android.fragment.photos.photoallcomment.PhotoAllCommentFragment
import com.vkmint.android.fragment.photos.vkphotoalbums.VKPhotoAlbumsFragment
import com.vkmint.android.fragment.photos.vkphotos.IVKPhotosView
import com.vkmint.android.fragment.photos.vkphotos.VKPhotosFragment
import com.vkmint.android.fragment.pin.createpin.CreatePinFragment
import com.vkmint.android.fragment.poll.PollFragment
import com.vkmint.android.fragment.poll.createpoll.CreatePollFragment
import com.vkmint.android.fragment.poll.voters.VotersFragment
import com.vkmint.android.fragment.products.ProductsFragment
import com.vkmint.android.fragment.products.marketview.MarketViewFragment
import com.vkmint.android.fragment.products.productalbums.ProductAlbumsFragment
import com.vkmint.android.fragment.requestexecute.RequestExecuteFragment
import com.vkmint.android.fragment.search.AudioSearchTabsFragment
import com.vkmint.android.fragment.search.SearchFragmentFactory
import com.vkmint.android.fragment.search.SearchTabsFragment
import com.vkmint.android.fragment.shortcutsview.ShortcutsViewFragment
import com.vkmint.android.fragment.shortedlinks.ShortedLinksFragment
import com.vkmint.android.fragment.theme.ThemeFragment
import com.vkmint.android.fragment.topics.TopicsFragment
import com.vkmint.android.fragment.userbanned.UserBannedFragment
import com.vkmint.android.fragment.videos.IVideosListView
import com.vkmint.android.fragment.videos.VideosFragment
import com.vkmint.android.fragment.videos.VideosTabsFragment
import com.vkmint.android.fragment.videos.videoalbumsbyvideo.VideoAlbumsByVideoFragment
import com.vkmint.android.fragment.videos.videopreview.VideoPreviewFragment
import com.vkmint.android.fragment.wall.AbsWallFragment
import com.vkmint.android.fragment.wall.userdetails.UserDetailsFragment.Companion.newInstance
import com.vkmint.android.fragment.wall.wallattachments.WallAttachmentsFragmentFactory
import com.vkmint.android.fragment.wall.wallattachments.wallsearchcommentsattachments.WallSearchCommentsAttachmentsFragment
import com.vkmint.android.fragment.wall.wallpost.WallPostFragment
import com.vkmint.common.getParcelableArrayListCompat
import com.vkmint.common.getParcelableArrayListExtraCompat
import com.vkmint.common.getParcelableCompat
import com.vkmint.common.getParcelableExtraCompat
import com.vkmint.android.link.LinkHelper
import com.vkmint.android.listener.ActivityFuturesListener
import com.vkmint.common.listener.BackPressCallback
import com.vkmint.common.listener.CanBackPressedCallback
import com.vkmint.android.listener.OnSectionResumeCallback
import com.vkmint.common.listener.UpdatableNavigation
import com.vkmint.android.media.music.MusicPlaybackController
import com.vkmint.android.media.music.MusicPlaybackController.ServiceToken
import com.vkmint.android.media.music.MusicPlaybackController.bindToServiceWithoutStart
import com.vkmint.android.media.music.MusicPlaybackController.isPlaying
import com.vkmint.android.media.music.MusicPlaybackController.stop
import com.vkmint.android.media.music.MusicPlaybackController.unbindFromService
import com.vkmint.android.media.music.MusicPlaybackService
import com.vkmint.android.media.music.MusicPlaybackService.Companion.startForPlayList
import com.vkmint.common.modalbottomsheetdialogfragment.ModalBottomSheetDialogFragment
import com.vkmint.common.modalbottomsheetdialogfragment.OptionRequest
import com.vkmint.android.model.Audio
import com.vkmint.android.model.Banned
import com.vkmint.android.model.Comment
import com.vkmint.android.model.Document
import com.vkmint.android.model.DrawerType
import com.vkmint.android.model.Manager
import com.vkmint.android.model.Message
import com.vkmint.android.model.NavigationPage
import com.vkmint.android.model.Peer
import com.vkmint.android.model.SectionCounters
import com.vkmint.android.model.User
import com.vkmint.android.model.UserDetails
import com.vkmint.android.model.drawer.AbsMenuItem
import com.vkmint.android.model.drawer.RecentChat
import com.vkmint.android.model.drawer.SectionMenuItem
import dev.ragnarok.fenrir.module.FenrirNative
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.orZero
import com.vkmint.android.place.Place
import com.vkmint.android.place.PlaceFactory
import com.vkmint.android.place.PlaceProvider
import com.vkmint.android.settings.ISettings
import com.vkmint.android.settings.Settings
import com.vkmint.android.settings.SwipesChatMode
import com.vkmint.android.settings.theme.ThemesController.currentStyle
import com.vkmint.android.settings.theme.ThemesController.nextRandom
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Accounts
import com.vkmint.android.util.Action
import com.vkmint.common.util.Logger
import com.vkmint.android.util.MainActivityTransforms
import com.vkmint.android.util.UnixTime
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.andThen
import com.vkmint.common.util.coroutines.CoroutinesUtils.dummy
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import com.vkmint.common.util.toast.CustomSnackbars
import com.vkmint.common.util.toast.CustomToast.Companion.createCustomToast
import com.vkmint.android.view.navigation.AbsNavigationView
import com.vkmint.android.view.navigation.AbsNavigationView.NavigationDrawerCallbacks
import com.vkmint.android.view.navigation.SideNavigationView
import com.vkmint.android.view.snowfall.SnowfallView
import com.vkmint.android.view.zoomhelper.ZoomHelper.Companion.getInstance
import kotlinx.coroutines.flow.filter
import kotlin.math.max

open class MainActivity : AppCompatActivity(), NavigationDrawerCallbacks, OnSectionResumeCallback,
    ActivityFuturesListener, PlaceProvider, ServiceConnection, UpdatableNavigation,
    NavigationBarView.OnItemSelectedListener {
    private val mCompositeJob = CompositeJob()
    private val postResumeActions: MutableList<Action<MainActivity>> = ArrayList(0)
    private val requestEnterPin = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) {
            finish()
        }
    }
    protected var mAccountId = 0L
    private val requestEnterPinZero = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) {
            finish()
        } else {
            Settings.get().ui().getDefaultPage(mAccountId).tryOpenWith(this)
        }
    }
    private val requestQRScan = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val scanner = result.data?.extras?.getString(Extra.URL)
            if (scanner.nonNullNoEmpty()) {
                try {
                    val PATTERN = Regex("qr\\.vk\\.(?:ru|com|me)/ca[?]q=(\\w+)")
                    val matcher = PATTERN.find(scanner)
                    matcher?.groupValues?.getOrNull(1)
                        ?.let {
                            PlaceFactory.getProcessAuthCodePlace(mAccountId, it)
                                .tryOpenWith(this)
                            return@registerForActivityResult
                        }
                } catch (_: NumberFormatException) {
                }

                MaterialAlertDialogBuilder(this)
                    .setIcon(com.vkmint.common.R.drawable.qr_code)
                    .setMessage(scanner)
                    .setTitle(getString(R.string.scan_qr))
                    .setPositiveButton(R.string.open) { _, _ ->
                        LinkHelper.openUrl(
                            this,
                            mAccountId,
                            scanner
                        )
                    }
                    .setNeutralButton(R.string.copy_text) { _, _ ->
                        val clipboard = getSystemService(
                            CLIPBOARD_SERVICE
                        ) as ClipboardManager?
                        val clip = ClipData.newPlainText("response", scanner)
                        clipboard?.setPrimaryClip(clip)
                        createCustomToast(this, null)?.showToast(R.string.copied_to_clipboard)
                    }
                    .setCancelable(true)
                    .create().show()
            }
        }
    }
    private val requestLogin = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        mAccountId = Settings.get()
            .accounts()
            .current
        if (mAccountId == ISettings.IAccountsSettings.INVALID_ID) {
            supportFinishAfterTransition()
        }
    }

    @get:LayoutRes
    protected open val mainContentView: Int
        get() = if (Settings.get().main().is_side_navigation) {
            R.layout.activity_main_side
        } else {
            R.layout.activity_main
        }

    @get:IdRes
    protected open val mainContainerViewId: Int
        get() = R.id.fragment

    @get:MainActivityTransforms
    protected open val mainActivityTransform: Int
        get() = MainActivityTransforms.MAIN

    protected var mLastBackPressedTime: Long = 0

    private val requestCreatePin = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val values = CreatePinFragment.extractValueFromIntent(result.data)
            Settings.get()
                .security()
                .setPin(values)
            Settings.get().security().isUsePinForSecurity = true
        }
    }

    private fun startCreatePinActivity() {
        val o = Intent(this, CreatePinActivity::class.java)
        requestCreatePin.launch(o)
    }

    /**
     * Атрибуты секции, которая на данный момент находится на главном контейнере экрана
     */
    private var mCurrentFrontSection: AbsMenuItem? = null
    private var mToolbar: Toolbar? = null
    private var mBottomNavigation: NavigationBarView? = null
    private val snackbarAnchorView: View?
        get() = if (mBottomNavigation is NavigationRailView) findViewById(R.id.miniplayer_rail_container) else mBottomNavigationContainer
    private var mBottomNavigationContainer: ViewGroup? = null
    private var mViewFragment: FragmentContainerView? = null
    private val requestLoginZero = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        mAccountId = Settings.get()
            .accounts()
            .current
        if (mAccountId == ISettings.IAccountsSettings.INVALID_ID) {
            supportFinishAfterTransition()
        } else {
            Settings.get().ui().getDefaultPage(mAccountId).tryOpenWith(this)
            checkFCMRegistration(true)

            if (!Settings.get().security().isUsePinForSecurity) {
                startCreatePinActivity()
            }
        }
    }
    private val mOnBackStackChangedListener = FragmentManager.OnBackStackChangedListener {
        resolveToolbarNavigationIcon()
        keyboardHide()
    }
    private var mAudioPlayServiceToken: ServiceToken? = null

    /**
     * First - DrawerItem, second - Clear back stack before adding
     */
    private var mTargetPage: Pair<AbsMenuItem, Boolean>? = null
    private var resumed = false
    private var isZoomPhoto = false

    private fun postResume(action: Action<MainActivity>) {
        if (resumed) {
            action.call(this)
        } else {
            postResumeActions.add(action)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Utils.updateActivityContext(newBase))
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        return navigationView?.checkCloseByClick(ev) == true || if (!isZoomPhoto) {
            super.dispatchTouchEvent(ev)
        } else getInstance()?.dispatchTouchEvent(ev, this) == true || super.dispatchTouchEvent(ev)
    }

    open fun createInsetListener() {
        if (!Settings.get().main().is_side_navigation) {
            mBottomNavigationContainer?.let {
                ViewCompat.setOnApplyWindowInsetsListener(it) { v, windowInsets ->
                    val insets =
                        windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                    val imeFixedBottom =
                        if (windowInsets.isVisible(WindowInsetsCompat.Type.ime())) max(
                            windowInsets.getInsets(
                                WindowInsetsCompat.Type.ime()
                            ).bottom, insets.bottom
                        ) else insets.bottom
                    val isRail = mBottomNavigation is NavigationRailView
                    v.setPadding(
                        insets.left, if (isRail) insets.top else 0,
                        if (isRail) 0 else insets.right,
                        imeFixedBottom
                    )
                    navigationView?.setPadding(insets.left, insets.top, insets.right, 0)
                    findViewById<ViewGroup>(R.id.miniplayer_rail_container)?.setPadding(
                        0, 0, insets.right, imeFixedBottom
                    )
                    mViewFragment?.setPadding(
                        if (isRail) 0 else insets.left,
                        0,
                        insets.right,
                        0
                    )
                    WindowInsetsCompat.CONSUMED
                }
            }
        } else {
            navigationView?.let {
                ViewCompat.setOnApplyWindowInsetsListener(it) { v, windowInsets ->
                    val insets =
                        windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                    val imeFixedBottom =
                        if (windowInsets.isVisible(WindowInsetsCompat.Type.ime())) max(
                            windowInsets.getInsets(
                                WindowInsetsCompat.Type.ime()
                            ).bottom, insets.bottom
                        ) else insets.bottom
                    findViewById<ViewGroup>(R.id.main_root)?.setPadding(
                        insets.left, 0,
                        insets.right,
                        imeFixedBottom
                    )
                    v.setPadding(
                        insets.left, insets.top,
                        insets.right,
                        imeFixedBottom
                    )
                    WindowInsetsCompat.CONSUMED
                }
            }
        }
    }

    private fun refreshBottomMenu() {
        mBottomNavigation?.menuStopUpdate()
        val menu = mBottomNavigation?.menu
        if (menu != null) {
            menu.clear()
            var s = 0
            for (i in Settings.get().bottomDrawerSettings().categoriesOrder) {
                if (s > 3) {
                    break
                }
                if (!i.active) {
                    continue
                }
                val item = AbsNavigationView.getItemBySwitchableCategory(i.id) ?: continue
                menu.add(0, item.section, 0, item.title).setIcon(item.icon)
                s++
            }
            menu.add(
                0,
                AbsNavigationView.SECTION_ITEM_OTHER.type,
                0,
                AbsNavigationView.SECTION_ITEM_OTHER.title
            ).setIcon(AbsNavigationView.SECTION_ITEM_OTHER.icon)
        }
        mBottomNavigation?.menuRestoreUpdate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        delegate.applyDayNight()
        if (savedInstanceState == null && mainActivityTransform == MainActivityTransforms.MAIN) {
            nextRandom()
        }
        setTheme(currentStyle())
        Utils.prepareDensity(this)
        Utils.registerColorsThorVG(this)

        super.onCreate(savedInstanceState)
        isZoomPhoto = Settings.get().main().isDo_zoom_photo
        mCompositeJob.add(
            Settings.get()
                .accounts()
                .observeChanges
                .sharedFlowToMain { onCurrentAccountChange(it) })
        mCompositeJob.add(
            proxySettings
                .observeActive.sharedFlowToMain { stop() })
        mCompositeJob.add(
            Stores.instance
                .dialogs()
                .observeUnreadDialogsCount()
                .filter { it.first == mAccountId }
                .sharedFlowToMain { updateMessagesBagde(it.second) })
        bindToAudioPlayService()
        setContentView(mainContentView)

        if (Settings.get().main().isSnow_mode) {
            findViewById<ViewGroup>(R.id.main_root)?.let {
                val snowView = SnowfallView(this)
                val layoutParams = RelativeLayout.LayoutParams(
                    RelativeLayout.LayoutParams.MATCH_PARENT,
                    RelativeLayout.LayoutParams.MATCH_PARENT
                )
                snowView.layoutParams = layoutParams
                it.addView(snowView)
            }
        }

        if (Settings.get().main().is_side_navigation) {
            mCompositeJob.add(
                SideNavigationView.observeScanQr.sharedFlowToMain {
                    if (FenrirNative.isNativeLoaded) {
                        val intent =
                            Intent(
                                this@MainActivity,
                                CameraScanActivity::class.java
                            )
                        requestQRScan.launch(intent)
                    }
                })
        } else {
            mCompositeJob.add(
                Settings.get().bottomDrawerSettings().observeChanges.sharedFlowToMain {
                    refreshBottomMenu()
                    val r = mCurrentFrontSection?.type
                    if (r != null) {
                        mBottomNavigation?.menu?.findItem(r)?.isChecked =
                            true
                    }
                    navigationView?.selectPage(mCurrentFrontSection)
                })
        }

        mAccountId = Settings.get()
            .accounts()
            .current

        val mDrawerLayout = findViewById<DrawerLayout>(R.id.my_drawer_layout)

        mViewFragment = findViewById(mainContainerViewId)
        val anim: ObjectAnimator
        if (mDrawerLayout != null && Settings.get().main().is_side_navigation) {
            navigationView?.setUp(mDrawerLayout)
            anim = ObjectAnimator.ofPropertyValuesHolder(
                mViewFragment, PropertyValuesHolder.ofFloat(
                    View.ALPHA, 1f, 1f, 0.6f
                ),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0f, 0f, 100f)
            )
            anim.interpolator = LinearInterpolator()
        } else {
            anim = ObjectAnimator.ofPropertyValuesHolder(
                mViewFragment, PropertyValuesHolder.ofFloat(
                    View.ALPHA, 1f, 1f, 0.6f
                ),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, 0f, -100f)
            )
            anim.interpolator = LinearInterpolator()
        }
        navigationView?.setStatesCallback(object : AbsNavigationView.NavigationStatesCallbacks {
            override fun onMove(slideOffset: Float) {
                anim.setCurrentFraction(slideOffset)
            }

            override fun onOpened() {
                if (com.vkmint.common.util.M3EMotionHelper.areAnimatorsEnabled()) {
                    anim.start()
                }
            }

            override fun onClosed() {
                anim.cancel()
            }

            override fun closeKeyboard() {
                keyboardHide()
            }

        })
        mBottomNavigation = findViewById(R.id.bottom_navigation_menu)
        mBottomNavigation?.setOnItemSelectedListener(this)
        mBottomNavigationContainer = findViewById(R.id.bottom_navigation_menu_container)

        refreshBottomMenu()
        createInsetListener()
        Utils.applyEdgeToEdgeActivity(this)

        supportFragmentManager.addOnBackStackChangedListener(mOnBackStackChangedListener)
        resolveToolbarNavigationIcon()
        updateMessagesBagde(
            Stores.instance
                .dialogs()
                .getUnreadDialogsCount(mAccountId)
        )
        if (savedInstanceState == null) {
            val intentWasHandled = handleIntent(intent, true)
            if (!isAuthValid) {
                if (intentWasHandled) {
                    startAccountsActivity()
                } else {
                    startAccountsActivityZero()
                }
            } else {
                if (mainActivityTransform == MainActivityTransforms.MAIN) {
                    checkFCMRegistration(false)
                    mCompositeJob.add(
                        MusicPlaybackController.tracksExist.findAllAudios(this)
                            .andThen(
                                InteractorFactory.sticker
                                    .placeToStickerCache(this)
                            )
                            .fromIOToMain(dummy()) { t ->
                                if (Settings.get().main().isDeveloper_mode) {
                                    createCustomToast(
                                        this@MainActivity,
                                        null
                                    )?.showToastThrowable(t)
                                }
                            })
                    Settings.get().main().last_audio_sync.let {
                        if (it > 0 && UnixTime.now() - it > 900) {
                            Settings.get().main().set_last_audio_sync(-1)
                            mCompositeJob.add(
                                Includes.stores.tempStore().deleteAudios()
                                    .hiddenIO()
                            )
                        }
                    }
                    Settings.get().main().appStoredVersionEqual
                    if (Settings.get().main().isDelete_cache_images) {
                        cleanTmpFileCache(this, false)
                    }
                }
                updateNotificationCount(mAccountId)
                val needPin = (Settings.get().security().isUsePinForEntrance
                        && !intent.getBooleanExtra(EXTRA_NO_REQUIRE_PIN, false) && !Settings.get()
                    .security().isDelayedAllow)
                if (needPin) {
                    if (!intentWasHandled) {
                        startEnterPinActivityZero()
                    } else {
                        startEnterPinActivity()
                    }
                } else {
                    if (!intentWasHandled) {
                        Settings.get().ui().getDefaultPage(mAccountId).tryOpenWith(this)
                    }
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (navigationView?.isSheetOpen == true) {
                    navigationView?.closeSheet()
                    return
                }
                val front = frontFragment
                if (front is BackPressCallback) {
                    if (!(front as BackPressCallback).onBackPressed()) {
                        return
                    }
                }
                if (supportFragmentManager.backStackEntryCount == 1 || supportFragmentManager.backStackEntryCount <= 0) {
                    if (mainActivityTransform != MainActivityTransforms.SWIPEBLE) {
                        if (isFragmentWithoutNavigation) {
                            openNavigationPage(AbsNavigationView.SECTION_ITEM_FEED, false)
                            return
                        }
                        if (isChatFragment) {
                            openNavigationPage(AbsNavigationView.SECTION_ITEM_DIALOGS, false)
                            return
                        }
                    }
                    if (mLastBackPressedTime < 0
                        || mLastBackPressedTime + DOUBLE_BACK_PRESSED_TIMEOUT > System.currentTimeMillis()
                    ) {
                        supportFinishAfterTransition()
                        return
                    }
                    mLastBackPressedTime = System.currentTimeMillis()
                    CustomSnackbars.createCustomSnackbars(mViewFragment, snackbarAnchorView)
                        ?.setDurationSnack(BaseTransientBottomBar.LENGTH_SHORT)
                        ?.defaultSnack(R.string.click_back_to_exit, false)?.show()
                } else {
                    supportFragmentManager.popBackStack()
                }
            }
        })
        //CurrentTheme.dumpDynamicColors(this)
    }

    private fun updateNotificationCount(account: Long) {
        if (account == ISettings.IAccountsSettings.INVALID_ID) {
            removeNotificationsBadge()
            return
        }
        mCompositeJob.add(
            CountersInteractor(networkInterfaces).getApiCounters(account)
                .fromIOToMain({ counters -> updateNotificationsBadge(counters) }) { removeNotificationsBadge() })
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        for (action in postResumeActions) {
            action.call(this)
        }
        postResumeActions.clear()

        if (Settings.get()
                .main().isBe_online && !Utils.isHiddenAccount(mAccountId) && Utils.needSetOnline()
        ) {
            mCompositeJob.add(
                InteractorFactory.account.setOnline(mAccountId).hiddenIO()
            )
        }
    }

    private fun startEnterPinActivity() {
        requestEnterPin.launch(EnterPinActivity.getIntent(this))
    }

    private fun startEnterPinActivityZero() {
        requestEnterPinZero.launch(EnterPinActivity.getIntent(this))
    }

    private fun checkFCMRegistration(onlyCheckAvailableFCM: Boolean) {
        if (!checkPlayServices(this)) {
            if (!Settings.get().main().isDisabledErrorFCM) {
                mViewFragment?.let {
                    CustomSnackbars.createCustomSnackbars(mViewFragment, snackbarAnchorView)
                        ?.setDurationSnack(BaseTransientBottomBar.LENGTH_LONG)
                        ?.themedSnack(R.string.this_device_does_not_support_fcm)
                        ?.setAction(R.string.button_access) {
                            Settings.get().main().setDisableErrorFCM(true)
                        }
                        ?.show()
                }
            }
            return
        }
        if (onlyCheckAvailableFCM) {
            return
        }
        mCompositeJob.add(
            FCMRegistrationUtils.register
                .hiddenIO()
        )
    }

    private fun bindToAudioPlayService() {
        if (mAudioPlayServiceToken == null) {
            mAudioPlayServiceToken = bindToServiceWithoutStart(this, this)
        }
    }

    private fun resolveToolbarNavigationIcon() {
        mToolbar ?: return
        val manager = supportFragmentManager
        if (manager.backStackEntryCount > 1 || frontFragment is CanBackPressedCallback && (frontFragment as CanBackPressedCallback?)?.canBackPressed() == true) {
            mToolbar?.setNavigationIcon(com.vkmint.common.R.drawable.arrow_left)
            mToolbar?.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        } else {
            if (!isFragmentWithoutNavigation) {
                mToolbar?.setNavigationIcon(
                    if (Settings.get()
                            .main().isRunes_show
                    ) R.drawable.client_round else R.drawable.client_round_vk
                )
                mToolbar?.setNavigationOnClickListener {
                    if (Settings.get().main().is_side_navigation) {
                        val drawerLayout = findViewById<DrawerLayout>(R.id.my_drawer_layout)
                        drawerLayout?.openDrawer(GravityCompat.START)
                        return@setNavigationOnClickListener
                    }
                    val menus = ModalBottomSheetDialogFragment.Builder()
                    menus.add(
                        OptionRequest(
                            0,
                            getString(R.string.set_offline),
                            R.drawable.offline,
                            true
                        )
                    )
                    menus.add(
                        OptionRequest(
                            1,
                            getString(R.string.open_clipboard_url),
                            com.vkmint.common.R.drawable.web,
                            false
                        )
                    )
                    menus.add(
                        OptionRequest(
                            2,
                            getString(R.string.settings),
                            com.vkmint.common.R.drawable.preferences,
                            true
                        )
                    )
                    if (FenrirNative.isNativeLoaded) {
                        menus.add(
                            OptionRequest(
                                3,
                                getString(R.string.scan_qr),
                                com.vkmint.common.R.drawable.qr_code,
                                false
                            )
                        )
                    }
                    menus.show(
                        supportFragmentManager,
                        "main_activity_options"
                    ) { _, option ->
                        when (option.id) {
                            0 -> {
                                mCompositeJob.add(
                                    InteractorFactory.account
                                        .setOffline(mAccountId)
                                        .fromIOToMain({ onSetOffline(it) }) {
                                            onSetOffline(
                                                false
                                            )
                                        })
                            }

                            1 -> {
                                val clipBoard =
                                    getSystemService(CLIPBOARD_SERVICE) as ClipboardManager?
                                if (clipBoard?.primaryClip != null && clipBoard.primaryClip?.itemCount.orZero() > 0 && (clipBoard.primaryClip
                                        ?: return@show).getItemAt(0).text != null
                                ) {
                                    val temp =
                                        clipBoard.primaryClip?.getItemAt(0)?.text?.toString()
                                            ?.trim()
                                    LinkHelper.openUrl(
                                        this@MainActivity,
                                        mAccountId,
                                        temp
                                    )
                                }
                            }

                            2 -> {
                                PlaceFactory.getPreferencesPlace(mAccountId)
                                    .tryOpenWith(this@MainActivity)
                            }

                            3 if FenrirNative.isNativeLoaded -> {
                                val intent =
                                    Intent(
                                        this@MainActivity,
                                        CameraScanActivity::class.java
                                    )
                                requestQRScan.launch(intent)
                            }
                        }
                    }
                }
            } else {
                mToolbar?.setNavigationIcon(com.vkmint.common.R.drawable.arrow_left)
                if (mainActivityTransform != MainActivityTransforms.SWIPEBLE) {
                    mToolbar?.setNavigationOnClickListener {
                        openNavigationPage(
                            AbsNavigationView.SECTION_ITEM_FEED,
                            false
                        )
                    }
                } else {
                    mToolbar?.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
                }
            }
        }
    }

    private fun onSetOffline(success: Boolean) {
        if (success) createCustomToast(
            this,
            null
        )?.showToast(R.string.succ_offline) else createCustomToast(
            this, null
        )?.showToastError(R.string.err_offline)
    }

    private fun onCurrentAccountChange(newAccountId: Long) {
        mAccountId = newAccountId
        navigationView?.onAccountChange(newAccountId)
        Accounts.showAccountSwitchedToast(this)
        updateNotificationCount(newAccountId)
        if (!Settings.get().main().isDeveloper_mode) {
            stop()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Logger.d(TAG, "onNewIntent, intent: $intent")
        handleIntent(intent, false)
    }

    private fun handleIntent(intent: Intent?, isMain: Boolean): Boolean {
        if (intent == null) {
            return false
        }
        Logger.d(TAG, "handleIntent, extras: ${intent.extras}, action: ${intent.action}")
        when {
            ACTION_OPEN_WALL == intent.action -> {
                val owner_id = intent.extras!!.getLong(Extra.OWNER_ID)
                PlaceFactory.getOwnerWallPlace(mAccountId, owner_id, null).tryOpenWith(this)
                return true
            }

            ACTION_SWITCH_ACCOUNT == intent.action -> {
                val newAccountId = intent.extras!!.getLong(Extra.ACCOUNT_ID)
                if (Settings.get().accounts().current != newAccountId) {
                    if (!Settings.get().accounts().registered.contains(newAccountId)) {
                        createCustomToast(
                            this,
                            null
                        )?.showToastError(R.string.account_not_registered)
                    } else {
                        Settings.get()
                            .accounts().current = newAccountId
                        mAccountId = newAccountId
                    }
                }
                intent.action = ACTION_MAIN
            }

            ACTION_SHORTCUT_WALL == intent.action -> {
                var newAccountId = intent.extras!!.getLong(Extra.ACCOUNT_ID)
                val prefsAid = Settings.get()
                    .accounts()
                    .current
                val ownerId = intent.extras!!.getLong(Extra.OWNER_ID)
                if (prefsAid != newAccountId) {
                    if (!Settings.get().accounts().registered.contains(newAccountId)) {
                        newAccountId = prefsAid
                        createCustomToast(
                            this,
                            null
                        )?.showToastError(R.string.account_not_registered)
                    } else {
                        Settings.get()
                            .accounts().current = newAccountId
                        mAccountId = newAccountId
                    }
                }
                clearBackStack()
                openPlace(PlaceFactory.getOwnerWallPlace(newAccountId, ownerId, null))
                return true
            }

            ACTION_CHAT_FROM_SHORTCUT == intent.action -> {
                var aid = intent.extras!!.getLong(Extra.ACCOUNT_ID)
                val prefsAid = Settings.get()
                    .accounts()
                    .current
                if (prefsAid != aid) {
                    if (!Settings.get().accounts().registered.contains(aid)) {
                        aid = prefsAid
                        createCustomToast(
                            this,
                            null
                        )?.showToastError(R.string.account_not_registered)
                    } else {
                        Settings.get()
                            .accounts().current = aid
                    }
                }
                val peerId = intent.extras!!.getLong(Extra.PEER_ID)
                val title = intent.getStringExtra(Extra.TITLE)
                val imgUrl = intent.getStringExtra(Extra.IMAGE)
                val peer = Peer(peerId).setTitle(title).setAvaUrl(imgUrl)
                PlaceFactory.getChatPlace(aid, aid, peer).tryOpenWith(this)
                return Settings.get()
                    .ui().swipes_chat_mode != SwipesChatMode.SLIDR || Settings.get()
                    .ui().swipes_chat_mode == SwipesChatMode.DISABLED
            }

            Intent.ACTION_SEND_MULTIPLE == intent.action -> {
                val mime = intent.type
                if (mainActivityTransform == MainActivityTransforms.MAIN && intent.extras != null && mime.nonNullNoEmpty() && isMimeAudio(
                        mime
                    ) && intent.extras?.containsKey(Intent.EXTRA_STREAM) == true
                ) {
                    val uris = intent.getParcelableArrayListExtraCompat<Uri>(Intent.EXTRA_STREAM)
                    if (uris.nonNullNoEmpty()) {
                        val playlist = ArrayList<Audio>(
                            uris.size
                        )
                        for (i in uris) {
                            val track = UploadUtils.findFileName(this, i) ?: return false
                            var trackName = track.replace(".mp3", "")
                            var artist = ""
                            val arr = trackName.split(" - ").toTypedArray()
                            if (arr.size > 1) {
                                artist = arr[0]
                                trackName = trackName.replace("$artist - ", "")
                            }
                            val tmp = Audio().setIsLocal().setThumb_image_big(
                                "share_$i"
                            ).setThumb_image_little("share_$i").setUrl(i.toString())
                                .setOwnerId(mAccountId).setArtist(artist).setTitle(trackName)
                                .setId(i.toString().hashCode())
                            playlist.add(tmp)
                        }
                        intent.removeExtra(Intent.EXTRA_STREAM)
                        startForPlayList(this, playlist, 0)
                        PlaceFactory.getPlayerPlace(mAccountId).tryOpenWith(this)
                    }
                }
            }

            ACTION_SEND_ATTACHMENTS == intent.action -> {
                mCurrentFrontSection = AbsNavigationView.SECTION_ITEM_DIALOGS
                openNavigationPage(AbsNavigationView.SECTION_ITEM_DIALOGS, false)
                return true
            }

            ACTION_OPEN_PLACE == intent.action -> {
                val place: Place = intent.getParcelableExtraCompat(Extra.PLACE) ?: return false
                openPlace(place)
                return place.type != Place.CHAT || Settings.get()
                    .ui().swipes_chat_mode != SwipesChatMode.SLIDR || Settings.get()
                    .ui().swipes_chat_mode == SwipesChatMode.DISABLED
            }

            ACTION_OPEN_AUDIO_PLAYER == intent.action -> {
                openPlace(PlaceFactory.getPlayerPlace(mAccountId))
                return false
            }

            Intent.ACTION_VIEW == intent.action -> {
                val data = intent.data
                val mime = intent.type ?: ""
                if (mainActivityTransform == MainActivityTransforms.MAIN && mime.nonNullNoEmpty() && isMimeAudio(
                        mime
                    )
                ) {
                    val track = UploadUtils.findFileName(this, data) ?: return false
                    var trackName = track.replace(".mp3", "")
                    var artist = ""
                    val arr = trackName.split(" - ").toTypedArray()
                    if (arr.size > 1) {
                        artist = arr[0]
                        trackName = trackName.replace("$artist - ", "")
                    }
                    val tmp =
                        Audio().setIsLocal().setThumb_image_big("share_$data")
                            .setThumb_image_little(
                                "share_$data"
                            ).setUrl(data.toString()).setOwnerId(mAccountId).setArtist(artist)
                            .setTitle(trackName).setId(data.toString().hashCode())
                    startForPlayList(this, ArrayList(listOf(tmp)), 0)
                    PlaceFactory.getPlayerPlace(mAccountId).tryOpenWith(this)
                    return false
                }
                LinkHelper.openUrl(
                    this,
                    mAccountId,
                    data?.toString(),
                    isMain = isMain,
                    actionOpen = true
                )
                return true
            }

            intent.extras != null && checkInputExist(this) -> {
                mCurrentFrontSection = AbsNavigationView.SECTION_ITEM_DIALOGS
                openNavigationPage(AbsNavigationView.SECTION_ITEM_DIALOGS, false)
                return true
            }
        }
        return false
    }

    override fun setSupportActionBar(toolbar: Toolbar?) {
        mToolbar?.setNavigationOnClickListener(null)
        mToolbar?.setOnMenuItemClickListener(null)
        super.setSupportActionBar(toolbar)
        mToolbar = toolbar
        resolveToolbarNavigationIcon()
    }

    private fun openChat(accountId: Long, messagesOwnerId: Long, peer: Peer, closeMain: Boolean) {
        if (Settings.get().main().isEnable_show_recent_dialogs) {
            val recentChat = RecentChat(accountId, peer.id, peer.getTitle(), peer.avaUrl)
            navigationView?.appendRecentChat(recentChat)
            navigationView?.refreshNavigationItems()
            navigationView?.selectPage(recentChat)
        }
        if (Settings.get().ui().swipes_chat_mode == SwipesChatMode.DISABLED) {
            val chatFragment = newInstance(accountId, messagesOwnerId, peer)
            attachToFront(chatFragment)
        } else {
            if (Settings.get()
                    .ui().swipes_chat_mode == SwipesChatMode.SLIDR && mainActivityTransform == MainActivityTransforms.MAIN
            ) {
                val intent = Intent(this, ChatActivity::class.java)
                intent.action = ChatActivity.ACTION_OPEN_PLACE
                intent.putExtra(
                    Extra.PLACE,
                    PlaceFactory.getChatPlace(accountId, messagesOwnerId, peer)
                )
                startActivity(intent)
                if (closeMain) {
                    Utils.finishActivityImmediate(this)
                }
            } else if (Settings.get()
                    .ui().swipes_chat_mode == SwipesChatMode.SLIDR && mainActivityTransform != MainActivityTransforms.MAIN
            ) {
                val chatFragment = newInstance(accountId, messagesOwnerId, peer)
                attachToFront(chatFragment)
            } else {
                throw UnsupportedOperationException()
            }
        }
    }

    private fun openRecentChat(chat: RecentChat) {
        val accountId = mAccountId
        val messagesOwnerId = mAccountId
        openChat(
            accountId,
            messagesOwnerId,
            Peer(chat.peerId).setAvaUrl(chat.iconUrl).setTitle(chat.title),
            false
        )
    }

    internal fun openTargetPage() {
        if (mTargetPage == null) {
            return
        }
        val item = mTargetPage?.first ?: return
        val clearBackStack = mTargetPage?.second == true
        if (item == mCurrentFrontSection) {
            return
        }
        if (item.type == AbsMenuItem.TYPE_ICON) {
            openNavigationPage(item, clearBackStack, true)
        }
        if (item.type == AbsMenuItem.TYPE_RECENT_CHAT) {
            openRecentChat(item as RecentChat)
        }
        mTargetPage = null
    }

    internal val navigationView: AbsNavigationView?
        get() {
            return findViewById(R.id.additional_navigation_menu)
        }

    internal fun openNavigationPage(item: AbsMenuItem, menu: Boolean) {
        openNavigationPage(item, true, menu)
    }

    private fun startAccountsActivity() {
        val intent = Intent(this, AccountsActivity::class.java)
        requestLogin.launch(intent)
    }

    private fun startAccountsActivityZero() {
        val intent = Intent(this, AccountsActivity::class.java)
        requestLoginZero.launch(intent)
    }

    private fun clearBackStack() {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        Logger.d(TAG, "Back stack was cleared")
    }

    private fun openNavigationPage(item: AbsMenuItem, clearBackStack: Boolean, menu: Boolean) {
        var doClearBackStack = clearBackStack
        if (item.type == AbsMenuItem.TYPE_RECENT_CHAT) {
            openRecentChat(item as RecentChat)
            return
        }
        val sectionDrawerItem = item as SectionMenuItem
        when (sectionDrawerItem.section) {
            NavigationPage.ACCOUNTS -> {
                startAccountsActivity()
                return
            }

            NavigationPage.STORIES -> {
                PlaceFactory.getHistoryVideoPreviewPlace(
                    mAccountId,
                    ArrayList(),
                    0
                ).tryOpenWith(this)
                return
            }

            NavigationPage.CLIPS -> {
                PlaceFactory.getShortVideoPlace(mAccountId, null)
                    .tryOpenWith(this@MainActivity)
                return
            }

            else -> {
                mCurrentFrontSection = item
                navigationView?.selectPage(item)
                if (Settings.get().main().isDo_not_clear_back_stack && menu && isPlaying) {
                    doClearBackStack = !doClearBackStack
                }
                if (doClearBackStack) {
                    clearBackStack()
                }
                val aid = mAccountId
                when (sectionDrawerItem.section) {
                    NavigationPage.DIALOGS -> openPlace(
                        PlaceFactory.getDialogsPlace(
                            aid,
                            aid,
                            null
                        )
                    )

                    NavigationPage.FRIENDS -> openPlace(
                        PlaceFactory.getFriendsFollowersPlace(
                            aid,
                            aid,
                            FriendsTabsFragment.TAB_ALL_FRIENDS,
                            null
                        )
                    )

                    NavigationPage.BIRTHDAYS -> openPlace(
                        PlaceFactory.getFriendsBirthdaysPlace(
                            aid,
                            aid
                        )
                    )

                    NavigationPage.GROUPS -> openPlace(
                        PlaceFactory.getCommunitiesPlace(
                            aid,
                            aid
                        )
                    )

                    NavigationPage.PREFERENCES -> openPlace(
                        PlaceFactory.getPreferencesPlace(
                            aid
                        )
                    )

                    NavigationPage.MUSIC -> openPlace(PlaceFactory.getAudiosPlace(aid, aid))
                    NavigationPage.DOCUMENTS -> openPlace(
                        PlaceFactory.getDocumentsPlace(
                            aid,
                            aid,
                            DocsListPresenter.ACTION_SHOW
                        )
                    )

                    NavigationPage.FEED -> openPlace(PlaceFactory.getFeedPlace(aid))
                    NavigationPage.FEEDBACK -> openPlace(
                        PlaceFactory.getNotificationsPlace(
                            aid
                        )
                    )

                    NavigationPage.PHOTOS -> openPlace(
                        PlaceFactory.getVKPhotoAlbumsPlace(
                            aid,
                            aid,
                            IVKPhotosView.ACTION_SHOW_PHOTOS,
                            null
                        )
                    )

                    NavigationPage.VIDEOS -> openPlace(
                        PlaceFactory.getVideosPlace(
                            aid,
                            aid,
                            IVideosListView.ACTION_SHOW,
                            false
                        )
                    )

                    NavigationPage.BOOKMARKS -> openPlace(
                        PlaceFactory.getBookmarksPlace(
                            aid,
                            FaveTabsFragment.TAB_PAGES
                        )
                    )

                    NavigationPage.SEARCH -> openPlace(
                        PlaceFactory.getSearchPlace(
                            aid,
                            SearchTabsFragment.TAB_PEOPLE
                        )
                    )

                    else -> throw IllegalArgumentException("Unknown place!!! $item")
                }
            }
        }
    }

    override fun onSheetItemSelected(item: AbsMenuItem, longClick: Boolean) {
        if (mCurrentFrontSection != null && mCurrentFrontSection == item) {
            return
        }
        mTargetPage = Pair(item, !longClick)
        //после закрытия бокового меню откроется данная страница
    }

    override fun onSheetClosed() {
        postResume(object : Action<MainActivity> {
            override fun call(target: MainActivity) {
                target.openTargetPage()
            }
        })
    }

    override fun onDestroy() {
        getInstance()?.dismissForActivity(this)
        mCompositeJob.cancel()
        supportFragmentManager.removeOnBackStackChangedListener(mOnBackStackChangedListener)

        unbindFromAudioPlayService()
        super.onDestroy()
    }

    private fun unbindFromAudioPlayService() {
        if (mAudioPlayServiceToken != null) {
            if (isChangingConfigurations) {
                MusicPlaybackController.doNotDestroyWhenActivityRecreated()
            }
            unbindFromService(mAudioPlayServiceToken)
            mAudioPlayServiceToken = null
        }
    }

    private val isAuthValid: Boolean
        get() = mAccountId != ISettings.IAccountsSettings.INVALID_ID

    /*
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev){
        SwipeTouchListener.getGestureDetector().onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }
     */
    fun keyboardHide() {
        try {
            val inputManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager?
            inputManager?.hideSoftInputFromWindow(
                window.decorView.rootView.windowToken,
                0
            )
        } catch (_: Exception) {
        }
    }

    internal val frontFragment: Fragment?
        get() = supportFragmentManager.findFragmentById(mainContainerViewId)

    internal val isChatFragment: Boolean
        get() = frontFragment is ChatFragment
    internal val isFragmentWithoutNavigation: Boolean
        get() = frontFragment is CommentsFragment ||
                frontFragment is PostCreateFragment

    override fun onNavigateUp(): Boolean {
        supportFragmentManager.popBackStack()
        return true
    }

    /* Убрать выделение в боковом меню */
    private fun resetNavigationSelection() {
        mCurrentFrontSection = null
        navigationView?.selectPage(null)
    }

    override fun onSectionResume(sectionDrawerItem: SectionMenuItem) {
        navigationView?.selectPage(sectionDrawerItem)
        mBottomNavigation?.menu?.findItem(sectionDrawerItem.section)?.isChecked = true
        mCurrentFrontSection = sectionDrawerItem
    }

    override fun onChatResume(accountId: Long, peerId: Long, title: String?, imgUrl: String?) {
        if (Settings.get().main().isEnable_show_recent_dialogs) {
            val recentChat = RecentChat(accountId, peerId, title, imgUrl)
            navigationView?.appendRecentChat(recentChat)
            navigationView?.refreshNavigationItems()
            navigationView?.selectPage(recentChat)
            mCurrentFrontSection = recentChat
        }
    }

    override fun onClearSelection() {
        resetNavigationSelection()
        mCurrentFrontSection = null
    }

    override fun readAllNotifications() {
        if (Utils.isHiddenAccount(mAccountId)) {
            return
        }
        mCompositeJob.add(
            InteractorFactory.feedback
                .markAsViewed(mAccountId)
                .fromIOToMain {
                    mBottomNavigation?.removeBadge(NavigationPage.FEEDBACK)
                    navigationView?.onUnreadNotificationsCountChange(0)
                }
        )
    }

    private fun attachToFront(fragment: Fragment, animate: Boolean = true) {
        val fragmentTransaction = supportFragmentManager.beginTransaction()
        if (animate) fragmentTransaction.setCustomAnimations(
            R.anim.fragment_enter,
            R.anim.fragment_exit
        )
        fragmentTransaction
            .replace(mainContainerViewId, fragment)
            .addToBackStack(null)
            .commitAllowingStateLoss()
    }

    override fun hideMenu(hide: Boolean) {
        if (hide) {
            navigationView?.closeSheet()
            navigationView?.blockSheet()
            mBottomNavigationContainer?.visibility = View.GONE
            findViewById<ViewGroup>(R.id.miniplayer_rail_container)?.visibility = View.GONE
            if (Settings.get().main().is_side_navigation) {
                findViewById<MaterialCardView>(R.id.miniplayer_side_root)?.visibility = View.GONE
            }
        } else {
            mBottomNavigationContainer?.visibility = View.VISIBLE
            findViewById<ViewGroup>(R.id.miniplayer_rail_container)?.visibility = View.VISIBLE
            if (Settings.get().main().is_side_navigation) {
                findViewById<MaterialCardView>(R.id.miniplayer_side_root)?.visibility = View.VISIBLE
            }
            navigationView?.unblockSheet()
        }
    }

    override fun openMenu(open: Boolean) {
//        if (open) {
//            getNavigationFragment().openSheet();
//        } else {
//            getNavigationFragment().closeSheet();
//        }
    }

    override fun openPlace(place: Place) {
        val args = place.safeArguments()
        if (Settings.get()
                .main().isBe_online && !Utils.isHiddenAccount(mAccountId) && Utils.needSetOnline()
        ) {
            mCompositeJob.add(
                InteractorFactory.account.setOnline(mAccountId).hiddenIO()
            )
        }
        when (place.type) {
            Place.VIDEO_PREVIEW -> attachToFront(VideoPreviewFragment.newInstance(args))
            Place.STORY_PLAYER -> place.launchActivityForResult(
                this,
                StoryPagerActivity.newInstance(this, args)
            )

            Place.SHORT_VIDEOS -> place.launchActivityForResult(
                this,
                ShortVideoPagerActivity.newInstance(this, args)
            )

            Place.FRIENDS_AND_FOLLOWERS -> attachToFront(FriendsTabsFragment.newInstance(args))
            Place.EXTERNAL_LINK -> attachToFront(BrowserFragment.newInstance(args))
            Place.DOC_PREVIEW -> {
                val document: Document? = args.getParcelableCompat(Extra.DOC)
                if (document != null && document.hasValidGifVideoLink()) {
                    val aid = args.getLong(Extra.ACCOUNT_ID)
                    val documents = ArrayList(listOf(document))
                    val extra = GifPagerActivity.buildArgs(aid, documents, 0)
                    place.launchActivityForResult(this, GifPagerActivity.newInstance(this, extra))
                } else {
                    attachToFront(DocPreviewFragment.newInstance(args))
                }
            }

            Place.WALL_POST -> attachToFront(WallPostFragment.newInstance(args))
            Place.COMMENTS -> attachToFront(CommentsFragment.newInstance(place))
            Place.WALL -> attachToFront(AbsWallFragment.newInstance(args))
            Place.CONVERSATION_ATTACHMENTS -> attachToFront(
                ConversationFragmentFactory.newInstance(
                    args
                )
            )

            Place.PLAYER -> {
                val player = supportFragmentManager.findFragmentByTag("audio_player")
                if (player is AudioPlayerFragment) player.dismiss()
                AudioPlayerFragment.newInstance(args).show(supportFragmentManager, "audio_player")
            }

            Place.CHAT -> {
                val peer: Peer = args.getParcelableCompat(Extra.PEER) ?: return
                openChat(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID),
                    peer,
                    place.isNeedFinishMain
                )
            }

            Place.SEARCH -> attachToFront(SearchTabsFragment.newInstance(args))
            Place.AUDIOS_SEARCH_TABS -> attachToFront(AudioSearchTabsFragment.newInstance(args))
            Place.GROUP_CHATS -> attachToFront(GroupChatsFragment.newInstance(args))
            Place.BUILD_NEW_POST -> {
                val postCreateFragment = PostCreateFragment.newInstance(args)
                attachToFront(postCreateFragment)
            }

            Place.EDIT_MESSAGE -> {
                val message: Message = args.getParcelableCompat(Extra.MESSAGE) ?: return
                val accountId = args.getLong(Extra.ACCOUNT_ID)
                attachToFront(MessageEditFragment.newInstance(accountId, message))
            }

            Place.EDIT_COMMENT -> {
                val comment: Comment? = args.getParcelableCompat(Extra.COMMENT)
                val accountId = args.getLong(Extra.ACCOUNT_ID)
                val commentId = args.getInt(Extra.COMMENT_ID)
                attachToFront(CommentEditFragment.newInstance(accountId, comment, commentId))
            }

            Place.EDIT_POST -> {
                val postEditFragment = PostEditFragment.newInstance(args)
                attachToFront(postEditFragment)
            }

            Place.REPOST -> {
                val repostFragment = RepostFragment.newInstance(args)
                attachToFront(repostFragment)
            }

            Place.DIALOGS -> attachToFront(
                DialogsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID),
                    args.getString(Extra.SUBTITLE)
                )
            )

            Place.FORWARD_MESSAGES -> attachToFront(FwdsFragment.newInstance(args))
            Place.TOPICS -> attachToFront(TopicsFragment.newInstance(args))
            Place.CHAT_MEMBERS -> attachToFront(ChatMembersFragment.newInstance(args))
            Place.FEED_BAN -> attachToFront(FeedBannedFragment.newInstance(args))
            Place.REMOTE_FILE_MANAGER -> attachToFront(
                FileManagerRemoteFragment.newInstance(
                    args.getLong(
                        Extra.ACCOUNT_ID
                    )
                )
            )

            Place.COMMUNITIES -> {
                val communitiesFragment = CommunitiesFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.USER_ID)
                )
                attachToFront(communitiesFragment)
            }

            Place.AUDIOS -> attachToFront(
                if (Settings.get().main().isAudio_catalog_v2) CatalogV2ListFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID)
                ) else AudiosTabsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID)
                )
            )

            Place.AUDIOS_LOCAL -> attachToFront(AudiosLocalFragment.newInstance(args))
            Place.AUDIO_PLAYLISTS -> attachToFront(AudioPlaylistsFragment.newInstance(args))

            Place.MENTIONS -> attachToFront(
                NewsfeedMentionsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID), args.getLong(
                        Extra.OWNER_ID
                    )
                )
            )

            Place.CATALOG_V2_AUDIO_SECTION -> attachToFront(
                CatalogV2SectionFragment.newInstance(
                    args
                )
            )

            Place.CATALOG_V2_AUDIO_CATALOG -> attachToFront(CatalogV2ListFragment.newInstance(args))
            Place.AUDIOS_IN_ALBUM -> attachToFront(AudiosFragment.newInstance(args))
            Place.SEARCH_BY_AUDIO -> attachToFront(
                AudiosRecommendationFragment.newInstance(
                    args.getLong(
                        Extra.ACCOUNT_ID
                    ), args.getLong(Extra.OWNER_ID), false, args.getInt(Extra.ID)
                )
            )

            Place.LOCAL_SERVER_PHOTO -> attachToFront(
                PhotosLocalServerFragment.newInstance(
                    args.getLong(
                        Extra.ACCOUNT_ID
                    )
                )
            )

            Place.VIDEO_ALBUM -> attachToFront(VideosFragment.newInstance(args))
            Place.VIDEOS -> attachToFront(VideosTabsFragment.newInstance(args))
            Place.VK_PHOTO_ALBUMS -> attachToFront(
                VKPhotoAlbumsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID),
                    args.getString(Extra.ACTION),
                    args.getParcelableCompat(Extra.OWNER), false
                )
            )

            Place.VK_PHOTO_ALBUM -> attachToFront(VKPhotosFragment.newInstance(args))
            Place.VK_PHOTO_ALBUM_GALLERY, Place.FAVE_PHOTOS_GALLERY, Place.SIMPLE_PHOTO_GALLERY, Place.SIMPLE_PHOTO_GALLERY_NATIVE, Place.VK_PHOTO_TMP_SOURCE, Place.VK_PHOTO_ALBUM_GALLERY_SAVED, Place.VK_PHOTO_ALBUM_GALLERY_NATIVE -> newInstance(
                this,
                place.type,
                args
            )?.let {
                place.launchActivityForResult(
                    this,
                    it
                )
            }

            Place.SINGLE_PHOTO -> place.launchActivityForResult(
                this,
                SinglePhotoActivity.newInstance(this, args)
            )

            Place.GIF_PAGER -> place.launchActivityForResult(
                this,
                GifPagerActivity.newInstance(this, args)
            )

            Place.POLL -> attachToFront(PollFragment.newInstance(args))
            Place.BOOKMARKS -> attachToFront(FaveTabsFragment.newInstance(args))
            Place.DOCS -> attachToFront(DocsFragment.newInstance(args))
            Place.FEED -> attachToFront(FeedFragment.newInstance(args))
            Place.NOTIFICATIONS -> {
                if (Utils.isOfficialVKAccount(mAccountId)) {
                    attachToFront(
                        FeedbackVKOfficialFragment.newInstance(
                            mAccountId
                        )
                    )
                } else {
                    attachToFront(FeedbackFragment.newInstance(args))
                }
            }

            Place.PREFERENCES -> attachToFront(PreferencesFragment.newInstance(args))
            Place.RESOLVE_DOMAIN -> {
                val domainDialog = ResolveDomainDialog.newInstance(args)
                domainDialog.show(supportFragmentManager, "resolve-domain")
            }

            Place.VK_INTERNAL_PLAYER -> {
                val videoActivity = VideoPlayerActivity.newInstance(this, args)
                place.launchActivityForResult(
                    this,
                    videoActivity
                )
            }

            Place.LIKES_AND_COPIES -> attachToFront(LikesFragment.newInstance(args))
            Place.STORIES_VIEWS -> attachToFront(StoriesViewFragment.newInstance(args))
            Place.CREATE_PHOTO_ALBUM, Place.EDIT_PHOTO_ALBUM -> {
                val createPhotoAlbumFragment = CreatePhotoAlbumFragment.newInstance(args)
                attachToFront(createPhotoAlbumFragment)
            }

            Place.MESSAGE_LOOKUP -> attachToFront(MessagesLookFragment.newInstance(args))
            Place.SEARCH_COMMENTS -> attachToFront(
                WallSearchCommentsAttachmentsFragment.newInstance(
                    args
                )
            )

            Place.COMMUNITY_MEMBERS -> attachToFront(
                CommunityMembersFragment.newInstance(args)
            )

            Place.UNREAD_MESSAGES -> attachToFront(NotReadMessagesFragment.newInstance(args))
            Place.SECURITY -> attachToFront(SecurityPreferencesFragment())
            Place.CREATE_POLL -> {
                attachToFront(CreatePollFragment.newInstance(args))
            }

            Place.COMMENT_CREATE -> openCommentCreatePlace(place)
            Place.LOGS -> attachToFront(LogsFragment.newInstance())
            Place.SINGLE_SEARCH -> {
                val singleTabSearchFragment = SearchFragmentFactory.create(args)
                attachToFront(singleTabSearchFragment)
            }

            Place.COMMUNITY_CONTROL -> {
                val communityControlFragment = CommunityControlFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getParcelableCompat(Extra.OWNER),
                    args.getParcelableCompat(Extra.SETTINGS)
                )
                attachToFront(communityControlFragment)
            }

            Place.COMMUNITY_INFO -> {
                val communityInfoFragment = CommunityInfoContactsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getParcelableCompat(Extra.OWNER)
                )
                attachToFront(communityInfoFragment)
            }

            Place.COMMUNITY_INFO_LINKS -> {
                val communityLinksFragment = CommunityInfoLinksFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getParcelableCompat(Extra.OWNER)
                )
                attachToFront(communityLinksFragment)
            }

            Place.SETTINGS_THEME -> {
                val themes = ThemeFragment()
                attachToFront(themes)
                if (navigationView?.isSheetOpen == true) {
                    navigationView?.closeSheet()
                    return
                }
            }

            Place.COMMUNITY_BAN_EDIT -> {
                val communityBanEditFragment = CommunityBanEditFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.GROUP_ID),
                    args.getParcelableCompat<Banned>(Extra.BANNED)
                )
                attachToFront(communityBanEditFragment)
            }

            Place.COMMUNITY_ADD_BAN -> attachToFront(
                CommunityBanEditFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.GROUP_ID),
                    args.getParcelableArrayListCompat(Extra.USERS)
                )
            )

            Place.COMMUNITY_MANAGER_ADD -> attachToFront(
                CommunityManagerEditFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.GROUP_ID),
                    args.getParcelableArrayListCompat(Extra.USERS)
                )
            )

            Place.COMMUNITY_MANAGER_EDIT -> attachToFront(
                CommunityManagerEditFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.GROUP_ID),
                    args.getParcelableCompat<Manager>(Extra.MANAGER)
                )
            )

            Place.REQUEST_EXECUTOR -> attachToFront(
                RequestExecuteFragment.newInstance(
                    args.getLong(
                        Extra.ACCOUNT_ID
                    )
                )
            )

            Place.USER_BLACKLIST -> attachToFront(UserBannedFragment.newInstance(args.getLong(Extra.ACCOUNT_ID)))
            Place.FRIENDS_BIRTHDAYS -> attachToFront(BirthDayFragment.newInstance(args))
            Place.DRAWER_EDIT -> attachToFront(DrawerEditFragment.newInstance(DrawerType.ADDITIONAL))
            Place.SIDE_DRAWER_EDIT -> attachToFront(DrawerEditFragment.newInstance(DrawerType.SIDE))
            Place.BOTTOM_DRAWER_EDIT -> attachToFront(DrawerEditFragment.newInstance(DrawerType.BOTTOM))
            Place.CATALOG_V2_LIST_EDIT -> attachToFront(CatalogV2ListEditFragment.newInstance())
            Place.ARTIST -> attachToFront(AudiosByArtistFragment.newInstance(args))
            Place.SHORT_LINKS -> attachToFront(ShortedLinksFragment.newInstance(args.getLong(Extra.ACCOUNT_ID)))
            Place.SHORTCUTS -> attachToFront(ShortcutsViewFragment())
            Place.AUTH_BY_CODE -> attachToFront(ProcessAuthCodeFragment.newInstance(args))
            Place.IMPORTANT_MESSAGES -> attachToFront(
                ImportantMessagesFragment.newInstance(
                    args.getLong(
                        Extra.ACCOUNT_ID
                    )
                )
            )

            Place.OWNER_ARTICLES -> attachToFront(
                OwnerArticlesFragment.newInstance(
                    args.getLong(
                        Extra.ACCOUNT_ID
                    ), args.getLong(Extra.OWNER_ID)
                )
            )

            Place.USER_DETAILS -> {
                val accountId = args.getLong(Extra.ACCOUNT_ID)
                val user: User = args.getParcelableCompat(Extra.USER) ?: return
                val details: UserDetails = args.getParcelableCompat("details") ?: return
                attachToFront(newInstance(accountId, user, details))
            }

            Place.WALL_ATTACHMENTS -> {
                val wall_attachments = WallAttachmentsFragmentFactory.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID),
                    args.getString(Extra.TYPE)
                )
                    ?: throw IllegalArgumentException("wall_attachments cant bee null")
                attachToFront(wall_attachments)
            }

            Place.MARKET_ALBUMS -> attachToFront(
                ProductAlbumsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID)
                )
            )

            Place.NARRATIVES -> attachToFront(
                NarrativesFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID)
                )
            )

            Place.MARKETS -> attachToFront(
                ProductsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID),
                    args.getInt(Extra.ALBUM_ID),
                    args.getBoolean(Extra.SERVICE)
                )
            )

            Place.PHOTO_ALL_COMMENT -> attachToFront(
                PhotoAllCommentFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID)
                )
            )

            Place.GIFTS -> attachToFront(
                GiftsFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.OWNER_ID)
                )
            )

            Place.MARKET_VIEW -> attachToFront(MarketViewFragment.newInstance(args))
            Place.ALBUMS_BY_VIDEO -> attachToFront(VideoAlbumsByVideoFragment.newInstance(args))
            Place.FRIENDS_BY_PHONES -> attachToFront(FriendsByPhonesFragment.newInstance(args))
            Place.VOTERS -> attachToFront(VotersFragment.newInstance(args))

            Place.FEED_OWNER_LIST -> {
                clearBackStack()
                attachToFront(
                    FeedOwnerListFragment.newInstance(
                        args.getLong(Extra.ACCOUNT_ID)
                    )
                )
            }

            Place.FEED_OWNERS -> attachToFront(
                FeedOwnersFragment.newInstance(
                    args.getLong(Extra.ACCOUNT_ID),
                    args.getLong(Extra.DB_ID)
                )
            )

            Place.REACTED_PEERS -> attachToFront(
                ReactedPeersFragment.newInstance(args)
            )

            Place.MESSAGES_READ_PEERS -> attachToFront(MessagesReadPeersFragment.newInstance(args))

            else -> throw IllegalArgumentException("Main activity can't open this place, type: " + place.type)
        }
    }

    private fun openCommentCreatePlace(place: Place) {
        val args = place.safeArguments()
        val fragment = CommentCreateFragment.newInstance(
            args.getLong(Extra.ACCOUNT_ID),
            args.getInt(Extra.COMMENT_ID),
            args.getLong(Extra.OWNER_ID),
            args.getString(Extra.BODY)
        )
        attachToFront(fragment)
    }

    override fun onServiceConnected(name: ComponentName, service: IBinder) {
        if (name.className == MusicPlaybackService::class.java.name) {
            Logger.d(TAG, "Connected to MusicPlaybackService")
        }
    }

    override fun onServiceDisconnected(name: ComponentName) {
        if (mAudioPlayServiceToken == null) return
        if (name.className == MusicPlaybackService::class.java.name) {
            Logger.d(TAG, "Disconnected from MusicPlaybackService")
            mAudioPlayServiceToken = null
            bindToAudioPlayService()
        }
    }

    private fun openPageAndCloseSheet(item: AbsMenuItem) {
        if (navigationView?.isSheetOpen == true) {
            navigationView?.closeSheet()
            onSheetItemSelected(item, false)
        } else {
            openNavigationPage(item, true)
        }
    }

    private fun updateMessagesBagde(count: Int) {
        navigationView?.onUnreadDialogsCountChange(count)
        if (mBottomNavigation != null) {
            if (count > 0) {
                val badgeDrawable = mBottomNavigation?.getOrCreateBadge(NavigationPage.DIALOGS)
                badgeDrawable?.isBadgeNotSaveColor = true
                badgeDrawable?.number = count
            } else {
                mBottomNavigation?.removeBadge(NavigationPage.DIALOGS)
            }
        }
    }

    private fun updateNotificationsBadge(counters: SectionCounters) {
        navigationView?.onUnreadDialogsCountChange(counters.messages)
        navigationView?.onUnreadNotificationsCountChange(counters.notifications)
        if (mBottomNavigation != null) {
            if (counters.notifications > 0) {
                val badgeDrawable = mBottomNavigation?.getOrCreateBadge(NavigationPage.FEEDBACK)
                badgeDrawable?.isBadgeNotSaveColor = true
                badgeDrawable?.number = counters.notifications
            } else {
                mBottomNavigation?.removeBadge(NavigationPage.FEEDBACK)
            }
            if (counters.messages > 0) {
                val badgeDrawable = mBottomNavigation?.getOrCreateBadge(NavigationPage.DIALOGS)
                badgeDrawable?.isBadgeNotSaveColor = true
                badgeDrawable?.number = counters.messages
            } else {
                mBottomNavigation?.removeBadge(NavigationPage.DIALOGS)
            }
        }
    }

    private fun removeNotificationsBadge() {
        navigationView?.onUnreadDialogsCountChange(0)
        navigationView?.onUnreadNotificationsCountChange(0)
        mBottomNavigation?.removeBadge(NavigationPage.FEEDBACK)
        mBottomNavigation?.removeBadge(NavigationPage.DIALOGS)
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            NavigationPage.OTHER -> {
                if (navigationView?.isSheetOpen == true) {
                    navigationView?.closeSheet()
                } else {
                    navigationView?.openSheet()
                }
                return true
            }

            else -> {
                val p = AbsNavigationView.getItemByPageId(item.itemId)
                if (p != null) {
                    openPageAndCloseSheet(p)
                    return true
                }
                return false
            }
        }
    }

    override fun onUpdateNavigation() {
        resolveToolbarNavigationIcon()
    }

    protected val DOUBLE_BACK_PRESSED_TIMEOUT = 2000

    companion object {
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val ACTION_OPEN_PLACE = "com.vkmint.android.activity.MainActivity.openPlace"
        const val ACTION_OPEN_AUDIO_PLAYER =
            "com.vkmint.android.activity.MainActivity.openAudioPlayer"
        const val ACTION_SEND_ATTACHMENTS = "com.vkmint.android.ACTION_SEND_ATTACHMENTS"

        const val ACTION_SWITCH_ACCOUNT = "com.vkmint.android.ACTION_SWITCH_ACCOUNT"
        const val ACTION_SHORTCUT_WALL = "com.vkmint.android.ACTION_SHORTCUT_WALL"
        const val ACTION_OPEN_WALL = "com.vkmint.android.ACTION_OPEN_WALL"
        const val ACTION_CHAT_FROM_SHORTCUT = "com.vkmint.android.ACTION_CHAT_FROM_SHORTCUT"

        const val EXTRA_NO_REQUIRE_PIN = "no_require_pin"

        /**
         * Extra with type [com.vkmint.android.model.ModelsBundle] only
         */
        const val EXTRA_INPUT_ATTACHMENTS = "input_attachments"
        private const val TAG = "MainActivity_LOG"

        /**
         * Check the device to make sure it has the Google Play Services APK. If
         * it doesn't, display a dialog that allows users to download the APK from
         * the Google Play Store or enable it in the device's system settings.
         */
        fun checkPlayServices(context: Context): Boolean {
            val apiAvailability = GoogleApiAvailability.getInstance()
            val resultCode = apiAvailability.isGooglePlayServicesAvailable(context)
            return resultCode == ConnectionResult.SUCCESS
        }
    }
}
