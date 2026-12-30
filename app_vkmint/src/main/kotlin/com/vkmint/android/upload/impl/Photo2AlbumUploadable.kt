package com.vkmint.android.upload.impl

import android.annotation.SuppressLint
import android.content.Context
import androidx.exifinterface.media.ExifInterface
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.db.interfaces.IPhotosStorage
import com.vkmint.android.db.model.entity.PhotoDboEntity
import com.vkmint.android.domain.mappers.Dto2Entity
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Photo
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.ExifGeoDegree
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.common.util.coroutines.CoroutinesUtils.andThen
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

class Photo2AlbumUploadable(
    private val context: Context,
    private val networker: INetworker,
    private val storage: IPhotosStorage
) : IUploadable<Photo> {
    @SuppressLint("CheckResult")
    override fun doUpload(
        upload: Upload,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Photo>> {
        val accountId = upload.accountId
        val albumId = upload.destination.id
        val groupId =
            if (upload.destination.ownerId < 0) abs(upload.destination.ownerId) else null
        return networker.vkDefault(accountId)
            .photos()
            .getUploadServer(albumId, groupId).flatMapConcat { server ->
                var input: Source? = null
                try {
                    (val first, val second) = UploadUtils.openSource(
                        context,
                        upload.fileUri,
                        upload.size
                    )
                    input = second
                    if (input == null) {
                        toFlowThrowable(
                            NotFoundException(
                                "Unable to open InputStream, URI: ${upload.fileUri}"
                            )
                        )
                    } else {
                        networker.uploads()
                            .uploadPhotoToAlbumRx(
                                server.url ?: throw NotFoundException("Upload url empty!"),
                                input,
                                first,
                                listener
                            )
                            .onCompletion { safelyClose(input) }
                            .flatMapConcat { dto ->
                                var latitude: Double? = null
                                var longitude: Double? = null
                                try {
                                    val exif = UploadUtils.createStream(
                                        context, upload.fileUri
                                    )?.let {
                                        ExifInterface(
                                            it
                                        )
                                    }
                                    val exifGeoDegree = exif?.let { ExifGeoDegree(it) }
                                    exifGeoDegree?.let {
                                        if (it.isValid) {
                                            latitude = it.latitude
                                            longitude = it.longitude
                                        }
                                    }
                                } catch (_: Exception) {
                                }
                                if (dto.json_data.isNullOrEmpty()) {
                                    toFlowThrowable(NotFoundException("VK doesn't upload this file"))
                                } else {
                                    networker
                                        .vkDefault(accountId)
                                        .photos()
                                        .save(
                                            albumId,
                                            groupId,
                                            dto.json_data,
                                            latitude,
                                            longitude,
                                            null
                                        )
                                        .flatMapConcat { photos ->
                                            if (photos.isEmpty()) {
                                                toFlowThrowable(
                                                    NotFoundException()
                                                )
                                            } else {
                                                val entity = Dto2Entity.mapPhoto(photos[0])
                                                val photo = Dto2Model.transform(photos[0])
                                                val result = toFlow(UploadResult(server, photo))
                                                if (upload.isAutoCommit) commit(
                                                    storage,
                                                    upload,
                                                    entity
                                                ).andThen(
                                                    result
                                                ) else result
                                            }
                                        }
                                }
                            }
                    }
                } catch (e: Exception) {
                    safelyClose(input)
                    if (e is CancellationException) {
                        throw e
                    }
                    toFlowThrowable(e)
                }
            }
    }

    private fun commit(
        storage: IPhotosStorage,
        upload: Upload,
        entity: PhotoDboEntity
    ): Flow<Boolean> {
        return storage.insertPhotosRx(
            upload.accountId,
            entity.ownerId,
            entity.albumId,
            listOf(entity),
            false
        )
    }
}