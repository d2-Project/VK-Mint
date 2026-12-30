package com.vkmint.android.upload.impl

import android.annotation.SuppressLint
import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.domain.interfaces.IAttachmentsRepository
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Photo
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Method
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
import kotlin.math.abs

class Photo2WallUploadable(
    private val context: Context,
    private val networker: INetworker,
    private val attachmentsRepository: IAttachmentsRepository
) : IUploadable<Photo> {
    @SuppressLint("CheckResult")
    override fun doUpload(
        upload: Upload,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Photo>> {
        val subjectOwnerId = upload.destination.ownerId
        val userId = if (subjectOwnerId > 0) subjectOwnerId else null
        val groupId = if (subjectOwnerId < 0) abs(subjectOwnerId) else null
        val accountId = upload.accountId
        return networker.vkDefault(accountId)
            .photos()
            .getWallUploadServer(groupId).flatMapConcat { server ->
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
                            .uploadPhotoToWallRx(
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
                                        .saveWallPhoto(
                                            userId,
                                            groupId,
                                            dto.json_data,
                                            null,
                                            null,
                                            null
                                        )
                                        .flatMapConcat {
                                            if (it.isEmpty()) {
                                                toFlowThrowable(
                                                    NotFoundException()
                                                )
                                            } else {
                                                val photo = Dto2Model.transform(it[0])
                                                val result = UploadResult(server, photo)
                                                if (upload.isAutoCommit) {
                                                    commit(
                                                        attachmentsRepository,
                                                        upload,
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

    private fun commit(
        repository: IAttachmentsRepository,
        upload: Upload,
        photo: Photo
    ): Flow<Boolean> {
        val accountId = upload.accountId
        val dest = upload.destination
        return when (dest.method) {
            Method.TO_COMMENT -> repository
                .attach(accountId, AttachmentFor.COMMENT, dest.id, null, listOf(photo))

            Method.TO_WALL -> repository
                .attach(accountId, AttachmentFor.POST, dest.id, null, listOf(photo))

            else -> toFlowThrowable(UnsupportedOperationException())
        }
    }
}