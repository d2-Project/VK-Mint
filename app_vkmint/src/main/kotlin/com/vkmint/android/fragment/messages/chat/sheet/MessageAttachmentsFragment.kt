package com.vkmint.android.fragment.messages.chat.sheet

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.activity.AttachmentsActivity
import com.vkmint.android.activity.AudioSelectActivity.Companion.createIntent
import com.vkmint.android.activity.DualTabPhotoActivity.Companion.createIntent
import com.vkmint.android.activity.VideoSelectActivity
import com.vkmint.android.db.model.AttachmentsTypes
import com.vkmint.android.fragment.base.BaseMvpBottomSheetDialogFragment
import com.vkmint.android.fragment.poll.createpoll.CreatePollDialogFragment
import com.vkmint.common.getParcelableArrayListExtraCompat
import com.vkmint.common.getParcelableCompat
import com.vkmint.common.getParcelableExtraCompat
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.AttachmentEntry
import com.vkmint.android.model.LocalPhoto
import com.vkmint.android.model.LocalVideo
import com.vkmint.android.model.ModelsBundle
import com.vkmint.android.model.Photo
import com.vkmint.android.model.Poll
import com.vkmint.android.model.selection.FileManagerSelectableSource
import com.vkmint.android.model.selection.LocalGallerySelectableSource
import com.vkmint.android.model.selection.LocalPhotosSelectableSource
import com.vkmint.android.model.selection.LocalVideosSelectableSource
import com.vkmint.android.model.selection.Sources
import com.vkmint.android.model.selection.VKPhotosSelectableSource
import com.vkmint.android.settings.Settings
import com.vkmint.android.upload.Upload
import com.vkmint.android.util.AppPerms.requestPermissionsAbs
import com.vkmint.android.util.Utils.hasScopedStorage
import me.minetsh.imaging.IMGEditActivity
import java.io.File

class MessageAttachmentsFragment :
    BaseMvpBottomSheetDialogFragment<MessageAttachmentsPresenter, IMessageAttachmentsView>(),
    IMessageAttachmentsView, AttachmentsBottomSheetAdapter.ActionListener {
    private val requestCameraPermission = requestPermissionsAbs(
        arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    ) {
        presenter?.fireCameraPermissionResolved()
    }
    private val requestCameraPermissionScoped =
        requestPermissionsAbs(
            arrayOf(Manifest.permission.CAMERA)
        ) {
            presenter?.fireCameraPermissionResolved()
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
    private val openRequestPhoto =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.data != null && result.resultCode == Activity.RESULT_OK) {
                val vkphotos: ArrayList<Photo>? =
                    result.data?.getParcelableArrayListExtraCompat(Extra.ATTACHMENTS)
                val localPhotos: ArrayList<LocalPhoto>? =
                    result.data?.getParcelableArrayListExtraCompat(Extra.PHOTOS)
                val file = result.data?.getStringExtra(Extra.PATH)
                val video: LocalVideo? = result.data?.getParcelableExtraCompat(Extra.VIDEO)
                lazyPresenter {
                    firePhotosSelected(requireActivity(), vkphotos, localPhotos, file, video?.data)
                }
            }
        }
    private val openRequestResizePhoto =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                assert(result.data != null)
                lazyPresenter {
                    doUploadFile(
                        (result.data
                            ?: return@lazyPresenter).getStringExtra(IMGEditActivity.EXTRA_IMAGE_SAVE_PATH)
                            ?: return@lazyPresenter,
                        Upload.IMAGE_SIZE_FULL,
                        1
                    )
                }
            }
        }
    private var mAdapter: AttachmentsBottomSheetAdapter? = null
    private var mRecyclerView: RecyclerView? = null
    private var mEmptyView: View? = null
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = BottomSheetDialog(requireActivity(), theme)
        val behavior: BottomSheetBehavior<*> = dialog.behavior
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        behavior.skipCollapsed = true
        return dialog
    }

    @SuppressLint("RestrictedApi")
    override fun setupDialog(dialog: Dialog, style: Int) {
        super.setupDialog(dialog, style)
        val view = View.inflate(requireActivity(), R.layout.bottom_sheet_attachments, null)
        mRecyclerView = view.findViewById(R.id.recycler_view)
        mRecyclerView?.layoutManager = LinearLayoutManager(
            requireActivity(),
            LinearLayoutManager.HORIZONTAL,
            false
        )
        mEmptyView = view.findViewById(R.id.no_attachments_text)
        view.findViewById<View>(R.id.button_send).setOnClickListener {
            parentFragmentManager.setFragmentResult(MESSAGE_CLOSE_ONLY, Bundle())
            getDialog()?.dismiss()
        }
        view.findViewById<View>(R.id.button_hide)
            .setOnClickListener { getDialog()?.dismiss() }
        view.findViewById<View>(R.id.button_video).setOnClickListener {
            presenter?.fireButtonVideoClick()
        }
        view.findViewById<View>(R.id.button_audio).setOnClickListener {
            presenter?.fireButtonAudioClick()
        }
        view.findViewById<View>(R.id.button_doc).setOnClickListener {
            presenter?.fireButtonDocClick()
        }
        view.findViewById<View>(R.id.button_camera).setOnClickListener {
            presenter?.fireButtonCameraClick()
        }
        view.findViewById<View>(R.id.button_photo_settings).setOnClickListener {
            presenter?.fireCompressSettings(
                requireActivity()
            )
        }
        view.findViewById<View>(R.id.button_photo_settings).visibility =
            if (Settings.get()
                    .main().isChange_upload_size || requireArguments().getBoolean(Extra.IS_CHAT)
            ) View.VISIBLE else View.GONE

        view.findViewById<ImageView>(R.id.button_photo_settings)
            .setImageResource(if (requireArguments().getBoolean(Extra.IS_CHAT)) R.drawable.chart_bar else R.drawable.photo_sizes)

        dialog.setContentView(view)

        parentFragmentManager.setFragmentResultListener(
            CreatePollDialogFragment.REQUEST_CREATE_POLL,
            this
        ) { _, result ->
            val poll: Poll = result.getParcelableCompat("poll") ?: return@setFragmentResultListener
            presenter?.fireAttachmentsSelected(arrayListOf(poll))
        }

        fireViewCreated()
    }

    override fun getPresenterFactory(saveInstanceState: Bundle?): MessageAttachmentsPresenter {
        val accountId = requireArguments().getLong(Extra.ACCOUNT_ID)
        val cmId = requireArguments().getInt(Extra.CM_ID)
        val peerId = requireArguments().getLong(Extra.PEER_ID)
        val messageOwnerId = requireArguments().getLong(Extra.OWNER_ID)
        val bundle: ModelsBundle = requireArguments().getParcelableCompat(Extra.BUNDLE)!!
        val isGroupChat = requireArguments().getBoolean(Extra.IS_CHAT)
        return MessageAttachmentsPresenter(
            accountId,
            messageOwnerId,
            cmId,
            peerId,
            bundle,
            isGroupChat,
            saveInstanceState
        )
    }

    override fun openPollCreationWindow(accountId: Long, ownerId: Long) {
        CreatePollDialogFragment.newInstance(accountId, ownerId, false)
            .show(parentFragmentManager, "poll_create")
    }

    override fun displayAttachments(entries: List<AttachmentEntry>) {
        mRecyclerView?.let {
            mAdapter = AttachmentsBottomSheetAdapter(entries, this)
            it.adapter = mAdapter
        }
    }

    override fun notifyDataAdded(positionStart: Int, count: Int) {
        mAdapter?.notifyItemRangeInserted(positionStart + 1, count)
    }

    override fun addPhoto(accountId: Long, ownerId: Long) {
        val sources = Sources()
            .with(LocalPhotosSelectableSource())
            .with(LocalGallerySelectableSource())
            .with(LocalVideosSelectableSource())
            .with(VKPhotosSelectableSource(accountId, ownerId))
            .with(FileManagerSelectableSource())
        val maxCount = if (Settings.get().main().isOver_ten_attach) 50 else 10
        val intent = createIntent(requireActivity(), maxCount, sources)
        openRequestPhoto.launch(intent)
    }

    override fun notifyEntryRemoved(index: Int) {
        mAdapter?.notifyItemRemoved(index + 1)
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
            .setItems(R.array.array_image_sizes_names) { _, j ->
                presenter?.fireUploadPhotoSizeSelected(
                    photos,
                    values[j]
                )
            }
            .setNegativeButton(R.string.button_cancel, null)
            .show()
    }

    override fun displayCropPhotoDialog(uri: Uri) {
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

    override fun displaySelectUploadFileSizeDialog(file: String) {
        val values = intArrayOf(
            Upload.IMAGE_SIZE_800,
            Upload.IMAGE_SIZE_1200,
            Upload.IMAGE_SIZE_FULL,
            Upload.IMAGE_SIZE_CROPPING
        )
        MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.select_image_size_title)
            .setItems(R.array.array_image_sizes_names) { _, j ->
                presenter?.fireUploadFileSizeSelected(
                    file,
                    values[j]
                )
            }
            .setNegativeButton(R.string.button_cancel, null)
            .show()
    }

    override fun changePercentageSmoothly(id: Int, progress: Int) {
        mAdapter?.changeUploadProgress(id, progress, true)
    }

    override fun notifyItemChanged(index: Int) {
        mAdapter?.notifyItemChanged(index + 1)
    }

    override fun setEmptyViewVisible(visible: Boolean) {
        if (mEmptyView != null) {
            (mEmptyView ?: return).visibility = if (visible) View.VISIBLE else View.GONE
        }
    }

    override fun requestCameraPermission() {
        if (hasScopedStorage()) requestCameraPermissionScoped.launch() else requestCameraPermission.launch()
    }

    override fun startCamera(fileUri: Uri) {
        openCameraRequest.launch(fileUri)
    }

    override fun syncAccompanyingWithParent(accompanying: ModelsBundle) {
        val data = Bundle()
        data.putParcelable(Extra.BUNDLE, accompanying)
        parentFragmentManager.setFragmentResult(MESSAGE_SYNC_ATTACHMENTS, data)
    }

    override fun startAddDocumentActivity(accountId: Long) {
        val intent =
            AttachmentsActivity.createIntent(requireActivity(), accountId, AttachmentsTypes.DOC)
        openRequestAudioVideoDoc.launch(intent)
    }

    override fun startAddVideoActivity(accountId: Long, ownerId: Long) {
        val intent = VideoSelectActivity.createIntent(requireActivity(), accountId, ownerId)
        openRequestAudioVideoDoc.launch(intent)
    }

    override fun startAddAudioActivity(accountId: Long) {
        val intent = createIntent(requireActivity(), accountId)
        openRequestAudioVideoDoc.launch(intent)
    }

    override fun onAddPhotoButtonClick() {
        presenter?.fireAddPhotoButtonClick()
    }

    override fun onButtonRemoveClick(entry: AttachmentEntry) {
        presenter?.fireRemoveClick(
            entry
        )
    }

    override fun onButtonRetryClick(entry: AttachmentEntry) {
        presenter?.fireRetryClick(
            entry
        )
    }

    companion object {
        const val MESSAGE_CLOSE_ONLY = "message_attachments_close_only"
        const val MESSAGE_SYNC_ATTACHMENTS = "message_attachments_sync"
        fun newInstance(
            accountId: Long,
            messageOwnerId: Long,
            cmId: Int,
            peerId: Long,
            bundle: ModelsBundle?,
            isGroupChat: Boolean
        ): MessageAttachmentsFragment {
            val args = Bundle()
            args.putLong(Extra.ACCOUNT_ID, accountId)
            args.putInt(Extra.CM_ID, cmId)
            args.putLong(Extra.OWNER_ID, messageOwnerId)
            args.putLong(Extra.PEER_ID, peerId)
            args.putBoolean(Extra.IS_CHAT, isGroupChat)
            args.putParcelable(Extra.BUNDLE, bundle)
            val fragment = MessageAttachmentsFragment()
            fragment.arguments = args
            return fragment
        }
    }
}
