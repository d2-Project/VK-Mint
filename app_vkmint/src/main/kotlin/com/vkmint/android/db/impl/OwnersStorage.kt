package com.vkmint.android.db.impl

import android.annotation.SuppressLint
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.provider.BaseColumns
import com.vkmint.android.db.VKMintContentProvider
import com.vkmint.android.db.VKMintContentProvider.Companion.getFriendListsContentUriFor
import com.vkmint.android.db.VKMintContentProvider.Companion.getGroupsContentUriFor
import com.vkmint.android.db.VKMintContentProvider.Companion.getGroupsDetContentUriFor
import com.vkmint.android.db.VKMintContentProvider.Companion.getUserContentUriFor
import com.vkmint.android.db.VKMintContentProvider.Companion.getUserDetContentUriFor
import com.vkmint.android.db.column.FriendListsColumns
import com.vkmint.android.db.column.GroupsColumns
import com.vkmint.android.db.column.GroupsDetailsColumns
import com.vkmint.android.db.column.UsersColumns
import com.vkmint.android.db.column.UsersDetailsColumns
import com.vkmint.android.db.interfaces.IOwnersStorage
import com.vkmint.android.db.model.BanAction
import com.vkmint.android.db.model.UserPatch
import com.vkmint.android.db.model.entity.CommunityDetailsEntity
import com.vkmint.android.db.model.entity.CommunityEntity
import com.vkmint.android.db.model.entity.FriendListEntity
import com.vkmint.android.db.model.entity.OwnerEntities
import com.vkmint.android.db.model.entity.UserDetailsEntity
import com.vkmint.android.db.model.entity.UserEntity
import com.vkmint.android.domain.mappers.Entity2Model
import com.vkmint.common.getBlob
import com.vkmint.common.getBoolean
import com.vkmint.common.getInt
import com.vkmint.common.getLong
import com.vkmint.common.getString
import com.vkmint.android.model.Manager
import com.vkmint.android.model.User
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.requireNonNull
import com.vkmint.android.util.UserInfoResolveUtil.getUserActivityLine
import com.vkmint.android.util.Utils
import com.vkmint.android.util.Utils.safeCountOf
import com.vkmint.common.util.coroutines.CoroutinesUtils.createPublishSubject
import com.vkmint.common.util.coroutines.CoroutinesUtils.emptyListFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.emptyTaskFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.msgpack.MsgPack

internal class OwnersStorage(context: AppStorages) : AbsStorage(context), IOwnersStorage {
    private val banActionsPublisher = createPublishSubject<BanAction>()
    private val managementActionsPublisher = createPublishSubject<Pair<Long, Manager>>()

    override fun fireBanAction(action: BanAction): Flow<Boolean> {
        return flow {
            banActionsPublisher.emit(action)
            emit(true)
        }
    }

    override fun observeBanActions(): SharedFlow<BanAction> {
        return banActionsPublisher
    }

    override fun fireManagementChangeAction(manager: Pair<Long, Manager>): Flow<Boolean> {
        return flow {
            managementActionsPublisher.emit(manager)
            emit(true)
        }
    }

    override fun observeManagementChanges(): SharedFlow<Pair<Long, Manager>> {
        return managementActionsPublisher
    }

    override fun getUserDetails(
        accountId: Long,
        userId: Long
    ): Flow<UserDetailsEntity?> {
        return flow {
            val uri = getUserDetContentUriFor(accountId)
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(userId.toString())
            val cursor = contentResolver.query(uri, null, where, args, null)
            var details: UserDetailsEntity? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    val json = c.getBlob(UsersDetailsColumns.DATA)
                    if (json.nonNullNoEmpty()) {
                        details =
                            MsgPack.decodeFromByteArrayEx(UserDetailsEntity.serializer(), json)
                    }
                }
            }
            emit(details)
        }
    }

    override fun getGroupsDetails(
        accountId: Long,
        groupId: Long
    ): Flow<CommunityDetailsEntity?> {
        return flow {
            val uri = getGroupsDetContentUriFor(accountId)
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(groupId.toString())
            val cursor = contentResolver.query(uri, null, where, args, null)
            var details: CommunityDetailsEntity? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    val json = c.getBlob(GroupsDetailsColumns.DATA)
                    if (json.nonNullNoEmpty()) {
                        details =
                            MsgPack.decodeFromByteArrayEx(CommunityDetailsEntity.serializer(), json)
                    }
                }
            }
            emit(details)
        }
    }

    override fun storeGroupsDetails(
        accountId: Long,
        groupId: Long,
        dbo: CommunityDetailsEntity
    ): Flow<Boolean> {
        return flow {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, groupId)
            cv.put(
                GroupsDetailsColumns.DATA,
                MsgPack.encodeToByteArrayEx(CommunityDetailsEntity.serializer(), dbo)
            )
            val uri = getGroupsDetContentUriFor(accountId)
            contentResolver.insert(uri, cv)
            emit(true)
        }
    }

    override fun storeUserDetails(
        accountId: Long,
        userId: Long,
        dbo: UserDetailsEntity
    ): Flow<Boolean> {
        return flow {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, userId)
            cv.put(
                UsersDetailsColumns.DATA,
                MsgPack.encodeToByteArrayEx(UserDetailsEntity.serializer(), dbo)
            )
            val uri = getUserDetContentUriFor(accountId)
            contentResolver.insert(uri, cv)
            emit(true)
        }
    }

    override fun applyPathes(accountId: Long, patches: List<UserPatch>): Flow<Boolean> {
        return if (patches.isEmpty()) {
            emptyTaskFlow()
        } else flow {
            val uri = getUserContentUriFor(accountId)
            val operations = ArrayList<ContentProviderOperation>(patches.size)
            for (patch in patches) {
                val cv = ContentValues()
                patch.status.requireNonNull {
                    cv.put(UsersColumns.USER_STATUS, it.status)
                }
                if (cv.size() > 0) {
                    operations.add(
                        ContentProviderOperation.newUpdate(uri)
                            .withValues(cv)
                            .withSelection(
                                BaseColumns._ID + " = ?",
                                arrayOf(patch.userId.toString())
                            )
                            .build()
                    )
                }
            }
            contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            emit(true)
        }
    }

    override fun findFriendsListsByIds(
        accountId: Long,
        userId: Long,
        ids: Collection<Long>
    ): Flow<MutableMap<Long, FriendListEntity>> {
        return flow {
            val uri = getFriendListsContentUriFor(accountId)
            val where =
                FriendListsColumns.USER_ID + " = ? " + " AND " + FriendListsColumns.LIST_ID + " IN(" + Utils.join(
                    ",",
                    ids
                ) + ")"
            val args = arrayOf(userId.toString())
            val cursor = context.contentResolver.query(uri, null, where, args, null)
            @SuppressLint("UseSparseArrays") val map: MutableMap<Long, FriendListEntity> =
                HashMap(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    val dbo = mapFriendsList(c)
                    map[dbo.id] = dbo
                }
            }
            emit(map)
        }
    }

    override fun getLocalizedUserActivity(accountId: Long, userId: Long): Flow<String?> {
        return flow {
            val uProjection = arrayOf(UsersColumns.LAST_SEEN, UsersColumns.ONLINE, UsersColumns.SEX)
            val uri = getUserContentUriFor(accountId)
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(userId.toString())
            val userActivityLine = context.contentResolver.query(uri, uProjection, where, args, null)?.use { cursor ->
                if (cursor.moveToNext()) {
                    val online = cursor.getBoolean(UsersColumns.ONLINE)
                    val lastSeen = cursor.getLong(UsersColumns.LAST_SEEN)
                    val sex = cursor.getInt(UsersColumns.SEX)
                    getUserActivityLine(context, lastSeen, online, sex, false)
                } else {
                    null
                }
            }
            emit(userActivityLine)
        }
    }

    override fun findUserDboById(accountId: Long, ownerId: Long): Flow<UserEntity?> {
        return flow {
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(ownerId.toString())
            val uri = getUserContentUriFor(accountId)
            val cursor = context.contentResolver.query(uri, null, where, args, null)
            var dbo: UserEntity? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    dbo = mapUserDbo(c)
                }
            }
            emit(dbo)
        }
    }

    override fun findCommunityDboById(
        accountId: Long,
        ownerId: Long
    ): Flow<CommunityEntity?> {
        return flow {
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(ownerId.toString())
            val uri = getGroupsContentUriFor(accountId)
            val cursor = context.contentResolver.query(uri, null, where, args, null)
            var dbo: CommunityEntity? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    dbo = mapCommunityDbo(c)
                }
            }
            emit(dbo)
        }
    }

    override fun findUserByDomain(accountId: Long, domain: String?): Flow<UserEntity?> {
        return flow {
            val uri = getUserContentUriFor(accountId)
            val where = UsersColumns.DOMAIN + " LIKE ?"
            val args = arrayOf(domain)
            val cursor = contentResolver.query(uri, null, where, args, null)
            var entity: UserEntity? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    entity = mapUserDbo(c)
                }
            }
            emit(entity)
        }
    }

    override fun findFriendBirtday(accountId: Long): Flow<List<User>> {
        return flow {
            val uri = getUserContentUriFor(accountId)
            val where = UsersColumns.BDATE + " IS NOT NULL AND " + UsersColumns.IS_FRIEND + " = 1"
            val cursor = contentResolver.query(uri, null, where, null, UsersColumns.BDATE + " DESC")
            val listEntity: ArrayList<User> = ArrayList()
            cursor?.use { c ->
                while (c.moveToNext()) {
                    Entity2Model.map(mapUserDbo(c))?.let { it1 -> listEntity.add(it1) }
                }
            }
            emit(listEntity)
        }
    }

    override fun findCommunityByDomain(
        accountId: Long,
        domain: String?
    ): Flow<CommunityEntity?> {
        return flow {
            val uri = getGroupsContentUriFor(accountId)
            val where = GroupsColumns.SCREEN_NAME + " LIKE ?"
            val args = arrayOf(domain)
            val cursor = contentResolver.query(uri, null, where, args, null)
            var entity: CommunityEntity? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    entity = mapCommunityDbo(c)
                }
            }
            emit(entity)
        }
    }

    override fun findUserDbosByIds(accountId: Long, ids: List<Long>): Flow<List<UserEntity>> {
        return if (ids.isEmpty()) {
            emptyListFlow()
        } else flow {
            val where: String
            val args: Array<String>?
            val uri = getUserContentUriFor(accountId)
            if (ids.size == 1) {
                where = BaseColumns._ID + " = ?"
                args = arrayOf(ids[0].toString())
            } else {
                where = BaseColumns._ID + " IN (" + Utils.join(",", ids) + ")"
                args = null
            }
            val cursor = contentResolver.query(uri, null, where, args, null, null)
            val dbos: MutableList<UserEntity> = ArrayList(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    dbos.add(mapUserDbo(c))
                }
            }
            emit(dbos)
        }
    }

    override fun findCommunityDbosByIds(
        accountId: Long,
        ids: List<Long>
    ): Flow<List<CommunityEntity>> {
        return if (ids.isEmpty()) {
            emptyListFlow()
        } else flow {
            val where: String
            val args: Array<String>?
            val uri = getGroupsContentUriFor(accountId)
            if (ids.size == 1) {
                where = BaseColumns._ID + " = ?"
                args = arrayOf(ids[0].toString())
            } else {
                where = BaseColumns._ID + " IN (" + Utils.join(",", ids) + ")"
                args = null
            }
            val cursor = contentResolver.query(uri, null, where, args, null, null)
            val dbos: MutableList<CommunityEntity> = ArrayList(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    dbos.add(mapCommunityDbo(c))
                }
            }
            emit(dbos)
        }
    }

    override fun storeUserDbos(accountId: Long, users: List<UserEntity>): Flow<Boolean> {
        return flow {
            val operations = ArrayList<ContentProviderOperation>(users.size)
            appendUsersInsertOperation(operations, accountId, users)
            contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            emit(true)
        }
    }

    override fun storeOwnerEntities(accountId: Long, entities: OwnerEntities?): Flow<Boolean> {
        return flow {
            if (entities == null) {
                emit(false)
            } else {
                val operations = ArrayList<ContentProviderOperation>(
                    entities.size()
                )
                appendUsersInsertOperation(operations, accountId, entities.userEntities)
                appendCommunitiesInsertOperation(operations, accountId, entities.communityEntities)
                contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
                emit(true)
            }
        }
    }

    override fun storeCommunityDbos(
        accountId: Long,
        communityEntities: List<CommunityEntity>
    ): Flow<Boolean> {
        return flow {
            val operations = ArrayList<ContentProviderOperation>(communityEntities.size)
            appendCommunitiesInsertOperation(operations, accountId, communityEntities)
            contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            emit(true)
        }
    }

    override fun getMissingUserIds(
        accountId: Long,
        ids: Collection<Long>
    ): Flow<Collection<Long>> {
        return if (ids.isEmpty()) {
            emptyListFlow()
        } else {
            flow {
                val copy: MutableSet<Long> = HashSet(ids)
                val projection = arrayOf(BaseColumns._ID)
                contentResolver.query(
                    getUserContentUriFor(accountId),
                    projection, BaseColumns._ID + " IN ( " + Utils.join(",", copy) + ")", null, null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(BaseColumns._ID)
                        copy.remove(id)
                    }
                }
                emit(copy)
            }
        }
    }

    override fun getMissingCommunityIds(
        accountId: Long,
        ids: Collection<Long>
    ): Flow<Collection<Long>> {
        return if (ids.isEmpty()) {
            emptyListFlow()
        } else {
            flow {
                val copy: MutableSet<Long> = HashSet(ids)
                val projection = arrayOf(BaseColumns._ID)
                contentResolver.query(
                    getGroupsContentUriFor(accountId),
                    projection, BaseColumns._ID + " IN ( " + Utils.join(",", copy) + ")", null, null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(BaseColumns._ID)
                        copy.remove(id)
                    }
                }
                emit(copy)
            }
        }
    }

    private fun mapFriendsList(cursor: Cursor): FriendListEntity {
        val id = cursor.getLong(FriendListsColumns.LIST_ID)
        val name = cursor.getString(FriendListsColumns.NAME)
        return FriendListEntity(id, name)
    }

    companion object {
        private fun appendUserInsertOperation(
            operations: MutableList<ContentProviderOperation>,
            uri: Uri,
            dbo: UserEntity
        ) {
            operations.add(
                ContentProviderOperation.newInsert(uri)
                    .withValues(createCv(dbo))
                    .build()
            )
        }

        private fun appendCommunityInsertOperation(
            operations: MutableList<ContentProviderOperation>,
            uri: Uri,
            dbo: CommunityEntity
        ) {
            operations.add(
                ContentProviderOperation.newInsert(uri)
                    .withValues(createCv(dbo))
                    .build()
            )
        }

        fun appendOwnersInsertOperations(
            operations: MutableList<ContentProviderOperation>,
            accountId: Long,
            ownerEntities: OwnerEntities?
        ) {
            ownerEntities ?: return
            appendUsersInsertOperation(operations, accountId, ownerEntities.userEntities)
            appendCommunitiesInsertOperation(operations, accountId, ownerEntities.communityEntities)
        }

        fun appendUsersInsertOperation(
            operations: MutableList<ContentProviderOperation>,
            accountId: Long,
            dbos: List<UserEntity>?
        ) {
            dbos ?: return
            val uri = getUserContentUriFor(accountId)
            for (dbo in dbos) {
                appendUserInsertOperation(operations, uri, dbo)
            }
        }

        fun appendCommunitiesInsertOperation(
            operations: MutableList<ContentProviderOperation>,
            accountId: Long,
            dbos: List<CommunityEntity>?
        ) {
            dbos ?: return
            val uri = getGroupsContentUriFor(accountId)
            for (dbo in dbos) {
                appendCommunityInsertOperation(operations, uri, dbo)
            }
        }

        private fun createCv(dbo: CommunityEntity): ContentValues {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, dbo.id)
            cv.put(GroupsColumns.NAME, dbo.name)
            cv.put(GroupsColumns.SCREEN_NAME, dbo.screenName)
            cv.put(GroupsColumns.IS_CLOSED, dbo.closed)
            cv.put(GroupsColumns.IS_BLACK_LISTED, dbo.isBlacklisted)
            cv.put(GroupsColumns.IS_VERIFIED, dbo.isVerified)
            cv.put(GroupsColumns.HAS_UNSEEN_STORIES, dbo.hasUnseenStories)
            cv.put(GroupsColumns.IS_ADMIN, dbo.isAdmin)
            cv.put(GroupsColumns.ADMIN_LEVEL, dbo.adminLevel)
            cv.put(GroupsColumns.IS_MEMBER, dbo.isMember)
            cv.put(GroupsColumns.MEMBER_STATUS, dbo.memberStatus)
            cv.put(GroupsColumns.MEMBERS_COUNT, dbo.membersCount)
            cv.put(GroupsColumns.TYPE, dbo.type)
            cv.put(GroupsColumns.PHOTO_50, dbo.photo50)
            cv.put(GroupsColumns.PHOTO_100, dbo.photo100)
            cv.put(GroupsColumns.PHOTO_200, dbo.photo200)
            return cv
        }

        private fun createCv(dbo: UserEntity): ContentValues {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, dbo.id)
            cv.put(UsersColumns.FIRST_NAME, dbo.firstName)
            cv.put(UsersColumns.LAST_NAME, dbo.lastName)
            cv.put(UsersColumns.ONLINE, dbo.isOnline)
            cv.put(UsersColumns.ONLINE_MOBILE, dbo.isOnlineMobile)
            cv.put(UsersColumns.ONLINE_APP, dbo.onlineApp)
            cv.put(UsersColumns.PHOTO_50, dbo.photo50)
            cv.put(UsersColumns.PHOTO_100, dbo.photo100)
            cv.put(UsersColumns.PHOTO_200, dbo.photo200)
            cv.put(UsersColumns.PHOTO_MAX, dbo.photoMax)
            cv.put(UsersColumns.LAST_SEEN, dbo.lastSeen)
            cv.put(UsersColumns.PLATFORM, dbo.platform)
            cv.put(UsersColumns.USER_STATUS, dbo.status)
            cv.put(UsersColumns.SEX, dbo.sex)
            cv.put(UsersColumns.DOMAIN, dbo.domain)
            cv.put(UsersColumns.IS_FRIEND, dbo.isFriend)
            cv.put(UsersColumns.FRIEND_STATUS, dbo.friendStatus)
            cv.put(UsersColumns.WRITE_MESSAGE_STATUS, dbo.canWritePrivateMessage)
            cv.put(UsersColumns.BDATE, dbo.bdate)
            cv.put(UsersColumns.IS_USER_BLACK_LIST, dbo.blacklisted_by_me)
            cv.put(UsersColumns.IS_BLACK_LISTED, dbo.blacklisted)
            cv.put(UsersColumns.IS_VERIFIED, dbo.isVerified)
            cv.put(UsersColumns.HAS_UNSEEN_STORIES, dbo.hasUnseenStories)
            cv.put(UsersColumns.IS_CAN_ACCESS_CLOSED, dbo.isCan_access_closed)
            cv.put(UsersColumns.MAIDEN_NAME, dbo.maiden_name)
            return cv
        }

        internal fun mapCommunityDbo(cursor: Cursor): CommunityEntity {
            return CommunityEntity(cursor.getLong(BaseColumns._ID))
                .setName(cursor.getString(GroupsColumns.NAME))
                .setScreenName(cursor.getString(GroupsColumns.SCREEN_NAME))
                .setClosed(cursor.getInt(GroupsColumns.IS_CLOSED))
                .setVerified(cursor.getBoolean(GroupsColumns.IS_VERIFIED))
                .setHasUnseenStories(cursor.getBoolean(GroupsColumns.HAS_UNSEEN_STORIES))
                .setBlacklisted(cursor.getBoolean(GroupsColumns.IS_BLACK_LISTED))
                .setAdmin(cursor.getBoolean(GroupsColumns.IS_ADMIN))
                .setAdminLevel(cursor.getInt(GroupsColumns.ADMIN_LEVEL))
                .setMember(cursor.getBoolean(GroupsColumns.IS_MEMBER))
                .setMemberStatus(cursor.getInt(GroupsColumns.MEMBER_STATUS))
                .setMembersCount(cursor.getInt(GroupsColumns.MEMBERS_COUNT))
                .setType(cursor.getInt(GroupsColumns.TYPE))
                .setPhoto50(cursor.getString(GroupsColumns.PHOTO_50))
                .setPhoto100(cursor.getString(GroupsColumns.PHOTO_100))
                .setPhoto200(cursor.getString(GroupsColumns.PHOTO_200))
        }

        internal fun mapUserDbo(cursor: Cursor): UserEntity {
            return UserEntity(cursor.getLong(BaseColumns._ID))
                .setFirstName(cursor.getString(UsersColumns.FIRST_NAME))
                .setLastName(cursor.getString(UsersColumns.LAST_NAME))
                .setOnline(cursor.getBoolean(UsersColumns.ONLINE))
                .setOnlineMobile(cursor.getBoolean(UsersColumns.ONLINE_MOBILE))
                .setOnlineApp(cursor.getInt(UsersColumns.ONLINE_APP))
                .setPhoto50(cursor.getString(UsersColumns.PHOTO_50))
                .setPhoto100(cursor.getString(UsersColumns.PHOTO_100))
                .setPhoto200(cursor.getString(UsersColumns.PHOTO_200))
                .setPhotoMax(cursor.getString(UsersColumns.PHOTO_MAX))
                .setLastSeen(cursor.getLong(UsersColumns.LAST_SEEN))
                .setPlatform(cursor.getInt(UsersColumns.PLATFORM))
                .setStatus(cursor.getString(UsersColumns.USER_STATUS))
                .setSex(cursor.getInt(UsersColumns.SEX))
                .setDomain(cursor.getString(UsersColumns.DOMAIN))
                .setFriend(cursor.getBoolean(UsersColumns.IS_FRIEND))
                .setFriendStatus(cursor.getInt(UsersColumns.FRIEND_STATUS))
                .setCanWritePrivateMessage(cursor.getBoolean(UsersColumns.WRITE_MESSAGE_STATUS))
                .setBdate(cursor.getString(UsersColumns.BDATE))
                .setBlacklisted_by_me(cursor.getBoolean(UsersColumns.IS_USER_BLACK_LIST))
                .setBlacklisted(cursor.getBoolean(UsersColumns.IS_BLACK_LISTED))
                .setVerified(cursor.getBoolean(UsersColumns.IS_VERIFIED))
                .setHasUnseenStories(cursor.getBoolean(UsersColumns.HAS_UNSEEN_STORIES))
                .setCan_access_closed(cursor.getBoolean(UsersColumns.IS_CAN_ACCESS_CLOSED))
                .setMaiden_name(cursor.getString(UsersColumns.MAIDEN_NAME))
        }
    }

}
