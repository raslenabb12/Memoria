package com.youme.memoria.search

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.paging.PagingData
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.loadingindicator.LoadingIndicator
import com.google.android.material.search.SearchBar
import com.google.android.material.search.SearchView
import com.yalantis.ucrop.UCrop
import com.youme.memoria.Album.CreateAlbumBottomFrag
import com.youme.memoria.Album.deleteAlert
import com.youme.memoria.Gallery.DateImageBlocks
import com.youme.memoria.Gallery.GalleryDateAdapter
import com.youme.memoria.ImageLoading.ImagePagingAdapter
import com.youme.memoria.ImageLoading.ImageUriItem
import com.youme.memoria.PhotoRepository
import com.youme.memoria.R
import com.youme.memoria.Utlis.MediaDeleter
import com.youme.memoria.Utlis.observe
import com.youme.memoria.imageViewer.imageViewerActivity
import com.youme.memoria.search.searchHistory.SearchHistroyAdapter
import com.youme.memoria.search.searchHistory.SearchHistroyViewModel
import com.youme.memoria.settings.SettingsPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class searchActivity : AppCompatActivity() {
    private lateinit var adapterDateBlocks: GalleryDateAdapter
    private lateinit var adapterStaggeredGrid: ImagePagingAdapter
    private val searchViewModuel : SearchViewModuel by viewModels()
    private val searchHistroyViewModuel : SearchHistroyViewModel by viewModels()
    private lateinit var historyAdapter: SearchHistroyAdapter

    private val removedUris = MutableStateFlow<Set<Uri>>(emptySet())
    private var toDeleteImages = listOf<Uri>()



    private val mediaDeleter = MediaDeleter(this, contextProvider = {this}) { uris -> onImagesRemoved(uris) }


    private val cropLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            when (result.resultCode) {
               RESULT_OK -> {
                    val croppedUri: Uri? = result.data?.let { UCrop.getOutput(it) }

                   searchViewModuel.setSearchImage(null)
                   searchViewModuel.setSearchImage(croppedUri)
                }
                UCrop.RESULT_ERROR -> {
                    val error = result.data?.let { UCrop.getError(it) }
                    error?.printStackTrace()
                }
            }
        }

    val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Toast.makeText(this,"images moved to trash", Toast.LENGTH_LONG).show()

                onImagesRemoved(toDeleteImages)
                toDeleteImages = emptyList()
            }else toDeleteImages=emptyList()
        }
    }

    private fun onImagesRemoved(images : List<Uri>){
        removedUris.update { it+images }
        adapterStaggeredGrid.clearSelection()
        adapterDateBlocks.clearSelection()
    }
    private lateinit var repo: PhotoRepository
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.search_layout)
        setupPadding()
        observeSearchLayout()
        adapterDateBlocks = GalleryDateAdapter(true,onClick = {uri->
            val intent = Intent(this@searchActivity, imageViewerActivity::class.java)

            intent.putExtra("pos", SearchResultCache.searchResults?.indexOfFirst { it.uri == uri })
            intent.putExtra("from_search",true)

            startActivity(intent)}, onItemSelected = {selected->setupOnSelection(selected.map { it.toUri() }.toList())})

        adapterStaggeredGrid = ImagePagingAdapter(onImageClick = {
                _,pos->
            val intent = Intent(this@searchActivity, imageViewerActivity::class.java)

            intent.putExtra("pos", pos)
            intent.putExtra("from_search",true)

            startActivity(intent)

        }, onSelection = {setupOnSelection(it.toList())})


        repo = PhotoRepository(this@searchActivity)

        val searchUri = intent.getStringExtra("uri")
        searchUri?.let {
            searchViewModuel.setSearchImage(it.toUri())
        }


        setupRecyclerView()
        setupSearch()

        setupFilterObserver()
        setupImageSearch()
        setupTopBar()
        setupSearchHistory()
        handleShareIntent(intent)
        handleSearchUrlIntent(intent)
        setupSelectionTools()

    }
    private fun handleSearchUrlIntent(intent: Intent) {
        val query = intent.data?.getQueryParameter("q")
        if (!query.isNullOrBlank()) {
            searchViewModuel.setSearchQuery(query)
        }
    }
    private fun setupSelectionTools(){
        val selectionToolbar = findViewById<MaterialToolbar>(R.id.selectionToolbar)
        selectionToolbar.setNavigationOnClickListener {
            adapterStaggeredGrid.clearSelection()
            adapterDateBlocks.clearSelection()
        }


    }
    private fun setupOnSelection(selected : List<Uri>){
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        val selectionToolbar = findViewById<MaterialToolbar>(R.id.selectionToolbar)
        val selectionBottomBar = findViewById<BottomNavigationView>(R.id.selectionBottomBar)
        selectionBottomBar.isVisible =!selected.isEmpty()
        toolbar.isVisible = selected.isEmpty()
        selectionToolbar.isVisible = !selected.isEmpty()
        selectionToolbar.apply {
            title = "${selected.size} Selected"
        }
        selectionBottomBar.setOnItemSelectedListener { item->
            when(item.itemId){
                R.id.create_album_with_images->{
                    CreateAlbumBottomFrag(selected).show(supportFragmentManager,"")
                }
                R.id.share_image->{
                    shareImages(selected)
                }
                R.id.delete_image->{
                    toDeleteImages = selected
                    mediaDeleter.requestDelete(selected,deleteLauncher)
                }
            }
            false
        }

    }
    fun shareImages(images: List<Uri>) {
        if (images.size>1){
            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, images as ArrayList<Uri>)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(shareIntent, "Share images"))
        }else{
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, images[0])
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(shareIntent, "Share image"))
        }

    }

    private fun setupRecyclerView(){

        val recyclerView = findViewById<RecyclerView>(R.id.rec)
        val staggeredLayoutManager = StaggeredGridLayoutManager(
            2,
            StaggeredGridLayoutManager.VERTICAL
        )
        staggeredLayoutManager.gapStrategy =
            StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS


        searchViewModuel.searchLayout.observe(this, Lifecycle.State.STARTED) { layout ->
                when(layout){
                    SearchLayout.STAGGERED->{
                        recyclerView.apply {
                            this.layoutManager = staggeredLayoutManager
                            adapter = adapterStaggeredGrid
                            itemAnimator = null
                        }
                    }
                    SearchLayout.DATEBLOCKS->{
                        recyclerView.apply {
                            this.layoutManager = LinearLayoutManager(this@searchActivity, LinearLayoutManager.VERTICAL,false)
                            adapter = adapterDateBlocks
                            itemAnimator = null
                        }
                    }
                }

        }





    }

    private fun setupFilterObserver(){
        val filtersTagsContiner = findViewById<ChipGroup>(R.id.chipGroup2)

        lifecycleScope.launch {
            searchViewModuel.searchfilters.collectLatest {searchFilters ->


                filtersTagsContiner.removeAllViews()
                searchFilters.folders.forEach { folder->
                    val chip = Chip(this@searchActivity).apply {
                        text  = folder.trimEnd('/').substringAfterLast("/")
                        isCloseIconVisible=true
                        setOnCloseIconClickListener {
                            val folderlist = searchFilters.folders.toMutableList()
                            folderlist.remove(folder)
                            searchViewModuel.setSearchFilters(searchViewModuel.searchfilters.value.copy(folders = folderlist))

                        }
                    }
                    filtersTagsContiner.addView(chip)
                }
            }
        }
    }

    private fun showSortDialog(ancher : View){
        val popupView = layoutInflater.inflate(R.layout.dialog_sort, null)
        val popupWindow = PopupWindow(popupView,250,300)


        popupWindow.isOutsideTouchable = true

        val radioGroup = popupView.findViewById<RadioGroup>(R.id.radio_group)

        lifecycleScope.launch {
            when(searchViewModuel.searchLayout.first()){
                SearchLayout.STAGGERED->{ radioGroup.check(R.id.staggerd)}
                SearchLayout.DATEBLOCKS->{ radioGroup.check(R.id.dateBlocks)}
            }
        }

        radioGroup.setOnCheckedChangeListener { _, id ->
            lifecycleScope.launch {
                SettingsPrefs.setSearchLayout(this@searchActivity,when(id){
                    R.id.staggerd->{SearchLayout.STAGGERED}
                    R.id.dateBlocks->{SearchLayout.DATEBLOCKS }
                    else -> return@launch
                })
            }

        }

        popupWindow.showAsDropDown(ancher)
    }
    private fun setupImageSearch() {
        val container = findViewById<AppBarLayout>(R.id.app_bar_layout)
        val searchBar = findViewById<View>(R.id.search_bar)
        val imageToolbar =
            layoutInflater.inflate(R.layout.image_search_topbar, container, false)
        val closeButton = imageToolbar.findViewById<ImageButton>(R.id.imageButton5)
        val imageview = imageToolbar.findViewById<ImageView>(R.id.imageView7)

        lifecycleScope.launch {
            searchViewModuel.searchImage.collectLatest { image ->
                if (image!=null){
                    searchBar.isVisible = false

                    Glide.with(this@searchActivity)
                        .load(image)
                        .skipMemoryCache(true)
                        .diskCacheStrategy(DiskCacheStrategy.NONE)
                        .into(imageview)

                    container.addView(imageToolbar,1)

                    closeButton.setOnClickListener {

                        //delete cached image
                        File(cacheDir,"cropped.jpg").delete()
                        searchViewModuel.setSearchImage(null)

                    }
                }else{
                    searchBar.isVisible = true
                    container.removeView(imageToolbar)

                }
            }

        }
    }

    private fun cropImage(image: Uri){
        val destinUri = Uri.fromFile(
            File(cacheDir,"cropped.jpg")
        )
        val options = UCrop.Options().apply {
            setCompressionFormat(Bitmap.CompressFormat.JPEG)
            setFreeStyleCropEnabled(true)
        }

        val intent = UCrop.of(image,destinUri)
            .withOptions(options)
            .useSourceImageAspectRatio()
            .getIntent(this)
        cropLauncher.launch(intent)
    }

    private fun setupTopBar(){
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finishAfterTransition() }
        val pickedImage = registerForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                cropImage(uri)
            }
        }

        toolbar.setOnMenuItemClickListener { item ->
            when(item.itemId){
                R.id.image_search->{ pickedImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}
                R.id.filter->{FilterBottomFrag().show(supportFragmentManager,"") }
                R.id.sort_view->{showSortDialog(toolbar.findViewById<View>(R.id.sort_view))}
            }
            true
        }
    }
    private fun showResults(state: SearchState.Success, removed: Set<Uri>, layout: SearchLayout){
        val progressbar = findViewById<LoadingIndicator>(R.id.loading)
        val recyclerView = findViewById<RecyclerView>(R.id.rec)


        progressbar.isVisible = false
        findViewById<View>(R.id.emptyState).isVisible= state.results.isEmpty()

        lifecycleScope.launch {
            val images = state.results.filter { it.first.uri.toUri() !in removed }
            val fmt = SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault())
            val dateBlocks = images.groupBy { (it.second * 100).toInt() }.map { t1 ->
                Pair(t1.key, t1.value.map { item -> item.first }
                    .groupBy { item -> fmt.format(Date(item.dateTaken ?: 0)) }.map {
                        DateImageBlocks(
                            it.key,
                            it.value.map { t2 ->
                                ImageUriItem(
                                    uri = t2.uri.toUri(),
                                    height = t2.height,
                                    width = t2.width,
                                    id = t2.uri.hashCode().toLong()
                                )
                            }.toMutableList()
                        )
                    })
            }
                .flatMap { it.second }


            val mappedList = images.map { it.first }.map {
                ImageUriItem(
                    uri = it.uri.toUri(),
                    height = it.height,
                    width = it.width,
                    id = it.uri.hashCode().toLong()
                )
            }

            SearchResultCache.searchResults = dateBlocks.flatMap { it.images }
            try {
                (recyclerView.layoutManager as StaggeredGridLayoutManager).invalidateSpanAssignments()
            } catch (e: Exception) {
                ""
            }
            adapterStaggeredGrid.submitData(lifecycle, PagingData.from(mappedList))
            adapterDateBlocks.submitData(lifecycle, PagingData.from(dateBlocks))


            when (layout) {
                SearchLayout.STAGGERED -> {
                    SearchResultCache.searchResults = mappedList
                }

                SearchLayout.DATEBLOCKS -> {
                    SearchResultCache.searchResults = dateBlocks.flatMap { it.images }
                }
            }
        }
    }


    private fun setupSearch(){
        val recyclerView = findViewById<RecyclerView>(R.id.rec)
        val searchBar = findViewById<SearchBar>(R.id.search_bar)
        val searchView = findViewById<SearchView>(R.id.search_view)
        val progressbar = findViewById<LoadingIndicator>(R.id.loading)

        onBackPressedDispatcher.addCallback(this){
            if (searchView.isShowing) searchView.hide() else finish()
        }

        searchView.setupWithSearchBar(searchBar)
        try {
            searchView.setStatusBarSpacerEnabled(false)
        } catch (e: Exception) {
            Log.d("api","${e.message}")
        }


        lifecycleScope.launch {
            progressbar.isVisible=false
            combine(
                searchViewModuel.results,
                removedUris,
                searchViewModuel.searchLayout
            ) { state, removed, layout -> Triple(state, removed, layout) }
                .collectLatest { (state, removed, layout) ->
                    progressbar.isVisible = state is SearchState.Loading
                    when (state) {
                        is SearchState.Success -> showResults(state, removed, layout)
                        is SearchState.Error -> {
                            progressbar.isVisible = false
                            Log.d("searcherror", "setupSearch: ${state.message}")
                            Toast.makeText(this@searchActivity, "Search failed. Please try again.", Toast.LENGTH_SHORT).show()
                        }
                        else -> {}
                    }
                }
        }
        adapterStaggeredGrid.addOnPagesUpdatedListener {
            recyclerView.post {
                recyclerView.scrollToPosition(0)
            }
        }
        adapterDateBlocks.addOnPagesUpdatedListener {
            recyclerView.post {
                recyclerView.scrollToPosition(0)
            }
        }

        lifecycleScope.launch {
            searchViewModuel.searchQuery.collectLatest { query->
                searchHistroyViewModuel.addToHistroy(query)
                searchBar.setText(query)
                searchView.hide()

            }
        }


        searchView.getEditText().setOnEditorActionListener { v, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = searchView.getEditText().text.toString()
                lifecycleScope.launch {
                    adapterDateBlocks.submitData(PagingData.from(emptyList()))
                    adapterStaggeredGrid.submitData(PagingData.from(emptyList()))
                }
                searchViewModuel.setSearchQuery(query)
                true
            } else false
        }

    }

    private fun observeSearchLayout(){
        SettingsPrefs.searchLayout(this).observe(this, Lifecycle.State.STARTED){
            searchViewModuel.setSearchLayout(it)
        }
    }

    private fun setupSearchHistory(){
        val searchBar = findViewById<SearchBar>(R.id.search_bar)
        val searchView = findViewById<SearchView>(R.id.search_view)
        val clearHistoryButton = findViewById<Button>(R.id.button19)


        historyAdapter = SearchHistroyAdapter(
            onPinnedClicked = { query,isPinned ->
                searchHistroyViewModuel.setPinned(query,!isPinned)
            },
            onClick = {query->
                searchViewModuel.setSearchQuery(query)
                searchHistroyViewModuel.addToHistroy(query)
                searchBar.setText(query)
                searchView.hide()
            },
            onLongClick = { query->
                deleteAlert(this@searchActivity,"Delete Search Item","Are you sure you want to delete \"$query\" from your search history? This action cannot be undone."){
                    searchHistroyViewModuel.deleteHistoryItem(query)
                }
            }
        )


        val recyclerView = findViewById<RecyclerView>(R.id.historyRec)
        recyclerView.apply {
            adapter  = historyAdapter
            layoutManager= LinearLayoutManager(this@searchActivity, LinearLayoutManager.VERTICAL,false)
        }

        clearHistoryButton.setOnClickListener {
            deleteAlert(this@searchActivity,"Clear Search History","Are you sure you want to delete all your search history? This action cannot be undone."){
                searchHistroyViewModuel.deleteHistory()
            }
        }



        lifecycleScope.launch {
            searchHistroyViewModuel.searchHistory.collectLatest {history->
                historyAdapter.submitData(history)
            }
        }
    }

    override fun onDestroy() {
        SearchResultCache.searchResults = null
        super.onDestroy()
    }

    private fun handleShareIntent(intent: Intent){
        if (intent.action== Intent.ACTION_SEND &&  intent.type?.startsWith("image/") == true){
            val imageUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            imageUri?.let { cropImage(imageUri) }

        }
    }

    private fun setupPadding(){
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            val params = view.layoutParams as ViewGroup.MarginLayoutParams
            params.topMargin = systemBars.top
            view.layoutParams = params

            insets
        }
    }
}