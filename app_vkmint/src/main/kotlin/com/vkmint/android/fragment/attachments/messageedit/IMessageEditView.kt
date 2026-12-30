package com.vkmint.android.fragment.attachments.messageedit

import com.vkmint.android.fragment.attachments.absattachmentsedit.IBaseAttachmentsEditView
import com.vkmint.android.fragment.base.core.IProgressView
import com.vkmint.android.model.Message

interface IMessageEditView : IBaseAttachmentsEditView, IProgressView {
    fun goBackWithResult(message: Message?)
    fun showConfirmWithoutSavingDialog()
    fun goBack()
}
