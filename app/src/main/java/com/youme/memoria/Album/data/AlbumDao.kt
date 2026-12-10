package com.youme.memoria.Album.data

import androidx.core.net.toUri
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.youme.memoria.Encoder.MemoriaEncoder
import com.youme.memoria.roomCach.AlbumEntity
import com.youme.memoria.roomCach.AlbumPhotoEntity
import com.youme.memoria.roomCach.AlbumsList
import com.youme.memoria.roomCach.toFloatArray
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.collections.map

@Dao
interface AlbumDao{

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbum(album: AlbumEntity)


    @Query("SELECT * FROM album_photo where albumId=:albumId")
    fun getAlbumsPhotos(albumId: String): Flow<List<AlbumPhotoEntity>>

    @Query("""
    SELECT uri FROM album_photo 
    WHERE albumId = :albumId 
    LIMIT 3
""")
    suspend fun getCoverUris(albumId: Long): List<String>


    @Query("SELECT * FROM album ")
    fun getAllAlbums(): List<AlbumEntity>

    @Query("DELETE FROM album_photo WHERE uri IN (:photoUris) and albumId=:albumId")
    suspend fun removeAlbumPhotos(photoUris: List<String>,albumId: String)


    @Query("select * from album_photo")
    suspend fun albumPhotoUris() : List<AlbumPhotoEntity>


    @Query("DELETE FROM album_photo WHERE albumId in (:albumIds)")
    suspend fun deleteAllAlbumPhotos(albumIds: List<String>)
    @Query("DELETE FROM album WHERE id in (:albumIds)")
    suspend fun deleteAlbum(albumIds: List<String>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhotos(photos: List<AlbumPhotoEntity>)





    data class AlbumWithPhotos(
        @Embedded val album: AlbumEntity,
        @Relation(
            parentColumn = "id",
            entityColumn = "albumId"
        )
        val photos: List<AlbumPhotoEntity>
    )

    @Query(""" update album set centroidEmbedding=:embeddings where id=:albumId """)
    suspend fun updateCentroidEmbedding(albumId: String,embeddings: ByteArray)



    @Query("""
    SELECT albumId, uri, photoCount FROM (
        SELECT albumId, uri,
               ROW_NUMBER() OVER (PARTITION BY albumId ORDER BY uri) AS rn,
               COUNT(*) OVER (PARTITION BY albumId) AS photoCount
        FROM album_photo
    ) WHERE rn <= :limit
""")
    fun getLimitedPhotos(limit: Int): Flow<List<AlbumPhotoPreview>>


    data class AlbumPhotoPreview(
        val albumId: String,
        val uri: String,
        val photoCount: Int
    )

    @Query("SELECT EXISTS(SELECT 1 FROM album_photo WHERE albumId = :albumId and uri =:photo)")
    suspend fun doesPhotoExistsInAlbum(albumId: String,photo: String): Boolean



    @Query("SELECT * FROM album")
    fun getAlbumsFlow(): Flow<List<AlbumEntity>>

    fun getAlbumsWithPhotos(limit: Int = 4): Flow<List<AlbumsList>> =
        combine(getAlbumsFlow(), getLimitedPhotos(limit)) { albums, photos ->
            val byAlbum = photos.groupBy { it.albumId }

            albums.map {album->
                val images = byAlbum[album.id].orEmpty()
                AlbumsList(album.id,album.name,images.map { it.uri.toUri() },images.getOrNull(0)?.photoCount?:0)
            }
        }




    fun getAlbumsWithPhotosWithImageCheck(photo: String, limit: Int = 4): Flow<List<AlbumsList>> =
        combine(getAlbumsFlow(), getLimitedPhotos(limit)) { albums, photos ->
            val byAlbum = photos.groupBy { it.albumId }
            albums.map {album->
                val images = byAlbum[album.id].orEmpty()
                AlbumsList(album.id,album.name,images.map { it.uri.toUri() },
                    images.getOrNull(0)?.photoCount?:0, containsImage = doesPhotoExistsInAlbum(album.id,photo))
            }

        }



}