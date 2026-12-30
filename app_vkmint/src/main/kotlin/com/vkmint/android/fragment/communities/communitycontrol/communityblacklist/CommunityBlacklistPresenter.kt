package com.vkmint.android.fragment.communities.communitycontrol.communityblacklist

import android.os.Bundle
import com.vkmint.android.Includes.networkInterfaces
import com.vkmint.android.Includes.stores
import com.vkmint.android.R
import com.vkmint.android.db.model.BanAction
import com.vkmint.android.domain.Repository.owners
import com.vkmint.android.domain.impl.GroupSettingsInteractor
import com.vkmint.android.domain.interfaces.IGroupSettingsInteractor
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.fragment.search.nextfrom.IntNextFrom
import com.vkmint.android.model.Banned
import com.vkmint.android.model.Owner
import com.vkmint.android.model.User
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.util.Utils.findIndexByPredicate
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import kotlinx.coroutines.flow.filter

class CommunityBlacklistPresenter(
    accountId: Long,
    private val groupId: Long,
    savedInstanceState: Bundle?
) : AccountDependencyPresenter<ICommunityBlacklistView>(accountId, savedInstanceState) {
    private val data: MutableList<Banned> = ArrayList()
    private val groupSettingsInteractor: IGroupSettingsInteractor
    private var loadingNow = false
    private var moreStartFrom: IntNextFrom
    private var endOfContent = false
    private fun onBanActionReceived(action: BanAction) {
        if (action.isBan) {
            //refresh data
            requestDataAtStart()
        } else {
            val index = findIndexByPredicate(
                data
            ) { it.banned.ownerId == action.ownerId }
            if (index != -1) {
                data.removeAt(index)
                view?.notifyItemRemoved(
                    index
                )
            }
        }
    }

    private fun setLoadingNow(loadingNow: Boolean) {
        this.loadingNow = loadingNow
        resolveRefreshingView()
    }

    private fun resolveRefreshingView() {
        view?.displayRefreshing(
            loadingNow
        )
    }

    private fun requestDataAtStart() {
        request(IntNextFrom(0))
    }

    private fun request(startFrom: IntNextFrom) {
        if (loadingNow) return
        setLoadingNow(true)
        appendJob(
            groupSettingsInteractor.getBanned(accountId, groupId, startFrom, COUNT)
                .fromIOToMain(
                    { (val first, val second) ->
                        onBannedUsersReceived(
                            startFrom,
                            second,
                            first
                        )
                    }
                ) { throwable -> onRequqestError(throwable) })
    }

    override fun onGuiCreated(viewHost: ICommunityBlacklistView) {
        super.onGuiCreated(viewHost)
        viewHost.diplayData(data)
    }

    private fun onRequqestError(throwable: Throwable) {
        setLoadingNow(false)
        throwable.printStackTrace()
        showError(throwable)
    }

    private fun onBannedUsersReceived(
        startFrom: IntNextFrom,
        nextFrom: IntNextFrom,
        users: List<Banned>
    ) {
        endOfContent = users.isEmpty()
        moreStartFrom = nextFrom
        if (startFrom.offset != 0) {
            val startSize = data.size
            data.addAll(users)
            view?.notifyItemsAdded(
                startSize,
                users.size
            )
        } else {
            data.clear()
            data.addAll(users)
            view?.notifyDataSetChanged()
        }
        setLoadingNow(false)
    }

    fun fireRefresh() {
        requestDataAtStart()
    }

    fun fireBannedClick(banned: Banned) {
        view?.openBanEditor(
            accountId,
            groupId,
            banned
        )
    }

    fun fireAddClick() {
        view?.startSelectProfilesActivity(
            accountId,
            groupId
        )
    }

    fun fireAddToBanUsersSelected(owners: ArrayList<Owner>) {
        val users = ArrayList<User>()
        for (i in owners) {
            if (i is User) {
                users.add(i)
            }
        }
        if (users.nonNullNoEmpty()) {
            view?.addUsersToBan(
                accountId,
                groupId,
                users
            )
        }
    }

    fun fireBannedRemoveClick(banned: Banned) {
        appendJob(
            groupSettingsInteractor
                .unban(accountId, groupId, banned.banned.ownerId)
                .fromIOToMain({ onUnbanComplete() }) { throwable ->
                    onUnbanError(
                        throwable
                    )
                })
    }

    private fun onUnbanComplete() {
        view?.customToast?.showToastSuccessBottom(
            R.string.deleted
        )
    }

    private fun onUnbanError(throwable: Throwable) {
        showError(
            throwable
        )
    }

    private fun canLoadMore(): Boolean {
        return !endOfContent && !loadingNow && data.nonNullNoEmpty() && moreStartFrom.offset > 0
    }

    fun fireScrollToBottom() {
        if (canLoadMore()) {
            request(moreStartFrom)
        }
    }

    companion object {
        private const val COUNT = 20
    }

    init {
        moreStartFrom = IntNextFrom(0)
        val networker = networkInterfaces
        val repository = stores.owners()
        groupSettingsInteractor = GroupSettingsInteractor(networker, repository, owners)
        appendJob(
            repository.observeBanActions()
                .filter { it.groupId == groupId }
                .sharedFlowToMain { onBanActionReceived(it) })
        requestDataAtStart()
    }
}