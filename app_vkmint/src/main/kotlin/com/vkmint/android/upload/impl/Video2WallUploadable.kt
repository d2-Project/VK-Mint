package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.common.contentLength
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.domain.interfaces.IAttachmentsRepository
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Video
import com.vkmint.common.toSource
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

class Video2WallUploadable(
    private val context: Context,
    private val networker: INetworker,
    private val attachmentsRepository: IAttachmentsRepository
) : IUploadable<Video> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Video>> {
        val accountId = upload.accountId
        val ownerId = upload.destination.ownerId
        val groupId = if (ownerId < 0) abs(ownerId) else null
        val serverSingle = networker.vkDefault(accountId)
            .video()
            .getVideoServer(1, groupId, UploadUtils.findFileName(context, upload.fileUri))
        return serverSingle.flatMapConcat { server ->
            var inputSource: Source? = null
            try {
                val uri = upload.fileUri
                val size =
                    uri?.contentLength(context) ?: throw NotFoundException("uri.path is empty")
                inputSource = uri.toSource(context)
                if (inputSource == null) {
                    toFlowThrowable(
                        NotFoundException(
                            "Unable to open InputStream, URI: $uri"
                        )
                    )
                } else {
                    val filename = UploadUtils.findFileName(context, uri)
                    networker.uploads()
                        .uploadVideoRx(
                            server.url ?: throw NotFoundException("Upload url empty!"),
                            filename,
                            inputSource,
                            size,
                            listener
                        )
                        .onCompletion { safelyClose(inputSource) }
                        .flatMapConcat { dto ->
                            val video =
                                Video().setId(dto.video_id).setOwnerId(dto.owner_id).setTitle(
                                    UploadUtils.findFileName(
                                        context, upload.fileUri
                                    )
                                )
                            val result = UploadResult(server, video)
                            if (upload.isAutoCommit) {
                                commit(attachmentsRepository, upload, video).map {
                                    result
                                }
                            } else {
                                toFlow(result)
                            }
                        }
                }
            } catch (e: Exception) {
                safelyClose(inputSource)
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
        video: Video
    ): Flow<Boolean> {
        val accountId = upload.accountId
        val dest = upload.destination
        return when (dest.method) {
            Method.TO_COMMENT -> repository
                .attach(accountId, AttachmentFor.COMMENT, dest.id, null, listOf(video))

            Method.TO_WALL -> repository
                .attach(accountId, AttachmentFor.POST, dest.id, null, listOf(video))

            else -> toFlowThrowable(UnsupportedOperationException())
        }
    }
}