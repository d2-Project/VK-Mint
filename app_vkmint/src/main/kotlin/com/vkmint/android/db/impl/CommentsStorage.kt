package com.vkmint.android.db.impl

import android.content.ContentProviderOperation
import android.content.ContentProviderResult
import android.content.ContentValues
import android.database.Cursor
import android.provider.BaseColumns
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.db.VKMintContentProvider
import com.vkmint.android.db.VKMintContentProvider.Companion.getCommentsContentUriFor
import com.vkmint.android.db.column.CommentsColumns
import com.vkmint.android.db.impl.AttachmentsStorage.Companion.mapAttachmentsFromBlob
import com.vkmint.android.db.interfaces.ICommentsStorage
import com.vkmint.android.db.model.entity.CommentEntity
import com.vkmint.android.db.model.entity.OwnerEntities
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.Repository
import com.vkmint.android.domain.mappers.Entity2Model
import com.vkmint.android.domain.mappers.Entity2Model.fillCommentOwnerIds
import com.vkmint.android.domain.mappers.Model2Entity
import com.vkmint.android.exception.NotFoundException
import com.vkmint.common.getBlob
import com.vkmint.common.getBoolean
import com.vkmint.common.getInt
import com.vkmint.common.getLong
import com.vkmint.common.getString
import com.vkmint.common.ifNonNullNoEmpty
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.Comment
import com.vkmint.android.model.CommentIntent
import com.vkmint.android.model.CommentUpdate
import com.vkmint.android.model.Commented
import com.vkmint.android.model.DraftComment
import com.vkmint.android.model.criteria.CommentsCriteria
import com.vkmint.common.requireNonNull
import com.vkmint.android.util.Exestime.log
import com.vkmint.android.util.UnixTime.now
import com.vkmint.android.util.Utils.safeCountOf
import com.vkmint.android.util.VKOwnIds
import com.vkmint.common.util.coroutines.CoroutinesUtils.createPublishSubject
import com.vkmint.common.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.singleOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.msgpack.MsgPack

internal class CommentsStorage(base: AppStorages) : AbsStorage(base), ICommentsStorage {
    private val minorUpdatesPublisher = createPublishSubject<CommentUpdate>()
    private val mStoreLock = Any()

    @Suppress("RETURN_VALUE_NOT_USED")
    override fun insert(
        accountId: Long,
        sourceId: Int,
        sourceOwnerId: Long,
        sourceType: Int,
        dbos: List<CommentEntity>,
        owners: OwnerEntities?,
        clearBefore: Boolean
    ): Flow<IntArray> {
        return flow {
            val operations = ArrayList<ContentProviderOperation>()
            if (clearBefore) {
                val delete = ContentProviderOperation
                    .newDelete(getCommentsContentUriFor(accountId))
                    .withSelection(
                        CommentsColumns.SOURCE_ID + " = ? " +
                                " AND " + CommentsColumns.SOURCE_OWNER_ID + " = ? " +
                                " AND " + CommentsColumns.COMMENT_ID + " != ? " +
                                " AND " + CommentsColumns.SOURCE_TYPE + " = ?", arrayOf(
                            sourceId.toString(),
                            sourceOwnerId.toString(),
                            CommentsColumns.PROCESSING_COMMENT_ID.toString(),
                            sourceType.toString()
                        )
                    ).build()
                operations.add(delete)
            }
            val indexes = IntArray(dbos.size)
            for (i in dbos.indices) {
                val dbo = dbos[i]
                val cv = getCV(sourceId, sourceOwnerId, sourceType, dbo)
                stores.attachments()
                    .attachToBlobSync(cv, AttachmentFor.COMMENT, dbo.getAttachments())
                    .singleOrNull()

                val mainPostHeaderOperation = ContentProviderOperation
                    .newInsert(getCommentsContentUriFor(accountId))
                    .withValues(cv)
                    .build()
                val mainPostHeaderIndex =
                    addToListAndReturnIndex(operations, mainPostHeaderOperation)
                indexes[i] = mainPostHeaderIndex
            }
            if (owners != null) {
                OwnersStorage.appendOwnersInsertOperations(operations, accountId, owners)
            }
            var results: Array<ContentProviderResult>
            synchronized(mStoreLock) {
                results = context.contentResolver.applyBatch(
                    VKMintContentProvider.AUTHORITY,
                    operations
                )
            }
            val ids = IntArray(dbos.size)
            for (i in indexes.indices) {
                val index = indexes[i]
                val result = results[index]
                ids[i] = extractId(result)
            }
            emit(ids)
        }
    }

    private fun createCursorByCriteria(criteria: CommentsCriteria): Cursor? {
        val uri = getCommentsContentUriFor(criteria.accountId)
        val range = criteria.range
        val commented = criteria.commented
        return if (range == null) {
            contentResolver.query(
                uri, null,
                CommentsColumns.SOURCE_ID + " = ? AND " +
                        CommentsColumns.SOURCE_OWNER_ID + " = ? AND " +
                        CommentsColumns.SOURCE_TYPE + " = ? AND " +
                        CommentsColumns.COMMENT_ID + " != ?", arrayOf(
                    commented.sourceId.toString(),
                    commented.sourceOwnerId.toString(),
                    commented.sourceType.toString(),
                    CommentsColumns.PROCESSING_COMMENT_ID.toString()
                ),
                CommentsColumns.COMMENT_ID + " DESC"
            )
        } else {
            contentResolver.query(
                uri,
                null,
                BaseColumns._ID + " >= ? AND " + BaseColumns._ID + " <= ?",
                arrayOf(range.first.toString(), range.last.toString()),
                CommentsColumns.COMMENT_ID + " DESC"
            )
        }
    }

    override fun getDbosByCriteria(criteria: CommentsCriteria): Flow<List<CommentEntity>> {
        return flow {
            val cursor = createCursorByCriteria(criteria)
            val dbos: MutableList<CommentEntity> = ArrayList(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    dbos.add(
                        mapDbo(c)
                    )
                }
            }
            emit(dbos)
        }
    }

    override fun findEditingComment(accountId: Long, commented: Commented): Flow<DraftComment?> {
        return flow {
            val cursor = contentResolver.query(
                getCommentsContentUriFor(accountId), null,
                CommentsColumns.COMMENT_ID + " = ? AND " +
                        CommentsColumns.SOURCE_ID + " = ? AND " +
                        CommentsColumns.SOURCE_OWNER_ID + " = ? AND " +
                        CommentsColumns.SOURCE_TYPE + " = ?", arrayOf(
                    CommentsColumns.PROCESSING_COMMENT_ID.toString(),
                    commented.sourceId.toString(),
                    commented.sourceOwnerId.toString(),
                    commented.sourceType.toString()
                ), null
            )
            var comment: DraftComment? = null
            cursor?.use { c ->
                if (c.moveToNext()) {
                    val dbid = c.getInt(BaseColumns._ID)
                    val text = c.getString(CommentsColumns.TEXT)
                    comment = DraftComment(dbid).setText(text)
                }
            }
            emit(comment)
        }.map { comment ->
            comment?.setAttachmentsCount(
                stores.attachments().getAttachmentsCount(
                    accountId = accountId,
                    attachmentFor = AttachmentFor.COMMENT,
                    attachToDbId = comment.id,
                    attachToElement = null
                ).single()
            )
        }
    }

    override fun saveDraftComment(
        accountId: Long,
        commented: Commented,
        text: String?,
        replyToUser: Long,
        replyToComment: Int
    ): Flow<Int> {
        return flow {
            val start = System.currentTimeMillis()
            var id = findCommentDbId(accountId, CommentsColumns.PROCESSING_COMMENT_ID, commented)
            val contentValues = ContentValues()
            contentValues.put(CommentsColumns.COMMENT_ID, CommentsColumns.PROCESSING_COMMENT_ID)
            contentValues.put(CommentsColumns.TEXT, text)
            contentValues.put(CommentsColumns.SOURCE_ID, commented.sourceId)
            contentValues.put(CommentsColumns.SOURCE_OWNER_ID, commented.sourceOwnerId)
            contentValues.put(CommentsColumns.SOURCE_TYPE, commented.sourceType)
            contentValues.put(CommentsColumns.FROM_ID, accountId)
            contentValues.put(CommentsColumns.DATE, now())
            contentValues.put(CommentsColumns.REPLY_TO_USER, replyToUser)
            contentValues.put(CommentsColumns.REPLY_TO_COMMENT, replyToComment)
            contentValues.put(CommentsColumns.THREADS_COUNT, 0)
            contentValues.putNull(CommentsColumns.THREADS)
            contentValues.put(CommentsColumns.LIKES, 0)
            contentValues.put(CommentsColumns.USER_LIKES, false)
            contentValues.put(CommentsColumns.CAN_EDIT, true)
            contentValues.put(CommentsColumns.CAN_LIKE, true)
            val commentsWithAccountUri = getCommentsContentUriFor(accountId)
            if (id == null) {
                val uri = contentResolver.insert(commentsWithAccountUri, contentValues)
                id = extractId(uri)
            } else {
                contentResolver.update(
                    commentsWithAccountUri, contentValues,
                    BaseColumns._ID + " = ?", arrayOf(id.toString())
                )
            }
            log("CommentsStorage.saveDraftComment", start, "id: $id")
            emit(id)
        }
    }

    override fun commitMinorUpdate(update: CommentUpdate): Flow<Boolean> {
        return flow {
            val cv = ContentValues()
            update.likeUpdate.requireNonNull {
                cv.put(CommentsColumns.USER_LIKES, it.userLikes)
                cv.put(CommentsColumns.LIKES, it.count)
            }
            update.deleteUpdate.requireNonNull {
                cv.put(CommentsColumns.DELETED, it.deleted)
            }
            val uri = getCommentsContentUriFor(update.accountId)
            contentResolver.update(
                uri, cv, CommentsColumns.COMMENT_ID + " = ? AND " +
                        CommentsColumns.SOURCE_ID + " = ? AND " +
                        CommentsColumns.SOURCE_OWNER_ID + " = ? AND " +
                        CommentsColumns.SOURCE_TYPE + " = ?", arrayOf(
                    update.commentId.toString(),
                    update.commented.sourceId.toString(),
                    update.commented.sourceOwnerId.toString(),
                    update.commented.sourceType.toString()
                )
            )
            minorUpdatesPublisher.emit(update)
            emit(true)
        }
    }

    @Suppress("RETURN_VALUE_NOT_USED")
    override fun commitEditComment(
        accountId: Long,
        commentId: Int,
        commented: Commented,
        text: String?,
        attachments: List<AbsModel>?
    ): Flow<Comment> {
        return flow {
            val dbId = findCommentDbId(accountId, commentId, commented) ?: throw NotFoundException()

            val cv = ContentValues()
            cv.put(CommentsColumns.TEXT, text)

            stores.attachments().attachToBlobSync(
                cv,
                AttachmentFor.COMMENT,
                Model2Entity.buildDboAttachments(attachments.orEmpty())
            ).singleOrNull()

            val uri = getCommentsContentUriFor(accountId)
            contentResolver.update(
                uri, cv, BaseColumns._ID + " = ?", arrayOf(
                    dbId.toString()
                )
            )
            emit(dbId)
        }.flatMapConcat { dbId ->
            getByDbId(accountId, dbId).flatMapConcat { ce ->
                val ownids = VKOwnIds()
                fillCommentOwnerIds(ownids, ce)
                Repository.owners
                    .findBaseOwnersDataAsBundle(
                        accountId,
                        ownids.all,
                        FetchMode.ANY
                    )
                    .map { owns ->
                        Entity2Model.buildCommentFromDbo(ce, owns) ?: throw NotFoundException()
                    }
            }
        }
    }

    override fun observeMinorUpdates(): SharedFlow<CommentUpdate> {
        return minorUpdatesPublisher
    }

    override fun deleteByDbId(accountId: Long, dbId: Int): Flow<Boolean> {
        return flow {
            val uri = getCommentsContentUriFor(accountId)
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(dbId.toString())
            contentResolver.delete(uri, where, args)
            emit(true)
        }
    }

    override fun updateDraftCommentAndGet(
        accountId: Long,
        dbId: Int,
        newCommentId: Int,
        intent: CommentIntent
    ): Flow<Comment> {
        return flow {
            val cv = ContentValues()
            cv.put(CommentsColumns.COMMENT_ID, newCommentId)
            cv.put(CommentsColumns.DATE, now())
            cv.put(CommentsColumns.TEXT, intent.message)
            cv.put(CommentsColumns.REPLY_TO_USER, intent.replyToUser)
            cv.put(CommentsColumns.REPLY_TO_COMMENT, intent.replyToComment ?: 0)
            val uri = getCommentsContentUriFor(accountId)
            contentResolver.update(
                uri, cv, BaseColumns._ID + " = ?", arrayOf(
                    dbId.toString()
                )
            )
            emit(true)
        }.flatMapConcat {
            getByDbId(accountId, dbId).flatMapConcat { ce ->
                val ownids = VKOwnIds()
                fillCommentOwnerIds(ownids, ce)
                Repository.owners
                    .findBaseOwnersDataAsBundle(
                        accountId,
                        ownids.all,
                        FetchMode.ANY
                    )
                    .map { owns ->
                        Entity2Model.buildCommentFromDbo(ce, owns) ?: throw NotFoundException()
                    }
                    .map {
                        if (intent.stickerId != null) {
                            it.setText("[sticker]")
                        }
                        it
                    }
            }
        }
    }

    override fun getByDbId(accountId: Long, dbId: Int): Flow<CommentEntity> {
        return flow {
            val uri = getCommentsContentUriFor(accountId)
            val where = BaseColumns._ID + " = ?"
            val args = arrayOf(dbId.toString())
            val comment = contentResolver.query(uri, null, where, args, null)?.use { cursor ->
                if (cursor.moveToNext()) mapDbo(cursor) else null
            } ?: throw NotFoundException()
            emit(comment)
        }
    }

    private fun findCommentDbId(aid: Long, commentId: Int, commented: Commented): Int? {
        val projection = arrayOf(BaseColumns._ID)
        val cursor = contentResolver.query(
            getCommentsContentUriFor(aid), projection,
            CommentsColumns.COMMENT_ID + " = ? AND " +
                    CommentsColumns.SOURCE_ID + " = ? AND " +
                    CommentsColumns.SOURCE_OWNER_ID + " = ? AND " +
                    CommentsColumns.SOURCE_TYPE + " = ?", arrayOf(
                commentId.toString(),
                commented.sourceId.toString(),
                commented.sourceOwnerId.toString(),
                commented.sourceType.toString()
            ), null
        )
        var result: Int? = null
        cursor?.use { c ->
            if (c.moveToNext()) {
                result = c.getInt(0)
            }
        }
        return result
    }

    private fun mapDbo(
        cursor: Cursor
    ): CommentEntity {
        val sourceId = cursor.getInt(CommentsColumns.SOURCE_ID)
        val sourceOwnerId =
            cursor.getLong(CommentsColumns.SOURCE_OWNER_ID)
        val sourceType = cursor.getInt(CommentsColumns.SOURCE_TYPE)
        val sourceAccessKey =
            cursor.getString(CommentsColumns.SOURCE_ACCESS_KEY)
        val id = cursor.getInt(CommentsColumns.COMMENT_ID)
        val threadsJson = cursor.getBlob(CommentsColumns.THREADS)
        val dbo = CommentEntity().set(sourceId, sourceOwnerId, sourceType, sourceAccessKey, id)
            .setFromId(cursor.getLong(CommentsColumns.FROM_ID))
            .setDate(cursor.getLong(CommentsColumns.DATE))
            .setText(cursor.getString(CommentsColumns.TEXT))
            .setReplyToUserId(cursor.getLong(CommentsColumns.REPLY_TO_USER))
            .setThreadsCount(cursor.getInt(CommentsColumns.THREADS_COUNT))
            .setReplyToComment(cursor.getInt(CommentsColumns.REPLY_TO_COMMENT))
            .setLikesCount(cursor.getInt(CommentsColumns.LIKES))
            .setUserLikes(cursor.getBoolean(CommentsColumns.USER_LIKES))
            .setCanLike(cursor.getBoolean(CommentsColumns.CAN_LIKE))
            .setCanEdit(cursor.getBoolean(CommentsColumns.CAN_EDIT))
            .setDeleted(cursor.getBoolean(CommentsColumns.DELETED))
        if (threadsJson != null) {
            dbo.setThreads(
                MsgPack.decodeFromByteArrayEx(
                    ListSerializer(CommentEntity.serializer()),
                    threadsJson
                )
            )
        }
        dbo.setAttachments(
            mapAttachmentsFromBlob(cursor, AttachmentFor.COMMENT)
        )
        return dbo
    }

    companion object {
        fun getCV(
            sourceId: Int,
            sourceOwnerId: Long,
            sourceType: Int,
            dbo: CommentEntity
        ): ContentValues {
            val cv = ContentValues()
            cv.put(CommentsColumns.COMMENT_ID, dbo.id)
            cv.put(CommentsColumns.FROM_ID, dbo.fromId)
            cv.put(CommentsColumns.DATE, dbo.date)
            cv.put(CommentsColumns.TEXT, dbo.text)
            cv.put(CommentsColumns.REPLY_TO_USER, dbo.replyToUserId)
            cv.put(CommentsColumns.REPLY_TO_COMMENT, dbo.replyToComment)
            cv.put(CommentsColumns.THREADS_COUNT, dbo.threadsCount)
            dbo.threads.ifNonNullNoEmpty({
                cv.put(
                    CommentsColumns.THREADS,
                    MsgPack.encodeToByteArrayEx(ListSerializer(CommentEntity.serializer()), it)
                )
            }, {
                cv.putNull(CommentsColumns.THREADS)
            })
            cv.put(CommentsColumns.LIKES, dbo.likesCount)
            cv.put(CommentsColumns.USER_LIKES, dbo.isUserLikes)
            cv.put(CommentsColumns.CAN_LIKE, dbo.isCanLike)
            cv.put(CommentsColumns.CAN_EDIT, dbo.isCanEdit)
            cv.put(CommentsColumns.SOURCE_ID, sourceId)
            cv.put(CommentsColumns.SOURCE_OWNER_ID, sourceOwnerId)
            cv.put(CommentsColumns.SOURCE_TYPE, sourceType)
            cv.put(CommentsColumns.DELETED, dbo.isDeleted)
            return cv
        }
    }

}
