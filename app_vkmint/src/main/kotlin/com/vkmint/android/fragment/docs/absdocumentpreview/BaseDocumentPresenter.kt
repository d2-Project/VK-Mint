package com.vkmint.android.fragment.docs.absdocumentpreview

import android.content.Context
import android.os.Bundle
import android.view.View
import com.vkmint.android.R
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IDocsInteractor
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.model.Document
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

open class BaseDocumentPresenter<V : IBasicDocumentView>(
    accountId: Long,
    savedInstanceState: Bundle?
) : AccountDependencyPresenter<V>(accountId, savedInstanceState) {
    private val docsInteractor: IDocsInteractor = InteractorFactory.doc
    fun fireWritePermissionResolved(context: Context, view: View?) {
        onWritePermissionResolved(context, view)
    }

    protected open fun onWritePermissionResolved(context: Context, view: View?) {
        // hook for child classes
    }

    protected fun addYourself(document: Document) {
        val docId = document.id
        val ownerId = document.ownerId
        appendJob(
            docsInteractor.add(accountId, docId, ownerId, document.accessKey)
                .fromIOToMain({
                    onDocAddedSuccessfully()
                }) {
                    showError(it)
                })
    }

    protected fun delete(id: Int, ownerId: Long) {
        appendJob(
            docsInteractor.delete(accountId, id, ownerId)
                .fromIOToMain({
                    onDocDeleteSuccessfully()
                }) { t -> onDocDeleteError(t) })
    }

    private fun onDocDeleteError(t: Throwable) {
        showError(t)
    }

    private fun onDocDeleteSuccessfully() {
        showToast(R.string.deleted, true)
    }

    private fun onDocAddedSuccessfully() {
        showToast(R.string.added, true)
    }

}