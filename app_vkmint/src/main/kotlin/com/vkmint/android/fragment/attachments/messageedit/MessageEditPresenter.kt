package com.vkmint.android.fragment.attachments.messageedit

import android.os.Bundle
import com.vkmint.android.R
import com.vkmint.android.domain.Repository.messages
import com.vkmint.android.domain.interfaces.IMessagesRepository
import com.vkmint.android.fragment.attachments.absattachmentsedit.AbsAttachmentsEditPresenter
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.AttachmentEntry
import com.vkmint.android.model.FwdMessages
import com.vkmint.android.model.LocalPhoto
import com.vkmint.android.model.Message
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadDestination
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.copyToArrayListWithPredicate
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain

class MessageEditPresenter(
    private val orig: Message,
    accountId: Long,
    savedInstanceState: Bundle?
) : AbsAttachmentsEditPresenter<IMessageEditView>(accountId, savedInstanceState) {
    private val destination: UploadDestination =
        UploadDestination.forMessage(orig.cmId, orig.peerId)
    private val messagesRepository: IMessagesRepository = messages
    private var editingNow = false
    private var canGoBack = false

    private fun onUploadsQueueChanged(pair: Pair<Upload, UploadResult<*>>) {
        val upload = pair.first
        val result = pair.second.result
        if (result !is AbsModel) {
            return
        }
        val index = findUploadIndexById(upload.getObjectId())
        val entry = AttachmentEntry(true, result)
        if (index != -1) {
            data[index] = entry
        } else {
            data.add(0, entry)
        }
        safeNotifyDataSetChanged()
    }

    private fun onUploadsReceived(uploads: List<Upload>) {
        data.addAll(createFrom(uploads))
        safeNotifyDataSetChanged()
    }

    override val needParcelSavingEntries: ArrayList<AttachmentEntry>
        get() = copyToArrayListWithPredicate(data) { it.attachment !is Upload }

    override fun onGuiCreated(viewHost: IMessageEditView) {
        super.onGuiCreated(viewHost)
        resolveButtonsAvailability()
        resolveProgressDialog()
    }

    private fun resolveButtonsAvailability() {
        view?.setSupportedButtons(
            photo = true,
            audio = true,
            video = true,
            doc = true,
            poll = false,
            timer = false
        )
    }

    private fun initialPopulateEntries() {
        val models: List<AbsModel> = orig.attachments?.toList() ?: emptyList()
        for (m in models) {
            data.add(AttachmentEntry(true, m))
        }
        orig.fwd?.run {
            data.add(AttachmentEntry(true, FwdMessages(this)))
        }
    }

    fun fireReadyClick() {
        if (hasUploads()) {
            view?.showError(R.string.upload_not_resolved_exception_message)
            return
        }
        val models = ArrayList<AbsModel>()
        var keepForward = false
        for (entry in data) {
            when (entry.attachment) {
                is FwdMessages -> keepForward = true
                is Upload -> {
                    view?.showError(R.string.upload_not_resolved_exception_message)
                    return
                }

                else -> models.add(entry.attachment)
            }
        }
        setEditingNow(true)
        appendJob(
            messagesRepository.editMessage(accountId, orig, getTextBody(), models, keepForward)
                .fromIOToMain({ message -> onEditComplete(message) }) { t ->
                    setEditingNow(false)
                    showError(t)
                })
    }

    private fun onEditComplete(message: Message) {
        setEditingNow(false)
        canGoBack = true
        view?.goBackWithResult(message)
    }

    private fun setEditingNow(editingNow: Boolean) {
        this.editingNow = editingNow
        resolveProgressDialog()
    }

    private fun resolveProgressDialog() {
        if (editingNow) {
            view?.displayProgressDialog(R.string.please_wait, R.string.saving, false)
        } else {
            view?.dismissProgressDialog()
        }
    }

    override fun onAttachmentRemoveClick(index: Int, attachment: AttachmentEntry) {
        manuallyRemoveElement(index)
    }

    override fun doUploadPhotos(photos: List<LocalPhoto>, size: Int) {
        val intents = UploadUtils.createIntents(accountId, destination, photos, size, false)
        uploadManager.enqueue(intents)
    }

    override fun doUploadFile(file: String, size: Int) {
        val intents = UploadUtils.createIntents(accountId, destination, file, size, false)
        uploadManager.enqueue(intents)
    }

    fun onBackPressed(): Boolean {
        if (canGoBack) {
            return true
        }
        view?.showConfirmWithoutSavingDialog()
        return false
    }

    fun fireSavingCancelClick() {
        uploadManager.cancelAll(accountId, destination)
        canGoBack = true
        view?.goBack()
    }

    init {
        if (savedInstanceState == null) {
            setTextBody(orig.text)
            initialPopulateEntries()
        }
        appendJob(
            uploadManager[accountId, destination]
                .fromIOToMain { uploads -> onUploadsReceived(uploads) })
        appendJob(
            uploadManager.observeAdding()
                .sharedFlowToMain {
                    onUploadQueueUpdates(it) { upload ->
                        upload.accountId == accountId && destination.compareTo(upload.destination)
                    }
                })
        appendJob(
            uploadManager.observeDeleting(false)
                .sharedFlowToMain { onUploadObjectRemovedFromQueue(it) })
        appendJob(
            uploadManager.observeStatus()
                .sharedFlowToMain { onUploadStatusUpdate(it) })
        appendJob(
            uploadManager.observeProgress()
                .sharedFlowToMain { onUploadProgressUpdate(it) })
        appendJob(
            uploadManager.observeResults()
                .sharedFlowToMain { onUploadsQueueChanged(it) })
    }
}
