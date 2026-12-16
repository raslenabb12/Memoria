package com.youme.memoria.settings.Duplicates

import android.app.Application
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youme.memoria.Gallery.DateImageBlocks
import com.youme.memoria.ImageLoading.ImageUriItem
import com.youme.memoria.PhotoRepository
import com.youme.memoria.roomCach.PhotosDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class DuplicatesViewModel(application: Application)  : AndroidViewModel(application) {



    val photoRepo = PhotoRepository(application)
    private val photoDao = PhotosDatabase.getInstance(application).photoDao()

    val duplicatesGroup = MutableStateFlow< List<DateImageBlocks>>(emptyList())

    init {
        findDuplicates()
    }

    fun findDuplicates() {
        viewModelScope.launch(Dispatchers.Default) {
            duplicatesGroup.value =emptyList()
            duplicatesGroup.value =
                photoRepo.findDuplicates(photoDao).mapIndexed { index, entities ->
                    DateImageBlocks("Group $index", entities.map { ImageUriItem(id = 222, it.uri.toUri(), 0, 0) }.toMutableList())
                }
        }
    }
}