package com.youme.memoria.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceFragment
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.youme.memoria.BuildConfig
import com.youme.memoria.Gallery.IndexingViewModel
import com.youme.memoria.Gallery.IndexingViewModelFactory
import com.youme.memoria.PhotoRepository
import com.youme.memoria.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.getValue
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.switchmaterial.SwitchMaterial
import com.youme.memoria.Utlis.observe
import com.youme.memoria.settings.Duplicates.DuplicatesViewer
import com.youme.memoria.settings.FoldersManager.FoldersManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class SettingsFragment : Fragment(R.layout.settings_layout) {
    private val indexingViewModel: IndexingViewModel by activityViewModels {
        IndexingViewModelFactory(PhotoRepository(requireContext()), requireContext().applicationContext)
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            indexingViewModel.startIndexing()
            if (!granted) Toast.makeText(requireContext(),"started indexing without notification", Toast.LENGTH_SHORT).show()
        }


    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }else indexingViewModel.startIndexing()
        }
        else{
            indexingViewModel.startIndexing()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        indexingViewModel.state.observe(viewLifecycleOwner, Lifecycle.State.STARTED,::onIndexingStateChanged)
        indexingViewModel.batteryTemp.observe(viewLifecycleOwner,Lifecycle.State.STARTED,::onBatteryTempChanged)
        indexingViewModel.dbSize.observe(viewLifecycleOwner,Lifecycle.State.STARTED,::onDBSizeChanged)


        setupGeneralSettings()
        setupFolders()
        setUpAppVersion()
        openRepo()


        requireView().findViewById<View>(R.id.find_duplicates).setOnClickListener {
            DuplicatesViewer().show(parentFragmentManager,"")
        }
    }


    private fun onBatteryTempChanged(temp : Float){
        val batteryStatusChip = requireView().findViewById<Chip>(R.id.chip)
        val alertText = requireView().findViewById<TextView>(R.id.textView4)
        batteryStatusChip.apply {
            text = "$temp°C"

            when {
                temp < 35f -> {
                    chipIconTint = ColorStateList.valueOf(Color.GREEN)
                    alertText.isVisible = false
                }

                temp < 42f -> {
                    val color = ColorStateList.valueOf("#FFA500".toColorInt())
                    chipIconTint = color
                    alertText.apply {
                        text = "Running a bit slower to keep your phone cool"
                        isVisible = true
                        setTextColor(color)
                    }
                }

                else -> {
                    val color = ColorStateList.valueOf(Color.RED)
                    chipIconTint = color
                    alertText.apply {
                        text =
                            "Paused — your device is warm. Indexing will resume once it cools down."
                        isVisible = true
                        setTextColor(color)
                    }
                }
            }
        }
    }
    private fun onDBSizeChanged(size: String){
        val dBSizeText = requireView().findViewById<TextView>(R.id.db_size)
        dBSizeText.text =size
    }
    private fun onIndexingStateChanged(state: IndexingViewModel.IndexingState){
        val progressLog = requireView().findViewById<TextView>(R.id.textView7)
        val progressBar = requireView().findViewById<LinearProgressIndicator>(R.id.progressBar2)
        val etaLog = requireView().findViewById<TextView>(R.id.textView5)

        val pauseBt = requireView().findViewById<MaterialButton>(R.id.button3)
        val resumeBt = requireView().findViewById<MaterialButton>(R.id.button4)
        try {
            when (state) {
                is IndexingViewModel.IndexingState.Ready -> {
                    progressLog.text = "${state.processed}/${state.total}"
                    progressBar.max = state.total
                    progressBar.progress = state.processed

                    etaLog.text = "${(state.processed * 100) / state.total}%"

                    resumeBt.apply {
                        isEnabled = true
                        setOnClickListener {
                            progressLog.text = "Loading.."
                            requestNotificationPermissionIfNeeded()
                        }
                    }
                    pauseBt.isEnabled = false
                }

                is IndexingViewModel.IndexingState.Running -> {
                    progressLog.text = "${state.processed}/${state.total}"
                    progressBar.max = state.total
                    progressBar.progress = state.processed
                    val old = " ETA: ${"%.1f".format(state.etaMinutes)}Min"

                    etaLog.apply {
                        isVisible = true
                        text = "${(state.processed * 100) / state.total}%  ETA: ${
                            formatEta(state.etaMinutes.toLong())
                        }"
                    }

                    pauseBt.apply {
                        isEnabled = true
                        setOnClickListener {
                            indexingViewModel.pause()
                        }
                    }
                    resumeBt.isEnabled = false
                }

                is IndexingViewModel.IndexingState.Idle -> {

                }

                is IndexingViewModel.IndexingState.Completed -> {
                    pauseBt.isEnabled = false
                    resumeBt.isEnabled = false
                    etaLog.isVisible = false
                    progressLog.text = "${state.total}/${state.total}"

                    progressBar.apply {
                        max = state.total
                        progress = state.total
                    }
                }
            }
        } catch (e: Exception) {
            // no done yet
        }
    }
    private fun openRepo(){
        val repoContainer = requireView().findViewById<MaterialCardView>(R.id.repo)
        repoContainer.setOnClickListener {
            val intent = Intent(Intent.ACTION_VIEW, "https://github.com/raslenabb12/Memoria".toUri())
            try {
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(requireContext(), "No browser found to open the link", Toast.LENGTH_SHORT).show()
            }
        }
    }
    private fun setUpAppVersion(){
        val versionName: String = BuildConfig.VERSION_NAME
        val versionText = requireView().findViewById<TextView>(R.id.version)
        versionText.text=versionName
    }
    private fun setupFolders(){

        val manageFoldersButton = requireView().findViewById<MaterialCardView>(R.id.manageFoldersButt)
        val foldersTitle = requireView().findViewById<TextView>(R.id.foldersTitle)

        manageFoldersButton.setOnClickListener {
            FoldersManager().show(parentFragmentManager,"")
        }

        indexingViewModel.folderPrefs.selectedBuckets.observe(viewLifecycleOwner,Lifecycle.State.STARTED,{
            indexingViewModel.scanGallery()
            requireView().findViewById<TextView>(R.id.textView33).text = "${it.size} selected"
        })
        indexingViewModel.folders.observe(viewLifecycleOwner, Lifecycle.State.STARTED,{  foldersTitle.text = "Manage Folders (${it.size})"})


        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                indexingViewModel.getBatteryTemperature()
            }
        }
    }
    private fun setupGeneralSettings(){
        val indicatorSwitch = requireView().findViewById<MaterialSwitch>(R.id.indictorSwitch)
        SettingsPrefs.getIndicatorStatus(requireContext())
            .observe(viewLifecycleOwner, Lifecycle.State.STARTED,{indicatorSwitch.isChecked = it})

        indicatorSwitch.setOnCheckedChangeListener { _, bool ->
            viewLifecycleOwner.lifecycleScope.launch {
                SettingsPrefs.setIndicatorStatus(requireContext(),bool)
            }
        }
    }
    private fun formatEta(etaMs: Long): String {
        if (etaMs <= 0) return "< 1s"
        val totalSeconds = etaMs / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }
}