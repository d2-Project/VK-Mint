package com.vkmint.android.fragment.base

import android.os.Bundle
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.vkmint.android.Constants
import com.vkmint.android.Extra
import com.vkmint.android.Includes.provideApplicationContext
import com.vkmint.android.dialog.BottomSheetErrorDialog
import com.vkmint.android.fragment.base.compat.AbsMvpDialogFragment
import com.vkmint.android.fragment.base.core.AbsPresenter
import com.vkmint.android.fragment.base.core.IErrorView
import com.vkmint.android.fragment.base.core.IMvpView
import com.vkmint.android.fragment.base.core.IProgressView
import com.vkmint.android.fragment.base.core.IToastView
import com.vkmint.android.service.ErrorLocalizer.localizeThrowable
import com.vkmint.android.util.Utils
import com.vkmint.android.util.spots.SpotsDialog
import com.vkmint.common.util.toast.AbsCustomToast
import com.vkmint.common.util.toast.CustomToast
import java.net.SocketTimeoutException
import java.net.UnknownHostException

abstract class BaseMvpDialogFragment<P : AbsPresenter<V>, V : IMvpView> :
    AbsMvpDialogFragment<P, V>(), IMvpView, IProgressView, IErrorView, IToastView {
    private var mLoadingProgressDialog: AlertDialog? = null
    override fun showError(errorText: String?) {
        if (isAdded) {
            customToast?.showToastError(errorText)
        }
    }

    override fun showError(@StringRes titleTes: Int, vararg params: Any?) {
        if (isAdded) {
            showError(getString(titleTes, *params))
        }
    }

    override fun showThrowable(throwable: Throwable?) {
        if (isAdded) {
            customToast?.showToastThrowable(throwable)
        }
    }

    override fun showBottomSheetError(title: String?, description: String?) {
        if (isResumed) {
            val dialog = BottomSheetErrorDialog()
            val bundle = Bundle()
            bundle.putString(Extra.TITLE, title)
            bundle.putString(Extra.DATA, description)
            dialog.arguments = bundle
            dialog.show(parentFragmentManager, "BottomSheetErrorDialog")
        }
    }

    override fun showBottomSheetError(throwable: Throwable?) {
        var pThrowable = throwable ?: return
        pThrowable = Utils.getCauseIfRuntime(pThrowable)
        if (Constants.IS_DEBUG) {
            pThrowable.printStackTrace()
        }
        if (isResumed) {
            val text = StringBuilder()
            if (pThrowable !is SocketTimeoutException && pThrowable !is UnknownHostException) {
                for (stackTraceElement in pThrowable.stackTrace) {
                    text.append("    ")
                    text.append(stackTraceElement)
                    text.append("\r\n")
                }
            }

            var stackTraceString = text.toString()
            if (stackTraceString.length > 500) {
                val disclaimer = " [stack trace too large]"
                stackTraceString = stackTraceString.take(500 - disclaimer.length) + disclaimer
            }

            showBottomSheetError(
                localizeThrowable(provideApplicationContext(), pThrowable),
                stackTraceString
            )
        }
    }

    override fun displayProgressDialog(
        @StringRes title: Int,
        @StringRes message: Int,
        cancelable: Boolean
    ) {
        dismissProgressDialog()
        mLoadingProgressDialog = SpotsDialog.Builder().setContext(requireActivity())
            .setMessage(getString(title) + ": " + getString(message)).setCancelable(cancelable)
            .build()
        mLoadingProgressDialog?.show()
    }

    override fun dismissProgressDialog() {
        runCatching {
            if (mLoadingProgressDialog?.isShowing == true) {
                mLoadingProgressDialog?.cancel()
            }
        }
        mLoadingProgressDialog = null
    }

    override fun onDestroyView() {
        dismissProgressDialog()
        super.onDestroyView()
    }

    override val customToast: AbsCustomToast?
        get() = if (isAdded) {
            CustomToast.createCustomToast(requireActivity(), view)
        } else null
}
