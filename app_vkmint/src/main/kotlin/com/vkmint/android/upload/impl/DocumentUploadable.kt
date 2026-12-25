package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.common.contentLength
import com.vkmint.android.db.interfaces.IDocsStorage
import com.vkmint.android.db.model.entity.DocumentDboEntity
import com.vkmint.android.domain.mappers.Dto2Entity
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Document
import com.vkmint.common.toSource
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

class DocumentUploadable(
    private val context: Context,
    private val networker: INetworker,
    private val storage: IDocsStorage
) : IUploadable<Document> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Document>> {
        val ownerId = upload.destination.ownerId
        val groupId = if (ownerId >= 0) null else ownerId
        val accountId = upload.accountId
        val serverSingle = if (initialServer == null) {
            networker.vkDefault(accountId)
                .docs()
                .getUploadServer(null, groupId)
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
                        .uploadDocumentRx(
                            server.url ?: throw NotFoundException("Upload url empty!"),
                            filename,
                            inputSource,
                            size,
                            listener
                        )
                        .onCompletion { safelyClose(inputSource) }
                        .flatMapConcat { dto ->
                            if (dto.file.isNullOrEmpty()) {
                                toFlowThrowable(NotFoundException("VK doesn't upload this file"))
                            } else {
                                networker
                                    .vkDefault(accountId)
                                    .docs()
                                    .save(dto.file, filename, null)
                                    .flatMapConcat { tmpList ->
                                        if (tmpList.type.isEmpty()) {
                                            toFlowThrowable(
                                                NotFoundException()
                                            )
                                        } else {
                                            val document = Dto2Model.transform(tmpList.doc)
                                            val result = UploadResult(server, document)
                                            if (upload.isAutoCommit) {
                                                val entity = Dto2Entity.mapDoc(tmpList.doc)
                                                commit(
                                                    storage,
                                                    upload,
                                                    entity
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
                safelyClose(inputSource)
                if (e is CancellationException) {
                    throw e
                }
                toFlowThrowable(e)
            }
        }
    }

    private fun commit(
        storage: IDocsStorage,
        upload: Upload,
        entity: DocumentDboEntity
    ): Flow<Boolean> {
        return storage.store(upload.accountId, entity.ownerId, listOf(entity), false)
    }
}