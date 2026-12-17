package com.vkmint.android.util.existfile

import android.content.Context
import com.vkmint.common.forEachJsonArrayString
import com.vkmint.common.kJson
import com.vkmint.android.model.Photo
import com.vkmint.android.model.wrappers.SelectablePhotoWrapper
import dev.ragnarok.fenrir.module.FileUtils
import dev.ragnarok.fenrir.module.StringExist
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.AppPerms.hasReadStoragePermissionSimple
import com.vkmint.android.util.Utils
import com.vkmint.android.util.coroutines.CoroutinesUtils.emptyTaskFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okio.buffer
import okio.source
import java.io.File
import java.io.IOException
import kotlin.math.abs

class FileExistNative : AbsFileExist {
    private val CachedAudios = StringExist(true)
    private val RemoteAudios = StringExist(true)
    private val CachedPhotos = StringExist(true)

    @Throws(IOException::class)
    private fun findRemoteAudios(context: Context, requestPermission: Boolean) {
        if (requestPermission) {
            if (!hasReadStoragePermissionSimple(context)) return
        }
        RemoteAudios.clear()
        val audios = File(Settings.get().main().musicDir, "local_server_audio_list.json")
        if (!audios.exists()) {
            return
        }
        val locale = Utils.appLocale
        audios.source().buffer().use { buffered ->
            kJson.forEachJsonArrayString(buffered) {
                val value = it.lowercase(locale).substringBeforeLast(".")
                if (value.isNotEmpty()) {
                    RemoteAudios.insert(value)
                }
            }
        }
    }

    @Throws(IOException::class)
    override fun findRemoteAudios(context: Context) {
        findRemoteAudios(context, true)
    }

    private fun transform_owner(owner_id: Long): String {
        return if (owner_id < 0) "club" + abs(owner_id) else "id$owner_id"
    }

    private fun existPhoto(photo: Photo): Boolean {
        return CachedPhotos.contains(transform_owner(photo.ownerId) + "_" + photo.getObjectId())
    }

    override fun findLocalImages(photos: List<SelectablePhotoWrapper>): Flow<Boolean> {
        return flow {
            val temp = File(Settings.get().main().photoDir)
            if (!temp.exists()) {
                emit(false)
                return@flow
            }
            CachedPhotos.clear()
            CachedPhotos.lockMutex(true)
            FileUtils.listDirRecursive(temp.absolutePath, CachedPhotos.getNativePointer())
            CachedPhotos.lockMutex(false)
            for (i in photos) {
                i.setDownloaded(existPhoto(i.photo))
            }
            emit(true)
        }
    }

    override fun addAudio(file: String) {
        CachedAudios.insert(file.lowercase(Utils.appLocale))
    }

    override fun removeAudio(file: String) {
        CachedAudios.delete(file.lowercase(Utils.appLocale))
    }

    override fun addPhoto(file: String) {
        CachedPhotos.insert(file.lowercase(Utils.appLocale))
    }

    override fun findAllAudios(context: Context): Flow<Boolean> {
        return if (!hasReadStoragePermissionSimple(context)) emptyTaskFlow() else flow {
            findRemoteAudios(context, false)
            val temp = File(Settings.get().main().musicDir)
            if (!temp.exists()) {
                emit(false)
                return@flow
            }
            val file_list = temp.listFiles()
            if (file_list == null || file_list.isEmpty()) {
                emit(false)
                return@flow
            }
            CachedAudios.clear()
            val locale = Utils.appLocale
            for (u in file_list) {
                if (u.isFile) {
                    val nameOnly = u.nameWithoutExtension.lowercase(locale)
                    if (nameOnly.isNotEmpty()) {
                        CachedAudios.insert(nameOnly)
                    }
                }
            }
            emit(true)
        }
    }

    override fun markExistPhotos(photos: List<SelectablePhotoWrapper>) {
        if (photos.isEmpty()) {
            return
        }
        for (i in photos) {
            i.setDownloaded(existPhoto(i.photo))
        }
    }

    override fun isExistRemoteAudio(file: String): Boolean {
        return RemoteAudios.has(file.lowercase(Utils.appLocale))
    }

    override fun isExistAllAudio(file: String): Int {
        val res = file.lowercase(Utils.appLocale)
        if (CachedAudios.has(res)) {
            return 1
        }
        return if (RemoteAudios.has(res)) {
            2
        } else 0
    }
}