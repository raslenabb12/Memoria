package com.youme.memoria.settings.FoldersManager

import android.annotation.SuppressLint
import android.content.res.Resources
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.room.util.query
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.youme.memoria.Gallery.IndexingViewModel
import com.youme.memoria.R
import com.youme.memoria.Utlis.observe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class FoldersManager : BottomSheetDialogFragment(R.layout.folders_manager_layout) {
    override fun getTheme(): Int = R.style.Theme_Memoria_BottomSheet
    private val indexingViewModel: IndexingViewModel by activityViewModels()
    private lateinit var Adapter : FoldersAdapter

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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val folderPref = indexingViewModel.folderPrefs
        val saveButton = requireView().findViewById<MaterialButton>(R.id.button17)
        Adapter= FoldersAdapter(lifecycleScope)

        folderPref.selectedBuckets.observe(viewLifecycleOwner, Lifecycle.State.STARTED){
            Adapter.setSelected(folderPref.selectedBuckets.first())
            requireView().findViewById<RecyclerView>(R.id.recyclerView).isVisible=true
            requireView().findViewById<View>(R.id.progress).isVisible=false
        }

        setupSearch()
        setupRecyclerView()
        saveButton.setOnClickListener {
            lifecycleScope.launch {
                indexingViewModel.pause()
                folderPref.setSelectedBuckets(Adapter.selectedFoldersFlow.value)
                dismiss()
            }
        }
        indexingViewModel.folders.observe(viewLifecycleOwner, Lifecycle.State.STARTED,){Adapter.submitData(it)}

        combine(
            folderPref.selectedBuckets,
            Adapter.selectedFoldersFlow,
        ) { savedInDatastore, currentInAdapter ->
            Pair(savedInDatastore , currentInAdapter)
        }.observe(viewLifecycleOwner, Lifecycle.State.STARTED) { (selectedInStorage,selectedInAdapter) ->
            if (Adapter.loadState) saveButton.isVisible = selectedInStorage!=selectedInAdapter
        }


        setupSelectionButtons()


    }

    private fun setupSearch(){
        val searchInputText = requireView().findViewById<TextView>(R.id.searchInput)
        searchInputText.doAfterTextChanged { query->
            Adapter.search(query.toString())
        }
    }
    private fun setupRecyclerView(){
        val recyclerView = requireView().findViewById<RecyclerView>(R.id.recyclerView)
        recyclerView.apply {
            isVisible=false
            layoutManager =
                LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false)
            adapter=Adapter
        }
    }

    private fun setupSelectionButtons(){
        val selecteAllButton = requireView().findViewById<Button>(R.id.button14)
        val deselecteAllButton = requireView().findViewById<Button>(R.id.button18)

        selecteAllButton.setOnClickListener {
            Adapter.setAllSelected()
        }
        deselecteAllButton.setOnClickListener {
            Adapter.setAllDeselected()
        }

    }
}