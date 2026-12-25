package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.common.contentLength
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Video
import com.vkmint.common.toSource
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import kotlin.coroutines.cancellation.CancellationException

class VideoUploadable(private val context: Context, private val networker: INetworker) :
    IUploadable<Video> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Video>> {
        val accountId = upload.accountId
        val ownerId = upload.destination.ownerId
        val groupId = if (ownerId >= 0) null else ownerId
        val isPrivate = upload.destination.id == 0
        val serverSingle = networker.vkDefault(accountId)
            .video()
            .getVideoServer(
                if (isPrivate) 1 else 0, groupId, UploadUtils.findFileName(
                    context, upload.fileUri
                )
            )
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
                        .map { dto ->
                            UploadResult(
                                server,
                                Video().setId(dto.video_id).setOwnerId(dto.owner_id).setTitle(
                                    UploadUtils.findFileName(
                                        context, upload.fileUri
                                    )
                                )
                            )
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
}