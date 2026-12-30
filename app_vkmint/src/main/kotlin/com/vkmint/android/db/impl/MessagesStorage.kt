package com.vkmint.android.db.impl

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.database.Cursor
import android.provider.BaseColumns
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.db.VKMintContentProvider
import com.vkmint.android.db.VKMintContentProvider.Companion.getMessageContentUriFor
import com.vkmint.android.db.RecordNotFoundException
import com.vkmint.android.db.column.MessagesColumns
import com.vkmint.android.db.impl.AttachmentsStorage.Companion.mapAttachmentsFromBlob
import com.vkmint.android.db.interfaces.IAttachmentsStorage
import com.vkmint.android.db.interfaces.IMessagesStorage
import com.vkmint.android.db.model.MessageEditEntity
import com.vkmint.android.db.model.MessagePatch
import com.vkmint.android.db.model.entity.KeyboardEntity
import com.vkmint.android.db.model.entity.MessageDboEntity
import com.vkmint.android.db.model.entity.ReactionEntity
import com.vkmint.android.exception.DatabaseException
import com.vkmint.android.exception.NotFoundException
import com.vkmint.common.getBlob
import com.vkmint.common.getBoolean
import com.vkmint.common.getInt
import com.vkmint.common.getLong
import com.vkmint.common.getString
import com.vkmint.common.ifNonNull
import com.vkmint.common.ifNonNullNoEmpty
import com.vkmint.android.model.ChatAction
import com.vkmint.android.model.DraftMessage
import com.vkmint.android.model.MessageStatus
import com.vkmint.android.model.criteria.MessagesCriteria
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.requireNonNull
import com.vkmint.android.util.Exestime.log
import com.vkmint.android.util.Utils.join
import com.vkmint.android.util.Utils.safeCountOf
import com.vkmint.common.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.singleOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.msgpack.MsgPack

internal class MessagesStorage(base: AppStorages) : AbsStorage(base), IMessagesStorage {
    override fun insertPeerDbos(
        accountId: Long,
        peerId: Long,
        dbos: List<MessageDboEntity>,
        clearHistory: Boolean
    ): Flow<Boolean> {
        return flow {
            val operations = ArrayList<ContentProviderOperation>()
            if (clearHistory) {
                val uri = getMessageContentUriFor(accountId)
                val where =
                    MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.STATUS + " = ?"
                val args = arrayOf(
                    peerId.toString(),
                    MessageStatus.SENT.toString()
                )
                operations.add(
                    ContentProviderOperation.newDelete(uri).withSelection(where, args).build()
                )
            }
            for (dbo in dbos) {
                appendDboOperation(
                    attachments = stores.attachments(),
                    accountId = accountId,
                    dbo = dbo,
                    target = operations
                )
            }
            contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            emit(true)
        }
    }

    override fun insert(accountId: Long, dbos: List<MessageDboEntity>): Flow<IntArray> {
        return flow {
            val uri = getMessageContentUriFor(accountId)
            for (dbo in dbos) {
                if (dbo.randomId > 0) {
                    contentResolver.delete(
                        uri,
                        MessagesColumns.FULL_PEER_ID + " = " + dbo.peerId +
                                " AND " + MessagesColumns.FULL_RANDOM_ID + " = " + dbo.randomId,
                        null
                    )
                }
            }
            val operations = ArrayList<ContentProviderOperation>()
            val indexes = IntArray(dbos.size)
            for (i in dbos.indices) {
                val dbo = dbos[i]
                val index = appendDboOperation(
                    attachments = stores.attachments(),
                    accountId = accountId,
                    dbo = dbo,
                    target = operations
                )
                indexes[i] = index
            }
            val results =
                contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            val ids = IntArray(dbos.size)
            for (i in indexes.indices) {
                val index = indexes[i]
                val result = results[index]
                ids[i] = extractId(result)
            }
            emit(ids)
        }
    }

    override fun findLastSentCmIdForPeer(
        accountId: Long,
        peerId: Long
    ): Flow<Pair<Int, Int>?> {
        return flow {
            val uri = getMessageContentUriFor(accountId)
            val projection =
                arrayOf(MessagesColumns.CONVERSATION_MESSAGE_ID, MessagesColumns.MESSAGE_ID)
            val where = MessagesColumns.PEER_ID + " = ?" +
                    " AND " + MessagesColumns.STATUS + " = ?" +
                    " AND " + MessagesColumns.DELETED + " = ?"
            val args = arrayOf(
                peerId.toString(), MessageStatus.SENT.toString(),
                "0"
            )
            val cursor = contentResolver.query(
                uri,
                projection,
                where,
                args,
                MessagesColumns.FULL_CONVERSATION_MESSAGE_ID + " DESC LIMIT 1"
            )
            var found: Pair<Int, Int>? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    found = Pair(
                        c.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID),
                        c.getInt(MessagesColumns.MESSAGE_ID)
                    )
                }
            }
            emit(found)
        }
    }

    private fun queryMessagesByCriteria(criteria: MessagesCriteria): Cursor? {
        val where: String
        val args: Array<String>
        val startCmId = criteria.startCmId
        if (startCmId == null) {
            where = MessagesColumns.PEER_ID + " = ?" +
                    " AND " + MessagesColumns.STATUS + " != ?"
            args = arrayOf(
                criteria.peerId.toString(),
                MessageStatus.EDITING.toString()
            )
        } else {
            where = MessagesColumns.PEER_ID + " = ?" +
                    " AND " + MessagesColumns.FULL_CONVERSATION_MESSAGE_ID + " < ? " +
                    " AND " + MessagesColumns.STATUS + " != ?"
            args = arrayOf(
                criteria.peerId.toString(),
                startCmId.toString(), MessageStatus.EDITING.toString()
            )
        }
        val uri = getMessageContentUriFor(criteria.accountId)
        return contentResolver.query(uri, null, where, args, ORDER_BY)
    }

    override fun getByCriteria(
        criteria: MessagesCriteria,
        withAtatchments: Boolean,
        withForwardMessages: Boolean
    ): Flow<List<MessageDboEntity>> {
        return flow {
            val start = System.currentTimeMillis()
            val cursor = queryMessagesByCriteria(criteria)
            val dbos = ArrayList<MessageDboEntity>(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    val dbo = fullMapDbo(
                        accountId = criteria.accountId,
                        cursor = c,
                        withAttachments = withAtatchments,
                        withForwardMessages = withForwardMessages
                    )
                    val position = dbos.size - c.position
                    dbos.add(position, dbo)
                }
            }
            log("MessagesStorage.getByCriteria", start, "count: " + dbos.size)
            emit(dbos)
        }
    }

    override fun insert(accountId: Long, peerId: Long, patch: MessageEditEntity): Flow<Int> {
        return flow {
            val uri = getMessageContentUriFor(accountId)
            val dbId = contentResolver.query(
                uri,
                arrayOf(MessagesColumns.CONVERSATION_MESSAGE_ID),
                null,
                null,
                MessagesColumns.CONVERSATION_MESSAGE_ID + " ASC LIMIT 1"
            )?.use { tmpCursor ->
                if (tmpCursor.moveToNext()) {
                    tmpCursor.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID) - 1
                } else {
                    0
                }
            } ?: 0
            if (dbId == 0) {
                throw DatabaseException("Saved message id = 0")
            }

            val cv = ContentValues()
            cv.put(MessagesColumns.CONVERSATION_MESSAGE_ID, dbId)
            cv.put(MessagesColumns.PEER_ID, peerId)
            cv.put(MessagesColumns.FROM_ID, patch.senderId)
            cv.put(MessagesColumns.DATE, patch.date)
            //cv.put(MessageColumns.READ_STATE, patch.isRead());
            cv.put(MessagesColumns.OUT, patch.isOut)
            //cv.put(MessageColumns.TITLE, patch.getTitle());
            cv.put(MessagesColumns.TEXT, patch.text)
            cv.put(MessagesColumns.IMPORTANT, patch.isImportant)
            cv.put(MessagesColumns.DELETED, patch.isDeleted)
            cv.put(MessagesColumns.STATUS, patch.status)
            patch.extras.ifNonNull({
                cv.put(
                    MessagesColumns.EXTRAS,
                    MsgPack.encodeToByteArrayEx(
                        MapSerializer(Int.serializer(), String.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(
                    MessagesColumns.EXTRAS
                )
            })

            cv.put(MessagesColumns.PAYLOAD, patch.payload)

            patch.forward.ifNonNullNoEmpty({
                cv.put(
                    MessagesColumns.FORWARD_BLOB,
                    MsgPack.encodeToByteArrayEx(
                        ListSerializer(MessageDboEntity.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(MessagesColumns.FORWARD_BLOB)
            })

            stores.attachments()
                .attachToBlobSync(cv, AttachmentFor.MESSAGE, patch.attachments).singleOrNull()

            val result = contentResolver.insert(uri, cv)
            extractId(result)
            emit(dbId)
        }
    }

    override fun applyPatch(
        accountId: Long,
        cmId: Int,
        peerId: Long,
        patch: MessageEditEntity
    ): Flow<Int> {
        return flow {
            val uri = getMessageContentUriFor(accountId)
            val cv = ContentValues()
            cv.put(MessagesColumns.FROM_ID, patch.senderId)
            cv.put(MessagesColumns.DATE, patch.date)
            //cv.put(MessageColumns.READ_STATE, patch.isRead());
            cv.put(MessagesColumns.OUT, patch.isOut)
            //cv.put(MessageColumns.TITLE, patch.getTitle());
            cv.put(MessagesColumns.TEXT, patch.text)
            cv.put(MessagesColumns.IMPORTANT, patch.isImportant)
            cv.put(MessagesColumns.DELETED, patch.isDeleted)
            cv.put(MessagesColumns.STATUS, patch.status)

            patch.extras.ifNonNull({
                cv.put(
                    MessagesColumns.EXTRAS,
                    MsgPack.encodeToByteArrayEx(
                        MapSerializer(
                            Int.serializer(),
                            String.serializer()
                        ), it
                    )
                )
            }, {
                cv.putNull(
                    MessagesColumns.EXTRAS
                )
            })

            cv.put(MessagesColumns.PAYLOAD, patch.payload)

            val where =
                MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?"
            val args = arrayOf(peerId.toString(), cmId.toString())

            stores.attachments()
                .attachToBlobSync(
                    cv = cv,
                    attachmentFor = AttachmentFor.MESSAGE,
                    attachmentsEntities = patch.attachments,
                    where = where,
                    args = args,
                    replace = false,
                    accountId = accountId
                )
                .singleOrNull()

            patch.forward.ifNonNullNoEmpty({
                cv.put(
                    MessagesColumns.FORWARD_BLOB,
                    MsgPack.encodeToByteArrayEx(
                        ListSerializer(MessageDboEntity.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(MessagesColumns.FORWARD_BLOB)
            })

            contentResolver.update(uri, cv, where, args)
            emit(cmId)
        }
    }

    private fun fullMapDbo(
        accountId: Long,
        cursor: Cursor,
        withAttachments: Boolean,
        withForwardMessages: Boolean,
    ): MessageDboEntity {
        val dbo = baseMapDbo(cursor)
        if (withAttachments) {
            val attachments = mapAttachmentsFromBlob(
                cursor = cursor,
                attachmentFor = AttachmentFor.MESSAGE
            )
            dbo.setAttachments(attachments)
        } else {
            dbo.setAttachments(null)
        }
        if (withForwardMessages) {
            val forwardsJson =
                cursor.getBlob(MessagesColumns.FORWARD_BLOB)
            val forwards = if (forwardsJson.nonNullNoEmpty()) {
                val forwardsEntity =
                    MsgPack.decodeFromByteArrayEx(
                        ListSerializer(MessageDboEntity.serializer()),
                        forwardsJson
                    )
                forwardsEntity.ifEmpty {
                    null
                }
            } else {
                null
            }
            for (i in forwards.orEmpty()) {
                i.setOut(i.fromId == accountId)
            }
            dbo.setForwardMessages(forwards)
        } else {
            dbo.setForwardMessages(null)
        }
        return dbo
    }

    override fun findDraftMessage(accountId: Long, peerId: Long): Flow<DraftMessage?> {
        return flow {
            val columns = arrayOf(MessagesColumns.CONVERSATION_MESSAGE_ID, MessagesColumns.TEXT)
            val uri = getMessageContentUriFor(accountId)
            val where = MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.STATUS + " = ?"
            val args = arrayOf(peerId.toString(), MessageStatus.EDITING.toString())
            val cursor = contentResolver.query(
                uri,
                columns,
                where,
                args,
                null
            )
            var message: DraftMessage? = null
            cursor?.use { c ->
                if (isActive() && c.moveToNext()) {
                    val cmId = c.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID)
                    val body = c.getString(MessagesColumns.TEXT)
                    message = DraftMessage(cmId, body)
                }
            }
            if (isActive()) {
                if (message != null) {
                    val count = stores.attachments()
                        .getAttachmentsCount(
                            accountId = accountId,
                            attachmentFor = AttachmentFor.MESSAGE,
                            where = where,
                            args = args
                        )
                        .single()
                    message.setAttachmentsCount(count)
                }
                emit(message)
            }
        }
    }

    override fun saveDraftMessageBody(accountId: Long, peerId: Long, text: String?): Flow<Int> {
        return flow {
            val start = System.currentTimeMillis()
            val uri = getMessageContentUriFor(accountId)
            val cv = ContentValues()
            cv.put(MessagesColumns.TEXT, text)
            cv.put(MessagesColumns.PEER_ID, peerId)
            cv.put(MessagesColumns.STATUS, MessageStatus.EDITING)
            var existDraftCmId = findDraftCmId(accountId, peerId)
            if (existDraftCmId != null) {
                contentResolver.update(
                    uri,
                    cv,
                    MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?",
                    arrayOf(peerId.toString(), existDraftCmId.toString())
                )
            } else {
                val dbId = contentResolver.query(
                    uri,
                    arrayOf(MessagesColumns.CONVERSATION_MESSAGE_ID),
                    null,
                    null,
                    MessagesColumns.CONVERSATION_MESSAGE_ID + " ASC LIMIT 1"
                )?.use { tmpCursor ->
                    if (tmpCursor.moveToNext()) {
                        tmpCursor.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID) - 1
                    } else {
                        0
                    }
                } ?: 0
                if (dbId == 0) {
                    throw DatabaseException("Saved message id = 0")
                }
                cv.put(MessagesColumns.CONVERSATION_MESSAGE_ID, dbId)
                val resultUri = contentResolver.insert(uri, cv)
                extractId(resultUri)
                existDraftCmId = dbId
            }
            log("saveDraftMessageBody", start)
            emit(existDraftCmId)
        }
    }

    override fun applyPatches(accountId: Long, patches: Collection<MessagePatch>): Flow<Boolean> {
        return flow {
            val uri = getMessageContentUriFor(accountId)
            val operations = ArrayList<ContentProviderOperation>(patches.size)
            for (patch in patches) {
                val cv = ContentValues()
                patch.reaction.requireNonNull { to ->
                    if (!to.keepMyReaction) {
                        cv.put(MessagesColumns.REACTION_ID, to.reactionId)
                    }
                    to.reactions.ifNonNullNoEmpty({
                        cv.put(
                            MessagesColumns.REACTIONS,
                            MsgPack.encodeToByteArrayEx(
                                ListSerializer(ReactionEntity.serializer()),
                                it
                            )
                        )
                    }, {
                        cv.putNull(
                            MessagesColumns.REACTIONS
                        )
                    })
                }

                patch.deletion.requireNonNull {
                    cv.put(MessagesColumns.DELETED, it.deleted)
                    cv.put(MessagesColumns.DELETED_FOR_ALL, it.deletedForAll)
                }
                patch.important.requireNonNull {
                    cv.put(MessagesColumns.IMPORTANT, it.important)
                }

                if (cv.size() > 0) {
                    operations.add(
                        ContentProviderOperation.newUpdate(uri)
                            .withValues(cv)
                            .withSelection(
                                MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?",
                                arrayOf(patch.peerId.toString(), patch.cmId.toString())
                            )
                            .build()
                    )
                }
            }
            if (operations.isNotEmpty()) {
                contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            }
            emit(true)
        }
    }

    override fun getMessageStatus(accountId: Long, cmId: Int, peerId: Long): Flow<Int> {
        return flow {
            val cursor = contentResolver.query(
                getMessageContentUriFor(accountId),
                arrayOf(MessagesColumns.STATUS),
                MessagesColumns.FULL_PEER_ID + " = ? AND " + MessagesColumns.FULL_CONVERSATION_MESSAGE_ID + " = ?",
                arrayOf(peerId.toString(), cmId.toString()),
                null
            )
            var result: Int? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    result = c.getInt(MessagesColumns.STATUS)
                }
            }
            if (result == null) {
                throw RecordNotFoundException("Message with id $cmId not found")
            }
            emit(result)
        }
    }

    private fun findDraftCmId(accountId: Long, peerId: Long): Int? {
        val columns = arrayOf(MessagesColumns.CONVERSATION_MESSAGE_ID)
        val uri = getMessageContentUriFor(accountId)
        val cursor = contentResolver.query(
            uri,
            columns,
            MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.STATUS + " = ?",
            arrayOf(peerId.toString(), MessageStatus.EDITING.toString()),
            null
        )
        var id: Int? = null
        cursor?.use { c ->
            if (c.moveToNext()) {
                id = c.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID)
            }
        }
        return id
    }

    override fun changeMessageStatus(
        accountId: Long,
        dbCmId: Int,
        peerId: Long,
        @MessageStatus status: Int,
        vkCmId: Int?,
        vkMessageId: Int?
    ): Flow<Boolean> {
        return flow {
            val contentValues = ContentValues()
            contentValues.put(MessagesColumns.STATUS, status)
            if (vkCmId != null) {
                contentValues.put(MessagesColumns.CONVERSATION_MESSAGE_ID, vkCmId)
            }
            if (vkMessageId != null) {
                contentValues.put(MessagesColumns.MESSAGE_ID, vkMessageId)
            }
            val uri = getMessageContentUriFor(accountId)
            val count = contentResolver.update(
                uri,
                contentValues,
                MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?",
                arrayOf(peerId.toString(), dbCmId.toString())
            )
            if (count > 0) {
                emit(true)
                return@flow
            }
            if (vkCmId != null) {
                val found = contentResolver.query(
                    uri,
                    arrayOf(MessagesColumns.CONVERSATION_MESSAGE_ID),
                    MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?",
                    arrayOf(peerId.toString(), vkCmId.toString()),
                    null
                )?.use { cursor ->
                    cursor.moveToNext()
                } == true
                if (found) {
                    emit(true)
                    return@flow
                }
            }
            throw NotFoundException()
        }
    }

    override fun deleteMessage(accountId: Long, cmId: Int, peerId: Long): Flow<Boolean> {
        require(cmId != 0 && peerId != 0L) { "Invalid message id: $cmId or peer id: $peerId" }
        return flow {
            val uri = getMessageContentUriFor(accountId)
            val count = contentResolver.delete(
                uri,
                MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?",
                arrayOf(peerId.toString(), cmId.toString())
            )
            emit(count > 0)
        }
    }

    override fun deleteMessages(
        accountId: Long,
        cmIds: Collection<Pair<Long, Int>>
    ): Flow<Boolean> {
        return flow {
            val uri = getMessageContentUriFor(accountId)

            val where = cmIds.joinToString(" OR ", prefix = "(", postfix = ")") {
                "(${MessagesColumns.FULL_PEER_ID} = ${it.first} AND " +
                        "${MessagesColumns.FULL_CONVERSATION_MESSAGE_ID} = ${it.second})"
            }
            val count = contentResolver.delete(uri, where, null)
            emit(count > 0)
        }
    }

    override fun changeMessagesStatus(
        accountId: Long,
        peerId: Long,
        cmIds: Collection<Int>,
        @MessageStatus status: Int
    ): Flow<Boolean> {
        return flow {
            val copy: Set<Int> = HashSet(cmIds)
            val contentValues = ContentValues()
            contentValues.put(MessagesColumns.STATUS, status)
            val uri = getMessageContentUriFor(accountId)
            val where = MessagesColumns.FULL_CONVERSATION_MESSAGE_ID + " IN(" + join(
                ",",
                copy
            ) + ") AND " + MessagesColumns.FULL_PEER_ID + " = ?"
            val count = contentResolver.update(
                uri, contentValues,
                where, arrayOf(peerId.toString())
            )
            if (count > 0) {
                emit(true)
            } else {
                throw NotFoundException()
            }
        }
    }

    override fun getMissingMessages(
        accountId: Long,
        cmIds: Collection<Pair<Long, Int>>
    ): Flow<Collection<Pair<Long, Int>>> {
        return flow {
            val copy: MutableList<Pair<Long, Int>> = ArrayList(cmIds)
            val uri = getMessageContentUriFor(accountId)
            val projection =
                arrayOf(MessagesColumns.PEER_ID, MessagesColumns.CONVERSATION_MESSAGE_ID)

            val where = cmIds.joinToString(" OR ", prefix = "(", postfix = ")") {
                "(${MessagesColumns.FULL_PEER_ID} = ${it.first} AND " +
                        "${MessagesColumns.FULL_CONVERSATION_MESSAGE_ID} = ${it.second})"
            }
            contentResolver.query(uri, projection, where, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID)
                    val peerId = cursor.getLong(MessagesColumns.PEER_ID)
                    copy.removeIf {
                        it.first == peerId && it.second == id
                    }
                }
            }
            emit(ArrayList(copy))
        }
    }

    override fun findMessagesByIds(
        accountId: Long,
        cmIds: List<Pair<Long, Int>>,
        withAttachments: Boolean,
        withForwardMessages: Boolean
    ): Flow<List<MessageDboEntity>> {
        return flow {
            val uri = getMessageContentUriFor(accountId)
            val where: String
            val args: Array<String>?
            if (cmIds.size == 1) {
                where =
                    MessagesColumns.PEER_ID + " = ? AND " + MessagesColumns.CONVERSATION_MESSAGE_ID + " = ?"
                args = arrayOf(cmIds[0].first.toString(), cmIds[0].second.toString())
            } else {
                where = cmIds.joinToString(" OR ", prefix = "(", postfix = ")") {
                    "(${MessagesColumns.FULL_PEER_ID} = ${it.first} AND " +
                            "${MessagesColumns.FULL_CONVERSATION_MESSAGE_ID} = ${it.second})"
                }
                args = null
            }
            val cursor = contentResolver.query(uri, null, where, args, null)
            val dbos = ArrayList<MessageDboEntity>(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    val dbo = fullMapDbo(
                        accountId = accountId,
                        cursor = c,
                        withAttachments = withAttachments,
                        withForwardMessages = withForwardMessages
                    )
                    val position = dbos.size - c.position
                    dbos.add(position, dbo)
                }
            }
            emit(dbos)
        }
    }

    override fun findFirstUnsentMessage(
        accountIds: Collection<Long>,
        withAttachments: Boolean,
        withForwardMessages: Boolean
    ): Flow<Pair<Long, MessageDboEntity>?> {
        return flow {
            val where = MessagesColumns.STATUS + " = ?"
            val args = arrayOf(MessageStatus.QUEUE.toString())
            val orderBy = MessagesColumns.DATE + " ASC LIMIT 1"
            for (accountId in accountIds) {
                if (!isActive()) {
                    break
                }
                val uri = getMessageContentUriFor(accountId)
                val entity = contentResolver.query(uri, null, where, args, orderBy)?.use { cursor ->
                    if (cursor.moveToNext()) {
                        fullMapDbo(
                            accountId = accountId,
                            cursor = cursor,
                            withAttachments = withAttachments,
                            withForwardMessages = withForwardMessages
                        )
                    } else {
                        null
                    }
                }
                if (entity != null) {
                    emit(Pair(accountId, entity))
                    return@flow
                }
            }
            emit(null)
        }
    }

    override fun requeueMessagesWithStatus(
        accountIds: Collection<Long>,
        @MessageStatus status: Int
    ): Flow<Int> {
        return flow {
            val contentValues = ContentValues()
            contentValues.put(MessagesColumns.STATUS, MessageStatus.QUEUE)
            var total = 0
            for (accountId in accountIds) {
                if (!isActive()) {
                    break
                }
                total += contentResolver.update(
                    getMessageContentUriFor(accountId),
                    contentValues,
                    MessagesColumns.STATUS + " = ?",
                    arrayOf(status.toString())
                )
            }
            emit(total)
        }
    }

    override fun findMessageIdsWithStatus(
        accountIds: Collection<Long>,
        @MessageStatus status: Int
    ): Flow<List<Triple<Long, Long, Int>>> {
        return flow {
            val result = ArrayList<Triple<Long, Long, Int>>()
            val projection = arrayOf(
                MessagesColumns.PEER_ID,
                MessagesColumns.CONVERSATION_MESSAGE_ID
            )
            val where = MessagesColumns.STATUS + " = ?"
            val args = arrayOf(status.toString())
            for (accountId in accountIds) {
                if (!isActive()) {
                    break
                }
                contentResolver.query(
                    getMessageContentUriFor(accountId),
                    projection,
                    where,
                    args,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        result.add(
                            Triple(
                                accountId,
                                cursor.getLong(0),
                                cursor.getInt(1)
                            )
                        )
                    }
                }
            }
            emit(result)
        }
    }

    companion object {
        private const val ORDER_BY =
            "${MessagesColumns.FULL_STATUS}, ${MessagesColumns.FULL_CONVERSATION_MESSAGE_ID} ASC"

        suspend fun appendDboOperation(
            attachments: IAttachmentsStorage,
            accountId: Long,
            dbo: MessageDboEntity,
            target: MutableList<ContentProviderOperation>
        ): Int {
            val cv = ContentValues()
            cv.put(MessagesColumns.CONVERSATION_MESSAGE_ID, dbo.cmId)
            cv.put(MessagesColumns.PEER_ID, dbo.peerId)
            cv.put(MessagesColumns.MESSAGE_ID, dbo.messageId)
            cv.put(MessagesColumns.FROM_ID, dbo.fromId)
            cv.put(MessagesColumns.DATE, dbo.date)
            //cv.put(MessageColumns.READ_STATE, dbo.isRead());
            cv.put(MessagesColumns.OUT, dbo.isOut)
            //cv.put(MessageColumns.TITLE, dbo.getTitle());
            cv.put(MessagesColumns.TEXT, dbo.text)
            cv.put(MessagesColumns.IMPORTANT, dbo.isImportant)
            cv.put(MessagesColumns.DELETED, dbo.isDeleted)
            cv.put(MessagesColumns.STATUS, dbo.status)
            cv.put(MessagesColumns.ACTION, dbo.action)
            cv.put(MessagesColumns.ACTION_MID, dbo.actionMemberId)
            cv.put(MessagesColumns.ACTION_EMAIL, dbo.actionEmail)
            cv.put(MessagesColumns.ACTION_TEXT, dbo.actionText)
            cv.put(MessagesColumns.ACTION_PHOTO_50, dbo.actionPhoto50)
            cv.put(MessagesColumns.ACTION_PHOTO_100, dbo.actionPhoto100)
            cv.put(MessagesColumns.ACTION_PHOTO_200, dbo.actionPhoto200)
            cv.put(MessagesColumns.RANDOM_ID, dbo.randomId)
            dbo.extras.ifNonNull({
                cv.put(
                    MessagesColumns.EXTRAS,
                    MsgPack.encodeToByteArrayEx(
                        MapSerializer(Int.serializer(), String.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(
                    MessagesColumns.EXTRAS
                )
            })

            dbo.keyboard.ifNonNull({
                cv.put(
                    MessagesColumns.KEYBOARD,
                    MsgPack.encodeToByteArrayEx(KeyboardEntity.serializer(), it)
                )
            }, {
                cv.putNull(
                    MessagesColumns.KEYBOARD
                )
            })
            dbo.reactions.ifNonNull({
                cv.put(
                    MessagesColumns.REACTIONS,
                    MsgPack.encodeToByteArrayEx(ListSerializer(ReactionEntity.serializer()), it)
                )
            }, {
                cv.putNull(
                    MessagesColumns.REACTIONS
                )
            })
            cv.put(MessagesColumns.UPDATE_TIME, dbo.updateTime)
            cv.put(MessagesColumns.REACTION_ID, dbo.reactionId)
            cv.put(MessagesColumns.VERSION, dbo.version)
            cv.put(MessagesColumns.PAYLOAD, dbo.payload)
            attachments.attachToBlobSync(cv, AttachmentFor.MESSAGE, dbo.getAttachments())
                .singleOrNull()

            dbo.forwardMessages.ifNonNullNoEmpty({
                cv.put(
                    MessagesColumns.FORWARD_BLOB,
                    MsgPack.encodeToByteArrayEx(
                        ListSerializer(MessageDboEntity.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(MessagesColumns.FORWARD_BLOB)
            })

            val uri = getMessageContentUriFor(accountId)
            val builder = ContentProviderOperation.newInsert(uri)
                .withValues(cv)

            return addToListAndReturnIndex(target, builder.build())
        }

        internal fun baseMapDbo(cursor: Cursor): MessageDboEntity {
            @MessageStatus val status =
                cursor.getInt(MessagesColumns.STATUS)
            @ChatAction val action =
                cursor.getInt(MessagesColumns.ACTION)
            val localId = cursor.getLong(BaseColumns._ID)
            val cmId = cursor.getInt(MessagesColumns.CONVERSATION_MESSAGE_ID)
            val peerId = cursor.getLong(MessagesColumns.PEER_ID)
            val fromId = cursor.getLong(MessagesColumns.FROM_ID)
            var extras: Map<Int, String>? = null
            var keyboard: KeyboardEntity? = null
            var reactions: List<ReactionEntity>? = null
            val extrasText = cursor.getBlob(MessagesColumns.EXTRAS)
            if (extrasText.nonNullNoEmpty()) {
                extras = MsgPack.decodeFromByteArrayEx(
                    MapSerializer(
                        Int.serializer(),
                        String.serializer()
                    ), extrasText
                )
            }
            val keyboardText =
                cursor.getBlob(MessagesColumns.KEYBOARD)
            if (keyboardText.nonNullNoEmpty()) {
                keyboard = MsgPack.decodeFromByteArrayEx(KeyboardEntity.serializer(), keyboardText)
            }

            val reactionText =
                cursor.getBlob(MessagesColumns.REACTIONS)
            if (reactionText.nonNullNoEmpty()) {
                reactions = MsgPack.decodeFromByteArrayEx(
                    ListSerializer(ReactionEntity.serializer()),
                    reactionText
                )
            }

            return MessageDboEntity().set(cmId, peerId, fromId)
                .setMessageId(cursor.getInt(MessagesColumns.MESSAGE_ID))
                .setLocalId(localId)
                .setStatus(status)
                .setAction(action)
                .setExtras(extras)
                .setText(cursor.getString(MessagesColumns.TEXT)) //.setRead(cursor.getBoolean(MessageColumns.READ_STATE))
                .setOut(cursor.getBoolean(MessagesColumns.OUT))
                .setStatus(status)
                .setDate(cursor.getLong(MessagesColumns.DATE))
                .setDeleted(cursor.getBoolean(MessagesColumns.DELETED))
                .setDeletedForAll(cursor.getBoolean(MessagesColumns.DELETED_FOR_ALL)) //.setTitle(cursor.getString(MessageColumns.TITLE))
                .setImportant(cursor.getBoolean(MessagesColumns.IMPORTANT))
                .setAction(action)
                .setActionMemberId(cursor.getLong(MessagesColumns.ACTION_MID))
                .setActionEmail(cursor.getString(MessagesColumns.ACTION_EMAIL))
                .setActionText(cursor.getString(MessagesColumns.ACTION_TEXT))
                .setActionPhoto50(cursor.getString(MessagesColumns.ACTION_PHOTO_50))
                .setActionPhoto100(cursor.getString(MessagesColumns.ACTION_PHOTO_100))
                .setActionPhoto200(cursor.getString(MessagesColumns.ACTION_PHOTO_200))
                .setRandomId(cursor.getLong(MessagesColumns.RANDOM_ID))
                .setUpdateTime(cursor.getLong(MessagesColumns.UPDATE_TIME))
                .setReactionId(cursor.getInt(MessagesColumns.REACTION_ID))
                .setVersion(cursor.getInt(MessagesColumns.VERSION))
                .setPayload(cursor.getString(MessagesColumns.PAYLOAD))
                .setKeyboard(keyboard)
                .setReactions(reactions)
        }
    }
}
