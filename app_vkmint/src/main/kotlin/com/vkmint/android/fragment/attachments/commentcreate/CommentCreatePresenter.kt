package com.vkmint.android.fragment.attachments.commentcreate

import android.os.Bundle
import com.vkmint.android.Includes
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.domain.interfaces.IAttachmentsRepository
import com.vkmint.android.domain.interfaces.IAttachmentsRepository.IAddEvent
import com.vkmint.android.domain.interfaces.IAttachmentsRepository.IBaseEvent
import com.vkmint.android.domain.interfaces.IAttachmentsRepository.IRemoveEvent
import com.vkmint.android.fragment.attachments.absattachmentsedit.AbsAttachmentsEditPresenter
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.AttachmentEntry
import com.vkmint.android.model.LocalPhoto
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.upload.UploadDestination
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.removeIf
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.zip

class CommentCreatePresenter(
    accountId: Long,
    commentDbid: Int,
    sourceOwnerId: Long,
    body: String?,
    savedInstanceState: Bundle?
) : AbsAttachmentsEditPresenter<ICreateCommentView>(accountId, savedInstanceState) {
    private val commentId: Int = commentDbid
    private val destination: UploadDestination =
        UploadDestination.forComment(commentId, sourceOwnerId)
    private val attachmentsRepository: IAttachmentsRepository = Includes.attachmentsRepository
    private fun filterAttachEvents(event: IBaseEvent): Boolean {
        return event.accountId == accountId && event.attachToDbId == commentId && event.attachmentFor == AttachmentFor.COMMENT
    }

    private fun handleAttachmentRemoving(event: IRemoveEvent) {
        if (removeIf(
                data
            ) {
                it.attachment.getAttachmentKey() == event.attachmentKey
            }
        ) {
            safeNotifyDataSetChanged()
        }
    }

    private fun handleAttachmentsAdding(event: IAddEvent) {
        addAll(event.attachments)
    }

    private fun addAll(dtos: List<AbsModel>) {
        val size = data.size
        for (dto in dtos) {
            data.add(AttachmentEntry(true, dto).setStored(true))
        }
        safelyNotifyItemsAdded(size, dtos.size)
    }

    private fun attachmentsSingle(): Flow<List<AttachmentEntry>> {
        return attachmentsRepository
            .getAttachments(
                accountId = accountId,
                attachmentFor = AttachmentFor.COMMENT,
                attachToDbId = commentId,
                attachToElement = null
            )
            .map { createFrom(it, true) }
    }

    private fun uploadsSingle(): Flow<List<AttachmentEntry>> {
        return uploadManager[accountId, destination]
            .map { u ->
                createFrom(
                    u
                )
            }
    }

    private fun loadAttachments() {
        appendJob(
            attachmentsSingle()
                .zip(uploadsSingle()) { first, second ->
                    combine(
                        first, second
                    )
                }
                .fromIOToMain({ onAttachmentsRestored(it) }) { it.printStackTrace() })
    }

    private fun onAttachmentsRestored(entries: List<AttachmentEntry>) {
        data.addAll(entries)
        if (entries.nonNullNoEmpty()) {
            safeNotifyDataSetChanged()
        }
    }

    override fun onAttachmentRemoveClick(index: Int, attachment: AttachmentEntry) {
        if (attachment.stored) {
            attachmentsRepository.remove(
                accountId = accountId,
                attachmentFor = AttachmentFor.COMMENT,
                attachmentKey = attachment.attachment.getAttachmentKey(),
                attachToDbId = commentId,
                attachToElement = null
            ).hiddenIO()
            // из списка не удаляем, так как удаление из репозитория "слушается"
            // (будет удалено асинхронно и после этого удалится из списка)
        } else {
            // такого в комментах в принципе быть не может !!!
            manuallyRemoveElement(index)
        }
    }

    override fun onModelsAdded(models: List<AbsModel>) {
        attachmentsRepository.attach(
            accountId = accountId,
            attachmentFor = AttachmentFor.COMMENT,
            attachToDbId = commentId,
            attachToElement = null,
            models = models
        ).hiddenIO()
    }

    override fun doUploadPhotos(photos: List<LocalPhoto>, size: Int) {
        uploadManager.enqueue(UploadUtils.createIntents(accountId, destination, photos, size, true))
    }

    override fun doUploadFile(file: String, size: Int) {
        uploadManager.enqueue(UploadUtils.createIntents(accountId, destination, file, size, true))
    }

    override fun onGuiCreated(viewHost: ICreateCommentView) {
        super.onGuiCreated(viewHost)
        resolveButtonsVisibility()
    }

    private fun resolveButtonsVisibility() {
        view?.setSupportedButtons(
            photo = true,
            audio = true,
            video = true,
            doc = true,
            poll = false,
            timer = false
        )
    }

    private fun returnDataToParent() {
        view?.returnDataToParent(
            getTextBody()
        )
    }

    fun fireReadyClick() {
        view?.goBack()
    }

    fun onBackPressed(): Boolean {
        returnDataToParent()
        return true
    }

    init {
        if (savedInstanceState == null) {
            setTextBody(body)
        }
        appendJob(
            uploadManager.observeAdding()
                .sharedFlowToMain { it -> onUploadQueueUpdates(it) { destination.compareTo(it.destination) } })
        appendJob(
            uploadManager.observeStatus()
                .sharedFlowToMain {
                    onUploadStatusUpdate(
                        it
                    )
                })
        appendJob(
            uploadManager.observeProgress()
                .sharedFlowToMain { onUploadProgressUpdate(it) })
        appendJob(
            uploadManager.observeDeleting(true)
                .sharedFlowToMain {
                    onUploadObjectRemovedFromQueue(
                        it
                    )
                })
        appendJob(
            attachmentsRepository.observeAdding()
                .filter { filterAttachEvents(it) }
                .sharedFlowToMain { handleAttachmentsAdding(it) })
        appendJob(
            attachmentsRepository.observeRemoving()
                .filter { filterAttachEvents(it) }
                .sharedFlowToMain { handleAttachmentRemoving(it) })
        loadAttachments()
    }
}
