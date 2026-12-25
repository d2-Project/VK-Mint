package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.android.domain.interfaces.IWallsRepository
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Post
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

class OwnerPhotoUploadable(
    private val context: Context,
    private val networker: INetworker,
    private val walls: IWallsRepository
) : IUploadable<Post> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Post>> {
        val accountId = upload.accountId
        val ownerId = upload.destination.ownerId
        val serverSingle = if (initialServer == null) {
            networker.vkDefault(accountId)
                .photos()
                .getOwnerPhotoUploadServer(ownerId)
        } else {
            toFlow(initialServer)
        }
        return serverSingle.flatMapConcat { server ->
            var input: Source? = null
            try {
                val tmpSources = UploadUtils.openSource(context, upload.fileUri, upload.size)
                input = tmpSources.second
                if (input == null) {
                    toFlowThrowable(
                        NotFoundException(
                            "Unable to open InputStream, URI: ${upload.fileUri}"
                        )
                    )
                } else {
                    networker.uploads()
                        .uploadOwnerPhotoRx(
                            server.url ?: throw NotFoundException("Upload url empty!"),
                            input,
                            tmpSources.first,
                            listener
                        )
                        .onCompletion { safelyClose(input) }
                        .flatMapConcat { dto ->
                            if (dto.json_data.isNullOrEmpty()) {
                                toFlowThrowable(NotFoundException("VK doesn't upload this file"))
                            } else {
                                networker.vkDefault(accountId)
                                    .photos()
                                    .saveOwnerPhoto(dto.json_data)
                                    .flatMapConcat { response ->
                                        if (response.postId == 0) {
                                            toFlowThrowable(
                                                NotFoundException("Post id=0")
                                            )
                                        } else {
                                            walls.getById(accountId, ownerId, response.postId)
                                                .map { post -> UploadResult(server, post) }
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
}