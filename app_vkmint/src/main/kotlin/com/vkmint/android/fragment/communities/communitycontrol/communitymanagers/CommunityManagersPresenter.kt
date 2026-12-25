package com.vkmint.android.fragment.communities.communitycontrol.communitymanagers

import android.os.Bundle
import com.vkmint.android.Includes.networkInterfaces
import com.vkmint.android.Includes.stores
import com.vkmint.android.R
import com.vkmint.android.api.Fields
import com.vkmint.android.api.model.VKApiCommunity
import com.vkmint.android.domain.Repository.owners
import com.vkmint.android.domain.impl.GroupSettingsInteractor
import com.vkmint.android.domain.interfaces.IGroupSettingsInteractor
import com.vkmint.android.domain.mappers.Dto2Model.transformUser
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.model.Community
import com.vkmint.android.model.ContactInfo
import com.vkmint.android.model.Manager
import com.vkmint.android.model.Owner
import com.vkmint.android.model.User
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.sharedFlowToMain
import kotlinx.coroutines.flow.filter

class CommunityManagersPresenter(
    accountId: Long,
    private val groupId: Community,
    savedInstanceState: Bundle?
) :
    AccountDependencyPresenter<ICommunityManagersView>(accountId, savedInstanceState) {
    private val data: MutableList<Manager> = ArrayList()
    private val interactor: IGroupSettingsInteractor =
        GroupSettingsInteractor(networkInterfaces, stores.owners(), owners)
    private var loadingNow = false
    private fun onManagerActionReceived(manager: Manager) {
        val index =
            Utils.findIndexByPredicate(data) { m -> m.user?.getOwnerObjectId() == manager.user?.getOwnerObjectId() }
        val removing = manager.role.isNullOrEmpty()
        if (index != -1) {
            if (removing) {
                data.removeAt(index)
                view?.notifyItemRemoved(
                    index
                )
            } else {
                data[index] = manager
                view?.notifyItemChanged(
                    index
                )
            }
        } else {
            if (!removing) {
                data.add(0, manager)
                view?.notifyItemAdded(
                    0
                )
            }
        }
    }

    private fun findByIdU(contacts: List<ContactInfo>, user_id: Long): ContactInfo? {
        for (element in contacts) {
            if (element.userId == user_id) {
                return element
            }
        }
        return null
    }

    private fun onContactsReceived(contacts: List<ContactInfo>) {
        val Ids: MutableList<Long> = ArrayList(contacts.size)
        for (it in contacts) Ids.add(it.userId)
        appendJob(
            networkInterfaces.vkDefault(accountId).users()
                .get(Ids, null, Fields.FIELDS_BASE_USER, null)
                .fromIOToMain({
                    val managers: MutableList<Manager> = ArrayList(it.size)
                    for (user in it) {
                        val contact = findByIdU(contacts, user.id)
                        val manager = Manager(transformUser(user), user.role)
                        if (contact != null) {
                            manager.setDisplayAsContact(true).setContactInfo(contact)
                        }
                        managers.add(manager)
                        onDataReceived(managers)
                    }
                }) { throwable -> onRequestError(throwable) })
    }

    private fun requestContacts() {
        appendJob(
            interactor.getContacts(accountId, groupId.id)
                .fromIOToMain({ contacts -> onContactsReceived(contacts) }) { throwable ->
                    onRequestError(
                        throwable
                    )
                })
    }

    private fun requestData() {
        setLoadingNow(true)
        if (groupId.adminLevel < VKApiCommunity.AdminLevel.ADMIN) {
            requestContacts()
            return
        }
        appendJob(
            interactor.getManagers(accountId, groupId.id)
                .fromIOToMain({ managers -> onDataReceived(managers) }) { throwable ->
                    onRequestError(
                        throwable
                    )
                })
    }

    override fun onGuiCreated(viewHost: ICommunityManagersView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(data)
    }

    private fun setLoadingNow(loadingNow: Boolean) {
        this.loadingNow = loadingNow
        resolveRefreshingView()
    }

    override fun onGuiResumed() {
        super.onGuiResumed()
        resolveRefreshingView()
    }

    private fun resolveRefreshingView() {
        resumedView?.displayRefreshing(
            loadingNow
        )
    }

    private fun onRequestError(throwable: Throwable) {
        setLoadingNow(false)
        showError(
            throwable
        )
    }

    private fun onDataReceived(managers: List<Manager>) {
        setLoadingNow(false)
        data.clear()
        data.addAll(managers)
        view?.notifyDataSetChanged()
    }

    fun fireRefresh() {
        requestData()
    }

    fun fireManagerClick(manager: Manager) {
        view?.goToManagerEditing(
            accountId,
            groupId.id,
            manager
        )
    }

    fun fireRemoveClick(manager: Manager) {
        val user = manager.user ?: return
        appendJob(
            interactor.editManager(
                accountId,
                groupId.id,
                user,
                null,
                false,
                null,
                null,
                null
            )
                .fromIOToMain({ onRemoveComplete() }) { throwable ->
                    onRemoveError(
                        throwable
                    )
                })
    }

    private fun onRemoveError(throwable: Throwable) {
        throwable.printStackTrace()
        showError(throwable)
    }

    private fun onRemoveComplete() {
        view?.customToast?.showToastSuccessBottom(
            R.string.deleted
        )
    }

    fun fireButtonAddClick() {
        view?.startSelectProfilesActivity(
            accountId,
            groupId.id
        )
    }

    fun fireProfilesSelected(owners: ArrayList<Owner>) {
        val users = ArrayList<User>()
        for (i in owners) {
            if (i is User) {
                users.add(i)
            }
        }
        if (users.nonNullNoEmpty()) {
            view?.startAddingUsersToManagers(
                accountId,
                groupId.id,
                users
            )
        }
    }

    init {
        appendJob(
            stores
                .owners()
                .observeManagementChanges()
                .filter { it.first == groupId.id }
                .sharedFlowToMain { pair -> onManagerActionReceived(pair.second) })
        requestData()
    }
}