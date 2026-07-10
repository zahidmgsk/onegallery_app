package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE isDeleted = 0 AND isHidden = 0 ORDER BY timestamp DESC")
    fun getAllMediaReactive(): Flow<List<MediaItem>>

    @Query("SELECT * FROM media_items WHERE isDeleted = 0 AND isHidden = 0 ORDER BY timestamp DESC")
    suspend fun getAllMedia(): List<MediaItem>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 AND isDeleted = 0 AND isHidden = 0 ORDER BY timestamp DESC")
    fun getFavoritesReactive(): Flow<List<MediaItem>>

    @Query("SELECT * FROM media_items WHERE isHidden = 1 AND isDeleted = 0 ORDER BY timestamp DESC")
    fun getHiddenReactive(): Flow<List<MediaItem>>

    @Query("SELECT * FROM media_items WHERE isDeleted = 1 ORDER BY deletedTimestamp DESC")
    fun getDeletedReactive(): Flow<List<MediaItem>>

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun getMediaItemById(id: Int): MediaItem?

    @Query("SELECT DISTINCT customAlbum FROM media_items WHERE customAlbum IS NOT NULL AND isDeleted = 0 AND isHidden = 0")
    fun getCustomAlbumsReactive(): Flow<List<String>>

    @Query("SELECT * FROM media_items WHERE (customAlbum = :albumName OR (:albumName = 'Camera' AND customAlbum = 'Camera Roll')) AND isDeleted = 0 AND isHidden = 0 ORDER BY timestamp DESC")
    fun getMediaByAlbumReactive(albumName: String): Flow<List<MediaItem>>

    @Query("UPDATE media_items SET customAlbum = NULL WHERE customAlbum = :albumName")
    suspend fun dissolveAlbum(albumName: String)

    @Query("UPDATE media_items SET isDeleted = 1, deletedTimestamp = :deleteTime WHERE customAlbum = :albumName")
    suspend fun trashAlbumMedia(albumName: String, deleteTime: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaList(items: List<MediaItem>)

    @Update
    suspend fun updateMedia(item: MediaItem)

    @Delete
    suspend fun deleteMedia(item: MediaItem)

    @Query("DELETE FROM media_items WHERE isDeleted = 1")
    suspend fun clearTrash()

    @Query("SELECT COUNT(*) FROM media_items WHERE customAlbum = :albumName AND isDeleted = 0 AND isHidden = 0")
    suspend fun getAlbumMediaCount(albumName: String): Int

    @Query("DELETE FROM media_items WHERE uriString LIKE 'http%'")
    suspend fun deletePreloadedMedia()

    @Query("DELETE FROM media_items WHERE id NOT IN (SELECT MIN(id) FROM media_items GROUP BY title, timestamp)")
    suspend fun removeDuplicateTitleTimestamps()
}
