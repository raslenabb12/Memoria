package com.youme.memoria.Album

import android.content.Context
import android.media.Image
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.PagingData
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.youme.memoria.Album.AlbumViewer.AlbumViewerAdapter
import com.youme.memoria.Preset
import com.youme.memoria.R
import com.youme.memoria.roomCach.AlbumPhotoEntity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.getValue


class CreateAlbumBottomFrag(val images : List<Uri> = emptyList()) : BottomSheetDialogFragment(R.layout.create_album_bottomfrag) {
    override fun getTheme(): Int = R.style.Theme_Memoria_BottomSheet


    private val viewModuel: AlbumViewModel by activityViewModels()
    private lateinit var imageAdapter: AlbumViewerAdapter

    private var title : String = ""
    private var startMode: Int = 0
    private var autoUpdate : Boolean=true
    private var confPreset : Float = 0.19f


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        setupTitle()
        setupStartMode()
        setupAutoUpdate()
        setupAddImageRefrence()
        setupConfPreset()
        setupCreateWithImages()

        val submitButton =requireView().findViewById<MaterialButton>(R.id.button9)
        val cancelButton = requireView().findViewById<MaterialButton>(R.id.button10)
        submitButton.setOnClickListener {
            if(title.isNotEmpty()){
              if (images.isEmpty()) viewModuel.createAlbum(title,startMode,autoUpdate,confPreset)
                else {
                    viewModuel.createAlbumAndAddImages(title,autoUpdate)
                }

                dismiss()
            }

        }
        cancelButton.setOnClickListener {
            dismiss()
        }



    }
    private fun setupCreateWithImages(){
        requireView().findViewById<View>(R.id.cardView).isVisible = images.isEmpty()
        requireView().findViewById<View>(R.id.button21).isVisible = images.isEmpty()
        requireView().findViewById<View>(R.id.presetGroup).isVisible = images.isEmpty()
        requireView().findViewById<View>(R.id.addImageContainer).isVisible = !images.isEmpty()
        viewModuel.refrenceImages.value = images
    }
    private fun setupTitle(){
        val editText = requireView().findViewById<TextInputEditText>(R.id.title_textedit)
        editText.doAfterTextChanged {text->
            title = text.toString()
        }

    }
    private fun setupStartMode(){
        val tablayout = requireView().findViewById<TabLayout>(R.id.startIndixTable)
        val addToImageContainer = requireView().findViewById<View>(R.id.addImageContainer)
        val confPreset = requireView().findViewById<ChipGroup>(R.id.presetGroup)
        tablayout.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    startMode=tablayout.selectedTabPosition
                    addToImageContainer.isVisible = (tablayout.selectedTabPosition==1)
                    confPreset.isVisible = (tablayout.selectedTabPosition==0)
                }

                override fun onTabUnselected(tab: TabLayout.Tab) {}

                override fun onTabReselected(tab: TabLayout.Tab) {}
            }
        )
    }
    private fun setupConfPreset(){
        val confPresetGroup = requireView().findViewById<ChipGroup>(R.id.presetGroup)

        confPresetGroup.setOnCheckedStateChangeListener { group, ids  ->
            val value = when (ids.firstOrNull()) {
                R.id.chipLoose -> .17f
                R.id.chipBalanced -> .19f
                R.id.chipStrict -> .21f
                else -> return@setOnCheckedStateChangeListener
            }
            confPreset = value
        }

    }
    private fun setupAddImageRefrence(){
        val recyclerView = requireView().findViewById<RecyclerView>(R.id.imagesRec)
        val addImageButton = requireView().findViewById<Button>(R.id.button21)
        val pickedImage = registerForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                viewModuel.addReferncePhoto(uri)
            }
        }
        addImageButton.setOnClickListener { pickedImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

        imageAdapter = AlbumViewerAdapter(emptyList(),{selected,_->
            selectedRefrenecUi(selected)
        },{}, isGroupSelection = {false})
        recyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), 4)
            adapter = imageAdapter
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){
                viewModuel.refrenceImages.collectLatest { images->
                    imageAdapter.submitData(images.map { AlbumPhotoEntity("",it.toString()) })
                }
            }

        }
    }
    private fun selectedRefrenecUi(selected: List<String>){
        val deleteButton = requireView().findViewById<Button>(R.id.button22)
        deleteButton.isVisible=selected.isNotEmpty()
        deleteButton.setOnClickListener {
            viewModuel.removeReferncePhotos(selected.map { it.toUri() })
            imageAdapter.removeSelected()
        }
    }
    private fun setupAutoUpdate(){
        val switch = requireView().findViewById<MaterialSwitch>(R.id.autoUpdateBt)
        switch.setOnClickListener {
            autoUpdate = switch.isChecked
        }
    }
}