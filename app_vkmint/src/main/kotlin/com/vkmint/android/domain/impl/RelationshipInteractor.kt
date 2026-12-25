package com.vkmint.android.domain.impl

import com.vkmint.android.api.Fields
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.db.interfaces.IStorages
import com.vkmint.android.domain.interfaces.IRelationshipInteractor
import com.vkmint.android.domain.interfaces.IRelationshipInteractor.DeletedCodes
import com.vkmint.android.domain.mappers.Dto2Entity.mapUsers
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.domain.mappers.Dto2Model.transformUsers
import com.vkmint.android.domain.mappers.Entity2Model.buildOwnerUsersFromDbo
import com.vkmint.android.domain.mappers.Entity2Model.buildUsersFromDbo
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.FriendsCounters
import com.vkmint.android.model.Owner
import com.vkmint.android.model.User
import com.vkmint.common.orZero
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils.listEmptyIfNull
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map

class RelationshipInteractor(
    private val repositories: IStorages,
    private val networker: INetworker
) : IRelationshipInteractor {
    override fun getCachedGroupMembers(accountId: Long, groupId: Long): Flow<List<Owner>> {
        return repositories.relativeship()
            .getGroupMembers(accountId, groupId)
            .map { obj -> buildOwnerUsersFromDbo(obj) }
    }

    override fun getGroupMembers(
        accountId: Long,
        groupId: Long,
        offset: Int,
        count: Int,
        filter: String?
    ): Flow<List<Owner>> {
        return networker.vkDefault(accountId)
            .groups()
            .getMembers(
                groupId.toString(),
                null,
                offset,
                count,
                Fields.FIELDS_BASE_OWNER,
                filter
            )
            .flatMapConcat { items ->
                val dtos = listEmptyIfNull(
                    items.items
                )
                if (filter.isNullOrEmpty()) {
                    val dbos = mapUsers(dtos)
                    repositories.relativeship()
                        .storeGroupMembers(accountId, dbos, groupId, offset == 0)
                        .map {
                            Dto2Model.transformOwners(dtos, null)
                        }
                } else {
                    toFlow(Dto2Model.transformOwners(dtos, null))
                }
            }
    }

    override fun getCachedFriends(accountId: Long, objectId: Long): Flow<List<User>> {
        return repositories.relativeship()
            .getFriends(accountId, objectId)
            .map { obj -> buildUsersFromDbo(obj) }
    }

    override fun getCachedFollowers(accountId: Long, objectId: Long): Flow<List<User>> {
        return repositories.relativeship()
            .getFollowers(accountId, objectId)
            .map { obj -> buildUsersFromDbo(obj) }
    }

    override fun getCachedRequests(accountId: Long): Flow<List<User>> {
        return repositories.relativeship()
            .getRequests(accountId)
            .map { obj -> buildUsersFromDbo(obj) }
    }

    override fun getActualFriendsList(
        accountId: Long,
        objectId: Long,
        count: Int?,
        offset: Int
    ): Flow<List<User>> {
        val order = if (accountId == objectId) "hints" else null
        return networker.vkDefault(accountId)
            .friends().get(objectId, order, null, count, offset, Fields.FIELDS_BASE_USER, null)
            .map { items -> listEmptyIfNull(items.items) }
            .flatMapConcat { dtos ->
                val dbos = mapUsers(dtos)
                val users = transformUsers(dtos)
                repositories.relativeship()
                    .storeFriends(accountId, dbos, objectId, offset == 0)
                    .map {
                        users
                    }
            }
    }

    override fun getOnlineFriends(
        accountId: Long,
        objectId: Long,
        count: Int,
        offset: Int
    ): Flow<List<User>> {
        val order =
            if (accountId == objectId) "hints" else null // hints (сортировка по популярности) доступна только для своих друзей
        return networker.vkDefault(accountId)
            .friends()
            .getOnline(objectId, order, count, offset, Fields.FIELDS_BASE_USER)
            .map { response -> listEmptyIfNull(response.profiles) }
            .map { obj -> transformUsers(obj) }
    }

    override fun getRecommendations(accountId: Long, count: Int?): Flow<List<User>> {
        return networker.vkDefault(accountId)
            .friends()
            .getRecommendations(count, Fields.FIELDS_BASE_USER, null)
            .map { response -> listEmptyIfNull(response.items) }
            .map { obj -> transformUsers(obj) }
    }

    override fun deleteSubscriber(accountId: Long, subscriber_id: Long): Flow<Int> {
        return networker.vkDefault(accountId)
            .friends()
            .deleteSubscriber(subscriber_id)
    }

    override fun getFollowers(
        accountId: Long,
        objectId: Long,
        count: Int,
        offset: Int
    ): Flow<List<User>> {
        return (if (accountId == objectId) networker.vkDefault(accountId)
            .users().getRequests(
                offset,
                count,
                1,
                0,
                0,
                if (Settings.get().main().isOnlyNotViewedFollowers) 0 else 1,
                0,
                Fields.FIELDS_BASE_USER
            ) else networker.vkDefault(accountId)
            .users().getFollowers(objectId, offset, count, Fields.FIELDS_BASE_USER, null))
            .map { items -> listEmptyIfNull(items.items) }
            .flatMapConcat { dtos ->
                val dbos = mapUsers(dtos)
                val users = transformUsers(dtos)
                repositories.relativeship()
                    .storeFollowers(accountId, dbos, objectId, offset == 0)
                    .map {
                        users
                    }
            }
    }

    override fun getRequests(
        accountId: Long,
        offset: Int?,
        count: Int?,
        store: Boolean
    ): Flow<List<User>> {
        return networker.vkDefault(accountId)
            .users()
            .getRequests(offset, count, 1, 1, null, null, 0, Fields.FIELDS_BASE_USER)
            .map { items -> listEmptyIfNull(items.items) }
            .flatMapConcat { dtos ->
                val dbos = mapUsers(dtos)
                val users = transformUsers(dtos)
                if (store) {
                    repositories.relativeship()
                        .storeRequests(accountId, dbos, accountId, offset == 0)
                        .map {
                            users
                        }
                } else {
                    toFlow(users)
                }
            }
    }

    override fun getMutualFriends(
        accountId: Long,
        objectId: Long,
        count: Int,
        offset: Int
    ): Flow<List<User>> {
        return networker.vkDefault(accountId)
            .friends()
            .getMutual(accountId, objectId, count, offset, Fields.FIELDS_BASE_USER)
            .map { obj -> transformUsers(obj) }
    }

    override fun searchFriends(
        accountId: Long,
        userId: Long,
        count: Int,
        offset: Int,
        q: String?
    ): Flow<Pair<List<User>, Int>> {
        return networker.vkDefault(accountId)
            .friends()
            .search(userId, q, Fields.FIELDS_BASE_USER, null, offset, count)
            .map { items ->
                val users = transformUsers(listEmptyIfNull(items.items))
                Pair(users, items.count)
            }
    }

    override fun getFriendsCounters(accountId: Long, userId: Long): Flow<FriendsCounters> {
        return networker.vkDefault(accountId)
            .users().get(listOf(userId), null, "counters", null)
            .map { users ->
                if (users.isEmpty()) {
                    throw NotFoundException()
                }
                val user = users[0]
                val counters: FriendsCounters = if (user.counters != null) {
                    FriendsCounters(
                        user.counters?.friends.orZero(),
                        user.counters?.online_friends.orZero(),
                        user.counters?.followers.orZero(),
                        user.counters?.mutual_friends.orZero()
                    )
                } else {
                    FriendsCounters(0, 0, 0, 0)
                }
                counters
            }
    }

    override fun addFriend(
        accountId: Long,
        userId: Long,
        optionalText: String?,
        keepFollow: Boolean
    ): Flow<Int> {
        return networker.vkDefault(accountId)
            .friends()
            .add(userId, optionalText, keepFollow)
    }

    override fun deleteFriends(accountId: Long, userId: Long): Flow<Int> {
        return networker.vkDefault(accountId)
            .friends()
            .delete(userId)
            .map { response ->
                when {
                    response.friend_deleted -> {
                        DeletedCodes.FRIEND_DELETED
                    }

                    response.in_request_deleted -> {
                        DeletedCodes.IN_REQUEST_DELETED
                    }

                    response.out_request_deleted -> {
                        DeletedCodes.OUT_REQUEST_DELETED
                    }

                    response.suggestion_deleted -> {
                        DeletedCodes.SUGGESTION_DELETED
                    }

                    else -> throw UnsupportedOperationException()
                }
            }
    }
}
