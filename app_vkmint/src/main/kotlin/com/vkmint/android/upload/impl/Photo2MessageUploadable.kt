package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.domain.interfaces.IAttachmentsRepository
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Photo
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import kotlin.coroutines.cancellation.CancellationException

class Photo2MessageUploadable(
    private val context: Context,
    private val networker: INetworker,
    private val attachmentsRepository: IAttachmentsRepository
) : IUploadable<Photo> {
    override fun doUpload(
        upload: Upload,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Photo>> {
        val accountId = upload.accountId
        val cmId = upload.destination.id
        val peerId = upload.destination.ownerId
        return networker.vkDefault(accountId)
            .photos()
            .getMessagesUploadServer().flatMapConcat { server ->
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
                            .uploadPhotoToMessageRx(
                                server.url ?: throw NotFoundException("Upload url empty!"),
                                input,
                                first,
                                listener
                            )
                            .onCompletion { safelyClose(input) }
                            .flatMapConcat { dto ->
                                if (dto.json_data.isNullOrEmpty()) {
                                    toFlowThrowable(NotFoundException("VK doesn't upload this file"))
                                } else {
                                    networker.vkDefault(accountId)
                                        .photos()
                                        .saveMessagesPhoto(dto.json_data)
                                        .flatMapConcat { photos ->
                                            if (photos.isEmpty()) {
                                                toFlowThrowable(NotFoundException("[saveMessagesPhoto] returned empty list"))
                                            } else {
                                                val photo = Dto2Model.transform(photos[0])
                                                val result = UploadResult(server, photo)
                                                if (upload.isAutoCommit) {
                                                    attachIntoDatabaseRx(
                                                        attachmentsRepository,
                                                        accountId,
                                                        cmId,
                                                        peerId,
                                                        photo
                                                    ).map {
                                                        result
                                                    }
                                                } else {
                                                    toFlow(result)
                                                }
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

    companion object {
        internal fun attachIntoDatabaseRx(
            repository: IAttachmentsRepository,
            accountId: Long, cmId: Int, peerId: Long, photo: Photo
        ): Flow<Boolean> {
            return repository
                .attach(accountId, AttachmentFor.MESSAGE, 0, Pair(peerId, cmId), listOf(photo))
        }
    }
}
