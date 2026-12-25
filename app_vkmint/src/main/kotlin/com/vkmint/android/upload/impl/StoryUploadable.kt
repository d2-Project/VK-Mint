package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.common.contentLength
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.Repository.owners
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Story
import com.vkmint.android.settings.Settings
import com.vkmint.common.toSource
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.MessageMethod
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.listEmptyIfNull
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import kotlin.coroutines.cancellation.CancellationException

class StoryUploadable(private val context: Context, private val networker: INetworker) :
    IUploadable<Story> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Story>> {
        val accountId = upload.accountId
        val serverSingle = if (initialServer == null) {
            if (upload.destination.messageMethod == MessageMethod.VIDEO) networker.vkDefault(
                accountId
            ).stories().stories_getVideoUploadServer(null, upload.destination.ref)
            else {
                networker.vkDefault(accountId).stories()
                    .stories_getPhotoUploadServer(null, upload.destination.ref)
            }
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
                    networker.uploads()
                        .uploadStoryRx(
                            server.url ?: throw NotFoundException("Upload url empty!"),
                            filename,
                            inputSource,
                            size,
                            listener,
                            upload.destination.messageMethod == MessageMethod.VIDEO
                        )
                        .onCompletion { safelyClose(inputSource) }
                        .flatMapConcat { dto ->
                            networker
                                .vkDefault(accountId)
                                .stories()
                                .stories_save(dto)
                                .map {
                                    listEmptyIfNull(it.items)
                                }
                                .flatMapConcat { tmpList ->
                                    if (tmpList.isEmpty()) {
                                        toFlowThrowable(NotFoundException("[stories_save] returned empty list"))
                                    } else {
                                        owners.findBaseOwnersDataAsBundle(
                                            accountId, listOf(
                                                Settings.get().accounts().current
                                            ), FetchMode.ANY, null
                                        ).map {
                                            val document =
                                                Dto2Model.transformStory(tmpList[0], it)
                                            UploadResult(server, document)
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
}