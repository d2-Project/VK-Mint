package com.vkmint.android.place

import android.app.Activity
import android.app.Dialog
import android.net.Uri
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vkmint.android.R
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.Repository.owners
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.EditingPostType
import com.vkmint.android.model.Post
import com.vkmint.android.model.WallEditorAttrs
import com.vkmint.android.place.PlaceFactory.getCreatePostPlace
import com.vkmint.android.place.PlaceFactory.getEditPostPlace
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.android.util.spots.SpotsDialog
import java.lang.ref.WeakReference

object PlaceUtil {

    fun goToPostEditor(activity: Activity, accountId: Long, post: Post) {
        val dialog = createProgressDialog(activity)
        val dialogWeakReference = WeakReference<Dialog>(dialog)
        val reference = WeakReference(activity)
        val ownerId = post.ownerId
        val ids: MutableSet<Long> = HashSet()
        ids.add(accountId)
        ids.add(ownerId)
        val disposable = owners
            .findBaseOwnersDataAsBundle(accountId, ids, FetchMode.NET)
            .fromIOToMain({ owners ->
                val attrs = WallEditorAttrs(owners.getById(ownerId), owners.getById(accountId))
                val d = dialogWeakReference.get()
                d?.dismiss()
                val a = reference.get()
                if (a != null) {
                    getEditPostPlace(accountId, post, attrs).tryOpenWith(a)
                }
            }) { throwable -> safelyShowError(reference, throwable) }
        dialog.setOnCancelListener { disposable.cancel() }
        dialog.setOnDismissListener { disposable.cancel() }
    }

    private fun safelyShowError(reference: WeakReference<Activity>, throwable: Throwable) {
        val a = reference.get()
        if (a != null) {
            MaterialAlertDialogBuilder(a)
                .setTitle(R.string.error)
                .setMessage(Utils.getCauseIfRuntime(throwable).message)
                .setPositiveButton(R.string.button_ok, null)
                .show()
        }
    }

    @JvmOverloads
    fun goToPostCreation(
        activity: Activity,
        accountId: Long,
        ownerId: Long,
        @EditingPostType editingType: Int,
        input: List<AbsModel>?,
        streams: ArrayList<Uri>? = null,
        body: String? = null,
        mime: String? = null
    ) {
        val dialog = createProgressDialog(activity)
        val dialogWeakReference = WeakReference<Dialog>(dialog)
        val reference = WeakReference(activity)
        val ids: MutableSet<Long> = HashSet()
        ids.add(accountId)
        ids.add(ownerId)
        val disposable = owners
            .findBaseOwnersDataAsBundle(accountId, ids, FetchMode.NET)
            .fromIOToMain({ owners ->
                val attrs = WallEditorAttrs(owners.getById(ownerId), owners.getById(accountId))
                val d = dialogWeakReference.get()
                d?.dismiss()
                val a = reference.get()
                if (a != null) {
                    getCreatePostPlace(
                        accountId,
                        ownerId,
                        editingType,
                        input,
                        attrs,
                        streams,
                        body,
                        mime
                    ).tryOpenWith(a)
                }
            }) { throwable -> safelyShowError(reference, throwable) }
        dialog.setOnCancelListener { disposable.cancel() }
        dialog.setOnDismissListener { disposable.cancel() }
    }

    private fun createProgressDialog(activity: Activity): AlertDialog {
        val dialog = SpotsDialog.Builder().setContext(activity)
            .setMessage(activity.getString(R.string.message_obtaining_owner_information))
            .setCancelable(true).build()
        dialog.show()
        return dialog
    }
}