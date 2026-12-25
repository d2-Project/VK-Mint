package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.firstNonEmptyString
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import kotlin.coroutines.cancellation.CancellationException

class ChatPhotoUploadable(private val context: Context, private val networker: INetworker) :
    IUploadable<String> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<String>> {
        val accountId = upload.accountId
        val chat_id = upload.destination.ownerId
        val serverSingle = if (initialServer == null) {
            networker.vkDefault(accountId)
                .photos()
                .getChatUploadServer(chat_id)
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
                        .uploadChatPhotoRx(
                            server.url ?: throw NotFoundException("Upload url empty!"),
                            input,
                            tmpSources.first,
                            listener
                        )
                        .onCompletion { safelyClose(input) }
                        .flatMapConcat { dto ->
                            if (dto.response.isNullOrEmpty()) {
                                toFlowThrowable(NotFoundException("VK doesn't upload this file"))
                            } else {
                                networker.vkDefault(accountId)
                                    .photos()
                                    .setChatPhoto(dto.response)
                                    .map { response ->
                                        if (response.message_id == 0 || response.chat == null) {
                                            throw NotFoundException("message_id=0")
                                        } else {
                                            UploadResult(
                                                server,
                                                firstNonEmptyString(
                                                    response.chat?.photo_200,
                                                    response.chat?.photo_100,
                                                    response.chat?.photo_50
                                                ) ?: ""
                                            )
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