package com.vkmint.android.view

import com.vkmint.common.view.WeakViewAnimatorAdapter

import android.animation.Animator
import android.animation.ObjectAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.Animatable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isNotEmpty
import androidx.fragment.app.FragmentActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.squareup.picasso3.Transformation
import com.vkmint.android.AccountType
import com.vkmint.android.Constants
import com.vkmint.android.R
import com.vkmint.android.activity.SendAttachmentsActivity.Companion.startForSendAttachments
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IAudioInteractor
import com.vkmint.android.fragment.base.AttachmentsViewBinder.OnAttachmentsActionCallback
import com.vkmint.android.fragment.search.SearchContentType
import com.vkmint.android.fragment.search.criteria.AudioSearchCriteria
import com.vkmint.android.media.music.MusicPlaybackController.canPlayAfterCurrent
import com.vkmint.android.media.music.MusicPlaybackController.currentAudio
import com.vkmint.android.media.music.MusicPlaybackController.isNowPlayingOrPreparingOrPaused
import com.vkmint.android.media.music.MusicPlaybackController.observeServiceBinding
import com.vkmint.android.media.music.MusicPlaybackController.playAfterCurrent
import com.vkmint.android.media.music.MusicPlaybackController.playOrPause
import com.vkmint.android.media.music.MusicPlaybackController.playerStatus
import com.vkmint.android.media.music.MusicPlaybackController.stop
import com.vkmint.android.media.music.PlayerStatus
import com.vkmint.common.modalbottomsheetdialogfragment.ModalBottomSheetDialogFragment
import com.vkmint.common.modalbottomsheetdialogfragment.OptionRequest
import com.vkmint.android.model.Audio
import com.vkmint.android.model.menu.options.AudioOption
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.orZero
import com.vkmint.android.picasso.PicassoInstance.Companion.with
import com.vkmint.android.picasso.transforms.PolyTransformation
import com.vkmint.android.picasso.transforms.RoundTransformation
import com.vkmint.android.place.PlaceFactory.SearchByAudioPlace
import com.vkmint.android.place.PlaceFactory.getArtistPlace
import com.vkmint.android.place.PlaceFactory.getAudiosInAlbumPlace
import com.vkmint.android.place.PlaceFactory.getPlayerPlace
import com.vkmint.android.place.PlaceFactory.getSingleTabSearchPlace
import com.vkmint.android.settings.CurrentTheme
import com.vkmint.android.settings.Settings
import com.vkmint.common.toColor
import com.vkmint.android.util.AppPerms.hasReadWriteStoragePermission
import com.vkmint.android.util.AppTextUtils
import com.vkmint.android.util.DownloadWorkUtils.doDownloadAudio
import com.vkmint.android.util.Mp3InfoHelper.getBitrate
import com.vkmint.android.util.Mp3InfoHelper.getLength
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CancelableJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import com.vkmint.android.util.hls.M3U8
import com.vkmint.common.util.toast.CustomSnackbars
import com.vkmint.common.util.toast.CustomToast.Companion.createCustomToast
import com.vkmint.common.view.natives.animation.ThorVGLottieView

class AudioContainer : LinearLayout {
    private val mAudioInteractor: IAudioInteractor by lazy {
        InteractorFactory.audio
    }
    private var mPlayerDisposable = CancelableJob()
    private var audioListDisposable = CancelableJob()
    private var audios: List<Audio> = emptyList()
    private var currAudio = currentAudio
    private var holderPosition: Int? = null
    private val isAudioRoundIcon: Boolean =
        isInEditMode || Settings.get().main().isAudio_round_icon

    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr
    )

    constructor(
        context: Context,
        attrs: AttributeSet?,
        defStyleAttr: Int,
        defStyleRes: Int
    ) : super(context, attrs, defStyleAttr, defStyleRes)

    @get:DrawableRes
    private val audioCoverSimple: Int
        get() = if (Settings.get()
                .main().isAudio_round_icon
        ) com.vkmint.common.R.drawable.audio_button else com.vkmint.common.R.drawable.audio_button_material

    private val transformCover: Transformation by lazy {
        if (isAudioRoundIcon) RoundTransformation() else PolyTransformation()
    }

    private fun updateAudioStatus(holder: AudioHolder, audio: Audio) {
        if (audio != currAudio) {
            if (holder.visual.drawable is Animatable || holder.visual.drawable == null) {
                holder.visual.setImageResource(audio.songIcon)
                holder.playCover.clearColorFilter()
            }
            return
        }
        when (playerStatus()) {
            1 -> {
                Utils.doWavesLottie(holder.visual, true)
                holder.playCover.setColorFilter("#44000000".toColor())
            }

            2 -> {
                Utils.doWavesLottie(holder.visual, false)
                holder.playCover.setColorFilter("#44000000".toColor())
            }
        }
    }

    private fun deleteTrack(accountId: Long, audio: Audio) {
        audioListDisposable +=
            mAudioInteractor.delete(accountId, audio.id, audio.ownerId).fromIOToMain(
                { createCustomToast(context, null)?.showToast(R.string.deleted) }) { t ->
                createCustomToast(context, null)?.showToastThrowable(t)
            }
    }

    private fun addTrack(accountId: Long, audio: Audio) {
        audioListDisposable += mAudioInteractor.add(accountId, audio, null).fromIOToMain(
            { createCustomToast(context, null)?.showToast(R.string.added) }) { t ->
            createCustomToast(context, null)?.showToastThrowable(t)
        }
    }

    private fun getMp3AndBitrate(accountId: Long, audio: Audio) {
        if (audio.needRefresh()) {
            audioListDisposable += mAudioInteractor.getById(
                accountId,
                listOf(audio)
            ).fromIOToMain({ t -> getBitrate(t[0]) }) {
                getBitrate(
                    audio
                )
            }
        } else {
            getBitrate(audio)
        }
    }

    private fun getBitrate(audio: Audio) {
        val pUrl = audio.url
        if (pUrl.isNullOrEmpty()) {
            return
        }
        audioListDisposable += if (audio.isHLS) {
            M3U8(pUrl).length.fromIOToMain(
                { r ->
                    createCustomToast(context, null)?.showToast(
                        getBitrate(
                            context, audio.duration, r
                        )
                    )
                }
            ) { e ->
                createCustomToast(context, null)?.showToastThrowable(e)
            }
        } else {
            getLength(pUrl).fromIOToMain(
                { r ->
                    createCustomToast(context, null)?.showToast(
                        getBitrate(
                            context, audio.duration, r
                        )
                    )
                }
            ) { e ->
                createCustomToast(context, null)?.showToastThrowable(e)
            }
        }
    }

    fun dispose() {
        mPlayerDisposable.cancel()
        audioListDisposable.cancel()
        audios = emptyList()
    }

    private fun updateDownloadState(holder: AudioHolder, audio: Audio) {
        if (audio.downloadIndicator == 2) {
            holder.saved.setImageResource(com.vkmint.common.R.drawable.remote_cloud)
            Utils.setColorFilter(
                holder.saved, CurrentTheme.getColorSecondary(
                    context
                )
            )
        } else {
            holder.saved.setImageResource(com.vkmint.common.R.drawable.save)
            Utils.setColorFilter(
                holder.saved, CurrentTheme.getColorPrimary(
                    context
                )
            )
        }
        holder.saved.visibility =
            if (audio.downloadIndicator != 0) VISIBLE else GONE
    }

    private fun doMenu(
        holder: AudioHolder,
        mAttachmentsActionCallback: OnAttachmentsActionCallback?,
        position: Int,
        view: View,
        audio: Audio,
        audios: ArrayList<Audio>
    ) {
        val menus = ModalBottomSheetDialogFragment.Builder()
        menus.add(
            OptionRequest(
                AudioOption.play_item_audio,
                context.getString(R.string.play),
                com.vkmint.common.R.drawable.play,
                true
            )
        )
        if (canPlayAfterCurrent()) {
            menus.add(
                OptionRequest(
                    AudioOption.play_item_after_current_audio,
                    context.getString(R.string.play_audio_after_current),
                    com.vkmint.common.R.drawable.play_next,
                    false
                )
            )
        }
        if (audio.ownerId != Settings.get().accounts().current) {
            menus.add(
                OptionRequest(
                    AudioOption.add_item_audio,
                    context.getString(R.string.action_add),
                    R.drawable.list_add,
                    true
                )
            )
            menus.add(
                OptionRequest(
                    AudioOption.add_and_download_button,
                    context.getString(R.string.add_and_download_button),
                    R.drawable.add_download,
                    false
                )
            )
        } else menus.add(
            OptionRequest(
                AudioOption.add_item_audio,
                context.getString(R.string.delete),
                com.vkmint.common.R.drawable.ic_outline_delete,
                true
            )
        )
        menus.add(
            OptionRequest(
                AudioOption.share_button,
                context.getString(R.string.share),
                R.drawable.ic_outline_share,
                true
            )
        )
        menus.add(
            OptionRequest(
                AudioOption.save_item_audio,
                context.getString(R.string.save),
                com.vkmint.common.R.drawable.save,
                true
            )
        )
        if (audio.albumId != 0) menus.add(
            OptionRequest(
                AudioOption.open_album,
                context.getString(R.string.open_album),
                R.drawable.audio_album,
                false
            )
        )
        menus.add(
            OptionRequest(
                AudioOption.get_recommendation_by_audio,
                context.getString(R.string.get_recommendation_by_audio),
                R.drawable.music_mic,
                false
            )
        )
        if (audio.main_artists.nonNullNoEmpty()) menus.add(
            OptionRequest(
                AudioOption.goto_artist,
                context.getString(R.string.audio_goto_artist),
                R.drawable.artist_icon,
                false
            )
        )
        menus.add(
            OptionRequest(
                AudioOption.bitrate_item_audio,
                context.getString(R.string.get_bitrate),
                com.vkmint.common.R.drawable.high_quality,
                false
            )
        )
        menus.add(
            OptionRequest(
                AudioOption.search_by_artist,
                context.getString(R.string.search_by_artist),
                com.vkmint.common.R.drawable.magnify,
                true
            )
        )
        menus.add(
            OptionRequest(
                AudioOption.copy_url,
                context.getString(R.string.copy_url),
                com.vkmint.common.R.drawable.content_copy,
                false
            )
        )
        menus.header(
            Utils.firstNonEmptyString(audio.artist, " ") + " - " + audio.title,
            com.vkmint.common.R.drawable.song,
            audio.thumb_image_little
        )
        menus.columns(2)
        menus.show(
            (context as FragmentActivity).supportFragmentManager,
            "audio_options"
        ) { _, option ->
            when (option.id) {
                AudioOption.play_item_audio -> {
                    mAttachmentsActionCallback?.onAudioPlay(
                        position,
                        audios,
                        holderPosition
                    )
                    getPlayerPlace(Settings.get().accounts().current).tryOpenWith(
                        context
                    )
                }

                AudioOption.play_item_after_current_audio -> playAfterCurrent(audio)
                AudioOption.share_button -> startForSendAttachments(
                    context,
                    Settings.get().accounts().current,
                    audio
                )

                AudioOption.search_by_artist -> getSingleTabSearchPlace(
                    Settings.get().accounts().current,
                    SearchContentType.AUDIOS,
                    AudioSearchCriteria(
                        audio.artist,
                        by_artist = true,
                        in_main_page = false
                    )
                ).tryOpenWith(
                    context
                )

                AudioOption.get_recommendation_by_audio -> SearchByAudioPlace(
                    Settings.get().accounts().current, audio.ownerId, audio.id
                ).tryOpenWith(
                    context
                )

                AudioOption.open_album -> getAudiosInAlbumPlace(
                    Settings.get().accounts().current,
                    audio.album_owner_id,
                    audio.albumId,
                    audio.album_access_key
                ).tryOpenWith(
                    context
                )

                AudioOption.copy_url -> {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager?
                    val clip = ClipData.newPlainText("response", audio.url)
                    clipboard?.setPrimaryClip(clip)
                    createCustomToast(context, null)?.showToast(R.string.copied)
                }

                AudioOption.add_item_audio -> {
                    val myAudio = audio.ownerId == Settings.get().accounts().current
                    if (myAudio) {
                        deleteTrack(Settings.get().accounts().current, audio)
                    } else {
                        addTrack(Settings.get().accounts().current, audio)
                    }
                }

                AudioOption.add_and_download_button -> {
                    if (audio.ownerId != Settings.get().accounts().current) {
                        addTrack(Settings.get().accounts().current, audio)
                    }
                    if (!hasReadWriteStoragePermission(context)) {
                        mAttachmentsActionCallback?.onRequestWritePermissions()
                        return@show
                    }
                    audio.downloadIndicator = 1
                    updateDownloadState(holder, audio)
                    val ret = doDownloadAudio(
                        context,
                        audio,
                        Settings.get().accounts().current,
                        Force = false,
                        isLocal = false
                    )
                    when (ret) {
                        0 -> createCustomToast(context, null)?.showToastBottom(R.string.saved_audio)
                        1, 2 -> {
                            CustomSnackbars.createCustomSnackbars(view)
                                ?.setDurationSnack(BaseTransientBottomBar.LENGTH_LONG)
                                ?.themedSnack(
                                    if (ret == 1) R.string.audio_force_download else R.string.audio_force_download_pc
                                )
                                ?.setAction(
                                    R.string.button_yes
                                ) {
                                    doDownloadAudio(
                                        context,
                                        audio,
                                        Settings.get().accounts().current,
                                        Force = true,
                                        isLocal = false
                                    )
                                }
                                ?.show()
                        }

                        else -> {
                            audio.downloadIndicator = 0
                            updateDownloadState(holder, audio)
                            createCustomToast(context, null)?.showToastBottom(R.string.error_audio)
                        }
                    }
                }

                AudioOption.save_item_audio -> {
                    if (!hasReadWriteStoragePermission(context)) {
                        mAttachmentsActionCallback?.onRequestWritePermissions()
                        return@show
                    }
                    audio.downloadIndicator = 1
                    updateDownloadState(holder, audio)
                    val ret = doDownloadAudio(
                        context,
                        audio,
                        Settings.get().accounts().current,
                        Force = false,
                        isLocal = false
                    )
                    when (ret) {
                        0 -> createCustomToast(context, null)?.showToastBottom(R.string.saved_audio)
                        1, 2 -> {
                            CustomSnackbars.createCustomSnackbars(view)
                                ?.setDurationSnack(BaseTransientBottomBar.LENGTH_LONG)
                                ?.themedSnack(
                                    if (ret == 1) R.string.audio_force_download else R.string.audio_force_download_pc
                                )
                                ?.setAction(
                                    R.string.button_yes
                                ) {
                                    doDownloadAudio(
                                        context,
                                        audio,
                                        Settings.get().accounts().current,
                                        Force = true,
                                        isLocal = false
                                    )
                                }
                                ?.show()
                        }

                        else -> {
                            audio.downloadIndicator = 0
                            updateDownloadState(holder, audio)
                            createCustomToast(context, null)?.showToastBottom(R.string.error_audio)
                        }
                    }
                }

                AudioOption.bitrate_item_audio -> getMp3AndBitrate(
                    Settings.get().accounts().current, audio
                )

                AudioOption.goto_artist -> {
                    val artists = Utils.getArrayFromHash(audio.main_artists)
                    if (audio.main_artists?.keys?.size.orZero() > 1) {
                        MaterialAlertDialogBuilder(context)
                            .setItems(artists[1]) { _, which ->
                                getArtistPlace(
                                    Settings.get().accounts().current,
                                    artists[0][which]
                                ).tryOpenWith(
                                    context
                                )
                            }.show()
                    } else {
                        getArtistPlace(
                            Settings.get().accounts().current,
                            artists[0][0]
                        ).tryOpenWith(
                            context
                        )
                    }
                }
            }
        }
    }

    private fun doPlay(
        holder: AudioHolder,
        mAttachmentsActionCallback: OnAttachmentsActionCallback?,
        position: Int,
        audio: Audio,
        audios: ArrayList<Audio>
    ) {
        if (isNowPlayingOrPreparingOrPaused(audio)) {
            if (!Settings.get().main().isUse_stop_audio) {
                updateAudioStatus(holder, audio)
                playOrPause()
            } else {
                updateAudioStatus(holder, audio)
                stop()
            }
        } else {
            updateAudioStatus(holder, audio)
            mAttachmentsActionCallback?.onAudioPlay(position, audios, holderPosition)
        }
    }

    fun displayAudios(
        audios: ArrayList<Audio>?,
        mAttachmentsActionCallback: OnAttachmentsActionCallback?,
        holderPosition: Int?
    ) {
        if (audios.isNullOrEmpty()) {
            dispose()

            if (isNotEmpty()) {
                removeAllViews()
            }
            visibility = GONE
            return
        }
        visibility = VISIBLE
        this.audios = audios
        this.holderPosition = holderPosition
        val i = audios.size - childCount
        (0 until i).forEach { _ ->
            val itemView = LayoutInflater.from(context).inflate(R.layout.item_audio, this, false)
            val holder = AudioHolder(itemView)
            itemView.tag = holder
            addView(itemView)
        }
        if (childCount > audios.size) {
            removeViews(audios.size, childCount - audios.size)
        }
        for (g in audios.indices) {
            val root = getChildAt(g) as ViewGroup? ?: continue
            val check = root.tag as AudioHolder? ?: continue
            val audio = audios[g]
            check.tvTitle.text = audio.artist
            check.tvSubtitle.text = audio.title
            if (!audio.isLocal && !audio.isLocalServer && Constants.DEFAULT_ACCOUNT_TYPE == AccountType.VK_ANDROID && !audio.isHLS && audio.isHq) {
                check.quality.visibility = VISIBLE
            } else {
                check.quality.visibility = GONE
            }
            updateAudioStatus(check, audio)
            if (audio.thumb_image_little.nonNullNoEmpty()) {
                with()
                    .load(audio.thumb_image_little)
                    .placeholder(
                        ResourcesCompat.getDrawable(
                            context.resources, audioCoverSimple, context.theme
                        ) ?: return

                    )
                    .transform(transformCover)
                    .tag(Constants.PICASSO_TAG)
                    .into(check.playCover)
            } else {
                with().cancelRequest(check.playCover)
                check.playCover.setImageResource(audioCoverSimple)
            }
            check.ibPlay.setOnLongClickListener {
                if (audio.thumb_image_very_big.nonNullNoEmpty()
                    || audio.thumb_image_big.nonNullNoEmpty() || audio.thumb_image_little.nonNullNoEmpty()
                ) {
                    audio.artist?.let { it1 ->
                        audio.title?.let { it2 ->
                            Utils.firstNonEmptyString(
                                audio.thumb_image_very_big,
                                audio.thumb_image_big, audio.thumb_image_little
                            )?.let { it3 ->
                                mAttachmentsActionCallback?.onUrlPhotoOpen(
                                    it3, it1, it2
                                )
                            }
                        }
                    }
                }
                true
            }
            check.ibPlay.setOnClickListener { v ->
                if (Settings.get().main().isRevert_play_audio) {
                    doMenu(check, mAttachmentsActionCallback, g, v, audio, audios)
                } else {
                    doPlay(check, mAttachmentsActionCallback, g, audio, audios)
                }
            }
            if (audio.duration <= 0) check.time.visibility = INVISIBLE else {
                check.time.visibility = VISIBLE
                check.time.text = AppTextUtils.getDurationString(audio.duration)
            }
            updateDownloadState(check, audio)
            check.my.visibility =
                if (audio.ownerId == Settings.get().accounts().current) VISIBLE else GONE
            check.trackOption.setOnLongClickListener { v: View? ->
                if (!hasReadWriteStoragePermission(context)) {
                    mAttachmentsActionCallback?.onRequestWritePermissions()
                    return@setOnLongClickListener false
                }
                audio.downloadIndicator = 1
                updateDownloadState(check, audio)
                val ret = doDownloadAudio(
                    context,
                    audio,
                    Settings.get().accounts().current,
                    Force = false,
                    isLocal = false
                )
                when (ret) {
                    0 -> createCustomToast(context, null)?.showToastBottom(R.string.saved_audio)
                    1, 2 -> {
                        v?.let {
                            CustomSnackbars.createCustomSnackbars(it)
                                ?.setDurationSnack(BaseTransientBottomBar.LENGTH_LONG)
                                ?.themedSnack(
                                    if (ret == 1) R.string.audio_force_download else R.string.audio_force_download_pc
                                )
                                ?.setAction(
                                    R.string.button_yes
                                ) {
                                    doDownloadAudio(
                                        context,
                                        audio,
                                        Settings.get().accounts().current,
                                        Force = true,
                                        isLocal = false
                                    )
                                }
                                ?.show()
                        }
                    }

                    else -> {
                        audio.downloadIndicator = 0
                        updateDownloadState(check, audio)
                        createCustomToast(context, null)?.showToastBottom(R.string.error_audio)
                    }
                }
                true
            }
            check.trackOption.setOnClickListener { view ->
                check.cancelSelectionAnimation()
                check.startSomeAnimation()
                if (Settings.get().main().isRevert_play_audio) {
                    doPlay(check, mAttachmentsActionCallback, g, audio, audios)
                } else {
                    doMenu(check, mAttachmentsActionCallback, g, view, audio, audios)
                }
            }
            root.visibility = VISIBLE
        }
        mPlayerDisposable.cancel()
        if (isAttachedToWindow) {
            mPlayerDisposable += observeServiceBinding()
                .sharedFlowToMain { onServiceBindEvent(it) }
        }
    }

    private fun indexOf(startPos: Int, audio: Audio): Int {
        var ret = -1
        for (i in startPos..<audios.size) {
            if (audios[i] == audio) {
                ret = i
                break
            }
        }
        return ret
    }

    private fun updateAudio(audio: Audio?) {
        audio ?: return
        var pos = indexOf(0, audio)
        while (pos != -1) {
            val root = getChildAt(pos) as ViewGroup? ?: continue
            val holder = root.tag as AudioHolder? ?: continue
            updateAudioStatus(holder, audio)

            pos = indexOf(pos + 1, audio)
        }
    }

    private fun onServiceBindEvent(@PlayerStatus status: Int) {
        when (status) {
            PlayerStatus.UPDATE_METADATA, PlayerStatus.UPDATE_PLAY_PAUSE, PlayerStatus.SERVICE_KILLED -> {
                val tmpCurrAudio = currAudio
                currAudio = currentAudio

                if (childCount < audios.size) return

                if (status != PlayerStatus.UPDATE_METADATA || tmpCurrAudio != currAudio) {
                    updateAudio(tmpCurrAudio)
                    updateAudio(currAudio)
                }
            }

            PlayerStatus.REPEAT_MODE_CHANGED, PlayerStatus.SHUFFLE_MODE_CHANGED, PlayerStatus.UPDATE_PLAY_LIST, PlayerStatus.UPDATE_TRACK_INFO -> {}
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        if (audios.nonNullNoEmpty()) {
            val tmpCurrAudio = currAudio
            currAudio = currentAudio

            if (childCount >= audios.size) {
                if (tmpCurrAudio != currAudio) {
                    updateAudio(tmpCurrAudio)
                    updateAudio(currAudio)
                }
            }

            mPlayerDisposable.cancel()
            mPlayerDisposable += observeServiceBinding()
                .sharedFlowToMain { onServiceBindEvent(it) }
        } else {
            currAudio = null
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        mPlayerDisposable.cancel()
        audioListDisposable.cancel()
    }

    inner class AudioHolder(root: View) {
        val tvTitle: TextView = root.findViewById(R.id.dialog_title)
        val tvSubtitle: TextView = root.findViewById(R.id.dialog_message)
        val ibPlay: View = root.findViewById(R.id.item_audio_play)
        val playCover: ImageView = root.findViewById(R.id.item_audio_play_cover)
        val time: TextView = root.findViewById(R.id.item_audio_time)
        val saved: ImageView = root.findViewById(R.id.saved)
        val my: ImageView = root.findViewById(R.id.my)
        val quality: ImageView = root.findViewById(R.id.quality)
        val trackOption: View = root.findViewById(R.id.track_option)
        val selectionView: MaterialCardView = root.findViewById(R.id.item_audio_selection)
        private val isSelectedView: MaterialCardView = root.findViewById(R.id.item_audio_select_add)
        private val animationAdapter: Animator.AnimatorListener =
            object : WeakViewAnimatorAdapter<View>(selectionView) {
                override fun onAnimationEnd(view: View) {
                    view.visibility = GONE
                }

                override fun onAnimationStart(view: View) {
                    view.visibility = VISIBLE
                }

                override fun onAnimationCancel(view: View) {
                    view.visibility = GONE
                }
            }
        val visual: ThorVGLottieView = root.findViewById(R.id.item_audio_visual)
        var animator: ObjectAnimator? = null
        fun startSomeAnimation() {
            selectionView.setCardBackgroundColor(CurrentTheme.getColorSecondary(context))
            selectionView.alpha = 0.5f
            animator = ObjectAnimator.ofFloat(selectionView, ALPHA, 0.0f)
            animator?.duration = 500
            animator?.addListener(animationAdapter)
            animator?.start()
        }

        fun cancelSelectionAnimation() {
            animator?.cancel()
            animator = null
            selectionView.visibility = INVISIBLE
        }

        init {
            isSelectedView.visibility = GONE
        }
    }
}