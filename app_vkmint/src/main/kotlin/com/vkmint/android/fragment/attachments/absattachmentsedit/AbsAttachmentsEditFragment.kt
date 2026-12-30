package com.vkmint.android.fragment.attachments.absattachmentsedit

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isEmpty
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.vkmint.android.view.emoji.EmojiconsPopup
import com.vkmint.android.view.emoji.section.Emojicon
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.ActivityFeatures
import com.vkmint.android.activity.AttachmentsActivity
import com.vkmint.android.activity.AudioSelectActivity.Companion.createIntent
import com.vkmint.android.activity.PhotoAlbumsActivity
import com.vkmint.android.activity.PhotosActivity
import com.vkmint.android.db.model.AttachmentsTypes
import com.vkmint.android.fragment.base.BaseMvpFragment
import com.vkmint.android.fragment.photos.vkphotos.IVKPhotosView
import com.vkmint.android.fragment.poll.createpoll.CreatePollFragment
import com.vkmint.common.getParcelableArrayListExtraCompat
import com.vkmint.common.getParcelableCompat
import com.vkmint.common.listener.BackPressCallback
import com.vkmint.common.listener.TextWatcherAdapter
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.AttachmentEntry
import com.vkmint.android.model.LocalPhoto
import com.vkmint.android.model.Photo
import com.vkmint.android.model.Poll
import com.vkmint.android.place.PlaceFactory.getCreatePollPlace
import com.vkmint.android.upload.Upload
import com.vkmint.android.util.Action
import com.vkmint.android.util.AppPerms.requestPermissionsAbs
import com.vkmint.android.util.AppTextUtils.getDateFromUnixTime
import com.vkmint.android.util.Utils
import com.vkmint.android.util.Utils.hasScopedStorage
import com.vkmint.android.view.DateTimePicker
import com.vkmint.android.view.WeakRunnable
import com.vkmint.android.view.YoutubeButton
import me.minetsh.imaging.IMGEditActivity
import java.io.File

abstract class AbsAttachmentsEditFragment<P : AbsAttachmentsEditPresenter<V>, V : IBaseAttachmentsEditView> :
    BaseMvpFragment<P, V>(), IBaseAttachmentsEditView, AttchmentsEditorAdapter.Callback,
    BackPressCallback {

    private val requestCameraPermission = requestPermissionsAbs(
        arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    ) {
        lazyPresenter { fireCameraPermissionResolved() }
    }
    private val requestCameraPermissionScoped =
        requestPermissionsAbs(
            arrayOf(Manifest.permission.CAMERA)
        ) {
            lazyPresenter { fireCameraPermissionResolved() }
        }
    private val requestReadPermission =
        requestPermissionsAbs(
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        ) {
            lazyPresenter {
                fireReadStoragePermissionResolved()
            }
        }
    private val openCameraRequest =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { result ->
            if (result) {
                lazyPresenter {
                    firePhotoMade()
                }
            }
        }
    private val openRequestAudioVideoDoc =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.data != null && result.resultCode == Activity.RESULT_OK) {
                val attachments: ArrayList<AbsModel> =
                    (result.data
                        ?: return@registerForActivityResult).getParcelableArrayListExtraCompat(
                        Extra.ATTACHMENTS
                    )
                        ?: return@registerForActivityResult
                lazyPresenter {
                    fireAttachmentsSelected(attachments)
                }
            }
        }
    private val openRequestPhotoFromVK =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.data != null && result.resultCode == Activity.RESULT_OK) {
                val photos: ArrayList<Photo> =
                    (result.data
                        ?: return@registerForActivityResult).getParcelableArrayListExtraCompat("attachments")
                        ?: return@registerForActivityResult
                lazyPresenter {
                    fireVkPhotosSelected(photos)
                }
            }
        }
    private val openRequestPhotoFromGallery =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.data != null && result.resultCode == Activity.RESULT_OK) {
                val photos: ArrayList<LocalPhoto> =
                    (result.data
                        ?: return@registerForActivityResult).getParcelableArrayListExtraCompat(
                        Extra.PHOTOS
                    )
                        ?: return@registerForActivityResult
                lazyPresenter {
                    firePhotosFromGallerySelected(photos)
                }
            }
        }
    private val openRequestResizePhoto =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                lazyPresenter {
                    fireFileSelected(
                        ((result.data
                            ?: return@lazyPresenter).getStringExtra(IMGEditActivity.EXTRA_IMAGE_SAVE_PATH))
                            ?: return@lazyPresenter
                    )
                }
            }
        }
    private var mTextBody: TextInputEditText? = null
    private var mTimerRoot: View? = null
    private var mTimerTextInfo: TextView? = null
    private var mTimerInfoRoot: View? = null
    private var mButtonsBar: View? = null
    private var mButtonPhoto: YoutubeButton? = null
    private var mButtonAudio: YoutubeButton? = null
    private var mButtonVideo: YoutubeButton? = null
    private var mButtonDoc: YoutubeButton? = null
    private var mButtonPoll: YoutubeButton? = null
    private var mButtonTimer: MaterialButton? = null
    private var mBResult: FloatingActionButton? = null
    private var mAdapter: AttchmentsEditorAdapter? = null
    var underBodyContainer: ViewGroup? = null
        private set
    private var mEmptyText: TextView? = null
    private var rootView: View? = null
    private var headerView: View? = null
    private var emojiPopup: EmojiconsPopup? = null
    private var emojiContainer: ViewGroup? = null
    private var emojiButton: ImageView? = null
    private var emojiVisible = false

    protected fun enableFullscreenEditorExtras(root: View) {
        val header = headerView ?: root
        emojiContainer = root.findViewById(R.id.editor_emoji_container)
        emojiButton = header.findViewById(R.id.button_emoji)
        val actionsRow = header.findViewById<View?>(R.id.editor_actions_row)
        actionsRow?.visibility = View.VISIBLE
        header.findViewById<View?>(R.id.button_send_edit)?.setOnClickListener { onResult() }
        emojiPopup = EmojiconsPopup(root, requireActivity())
        emojiPopup?.onEmojiconClickedListener = object : EmojiconsPopup.OnEmojiconClickedListener {
            override fun onEmojiconClicked(emojicon: Emojicon) {
                EmojiconsPopup.input(mTextBody, emojicon)
            }
        }
        emojiPopup?.onEmojiconBackspaceClickedListener =
            object : EmojiconsPopup.OnEmojiconBackspaceClickedListener {
                override fun onEmojiconBackspaceClicked(v: View) {
                    val event = KeyEvent(
                        0, 0, 0, KeyEvent.KEYCODE_DEL, 0, 0, 0, 0, KeyEvent.KEYCODE_ENDCALL
                    )
                    mTextBody?.dispatchKeyEvent(event)
                }
            }
        emojiPopup?.onSoftKeyboardOpenCloseListener =
            object : EmojiconsPopup.OnSoftKeyboardOpenCloseListener {
                override fun onKeyboardOpen() {
                    showEditorEmoji(false)
                }

                override fun onKeyboardClose() {}
            }
        emojiButton?.setOnClickListener {
            if (emojiPopup?.isKeyBoardOpen == true) {
                val imm =
                    requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(mTextBody?.windowToken, 0)
                showEditorEmoji(true)
            } else {
                showEditorEmoji(!emojiVisible)
            }
        }
        mTextBody?.setOnClickListener { showEditorEmoji(false) }
    }

    internal fun showEditorEmoji(visible: Boolean) {
        if (emojiVisible == visible) {
            return
        }
        val container = emojiContainer
        if (visible && container != null && container.isEmpty()) {
            emojiPopup?.getEmojiView(container)?.let { container.addView(it) }
        }
        emojiContainer?.visibility = if (visible) View.VISIBLE else View.GONE
        emojiVisible = visible
        emojiButton?.setImageResource(
            if (visible) R.drawable.keyboard_arrow_down else R.drawable.emoticon
        )
    }

    fun hideEditorEmoji(): Boolean {
        if (emojiVisible) {
            showEditorEmoji(false)
            return false
        }
        return true
    }

    abstract fun onResult()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.fragment_attachments_manager_new, container, false)
        rootView = root
        (requireActivity() as AppCompatActivity).setSupportActionBar(root.findViewById(R.id.toolbar))
        val spancount = resources.getInteger(R.integer.attachments_editor_column_count)
        val recyclerView: RecyclerView = root.findViewById(R.id.recycler_view)
        mBResult = root.findViewById(R.id.selected)
        mBResult?.setOnClickListener {
            onResult()
        }
        val manager: RecyclerView.LayoutManager = GridLayoutManager(requireActivity(), spancount)
        recyclerView.layoutManager = manager
        val headerView = inflater.inflate(R.layout.header_attachments_manager, recyclerView, false)
        this.headerView = headerView
        mAdapter = AttchmentsEditorAdapter(mutableListOf(), this)
        mAdapter?.addHeader(headerView)
        recyclerView.adapter = mAdapter
        underBodyContainer = headerView.findViewById(R.id.under_body_container)
        mTextBody = headerView.findViewById(R.id.fragment_create_post_text)
        mTextBody?.addTextChangedListener(object : TextWatcherAdapter() {
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                presenter?.fireTextChanged(s)
            }
        })
        mTimerRoot = headerView.findViewById(R.id.timer_root)
        mTimerInfoRoot = headerView.findViewById(R.id.post_schedule_info_root)
        mTimerTextInfo = headerView.findViewById(R.id.post_schedule_info)
        mButtonsBar = headerView.findViewById(R.id.buttons_bar)
        mButtonPhoto = mButtonsBar?.findViewById(R.id.fragment_create_post_photo)
        mButtonAudio = mButtonsBar?.findViewById(R.id.fragment_create_post_audio)
        mButtonVideo = mButtonsBar?.findViewById(R.id.fragment_create_post_video)
        mButtonDoc = mButtonsBar?.findViewById(R.id.fragment_create_post_doc)
        mButtonPoll = mButtonsBar?.findViewById(R.id.fragment_create_post_poll)
        mButtonTimer = headerView.findViewById(R.id.button_postpone)
        mButtonPhoto?.setOnClickListener {
            presenter?.fireButtonPhotoClick()
        }
        mButtonAudio?.setOnClickListener {
            presenter?.fireButtonAudioClick()
        }
        mButtonVideo?.setOnClickListener {
            presenter?.fireButtonVideoClick()
        }
        mButtonDoc?.setOnClickListener {
            presenter?.fireButtonDocClick()
        }
        mButtonPoll?.setOnClickListener {
            presenter?.fireButtonPollClick()
        }
        headerView.findViewById<View>(R.id.button_disable_postpone).setOnClickListener {
            presenter?.fireButtonTimerClick()
        }
        mButtonTimer?.setOnClickListener {
            presenter?.fireButtonTimerClick()
        }
        mEmptyText = headerView.findViewById(R.id.empty_text)
        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        emojiPopup?.destroy()
        emojiPopup = null
        emojiContainer = null
        emojiButton = null
        rootView = null
        headerView = null
        mAdapter?.cleanup()
        mAdapter = null
        mTextBody = null
        mTimerRoot = null
        mTimerTextInfo = null
        mTimerInfoRoot = null
        mButtonsBar = null
        mButtonPhoto = null
        mButtonAudio = null
        mButtonVideo = null
        mButtonDoc = null
        mButtonPoll = null
        mButtonTimer = null
        mBResult = null
        underBodyContainer = null
        mEmptyText = null
    }

    override fun updateProgressAtIndex(index: Int, progress: Int) {
        mAdapter?.updateEntityProgress(index, progress)
    }

    override fun displayInitialModels(models: MutableList<AttachmentEntry>) {
        mAdapter?.setItems(models)
        resolveEmptyTextVisibility()
    }

    override fun setSupportedButtons(
        photo: Boolean, audio: Boolean, video: Boolean, doc: Boolean,
        poll: Boolean, timer: Boolean
    ) {
        mButtonPhoto?.visibility = if (photo) View.VISIBLE else View.GONE
        mButtonAudio?.visibility = if (audio) View.VISIBLE else View.GONE
        mButtonVideo?.visibility = if (video) View.VISIBLE else View.GONE
        mButtonDoc?.visibility = if (doc) View.VISIBLE else View.GONE
        mButtonPoll?.visibility = if (poll) View.VISIBLE else View.GONE
        mTimerRoot?.visibility = if (timer) View.VISIBLE else View.GONE
        mButtonsBar?.visibility =
            if (photo || video || doc || poll) View.VISIBLE else View.GONE
    }

    override fun setTextBody(text: CharSequence?) {
        mTextBody?.setText(text)
    }

    override fun openAddVkPhotosWindow(maxSelectionCount: Int, accountId: Long, ownerId: Long) {
        val intent = Intent(requireActivity(), PhotoAlbumsActivity::class.java)
        intent.putExtra(Extra.OWNER_ID, accountId)
        intent.putExtra(Extra.ACCOUNT_ID, ownerId)
        intent.putExtra(Extra.ACTION, IVKPhotosView.ACTION_SELECT_PHOTOS)
        openRequestPhotoFromVK.launch(intent)
    }

    private fun startAttachmentsActivity(accountId: Long, type: Int) {
        val intent = Intent(requireActivity(), AttachmentsActivity::class.java)
        intent.putExtra(Extra.TYPE, type)
        intent.putExtra(Extra.ACCOUNT_ID, accountId)
        openRequestAudioVideoDoc.launch(intent)
    }

    override fun openAddAudiosWindow(maxSelectionCount: Int, accountId: Long) {
        val intent = createIntent(requireActivity(), accountId)
        openRequestAudioVideoDoc.launch(intent)
    }

    override fun openAddVideosWindow(maxSelectionCount: Int, accountId: Long) {
        startAttachmentsActivity(accountId, AttachmentsTypes.VIDEO)
    }

    override fun openAddDocumentsWindow(maxSelectionCount: Int, accountId: Long) {
        startAttachmentsActivity(accountId, AttachmentsTypes.DOC)
    }

    override fun openAddPhotoFromGalleryWindow(maxSelectionCount: Int) {
        val attachPhotoIntent = Intent(requireActivity(), PhotosActivity::class.java)
        attachPhotoIntent.putExtra(PhotosActivity.EXTRA_MAX_SELECTION_COUNT, maxSelectionCount)
        openRequestPhotoFromGallery.launch(attachPhotoIntent)
    }

    override fun onRemoveClick(dataposition: Int, entry: AttachmentEntry) {
        presenter?.fireRemoveClick(dataposition, entry)
    }

    override fun requestCameraPermission() {
        if (hasScopedStorage()) requestCameraPermissionScoped.launch() else requestCameraPermission.launch()
    }

    override fun requestReadExternalStoragePermission() {
        requestReadPermission.launch()
    }

    override fun openCamera(photoCameraUri: Uri) {
        openCameraRequest.launch(photoCameraUri)
    }

    override fun notifyDataSetChanged() {
        mAdapter?.notifyDataSetChanged()
        resolveEmptyTextVisibility()
    }

    override fun notifyItemRangeInsert(position: Int, count: Int) {
        mAdapter?.notifyItemBindableRangeInserted(position, count)
        resolveEmptyTextVisibility()
    }

    override fun displaySelectUploadPhotoSizeDialog(photos: List<LocalPhoto>) {
        val values = intArrayOf(
            Upload.IMAGE_SIZE_800,
            Upload.IMAGE_SIZE_1200,
            Upload.IMAGE_SIZE_FULL,
            Upload.IMAGE_SIZE_CROPPING
        )
        MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.select_image_size_title)
            .setItems(
                R.array.array_image_sizes_names
            ) { _, index ->
                presenter?.fireUploadPhotoSizeSelected(
                    photos,
                    values[index]
                )
            }
            .show()
    }

    override fun displayCropPhotoDialog(uri: Uri?) {
        try {
            openRequestResizePhoto.launch(
                Intent(requireContext(), IMGEditActivity::class.java)
                    .putExtra(IMGEditActivity.EXTRA_IMAGE_URI, uri)
                    .putExtra(
                        IMGEditActivity.EXTRA_IMAGE_SAVE_PATH,
                        File(requireActivity().externalCacheDir.toString() + File.separator + "scale.jpg").absolutePath
                    )
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        parentFragmentManager.setFragmentResultListener(
            CreatePollFragment.REQUEST_CREATE_POLL,
            this
        ) { _, result ->
            val poll: Poll = result.getParcelableCompat("poll") ?: return@setFragmentResultListener
            presenter?.firePollCreated(poll)
        }
    }

    override fun openPollCreationWindow(accountId: Long, ownerId: Long) {
        getCreatePollPlace(accountId, ownerId)
            .tryOpenWith(requireActivity())
    }

    override fun displayChoosePhotoTypeDialog() {
        val items = arrayOf(
            getString(R.string.from_vk_albums),
            getString(R.string.from_local_albums),
            getString(R.string.from_camera)
        )
        MaterialAlertDialogBuilder(requireActivity()).setItems(items) { _, i ->
            when (i) {
                0 -> presenter?.firePhotoFromVkChoose()
                1 -> presenter?.firePhotoFromLocalGalleryChoose()
                2 -> presenter?.firePhotoFromCameraChoose()
            }
        }.show()
    }

    override fun notifySystemAboutNewPhoto(uri: Uri) {
        requireActivity().sendBroadcast(
            @Suppress("deprecation") Intent(
                Intent.ACTION_MEDIA_SCANNER_SCAN_FILE,
                uri
            )
        )
    }

    override fun setTimerValue(time: Long?) {
        mButtonTimer?.visibility =
            if (time == null) View.VISIBLE else View.GONE
        mTimerInfoRoot?.visibility =
            if (time == null) View.GONE else View.VISIBLE
        if (mTimerTextInfo != null) {
            if (time != null) {
                val formattedTime = getDateFromUnixTime(requireActivity(), time)
                mTimerTextInfo?.text =
                    getString(
                        R.string.will_be_posted_at,
                        formattedTime.lowercase(Utils.appLocale)
                    )
                mTimerTextInfo?.visibility = View.VISIBLE
            } else {
                mTimerTextInfo?.visibility = View.GONE
            }
        }
    }

    override fun notifyItemRemoved(position: Int) {
        mAdapter?.notifyItemBindableRemoved(position)
        if (mAdapter?.realItemCount == 0) {
            postResolveEmptyTextVisibility()
        }
    }

    override fun notifyItemChanged(position: Int) {
        mAdapter?.notifyItemBindableChanged(position)
        if (mAdapter?.realItemCount == 0) {
            postResolveEmptyTextVisibility()
        }
    }

    private fun postResolveEmptyTextVisibility() {
        if (mEmptyText != null) {
            val action: Action<AbsAttachmentsEditFragment<P, V>> =
                object : Action<AbsAttachmentsEditFragment<P, V>> {
                    override fun call(target: AbsAttachmentsEditFragment<P, V>) {
                        target.resolveEmptyTextVisibility()
                    }
                }
            mEmptyText?.postDelayed(WeakRunnable(this, action), 1000)
        }
    }

    internal fun resolveEmptyTextVisibility() {
        mEmptyText?.visibility =
            if (mAdapter?.realItemCount == 0) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        ActivityFeatures.Builder()
            .begin()
            .setHideNavigationMenu(true)
            .build()
            .apply(requireActivity())
    }

    override fun showEnterTimeDialog(initialTimeUnixtime: Long) {
        DateTimePicker.Builder(requireActivity())
            .setOnlyDate(false)
            .setTime(initialTimeUnixtime)
            .setCallback(object : DateTimePicker.Callback {
                override fun onDateTimeSelected(unixTime: Long) {
                    presenter?.fireTimerTimeSelected(unixTime)
                }
            })
            .show()
    }

    override fun onBackPressed(): Boolean {
        return true
    }
}