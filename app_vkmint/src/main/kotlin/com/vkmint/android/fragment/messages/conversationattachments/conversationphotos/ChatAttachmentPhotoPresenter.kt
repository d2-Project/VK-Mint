package com.vkmint.android.fragment.messages.conversationattachments.conversationphotos

import android.os.Bundle
import com.vkmint.android.R
import com.vkmint.android.api.model.VKApiPhoto
import com.vkmint.android.api.model.interfaces.VKApiAttachment
import com.vkmint.android.db.Stores
import com.vkmint.android.db.serialize.Serializers
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.fragment.messages.conversationattachments.abschatattachments.BaseChatAttachmentsPresenter
import com.vkmint.android.model.Photo
import com.vkmint.android.model.TmpSource
import dev.ragnarok.fenrir.module.FenrirNative
import dev.ragnarok.fenrir.module.parcel.ParcelFlags
import dev.ragnarok.fenrir.module.parcel.ParcelNative
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.PersistentLogger
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatAttachmentPhotoPresenter(peerId: Long, accountId: Long, savedInstanceState: Bundle?) :
    BaseChatAttachmentsPresenter<Photo, IChatAttachmentPhotosView>(
        peerId,
        accountId,
        savedInstanceState
    ) {
    private val openGalleryDisposableHolder = CompositeJob()
    override fun requestAttachments(
        peerId: Long,
        nextFrom: String?
    ): Flow<Pair<String?, List<Photo>>> {
        return messageRepository.getHistoryAttachments(
            accountId = accountId,
            peerId = peerId,
            mediaType = VKApiAttachment.TYPE_PHOTO,
            startFrom = nextFrom,
            count = 50,
            photoSizes = true,
            preserveOrder = true,
            maxForwardsLevel = 45
        )
            .map { response ->
                val photos: MutableList<Photo> = ArrayList()
                response.items.nonNullNoEmpty {
                    for (one in it) {
                        if (one.entry != null && one.entry?.attachment is VKApiPhoto) {
                            val dto = one.entry?.attachment as VKApiPhoto
                            photos.add(
                                Dto2Model.transform(dto).setMsgCmId(one.cmId)
                                    .setMsgPeerId(peerId)
                            )
                        }
                    }
                }
                Pair(response.next_from, photos)
            }
    }

    override fun onDataChanged() {
        super.onDataChanged()
        resolveToolbar()
    }

    override fun onGuiCreated(viewHost: IChatAttachmentPhotosView) {
        super.onGuiCreated(viewHost)
        resolveToolbar()
    }

    private fun resolveToolbar() {
        view?.setToolbarTitleString(getString(R.string.attachments_in_chat))
        view?.setToolbarTitleString(getString(R.string.photos_count, Utils.safeCountOf(data)))
    }

    override fun onDestroyed() {
        openGalleryDisposableHolder.cancel()
        super.onDestroyed()
    }

    fun firePhotoClick(position: Int) {
        if (FenrirNative.isNativeLoaded && Settings.get().main().isNative_parcel_photo) {
            view?.goToTempPhotosGallery(
                accountId,
                ParcelNative.createParcelableList(data, ParcelFlags.NULL_LIST),
                position
            )
        } else {
            val source = TmpSource(fireTempDataUsage(), 0)
            openGalleryDisposableHolder.add(
                Stores.instance
                    .tempStore()
                    .putTemporaryData(
                        source.ownerId,
                        source.sourceId,
                        data,
                        Serializers.PHOTOS_SERIALIZER
                    )
                    .fromIOToMain({
                        onPhotosSavedToTmpStore(
                            position,
                            source
                        )
                    }) { PersistentLogger.logThrowable("ChatAttachmentPhotoPresenter", it) })
        }
    }

    private fun onPhotosSavedToTmpStore(index: Int, source: TmpSource) {
        view?.goToTempPhotosGallery(
            accountId,
            source,
            index
        )
    }
}