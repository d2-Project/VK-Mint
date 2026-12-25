package com.vkmint.android.upload.impl

import android.content.Context
import com.vkmint.android.api.PercentagePublisher
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.server.UploadServer
import com.vkmint.android.api.model.server.VKApiAudioUploadServer
import com.vkmint.common.contentLength
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.model.Audio
import com.vkmint.android.settings.Settings
import com.vkmint.common.toSource
import com.vkmint.android.upload.IUploadable
import com.vkmint.android.upload.Upload
import com.vkmint.android.upload.UploadResult
import com.vkmint.android.upload.UploadUtils
import com.vkmint.android.util.Utils.firstNonEmptyString
import com.vkmint.android.util.Utils.safelyClose
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import okio.Source
import java.net.URLEncoder

class RemoteAudioPlayUploadable(private val context: Context, private val networker: INetworker) :
    IUploadable<Audio> {
    override fun doUpload(
        upload: Upload,
        initialServer: UploadServer?,
        listener: PercentagePublisher?
    ): Flow<UploadResult<Audio>> {
        var inputSource: Source? = null
        val localSettings = Settings.get().main().localServer
        return try {
            var serverUrl = firstNonEmptyString(
                localSettings.url,
                "https://debug.dev"
            ) + "/method/audio.remoteplay"
            if (localSettings.password != null) {
                serverUrl += "?password=" + URLEncoder.encode(localSettings.password, "utf-8")
            }
            val uri = upload.fileUri
            val size = uri?.contentLength(context) ?: throw NotFoundException("uri.path is empty")
            inputSource = uri.toSource(context)
            if (inputSource == null) {
                return toFlowThrowable(
                    NotFoundException(
                        "Unable to open InputStream, URI: $uri"
                    )
                )
            }
            val filename = UploadUtils.findFileName(
                context, uri
            )
            networker.uploads()
                .remotePlayAudioRx(serverUrl, filename, inputSource, size, listener)
                .onCompletion { safelyClose(inputSource) }
                .map { dto ->
                    UploadResult(
                        VKApiAudioUploadServer(serverUrl), Audio().setId(
                            dto.response ?: throw NotFoundException()
                        )
                    )
                }
        } catch (e: Exception) {
            safelyClose(inputSource)
            toFlowThrowable(e)
        }
    }
}
