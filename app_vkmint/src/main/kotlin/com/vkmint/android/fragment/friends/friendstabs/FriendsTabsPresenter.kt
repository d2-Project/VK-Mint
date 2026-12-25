package com.vkmint.android.fragment.friends.friendstabs

import android.os.Bundle
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.Repository.owners
import com.vkmint.android.domain.interfaces.IOwnersRepository
import com.vkmint.android.domain.interfaces.IRelationshipInteractor
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.FriendsCounters
import com.vkmint.android.model.Owner
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class FriendsTabsPresenter(
    accountId: Long,
    private val userId: Long,
    counters: FriendsCounters?,
    savedInstanceState: Bundle?
) : AccountDependencyPresenter<IFriendsTabsView>(accountId, savedInstanceState) {
    private val relationshipInteractor: IRelationshipInteractor =
        InteractorFactory.relationship
    private val ownersRepository: IOwnersRepository = owners
    private var counters: FriendsCounters? = null
    private var owner: Owner? = null
    private fun requestOwnerInfo() {
        appendJob(
            ownersRepository.getBaseOwnerInfo(
                accountId,
                userId,
                FetchMode.ANY
            )
                .fromIOToMain { owner -> onOwnerInfoReceived(owner) })
    }

    fun fireFriendsBirthday() {
        view?.onFriendsBirthday(accountId, userId)
    }

    fun isMe(): Boolean {
        return accountId == userId
    }

    private fun onOwnerInfoReceived(owner: Owner) {
        this.owner = owner
        view?.displayUserNameAtToolbar(
            owner.fullName
        )
    }

    private fun requestCounters() {
        appendJob(
            relationshipInteractor.getFriendsCounters(accountId, userId)
                .fromIOToMain({ counters -> onCountersReceived(counters) }) { t ->
                    onCountersGetError(
                        t
                    )
                })
    }

    override fun onGuiResumed() {
        super.onGuiResumed()
        view?.setDrawerFriendsSectionSelected(
            userId == accountId
        )
    }

    private fun onCountersGetError(t: Throwable) {
        view?.displayCounters(
            counters ?: FriendsCounters(0, 0, 0, 0)
        )
        showError(t)
    }

    private fun onCountersReceived(counters: FriendsCounters) {
        this.counters = counters
        view?.displayCounters(
            counters
        )
    }

    override fun onGuiCreated(viewHost: IFriendsTabsView) {
        super.onGuiCreated(viewHost)
        viewHost.configTabs(accountId, userId, userId != accountId)
        viewHost.displayCounters(counters ?: FriendsCounters(0, 0, 0, 0))
    }

    companion object {
        private const val SAVE_COUNTERS = "save_counters"
    }

    init {
        if (savedInstanceState != null) {
            this.counters = savedInstanceState.getParcelableCompat(SAVE_COUNTERS)
        } else {
            this.counters = counters
        }
        if (this.counters == null) {
            this.counters = FriendsCounters(0, 0, 0, 0)
            requestCounters()
        }
        if (owner == null && userId != accountId) {
            requestOwnerInfo()
        }
    }
}