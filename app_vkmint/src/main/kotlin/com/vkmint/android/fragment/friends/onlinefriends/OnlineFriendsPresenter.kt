package com.vkmint.android.fragment.friends.onlinefriends

import android.os.Bundle
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IRelationshipInteractor
import com.vkmint.android.fragment.absownerslist.ISimpleOwnersView
import com.vkmint.android.fragment.absownerslist.SimpleOwnersPresenter
import com.vkmint.android.model.User
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class OnlineFriendsPresenter(
    accountId: Long,
    private val userId: Long,
    savedInstanceState: Bundle?
) :
    SimpleOwnersPresenter<ISimpleOwnersView>(accountId, savedInstanceState) {
    private val relationshipInteractor: IRelationshipInteractor =
        InteractorFactory.relationship
    private val actualDataDisposable = CompositeJob()
    private var endOfContent = false
    private var actualDataLoading = false
    private var doLoadTabs = false
    private var offset = 0
    private fun resolveRefreshingView() {
        resumedView?.displayRefreshing(
            actualDataLoading
        )
    }

    override fun onGuiResumed() {
        super.onGuiResumed()
        resolveRefreshingView()
        doLoadTabs = if (doLoadTabs) {
            return
        } else {
            true
        }
        offset = 0
        requestActualData()
    }

    private fun requestActualData() {
        actualDataLoading = true
        resolveRefreshingView()
        actualDataDisposable.add(
            relationshipInteractor.getOnlineFriends(
                accountId,
                userId,
                200,
                offset
            )
                .fromIOToMain({ users -> onDataReceived(users) }) { t ->
                    onDataGetError(
                        t
                    )
                })
    }

    private fun onDataGetError(t: Throwable) {
        actualDataLoading = false
        resolveRefreshingView()
        showError(t)
    }

    private fun onDataReceived(users: List<User>) {
        actualDataLoading = false
        endOfContent = users.isEmpty()
        if (offset == 0) {
            data.clear()
            data.addAll(users)
            view?.notifyDataSetChanged()
        } else {
            val sizeBefore = data.size
            data.addAll(users)
            view?.notifyDataAdded(
                sizeBefore,
                users.size
            )
        }
        resolveRefreshingView()
        offset += 200
    }

    override fun onUserScrolledToEnd() {
        if (!endOfContent && !actualDataLoading && offset > 0) {
            requestActualData()
        }
    }

    override fun onUserRefreshed() {
        actualDataDisposable.clear()
        offset = 0
        requestActualData()
    }

    override fun onDestroyed() {
        actualDataDisposable.cancel()
        super.onDestroyed()
    }

}