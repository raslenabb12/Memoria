package com.youme.memoria.Album

import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import com.youme.memoria.Album.AlbumViewer.AlbumViewerAdapter
import com.youme.memoria.Album.data.AlbumRepo
import com.youme.memoria.Encoder.MemoriaEncoder
import com.youme.memoria.PhotoRepository
import com.youme.memoria.Preset
import com.youme.memoria.roomCach.AlbumPhotoEntity
import com.youme.memoria.roomCach.AlbumsList
import com.youme.memoria.roomCach.PhotosDatabase
import com.youme.memoria.roomCach.toByteArray
import com.youme.memoria.roomCach.toFloatArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.collections.map


class AlbumViewModel(application: Application): AndroidViewModel(application){

    val albumRepo = AlbumRepo(application)
    val photoRepo = PhotoRepository(application)

    private val dao = PhotosDatabase.getInstance(application).AlbumDao()
    private val photoDao = PhotosDatabase.getInstance(application).photoDao()

    val refrenceImages = MutableStateFlow<List<Uri>>(emptyList())


    //val imageEmbeddings = MutableStateFlow<FloatArray>(FloatArray(0))


    val albumsFlow  = dao.getAlbumsWithPhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun getAlbumsWithImageCheck(uri: String) = dao.getAlbumsWithPhotosWithImageCheck(uri)


    // TODO:  to display albums with best one to add the image to, with ranking
//    fun getAlbumsWithImageCheck(uri: String) = imageEmbeddings.flatMapLatest { emb ->
//        val flow = dao.getAlbumsWithPhotosWithImageCheck(uri, imageEmbeddings = emb)
//        if (emb.isEmpty()) flow.onStart {
//            viewModelScope.launch {
//                photoRepo.initializeImageModel()
//                val encoded = photoRepo.encodeImage(application, uri.toUri())
//                if (encoded.isNotEmpty()) imageEmbeddings.value = encoded
//            }
//        } else flow
//    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getAlbumPhotos(albumId : String) = dao.getAlbumsPhotos(albumId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())



    fun deleteAlbumPhotos(photos: List<String>, Adapter: AlbumViewerAdapter, photosList : List<AlbumPhotoEntity>){
        viewModelScope.launch {

            val newlist = photosList.filter { it.uri !in photos }
            val albumId = photosList.getOrNull(0)?.albumId

            dao.removeAlbumPhotos(photos,albumId?:"")
            albumId?.let {
                if (newlist.isNotEmpty()){
                    refreshCentroid(albumId)
                }else{
                    dao.updateCentroidEmbedding(albumId, ByteArray(0))
                }
            }
            Adapter.removeSelected()
        }

    }
    fun deletePhotoFromAlbum(uri : String,albumId: String){
        viewModelScope.launch {
            dao.removeAlbumPhotos(mutableListOf(uri),albumId?:"")
            refreshCentroid(albumId)
        }
    }
    fun addPhotoToAlbum(uri: String,albumId: String){
        viewModelScope.launch {
           if (!photoDao.photoExists(uri)) {
               photoRepo.encodeAndSaveImage(application,uri.toUri())
           }
            dao.insertPhotos(listOf(AlbumPhotoEntity(albumId,uri)))
            refreshCentroid(albumId)

        }
    }

    private suspend fun forEachEmbedding(block: (String, FloatArray) -> Unit) {
        var last = ""
        while (true) {
            val page = photoDao.getEmbeddingPage(last, 200)
            if (page.isEmpty()) break
            page.forEach { block(it.uri, it.embedding.toFloatArray()) }
            last = page.last().uri
        }
    }

    private fun updateByCentroid(centroid: FloatArray, albumId: String, threshold: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            val matches = mutableListOf<String>()
            val sum = FloatArray(512)
            val centroid = if (centroid.isEmpty()) FloatArray(512) else centroid
            forEachEmbedding { uri, emb ->
                if (emb.isEmpty()) return@forEachEmbedding
                if (MemoriaEncoder.cosineSimilarity(centroid, emb) >= threshold ) {
                    matches += uri
                    for (i in sum.indices) sum[i] += emb[i]
                }
            }
            if (matches.isEmpty()) return@launch
            albumRepo.addPhotosToAlbum(matches.map { AlbumPhotoEntity(albumId, it) })
            dao.updateCentroidEmbedding(albumId, MemoriaEncoder.l2Normalize(sum).toByteArray())
        }

    }
    suspend fun updatedB(){
        viewModelScope.launch(Dispatchers.IO) {
            dao.getAllAlbums().filter { it.autoUpdate }.forEach { album->
                    if (album.centroidEmbedding.isNotEmpty()){
                        viewModelScope.launch {
                            updateByCentroid(album.centroidEmbedding.toFloatArray(), album.id,0.80f)
                        }
                    }
                    else{
                        updateEmbeddingsByNameSearch(album.name,album.id)
                }
            }
        }
    }

    private fun updateEmbeddingsByNameSearch(albumName:String,albumId: String,conf : Float = 0.19f){
        viewModelScope.launch {
            photoRepo.initializeTextModel()
            val photosList = photoRepo.search(albumName,photoDao.getAll(), conf)
            albumRepo.addPhotosToAlbum(photosList.map { AlbumPhotoEntity(albumId,it.first.uri) })
            dao.updateCentroidEmbedding(albumId,albumRepo.computeCentroid(photosList.map { it.first.embedding.toFloatArray() }).toByteArray())
        }
    }
    private suspend fun refreshCentroid(albumId: String) = withContext(Dispatchers.Default) {
        val uris = dao.getAlbumsPhotos(albumId).first().map { it.uri }
        val sum = FloatArray(MemoriaEncoder.EMBED_DIM)
        var count = 0

        uris.chunked(500).forEach { chunk ->
            photoDao.getPhotosByUri(chunk).forEach { photo ->
                val emb = photo.embedding.toFloatArray()
                if (emb.size == sum.size) {
                    for (i in sum.indices) sum[i] += emb[i]
                    count++
                }
            }
        }

        val centroid = if (count == 0) ByteArray(0)
        else MemoriaEncoder.l2Normalize(sum).toByteArray()
        dao.updateCentroidEmbedding(albumId, centroid)
    }
    fun deleteAlbum(albumIds: List<String>, Adapter: AlbumAdapter){
        viewModelScope.launch {
            dao.deleteAlbum(albumIds)
            dao.deleteAllAlbumPhotos(albumIds)
            Adapter.removeSelected()
        }
    }

    fun createAlbum(title: String, startMode: Int, autoUpdate: Boolean,conf : Float = 0.19f){
        viewModelScope.launch {
            val albumId = UUID.randomUUID().toString()
            albumRepo.addAlbum(albumId,title,autoUpdate)
            when (startMode){
                0->{ viewModelScope.launch { updateEmbeddingsByNameSearch(title,albumId,conf) }}
                1->{
                    viewModelScope.launch {
                        photoRepo.initializeImageModel()
                        val centroidEmbedding = albumRepo.computeCentroid(refrenceImages.value.map { photoRepo.encodeImage(application,it) })
                        updateByCentroid(centroidEmbedding,albumId,0.80f)
                        refrenceImages.value=emptyList()
                    }
                }
            }
        }
    }
    fun createAlbumAndAddImages(title: String, autoUpdate: Boolean){
        viewModelScope.launch {
            val albumId = UUID.randomUUID().toString()
            albumRepo.addAlbum(albumId,title,autoUpdate)
            albumRepo.addPhotosToAlbum(refrenceImages.value.map { AlbumPhotoEntity(albumId,it.toString()) })
        }
    }
    override fun onCleared() {
        viewModelScope.launch(NonCancellable) {
            photoRepo.unloadModel()
        }
        super.onCleared()
    }

    fun addReferncePhoto(image: Uri){
        refrenceImages.value = refrenceImages.value.toMutableList().apply { add(image) }.distinct()
    }
    fun removeReferncePhotos(images: List<Uri>){
        refrenceImages.value = refrenceImages.value.toMutableList().apply { removeAll(images) }
    }

}