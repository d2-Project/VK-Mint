package com.vkmint.android.db.impl

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.provider.BaseColumns
import com.vkmint.android.db.VKMintContentProvider
import com.vkmint.android.db.VKMintContentProvider.Companion.getCountriesContentUriFor
import com.vkmint.android.db.column.CountriesColumns
import com.vkmint.android.db.interfaces.IDatabaseStore
import com.vkmint.android.db.model.entity.CountryDboEntity
import com.vkmint.common.getInt
import com.vkmint.common.getString
import com.vkmint.android.util.Utils.safeCountOf
import com.vkmint.common.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class DatabaseStorage internal constructor(base: AppStorages) : AbsStorage(base), IDatabaseStore {
    override fun storeCountries(accountId: Long, dbos: List<CountryDboEntity>): Flow<Boolean> {
        return flow {
            val uri = getCountriesContentUriFor(accountId)
            val operations = ArrayList<ContentProviderOperation>(dbos.size + 1)
            operations.add(ContentProviderOperation.newDelete(uri).build())
            for (dbo in dbos) {
                val cv = ContentValues()
                cv.put(BaseColumns._ID, dbo.id)
                cv.put(CountriesColumns.NAME, dbo.title)
                operations.add(
                    ContentProviderOperation.newInsert(uri)
                        .withValues(cv)
                        .build()
                )
            }
            contentResolver.applyBatch(VKMintContentProvider.AUTHORITY, operations)
            emit(true)
        }
    }

    override fun getCountries(accountId: Long): Flow<List<CountryDboEntity>> {
        return flow {
            val uri = getCountriesContentUriFor(accountId)
            val cursor = contentResolver.query(uri, null, null, null, null)
            val dbos: MutableList<CountryDboEntity> = ArrayList(safeCountOf(cursor))
            cursor?.use { c ->
                while (c.moveToNext()) {
                    if (!isActive()) {
                        break
                    }
                    val id = c.getInt(BaseColumns._ID)
                    val title =
                        c.getString(CountriesColumns.NAME)
                    dbos.add(CountryDboEntity().set(id, title))
                }
            }
            emit(dbos)
        }
    }
}