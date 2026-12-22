package com.youme.memoria.settings.Duplicates

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.view.isEmpty
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.paging.PagingData
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.youme.memoria.Album.deleteAlert
import com.youme.memoria.Gallery.GalleryDateAdapter
import com.youme.memoria.MainActivity
import com.youme.memoria.R
import com.youme.memoria.Utlis.MediaDeleter
import com.youme.memoria.imageViewer.imageViewerActivity
import com.youme.memoria.roomCach.AlbumPhotoEntity
import com.youme.memoria.search.SearchResultCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.getValue

class DuplicatesViewer : BottomSheetDialogFragment(R.layout.album_viewer_layout) {
    override fun getTheme(): Int = R.style.Theme_Memoria_BottomSheet
    private val removedUris = MutableStateFlow<Set<Uri>>(emptySet())
    private var toDeleteImages = listOf<Uri>()
    private val mediaDeleter=
        MediaDeleter(this, contextProvider = {requireContext()}) {uris-> onImagesRemoved(uris)}

    private val viewModuel: DuplicatesViewModel by viewModels()
    private lateinit var Adapter : GalleryDateAdapter

    val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Toast.makeText(this.requireContext(),"images moved to trash", Toast.LENGTH_LONG).show()
                onImagesRemoved(toDeleteImages)
                toDeleteImages = emptyList()
            }else toDeleteImages=emptyList()
        }
    }

    @SuppressLint("StringFormatInvalid")
    override fun onStart() {
        super.onStart()
        val dialog = dialog as? BottomSheetDialog ?: return
        val bottomSheet =
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?: return
        bottomSheet.let {
            val behavior = BottomSheetBehavior.from(it)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.peekHeight = Resources.getSystem().displayMetrics.heightPixels
            it.layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
            behavior.skipCollapsed = true
        }
    }
    private fun onImagesRemoved(images : List<Uri>){
        removedUris.update { it+images }
        Adapter.clearSelection()
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        setupUI()
        setupRecycleView()
    }


    private fun setupUI(){
        val toolbar = requireView().findViewById<MaterialToolbar>(R.id.materialToolbar2)
        toolbar.apply {
            setTitle("Duplicates")
            setNavigationOnClickListener { dismiss() }
        }
    }

    private fun setupRecycleView(){
        Adapter = GalleryDateAdapter(true, onClick = {uri ->
            viewLifecycleOwner.lifecycleScope.launch {
                val intent = Intent(requireContext(), imageViewerActivity::class.java)
                val pos =   SearchResultCache.searchResults?.indexOfFirst { it.uri == uri }
                intent.putExtra("pos", pos)
                intent.putExtra("from_search",true)

                startActivity(intent)
            }
        }
        , onItemSelected = {selected -> setupSelectedUi(selected.toList())})

        val recyclerView = requireView().findViewById<RecyclerView>(R.id.rec)

        recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL,false)
            adapter = Adapter
        }
        lifecycleScope.launch {
            viewModuel.duplicatesGroup.combine(removedUris){grps,deleted->
                grps.map { grp -> grp.copy(images = grp.images.filter { it.uri !in deleted }.toMutableList()) }.filter { it.images.size > 1 }
            }.collectLatest { data->
                Adapter.submitData(PagingData.from(data))
                SearchResultCache.searchResults = data.flatMap {grp-> grp.images }
            }
        }


    }
    private fun setupSelectedUi(selected: List<String>) {
        val toolbar = requireView().findViewById<MaterialToolbar>(R.id.materialToolbar2)
        toolbar.title = if (selected.isNotEmpty()) "${selected.size} selected" else "Duplicates"
        toolbar.isTitleCentered = selected.isEmpty()
        toolbar.setNavigationOnClickListener { dismiss() }

        toolbar.menu.clear()
        if (selected.isNotEmpty()) {
            val uris = selected.map { it.toUri() }
            toolbar.menu.add("Delete").apply {
                setIcon(R.drawable.baseline_delete_24)
                setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                setOnMenuItemClickListener {
                    toDeleteImages = uris
                    mediaDeleter.requestDelete(uris, deleteLauncher)
                    true
                }
            }
        }
    }
}