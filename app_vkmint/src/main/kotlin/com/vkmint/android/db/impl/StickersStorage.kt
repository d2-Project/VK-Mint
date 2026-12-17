package com.vkmint.android.db.impl

import android.content.ContentValues
import android.database.Cursor
import android.provider.BaseColumns
import androidx.core.database.sqlite.transaction
import com.vkmint.android.api.model.VKApiStickerNotFull
import com.vkmint.android.db.TempDataHelper
import com.vkmint.android.db.column.StickerSetsColumns
import com.vkmint.android.db.column.StickerSetsCustomColumns
import com.vkmint.android.db.column.StickersKeywordsColumns
import com.vkmint.android.db.interfaces.IStickersStorage
import com.vkmint.android.db.model.entity.StickerDboEntity
import com.vkmint.android.db.model.entity.StickerSetEntity
import com.vkmint.android.db.model.entity.StickersKeywordsEntity
import com.vkmint.common.getBlob
import com.vkmint.common.getBoolean
import com.vkmint.common.getInt
import com.vkmint.common.getString
import com.vkmint.common.ifNonNull
import com.vkmint.common.insert
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Exestime.log
import com.vkmint.android.util.Utils.safeCountOf
import com.vkmint.android.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.msgpack.MsgPack

internal class StickersStorage(base: AppStorages) : AbsStorage(base), IStickersStorage {
    override fun storeStickerSets(accountId: Long, sets: List<StickerSetEntity>): Flow<Boolean> {
        return flow {
            val start = System.currentTimeMillis()
            val db = TempDataHelper.helper.writableDatabase
            db.transaction {
                val whereDel = StickerSetsColumns.ACCOUNT_ID + " = ?"
                db.delete(StickerSetsColumns.TABLENAME, whereDel, arrayOf(accountId.toString()))
                for ([i, entity] in sets.withIndex()) {
                    db.insert(StickerSetsColumns.TABLENAME, null, createCv(accountId, entity, i))
                }
            }
            log("StickersStorage.storeStickerSets", start, "count: " + safeCountOf(sets))
            emit(true)
        }
    }

    override fun storeStickerSetsCustom(
        accountId: Long,
        sets: List<StickerSetEntity>
    ): Flow<Boolean> {
        return flow {
            val start = System.currentTimeMillis()
            val db = TempDataHelper.helper.writableDatabase
            db.transaction {
                val whereDel = StickerSetsCustomColumns.ACCOUNT_ID + " = ?"
                db.delete(
                    StickerSetsCustomColumns.TABLENAME,
                    whereDel,
                    arrayOf(accountId.toString())
                )
                for ([i, entity] in sets.withIndex()) {
                    db.insert(
                        StickerSetsCustomColumns.TABLENAME,
                        null,
                        createCvCustom(accountId, entity, i)
                    )
                }
            }
            log("StickersStorage.storeStickerSetsCustom", start, "count: " + safeCountOf(sets))
            emit(true)
        }
    }

    override fun clearAccount(accountId: Long): Flow<Boolean> {
        Settings.get().main().del_last_sticker_sets_sync(accountId)
        Settings.get().main().del_last_sticker_sets_custom_sync(accountId)
        Settings.get().main().del_stickers_version_hash(accountId)
        return flow {
            val db = TempDataHelper.helper.writableDatabase
            db.transaction {
                val whereDel = StickerSetsColumns.ACCOUNT_ID + " = ?"
                db.delete(StickerSetsColumns.TABLENAME, whereDel, arrayOf(accountId.toString()))
                val whereDelC = StickerSetsCustomColumns.ACCOUNT_ID + " = ?"
                db.delete(
                    StickerSetsCustomColumns.TABLENAME,
                    whereDelC,
                    arrayOf(accountId.toString())
                )
                val whereDelK = StickersKeywordsColumns.ACCOUNT_ID + " = ?"
                db.delete(
                    StickersKeywordsColumns.TABLENAME,
                    whereDelK,
                    arrayOf(accountId.toString())
                )
            }
            emit(true)
        }
    }

    override fun storeKeyWords(
        accountId: Long,
        sets: List<StickersKeywordsEntity>,
        clear: Boolean
    ): Flow<Boolean> {
        return flow {
            val start = System.currentTimeMillis()
            val db = TempDataHelper.helper.writableDatabase
            db.transaction {
                if (clear) {
                    val whereDel = StickersKeywordsColumns.ACCOUNT_ID + " = ?"
                    db.delete(
                        StickersKeywordsColumns.TABLENAME,
                        whereDel,
                        arrayOf(accountId.toString())
                    )
                }
                for ([id, entity] in sets.withIndex()) {
                    db.insert(
                        StickersKeywordsColumns.TABLENAME,
                        null,
                        createCvStickersKeywords(accountId, entity, id)
                    )
                }
            }
            log("StickersStorage.storeKeyWords", start, "count: " + safeCountOf(sets))
            emit(true)
        }
    }

    override fun getStickerSets(accountId: Long): Flow<List<StickerSetEntity>> {
        return flow {
            val start = System.currentTimeMillis()
            val where =
                "${StickerSetsColumns.ACCOUNT_ID} = ?"
            val whereCustom =
                "${StickerSetsCustomColumns.ACCOUNT_ID} = ?"
            val args = arrayOf(accountId.toString())
            val cursor = TempDataHelper.helper.writableDatabase.query(
                StickerSetsColumns.TABLENAME,
                COLUMNS_STICKER_SET,
                where,
                args,
                null,
                null,
                null
            )
            val stickers: MutableList<StickerSetEntity> = ArrayList(cursor.count)
            cursor.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    stickers.add(mapStickerSet(c))
                }
            }
            stickers.sortByDescending { it.position }

            if (isActive()) {
                TempDataHelper.helper.writableDatabase.query(
                    StickerSetsCustomColumns.TABLENAME,
                    COLUMNS_STICKER_SET_CUSTOM,
                    whereCustom,
                    args,
                    null,
                    null,
                    null
                ).use { customCursor ->
                    while (customCursor.moveToNext()) {
                        if (!isActive()) {
                            break
                        }
                        stickers.insert(0, mapStickerSetCustom(customCursor))
                    }
                }
            }
            log("StickersStorage.get", start, "count: " + stickers.size)
            emit(stickers)
        }
    }

    override fun getKeywordsStickers(accountId: Long, s: String): Flow<List<VKApiStickerNotFull>> {
        return flow {
            val where = "${StickersKeywordsColumns.ACCOUNT_ID} = ?"
            val args = arrayOf(accountId.toString())
            val cursor = TempDataHelper.helper.writableDatabase.query(
                StickersKeywordsColumns.TABLENAME,
                KEYWORDS_STICKER_COLUMNS,
                where,
                args,
                null,
                null,
                null
            )
            val stickers: MutableList<VKApiStickerNotFull> = ArrayList(safeCountOf(cursor))
            cursor.use { c ->
                while (c.moveToNext()) {
                    if (!isActive() || stickers.size > 40) {
                        break
                    }
                    val entity = mapStickersKeywords(c)
                    for (v in entity.keywords) {
                        if (v.contains(s, ignoreCase = true)) {
                            entity.stickers.let { stickers.addAll(it) }
                            break
                        }
                    }
                }
            }
            emit(stickers)
        }
    }

    companion object {
        private val COLUMNS_STICKER_SET = arrayOf(
            BaseColumns._ID,
            StickerSetsColumns.ACCOUNT_ID,
            StickerSetsColumns.POSITION,
            StickerSetsColumns.TITLE,
            StickerSetsColumns.ICON,
            StickerSetsColumns.PURCHASED,
            StickerSetsColumns.PROMOTED,
            StickerSetsColumns.ACTIVE,
            StickerSetsColumns.STICKERS
        )
        private val COLUMNS_STICKER_SET_CUSTOM = arrayOf(
            BaseColumns._ID,
            StickerSetsCustomColumns.ACCOUNT_ID,
            StickerSetsCustomColumns.POSITION,
            StickerSetsCustomColumns.TITLE,
            StickerSetsCustomColumns.ICON,
            StickerSetsCustomColumns.PURCHASED,
            StickerSetsCustomColumns.PROMOTED,
            StickerSetsCustomColumns.ACTIVE,
            StickerSetsCustomColumns.STICKERS
        )
        private val KEYWORDS_STICKER_COLUMNS = arrayOf(
            BaseColumns._ID,
            StickersKeywordsColumns.ACCOUNT_ID,
            StickersKeywordsColumns.KEYWORDS,
            StickersKeywordsColumns.STICKERS
        )

        internal fun createCv(accountId: Long, entity: StickerSetEntity, pos: Int): ContentValues {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, entity.id)
            cv.put(StickerSetsColumns.ACCOUNT_ID, accountId)
            cv.put(StickerSetsColumns.POSITION, pos)
            entity.icon.ifNonNull({
                cv.put(
                    StickerSetsColumns.ICON,
                    MsgPack.encodeToByteArrayEx(
                        ListSerializer(StickerSetEntity.Img.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(StickerSetsColumns.ICON)
            })
            cv.put(StickerSetsColumns.TITLE, entity.title)
            cv.put(StickerSetsColumns.PURCHASED, entity.isPurchased)
            cv.put(StickerSetsColumns.PROMOTED, entity.isPromoted)
            cv.put(StickerSetsColumns.ACTIVE, entity.isActive)

            entity.stickers.ifNonNull({
                cv.put(
                    StickerSetsColumns.STICKERS,
                    MsgPack.encodeToByteArrayEx(ListSerializer(StickerDboEntity.serializer()), it)
                )
            }, {
                cv.putNull(StickerSetsColumns.STICKERS)
            })
            return cv
        }

        internal fun createCvCustom(
            accountId: Long,
            entity: StickerSetEntity,
            pos: Int
        ): ContentValues {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, entity.id)
            cv.put(StickerSetsCustomColumns.ACCOUNT_ID, accountId)
            cv.put(StickerSetsCustomColumns.POSITION, pos)
            entity.icon.ifNonNull({
                cv.put(
                    StickerSetsCustomColumns.ICON,
                    MsgPack.encodeToByteArrayEx(
                        ListSerializer(StickerSetEntity.Img.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(StickerSetsCustomColumns.ICON)
            })
            cv.put(StickerSetsCustomColumns.TITLE, entity.title)
            cv.put(StickerSetsCustomColumns.PURCHASED, entity.isPurchased)
            cv.put(StickerSetsCustomColumns.PROMOTED, entity.isPromoted)
            cv.put(StickerSetsCustomColumns.ACTIVE, entity.isActive)

            entity.stickers.ifNonNull({
                cv.put(
                    StickerSetsCustomColumns.STICKERS,
                    MsgPack.encodeToByteArrayEx(ListSerializer(StickerDboEntity.serializer()), it)
                )
            }, {
                cv.putNull(StickerSetsCustomColumns.STICKERS)
            })
            return cv
        }

        internal fun createCvStickersKeywords(
            accountId: Long,
            entity: StickersKeywordsEntity,
            id: Int
        ): ContentValues {
            val cv = ContentValues()
            cv.put(BaseColumns._ID, id)
            cv.put(StickersKeywordsColumns.ACCOUNT_ID, accountId)
            entity.keywords.ifNonNull({
                cv.put(
                    StickersKeywordsColumns.KEYWORDS,
                    MsgPack.encodeToByteArrayEx(ListSerializer(String.serializer()), it)
                )
            }, {
                cv.putNull(StickersKeywordsColumns.KEYWORDS)
            })
            entity.stickers.ifNonNull({
                cv.put(
                    StickersKeywordsColumns.STICKERS,
                    MsgPack.encodeToByteArrayEx(
                        ListSerializer(VKApiStickerNotFull.serializer()),
                        it
                    )
                )
            }, {
                cv.putNull(StickersKeywordsColumns.STICKERS)
            })
            return cv
        }

        internal fun mapStickerSet(cursor: Cursor): StickerSetEntity {
            val stickersJson = cursor.getBlob(StickerSetsColumns.STICKERS)
            val iconJson = cursor.getBlob(StickerSetsColumns.ICON)
            return StickerSetEntity(cursor.getInt(BaseColumns._ID))
                .setStickers(
                    if (stickersJson == null) null else MsgPack.decodeFromByteArrayEx(
                        ListSerializer(StickerDboEntity.serializer()),
                        stickersJson
                    )
                )
                .setActive(cursor.getBoolean(StickerSetsColumns.ACTIVE))
                .setPurchased(cursor.getBoolean(StickerSetsColumns.PURCHASED))
                .setPromoted(cursor.getBoolean(StickerSetsColumns.PROMOTED))
                .setIcon(
                    if (iconJson == null) null else MsgPack.decodeFromByteArrayEx(
                        ListSerializer(
                            StickerSetEntity.Img.serializer()
                        ), iconJson
                    )
                )
                .setPosition(cursor.getInt(StickerSetsColumns.POSITION))
                .setTitle(cursor.getString(StickerSetsColumns.TITLE))
        }

        internal fun mapStickerSetCustom(cursor: Cursor): StickerSetEntity {
            val stickersJson = cursor.getBlob(StickerSetsCustomColumns.STICKERS)
            val iconJson = cursor.getBlob(StickerSetsCustomColumns.ICON)
            return StickerSetEntity(cursor.getInt(BaseColumns._ID))
                .setStickers(
                    if (stickersJson == null) null else MsgPack.decodeFromByteArrayEx(
                        ListSerializer(StickerDboEntity.serializer()),
                        stickersJson
                    )
                )
                .setActive(cursor.getBoolean(StickerSetsCustomColumns.ACTIVE))
                .setPurchased(cursor.getBoolean(StickerSetsCustomColumns.PURCHASED))
                .setPromoted(cursor.getBoolean(StickerSetsCustomColumns.PROMOTED))
                .setIcon(
                    if (iconJson == null) null else MsgPack.decodeFromByteArrayEx(
                        ListSerializer(
                            StickerSetEntity.Img.serializer()
                        ), iconJson
                    )
                )
                .setPosition(cursor.getInt(StickerSetsCustomColumns.POSITION))
                .setTitle(cursor.getString(StickerSetsCustomColumns.TITLE))
        }

        internal fun mapStickersKeywords(cursor: Cursor): StickersKeywordsEntity {
            val stickersJson =
                cursor.getBlob(StickersKeywordsColumns.STICKERS)
            val keywordsJson =
                cursor.getBlob(StickersKeywordsColumns.KEYWORDS)
            return StickersKeywordsEntity(
                if (keywordsJson == null) emptyList() else MsgPack.decodeFromByteArrayEx(
                    ListSerializer(
                        String.serializer()
                    ), keywordsJson
                ),
                if (stickersJson == null) emptyList() else MsgPack.decodeFromByteArrayEx(
                    ListSerializer(
                        VKApiStickerNotFull.serializer()
                    ), stickersJson
                ),
            )
        }
    }
}