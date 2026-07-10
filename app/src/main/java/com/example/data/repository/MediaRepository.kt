package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import com.example.data.database.MediaDao
import com.example.data.database.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MediaRepository(private val mediaDao: MediaDao) {

    val allMedia: Flow<List<MediaItem>> = mediaDao.getAllMediaReactive()
    val favorites: Flow<List<MediaItem>> = mediaDao.getFavoritesReactive()
    val hiddenMedia: Flow<List<MediaItem>> = mediaDao.getHiddenReactive()
    val deletedMedia: Flow<List<MediaItem>> = mediaDao.getDeletedReactive()
    val customAlbums: Flow<List<String>> = mediaDao.getCustomAlbumsReactive()

    fun getMediaByAlbum(album: String): Flow<List<MediaItem>> {
        return mediaDao.getMediaByAlbumReactive(album)
    }

    suspend fun insertMedia(item: MediaItem) {
        mediaDao.insertMedia(item)
    }

    suspend fun updateMedia(item: MediaItem) {
        mediaDao.updateMedia(item)
    }

    suspend fun deletePermanently(item: MediaItem) {
        mediaDao.deleteMedia(item)
    }

    suspend fun clearTrash() {
        mediaDao.clearTrash()
    }

    suspend fun toggleFavorite(id: Int) = withContext(Dispatchers.IO) {
        val item = mediaDao.getMediaItemById(id)
        if (item != null) {
            mediaDao.updateMedia(item.copy(isFavorite = !item.isFavorite))
        }
    }

    suspend fun moveToTrash(id: Int) = withContext(Dispatchers.IO) {
        val item = mediaDao.getMediaItemById(id)
        if (item != null) {
            mediaDao.updateMedia(
                item.copy(
                    isDeleted = true,
                    deletedTimestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun restoreFromTrash(id: Int) = withContext(Dispatchers.IO) {
        val item = mediaDao.getMediaItemById(id)
        if (item != null) {
            mediaDao.updateMedia(
                item.copy(
                    isDeleted = false,
                    deletedTimestamp = 0L
                )
            )
        }
    }

    suspend fun toggleHide(id: Int) = withContext(Dispatchers.IO) {
        val item = mediaDao.getMediaItemById(id)
        if (item != null) {
            mediaDao.updateMedia(
                item.copy(
                    isHidden = !item.isHidden,
                    // If hiding, remove from favorite/albums
                    isFavorite = if (!item.isHidden) false else item.isFavorite
                )
            )
        }
    }

    suspend fun addToAlbum(id: Int, albumName: String) = withContext(Dispatchers.IO) {
        val item = mediaDao.getMediaItemById(id)
        if (item != null) {
            mediaDao.updateMedia(item.copy(customAlbum = albumName))
        }
    }

    suspend fun dissolveAlbum(albumName: String) = withContext(Dispatchers.IO) {
        mediaDao.dissolveAlbum(albumName)
    }

    suspend fun deleteAlbumAndTrashMedia(albumName: String) = withContext(Dispatchers.IO) {
        mediaDao.trashAlbumMedia(albumName, System.currentTimeMillis())
    }

    suspend fun checkAndPrepopulateIfEmpty() = withContext(Dispatchers.IO) {
        // No longer prepopulating sample pictures as requested by user
    }

    suspend fun ensureDynamicFolders() = withContext(Dispatchers.IO) {
        // Removed preloaded custom categories/folders to keep it a pure device pictures gallery app as requested.
    }

    suspend fun deletePreloadedMedia() = withContext(Dispatchers.IO) {
        mediaDao.deletePreloadedMedia()
    }

    suspend fun scanDeviceImages(context: Context) = withContext(Dispatchers.IO) {
        try {
            // First, remove any existing duplicate records by title and timestamp in the database
            mediaDao.removeDuplicateTitleTimestamps()

            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            )

            val queryUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

            context.contentResolver.query(
                queryUri,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val bucketColumn = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

                val databaseMedia = mediaDao.getAllMedia()
                val existingUris = databaseMedia.map { it.uriString }.toSet()
                val existingTitleTimestamps = databaseMedia.map { "${it.title}_${it.timestamp}" }.toSet()

                val toInsertList = mutableListOf<MediaItem>()
                val seenInCurrentScan = mutableSetOf<String>()

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn) ?: "Captured Photo"
                    val dateAddedSec = cursor.getLong(dateColumn)
                    val timestamp = dateAddedSec * 1000L
                    val contentUri = ContentUris.withAppendedId(queryUri, id)
                    val uriString = contentUri.toString()
                    val bucketName = if (bucketColumn >= 0) cursor.getString(bucketColumn) else null

                    val itemScanKey = "${name}_$timestamp"

                    // Deduplicate checking unique URI, unique title+timestamp comb, and seen in current batch list
                    if (!existingUris.contains(uriString) && 
                        !existingTitleTimestamps.contains(itemScanKey) && 
                        !seenInCurrentScan.contains(itemScanKey)
                    ) {
                        seenInCurrentScan.add(itemScanKey)
                        toInsertList.add(
                            MediaItem(
                                uriString = uriString,
                                title = name,
                                timestamp = timestamp,
                                category = if (bucketName != null && bucketName.contains("Camera", ignoreCase = true)) "Camera" else "Other",
                                customAlbum = bucketName ?: "Camera"
                            )
                        )
                    }
                }

                if (toInsertList.isNotEmpty()) {
                    mediaDao.insertMediaList(toInsertList)
                    Log.d("MediaRepository", "Scanned and added ${toInsertList.size} new images from folders")
                }
            }
        } catch (e: Exception) {
            Log.e("MediaRepository", "Failed to scan device storage: ${e.message}", e)
        }
    }
}
