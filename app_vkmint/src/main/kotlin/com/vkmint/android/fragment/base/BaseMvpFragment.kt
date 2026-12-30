package com.vkmint.android.fragment.base

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.vkmint.android.Constants
import com.vkmint.android.Extra
import com.vkmint.android.Includes.provideApplicationContext
import com.vkmint.android.activity.ActivityUtils
import com.vkmint.android.dialog.BottomSheetErrorDialog
import com.vkmint.android.fragment.base.compat.AbsMvpFragment
import com.vkmint.android.fragment.base.core.AbsPresenter
import com.vkmint.android.fragment.base.core.IErrorView
import com.vkmint.android.fragment.base.core.IMvpView
import com.vkmint.android.fragment.base.core.IProgressView
import com.vkmint.android.fragment.base.core.IToastView
import com.vkmint.android.fragment.base.core.IToolbarView
import com.vkmint.android.service.ErrorLocalizer.localizeThrowable
import com.vkmint.android.util.Utils
import com.vkmint.android.util.ViewUtils
import com.vkmint.android.util.spots.SpotsDialog
import com.vkmint.common.util.toast.AbsCustomToast
import com.vkmint.common.util.toast.CustomToast
import java.net.SocketTimeoutException
import java.net.UnknownHostException

abstract class BaseMvpFragment<P : AbsPresenter<V>, V : IMvpView> : AbsMvpFragment<P, V>(),
    IMvpView, IProgressView, IErrorView, IToastView, IToolbarView {
    private var mLoadingProgressDialog: AlertDialog? = null
    protected fun hasHideToolbarExtra(): Boolean {
        return arguments?.getBoolean(EXTRA_HIDE_TOOLBAR) == true
    }

    override fun showError(errorText: String?) {
        if (isAdded) {
            customToast?.showToastError(errorText)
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

    override val customToast: AbsCustomToast?
        get() = if (isAdded) {
            CustomToast.createCustomToast(requireActivity(), view)
        } else null

    override fun showError(@StringRes titleTes: Int, vararg params: Any?) {
        if (isAdded) {
            showError(getString(titleTes, *params))
        }
    }

    override fun setToolbarSubtitle(subtitle: String?) {
        ActivityUtils.setToolbarSubtitle(this, subtitle)
    }

    override fun setToolbarTitle(title: String?) {
        ActivityUtils.setToolbarTitle(this, title)
    }

    protected fun styleSwipeRefreshLayoutWithCurrentTheme(
        swipeRefreshLayout: SwipeRefreshLayout?,
        needToolbarOffset: Boolean
    ) {
        ViewUtils.setupSwipeRefreshLayoutWithCurrentTheme(
            requireActivity(),
            swipeRefreshLayout,
            needToolbarOffset
        )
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

    companion object {
        const val EXTRA_HIDE_TOOLBAR = "extra_hide_toolbar"

        fun safelySetChecked(button: CompoundButton?, checked: Boolean) {
            button?.isChecked = checked
        }

        fun safelySetText(target: TextView?, text: String?) {
            target?.text = text
        }

        fun safelySetText(target: TextView?, @StringRes text: Int) {
            target?.setText(text)
        }

        fun safelySetVisibleOrGone(target: ViewGroup?, visible: Boolean) {
            target?.visibility = if (visible) View.VISIBLE else View.GONE
        }

        fun safelySetVisibleOrGoneView(target: View?, visible: Boolean) {
            target?.visibility = if (visible) View.VISIBLE else View.GONE
        }
    }
}
