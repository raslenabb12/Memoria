package com.youme.memoria.Album

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.textclassifier.SelectionEvent
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.youme.memoria.Album.AlbumViewer.AlbumPhotoViewer
import com.youme.memoria.Album.AlbumViewer.animateVisibility
import com.youme.memoria.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.getValue

class AlbumFragment : Fragment(R.layout.album_layout) {

    private val viewModuel: AlbumViewModel by activityViewModels()
    private lateinit var Adapter : AlbumAdapter


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Adapter = AlbumAdapter(emptyList(), onItemClick = {albumId ,title,size->
            AlbumPhotoViewer(albumId, title).show(parentFragmentManager,"")
        }, onItemSelected = {selected ->
            setupSelectionUI(selected)
        })

        setupRecycView()

        view.findViewById<FloatingActionButton>(R.id.CreateAlbum).setOnClickListener{
            CreateAlbumBottomFrag().show(parentFragmentManager,"")
        }
        setupUIDate()
    }
    private fun setupSelectionUI(selected: List<String>) {
        val deleteButton = requireView().findViewById<MaterialButton>(R.id.button15)
        val deleteBox = requireView().findViewById<MaterialCardView>(R.id.deleteBox)
        val selectionCounterText = requireView().findViewById<TextView>(R.id.textView37)
        deleteBox.animateVisibility(selected.isNotEmpty())
        selectionCounterText.text = "${selected.size} selected"


        deleteButton.setOnClickListener {
            deleteAlert(requireContext(),"Delete Album?","Are you sure you want to delete this album? This action cannot be undone."){
                viewModuel.deleteAlbum(selected,Adapter)
            }
        }
    }
    private fun setupRecycView(){
        val recyclerView = requireView().findViewById<RecyclerView>(R.id.AlbumRec)

        recyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(),3)
            adapter = Adapter
        }
    }
    private fun setupUIDate(){
        val emptyState = requireView().findViewById<View>(R.id.emptyState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){
                viewModuel.albumsFlow.collectLatest {data->
                    emptyState.isVisible=data.isEmpty()
                    Adapter.submitData(data)

                }
            }

        }

    }
    override fun onResume() {
        super.onResume()

        lifecycleScope.launch(Dispatchers.IO) {
            viewModuel.updatedB()
        }
    }
}
fun deleteAlert(context: Context,title: String,description:String,onClick : ()->Unit){
   MaterialAlertDialogBuilder(context, R.style.MyAlertDialogTheme)
        .setTitle(title)
        .setMessage(description)
        .setPositiveButton("Delete"){_,_->
            onClick()
        }
        .setNegativeButton("Cancel"){dialog,_->
            dialog.dismiss()

        }
        .show()
}