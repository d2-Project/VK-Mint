package com.vkmint.android.db.interfaces

import android.graphics.Bitmap
import android.net.Uri
import com.vkmint.android.model.Audio
import com.vkmint.android.model.LocalImageAlbum
import com.vkmint.android.model.LocalPhoto
import com.vkmint.android.model.LocalVideo
import com.vkmint.android.picasso.Content_Local
import kotlinx.coroutines.flow.Flow

interface ILocalMediaStorage : IStorage {
    fun getPhotos(albumId: Long): Flow<List<LocalPhoto>>
    val photos: Flow<List<LocalPhoto>>
    val imageAlbums: Flow<List<LocalImageAlbum>>
    val audioAlbums: Flow<List<LocalImageAlbum>>
    val videos: Flow<List<LocalVideo>>
    fun getAudios(accountId: Long): Flow<List<Audio>>
    fun getAudios(accountId: Long, albumId: Long): Flow<List<Audio>>
    fun getOldThumbnail(@Content_Local type: Int, contentId: Long): Bitmap?
    fun getThumbnail(uri: Uri?, x: Int, y: Int): Bitmap?
}