package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.common.contentLength
import com.vkmint.android.db.AttachmentFor
import com.vkmint.android.domain.interfaces.IAttachmentsRepository
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Audio
import com.vkmint.common.toSource
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.android.util.coroutines.CoroutinesUtils.toFlow
import com.vkmint.android.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import kotlin.coroutines.cancellation.CancellationException

class AudioToMessageUploadable(
    private val context: Context, private val networker: INetworker,
    private val attachmentsRepository: IAttachmentsRepository
) :
    IUploadable<Audio> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Audio>> {
        val accountId = upload.accountId
        val cmId = upload.destination.id
        val peerId = upload.destination.ownerId
        val serverSingle = if (initialServer == null) {
            networker.vkDefault(accountId)
                .audio()
                .uploadServer
        } else {
            toFlow(initialServer)
        }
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
                    var trackName = filename?.replace(".mp3", "").orEmpty()
                    var artist = ""
                    val arr = trackName.split(Regex(" - ")).toTypedArray()
                    if (arr.size > 1) {
                        artist = arr[0]
                        trackName = trackName.replace("$artist - ", "")
                    }
                    val finalArtist = artist
                    val finalTrackName = trackName
                    networker.uploads()
                        .uploadAudioRx(
                            server.url ?: throw NotFoundException("Upload url empty!"),
                            filename,
                            inputSource,
                            size,
                            listener
                        )
                        .onCompletion { safelyClose(inputSource) }
                        .flatMapConcat { dto ->
                            if (dto.audio.isNullOrEmpty()) {
                                toFlowThrowable(NotFoundException("VK doesn't upload this file"))
                            } else {
                                networker
                                    .vkDefault(accountId)
                                    .audio()
                                    .save(
                                        dto.server,
                                        dto.audio,
                                        dto.hash,
                                        finalArtist,
                                        finalTrackName
                                    )
                                    .flatMapConcat {
                                        val audio = Dto2Model.transform(it)
                                        val result = UploadResult(server, audio)
                                        if (upload.isAutoCommit) {
                                            attachIntoDatabaseRx(
                                                attachmentsRepository,
                                                accountId,
                                                cmId,
                                                peerId,
                                                audio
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
            } catch (e: Exception) {
                safelyClose(inputSource)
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
            accountId: Long, cmId: Int, peerId: Long, audio: Audio
        ): Flow<Boolean> {
            return repository
                .attach(accountId, AttachmentFor.MESSAGE, 0, Pair(peerId, cmId), listOf(audio))
        }
    }
}