package com.vkmint.android.domain.impl

import android.content.Context
import com.vkmint.android.api.Fields
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.RefreshToken
import com.vkmint.android.api.model.VKApiConversation
import com.vkmint.android.api.model.VKApiProcessAuthCode
import com.vkmint.android.api.model.VKApiProfileInfo
import com.vkmint.android.api.model.VKApiUser
import com.vkmint.android.api.model.response.PushSettingsResponse.ConversationsPush.ConversationPushItem
import com.vkmint.android.db.impl.ContactsUtils
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.interfaces.IAccountsInteractor
import com.vkmint.android.domain.interfaces.IBlacklistRepository
import com.vkmint.android.domain.interfaces.IOwnersRepository
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.model.Account
import com.vkmint.android.model.BannedPart
import com.vkmint.android.model.Community
import com.vkmint.android.model.ContactConversation
import com.vkmint.android.model.Owner
import com.vkmint.android.model.Peer
import com.vkmint.android.model.User
import com.vkmint.android.settings.ISettings.IAccountsSettings
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils
import com.vkmint.android.util.Utils.listEmptyIfNull
import com.vkmint.common.util.coroutines.CoroutinesUtils.andThen
import com.vkmint.common.util.coroutines.CoroutinesUtils.checkInt
import com.vkmint.common.util.coroutines.CoroutinesUtils.delayedFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.ignoreElement
import com.vkmint.common.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.single
import kotlin.time.Duration.Companion.milliseconds

class AccountsInteractor(
    private val networker: INetworker,
    private val settings: IAccountsSettings,
    private val blacklistRepository: IBlacklistRepository,
    private val ownersRepository: IOwnersRepository
) : IAccountsInteractor {
    override fun getBanned(accountId: Long, count: Int, offset: Int): Flow<BannedPart> {
        return networker.vkDefault(accountId)
            .account()
            .getBanned(count, offset, Fields.FIELDS_BASE_OWNER)
            .map { items ->
                val owners = Dto2Model.transformOwners(items.profiles, items.groups)
                val result = ArrayList<Owner>(owners.size)
                for (i in items.items.orEmpty()) {
                    val ip = Utils.findIndexById(owners, i)
                    if (ip < 0) {
                        continue
                    }
                    result.add(owners[ip])
                }
                BannedPart(result)
            }
    }

    @Suppress("RETURN_VALUE_NOT_USED")
    override fun banOwners(accountId: Long, owners: Collection<Owner>): Flow<Boolean> {
        return flow {
            for (owner in owners) {
                val s = networker.vkDefault(accountId)
                    .account()
                    .ban(owner.ownerId).checkInt().single()
                if (s) {
                    delay(1000.milliseconds) // чтобы не дергало UI
                    blacklistRepository.fireAdd(accountId, owner).single()
                }
            }
            emit(true)
        }
    }

    override fun unbanOwner(accountId: Long, ownerId: Long): Flow<Boolean> {
        return networker.vkDefault(accountId)
            .account()
            .unban(ownerId)
            .delayedFlow(1000) // чтобы не дергало UI
            .ignoreElement()
            .andThen(blacklistRepository.fireRemove(accountId, ownerId))
    }

    override fun changeStatus(accountId: Long, status: String?): Flow<Boolean> {
        return networker.vkDefault(accountId)
            .status()
            .set(status, null)
            .flatMapConcat {
                ownersRepository.handleStatusChange(
                    accountId,
                    accountId,
                    status
                )
            }
    }

    override fun refreshToken(
        accountId: Long,
        receipt: String?,
        receipt2: String?,
        nonce: String?,
        timestamp: Long?
    ): Flow<RefreshToken> {
        return networker.vkDefault(accountId)
            .account()
            .refreshToken(receipt, receipt2, nonce, timestamp)
    }

    override fun getExchangeToken(
        accountId: Long
    ): Flow<RefreshToken> {
        return networker.vkDefault(accountId)
            .account()
            .getExchangeToken()
    }

    override fun setOffline(accountId: Long): Flow<Boolean> {
        return networker.vkDefault(accountId)
            .account()
            .setOffline()
    }

    override fun setOnline(accountId: Long): Flow<Boolean> {
        return networker.vkDefault(accountId)
            .account()
            .setOnline()
    }

    override fun getProfileInfo(accountId: Long): Flow<VKApiProfileInfo> {
        return networker.vkDefault(accountId)
            .account()
            .profileInfo
    }

    override fun getPushSettings(accountId: Long): Flow<List<ConversationPushItem>> {
        return networker.vkDefault(accountId)
            .account()
            .pushSettings.map { it.pushSettings }
    }

    override fun saveProfileInfo(
        accountId: Long,
        first_name: String?,
        last_name: String?,
        maiden_name: String?,
        screen_name: String?,
        bdate: String?,
        home_town: String?,
        sex: Int?
    ): Flow<Int> {
        return networker.vkDefault(accountId)
            .account()
            .saveProfileInfo(first_name, last_name, maiden_name, screen_name, bdate, home_town, sex)
            .map { t -> t.status }
    }

    override fun getAll(refresh: Boolean): Flow<List<Account>> {
        return flow {
            val tmpIds: Collection<Long> = settings.registered
            val ids: Collection<Long> = if (!Settings.get().security().IsShow_hidden_accounts) {
                val lst = ArrayList<Long>()
                for (i in tmpIds) {
                    if (!Utils.isHiddenAccount(i)) {
                        lst.add(i)
                    }
                }
                lst
            } else {
                tmpIds
            }
            val accounts: MutableList<Account> = ArrayList(ids.size)
            for (id in ids) {
                if (!isActive()) {
                    break
                }
                val owner = ownersRepository.getBaseOwnerInfo(
                    id,
                    id,
                    if (refresh) FetchMode.NET else FetchMode.ANY
                ).catch { emit(if (id > 0) User(id) else Community(-id)) }.single()

                val account = Account(id, owner)
                accounts.add(account)
            }
            emit(accounts)
        }
    }

    override fun importMessagesContacts(
        accountId: Long,
        context: Context,
        offset: Int?,
        count: Int?
    ): Flow<List<ContactConversation>> {
        return ContactsUtils.getAllContactsJson(context).flatMapConcat {
            networker.vkDefault(accountId)
                .account().importMessagesContacts(it)
                .andThen(getContactList(accountId, offset, count))
        }
    }

    override fun processAuthCode(
        accountId: Long,
        auth_code: String, action: Int
    ): Flow<VKApiProcessAuthCode> {
        return networker.vkDefault(accountId)
            .account().processAuthCode(auth_code, action)
    }

    override fun resetMessagesContacts(
        accountId: Long,
        offset: Int?,
        count: Int?
    ): Flow<List<ContactConversation>> {
        return networker.vkDefault(accountId)
            .account().resetMessagesContacts().andThen(getContactList(accountId, offset, count))
    }

    private fun findProfiles(id: Long, list: List<VKApiUser>?): VKApiUser? {
        for (i in list.orEmpty()) {
            if (i.id == id) {
                return i
            }
        }
        return null
    }

    private fun findContacts(
        id: Long,
        list: List<VKApiConversation.ContactElement>?
    ): VKApiConversation.ContactElement? {
        for (i in list.orEmpty()) {
            if (Peer.fromContactId(i.id) == id) {
                return i
            }
        }
        return null
    }

    override fun getContactList(
        accountId: Long,
        offset: Int?,
        count: Int?
    ): Flow<List<ContactConversation>> {
        return networker.vkDefault(accountId)
            .account().getContactList(offset, count).map { items ->
                val dtos = listEmptyIfNull(items.items)
                val data: MutableList<ContactConversation> = ArrayList(dtos.size)
                for (i in dtos) {
                    val temp = ContactConversation(i)
                    findContacts(i, items.contacts)?.let {
                        temp.setTitle(it.name).setPhoto(
                            Utils.firstNonEmptyString(
                                it.photo_200,
                                it.photo_100,
                                it.photo_50
                            )
                        )
                            .setPhone(it.phone)
                            .setLast_seen_status(it.last_seen_status).setLastSeen(0)
                            .setIsContact(true)
                    } ?: findProfiles(i, items.profiles)?.let {
                        temp.setTitle(it.fullName).setPhoto(
                            Utils.firstNonEmptyString(
                                it.photo_200,
                                it.photo_100,
                                it.photo_50
                            )
                        )
                            .setPhone(null)
                            .setLast_seen_status(null).setLastSeen(it.last_seen).setIsContact(false)
                    }
                    data.add(temp)
                }
                data
            }
    }

    override fun validateAction(accountId: Long, confirm: Boolean, hash: String): Flow<Boolean> {
        return networker.vkDefault(accountId)
            .account()
            .validateAction(confirm, hash)
    }
}