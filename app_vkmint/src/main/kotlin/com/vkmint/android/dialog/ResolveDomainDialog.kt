package com.vkmint.android.dialog

import android.app.Dialog
import android.os.Bundle
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.dialog.base.AccountDependencyDialogFragment
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IUtilsInteractor
import com.vkmint.android.model.Owner
import com.vkmint.android.place.PlaceFactory.getExternalLinkPlace
import com.vkmint.android.place.PlaceFactory.getOwnerWallPlace
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.android.util.spots.SpotsDialog

class ResolveDomainDialog : AccountDependencyDialogFragment() {
    private var mAccountId = 0L
    private var url: String? = null
    private var domain: String? = null
    private var mUtilsInteractor: IUtilsInteractor? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mAccountId = requireArguments().getLong(Extra.ACCOUNT_ID)
        mUtilsInteractor = InteractorFactory.utils
        url = requireArguments().getString(Extra.URL)
        domain = requireArguments().getString(Extra.DOMAIN)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val progressDialog = SpotsDialog.Builder().setContext(requireActivity())
            .setMessage(getString(R.string.please_wait)).setCancelable(true).setCancelListener(this)
            .build()
        request()
        return progressDialog
    }

    private fun request() {
        appendJob(
            (mUtilsInteractor ?: return).resolveDomain(mAccountId, domain)
                .fromIOToMain({ onResolveResult(it) }) {
                    onResolveError()
                })
    }

    private fun onResolveError() {
        url?.let {
            getExternalLinkPlace(mAccountId, it).tryOpenWith(requireActivity())
        }
        dismissAllowingStateLoss()
    }

    private fun onResolveResult(owner: Owner?) {
        if (owner == null) {
            getExternalLinkPlace(accountId, url ?: return).tryOpenWith(requireActivity())
        } else {
            getOwnerWallPlace(
                mAccountId,
                owner
            ).tryOpenWith(requireActivity())
        }
        dismissAllowingStateLoss()
    }

    companion object {
        fun buildArgs(aid: Long, url: String?, domain: String?): Bundle {
            val args = Bundle()
            args.putLong(Extra.ACCOUNT_ID, aid)
            args.putString(Extra.URL, url)
            args.putString(Extra.DOMAIN, domain)
            return args
        }

        fun newInstance(aid: Long, url: String?, domain: String?): ResolveDomainDialog {
            return newInstance(buildArgs(aid, url, domain))
        }

        fun newInstance(args: Bundle?): ResolveDomainDialog {
            val domainDialog = ResolveDomainDialog()
            domainDialog.arguments = args
            return domainDialog
        }
    }
}