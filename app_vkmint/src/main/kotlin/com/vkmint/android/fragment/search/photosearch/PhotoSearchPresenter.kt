package com.vkmint.android.fragment.search.photosearch

import android.os.Bundle
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IPhotosInteractor
import com.vkmint.android.fragment.search.abssearch.AbsSearchPresenter
import com.vkmint.android.fragment.search.criteria.PhotoSearchCriteria
import com.vkmint.android.fragment.search.nextfrom.IntNextFrom
import com.vkmint.android.fragment.search.options.SimpleGPSOption
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.Photo
import dev.ragnarok.fenrir.module.FenrirNative
import dev.ragnarok.fenrir.module.parcel.ParcelFlags
import dev.ragnarok.fenrir.module.parcel.ParcelNative
import com.vkmint.android.settings.Settings
import com.vkmint.common.trimmedNonNullNoEmpty
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class PhotoSearchPresenter(
    accountId: Long,
    criteria: PhotoSearchCriteria?,
    savedInstanceState: Bundle?
) : AbsSearchPresenter<IPhotoSearchView, PhotoSearchCriteria, Photo, IntNextFrom>(
    accountId,
    criteria,
    savedInstanceState
) {
    private val photoInteractor: IPhotosInteractor = InteractorFactory.photo
    override val initialNextFrom: IntNextFrom
        get() = IntNextFrom(0)

    override fun readParcelSaved(savedInstanceState: Bundle, key: String): PhotoSearchCriteria? {
        return savedInstanceState.getParcelableCompat(key)
    }

    override fun isAtLast(startFrom: IntNextFrom): Boolean {
        return startFrom.offset == 0
    }

    override fun doSearch(
        accountId: Long,
        criteria: PhotoSearchCriteria,
        startFrom: IntNextFrom
    ): Flow<Pair<List<Photo>, IntNextFrom>> {
        val offset = startFrom.offset
        val nextFrom = IntNextFrom(50 + offset)
        return photoInteractor.search(accountId, criteria, offset, 50)
            .map { photos -> Pair(photos, nextFrom) }
    }

    override fun instantiateEmptyCriteria(): PhotoSearchCriteria {
        return PhotoSearchCriteria("")
    }

    override fun canSearch(criteria: PhotoSearchCriteria?): Boolean {
        return criteria?.query.trimmedNonNullNoEmpty() || (criteria?.findOptionByKey<SimpleGPSOption>(
            PhotoSearchCriteria.KEY_GPS
        ))?.has() == true
    }

    fun firePhotoClick(wrapper: Photo) {
        var Index = 0
        var trig = false
        val photos_ret = ArrayList<Photo>(data.size)
        for (i in data.indices) {
            val photo = data[i]
            photos_ret.add(photo)
            if (!trig && photo.getObjectId() == wrapper.getObjectId() && photo.ownerId == wrapper.ownerId) {
                Index = i
                trig = true
            }
        }
        val finalIndex = Index
        if (FenrirNative.isNativeLoaded && Settings.get().main().isNative_parcel_photo) {
            appendJob(
                flow {
                    val mem = ParcelNative.create(ParcelFlags.NULL_LIST)
                    mem.writeInt(photos_ret.size)
                    for (i in photos_ret.indices) {
                        if (!isActive()) {
                            mem.forceDestroy()
                            return@flow
                        }
                        val photo = photos_ret[i]
                        mem.writeParcelable(photo)
                    }
                    if (!isActive()) {
                        mem.forceDestroy()
                    } else {
                        emit(mem.nativePointer)
                    }
                }.fromIOToMain({
                    view?.displayGalleryNative(
                        accountId,
                        it,
                        finalIndex
                    )
                }) { obj -> obj.printStackTrace() })
        } else {
            view?.displayGallery(
                accountId,
                photos_ret,
                finalIndex
            )
        }
    }
}