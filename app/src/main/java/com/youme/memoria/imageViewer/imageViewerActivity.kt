package com.youme.memoria.imageViewer

import android.Manifest
import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.youme.memoria.Gallery.GalleryRepository
import com.youme.memoria.Gallery.GalleryViewModel
import com.youme.memoria.ImageLoading.ImageUriItem
import com.youme.memoria.Utlis.ImageUtil
import com.youme.memoria.R
import com.youme.memoria.Utlis.MediaDeleter
import com.youme.memoria.imageViewer.Album.AddToAlbumBottomSheet
import com.youme.memoria.search.SearchResultCache
import com.youme.memoria.search.searchActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class imageViewerActivity : AppCompatActivity(){
    private var startPosition = 0
    private var imageToDelete  : Uri?= null
    private val removedUris = MutableStateFlow<Set<Uri>>(emptySet())
    private val mediaDeleter = MediaDeleter(this, contextProvider = {this}) { uris -> removedUris.update { it+uris[0] } }

    private lateinit var Adatper : ImagePagerAdapter
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.imageview_activity)
        Adatper = ImagePagerAdapter({
            toggleBarsVisibility()
        },{})

        startPosition = intent.getIntExtra("pos", 0)
        setupViewPager()
        setupUi()
        setupPadding()
        setupBottomAppBar()

    }

    private fun setupUi(){
        val viewpager2= findViewById<ViewPager2>(R.id.viewpager)
        val toolbar  = findViewById<MaterialToolbar>(R.id.materialToolbar3)
        val swipeDownLayout = findViewById<SwipeDownLayout>(R.id.swipeDown)
        val progress = findViewById<CircularProgressIndicator>(R.id.progress)

        swipeDownLayout.onDismiss= {
            finish()
            overridePendingTransition(0, android.R.anim.fade_out)
        }

        swipeDownLayout.onDragProgress = {progres,_->

            findViewById<MaterialCardView>(R.id.progressBox).apply {
                isVisible=(progres*100)>0
                setCardBackgroundColor(if (progress.progress==progress.max) resources.getColor(R.color.primary_80) else Color.TRANSPARENT)
            }


            progress.progress = (progres*100).toInt()

        }


        toolbar.setNavigationOnClickListener {
            finish()
        }

        Adatper.addOnPagesUpdatedListener {
            toolbar.setOnMenuItemClickListener { item->
                when(item.itemId){
                    R.id.find_similar->{
                        val intent = Intent(this@imageViewerActivity, searchActivity::class.java)
                        intent.putExtra("uri",Adatper.peek(viewpager2.currentItem)?.uri.toString())
                        startActivity(intent)
                        true
                    }
                    R.id.show_albums->{
                        val currentItem = Adatper.peek(viewpager2.currentItem)
                        AddToAlbumBottomSheet(currentItem?.uri.toString()).show(supportFragmentManager,"")
                        true
                    }
                    else -> false
                }
            }
        }


    }
    private fun toggleBarsVisibility(){
        val bottomBar  = findViewById<BottomNavigationView>(R.id.photoBottomBar)
        val toolbar  = findViewById<MaterialToolbar>(R.id.materialToolbar3)
        toolbar.isVisible = !toolbar.isVisible
        bottomBar.isVisible =!bottomBar.isVisible
    }

    private fun showDateAndTime(viewpager2 : ViewPager2){
        try {
            val toolbar  = findViewById<MaterialToolbar>(R.id.materialToolbar3)
            val imageUri = Adatper.peek(viewpager2.currentItem)?.uri
            imageUri?.let {
                val fmDate = SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault())
                val fmTime = SimpleDateFormat("HH:mm", Locale.getDefault())
                val metaData = ImageUtil.getPhotoMetadata(this@imageViewerActivity,it)
                metaData?.let {
                    toolbar.setTitle(fmDate.format(Date(metaData.first)))
                    toolbar.setSubtitle(fmTime.format(Date(metaData.first)))
                }

            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupViewPager(){

        val viewpager2= findViewById<ViewPager2>(R.id.viewpager)

        viewpager2.adapter = Adatper





        // to update time and date on swipe
        viewpager2.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    showDateAndTime(viewpager2)
                }
            }
        )



        val isFromSearch = intent.getBooleanExtra("from_search",false)
        val imageId = intent.getLongExtra("imageId", -1L)



        lifecycleScope.launch {
            val source: Flow<PagingData<ImageUriItem>> = if (isFromSearch) {
                flowOf(PagingData.from(SearchResultCache.searchResults ?: emptyList()))
            } else {
                val ids = queryAllImageIds(contentResolver)
                if (imageId != -1L) {
                    val idx = ids.indexOf(imageId)
                    if (idx >= 0) startPosition = idx
                }
                val viewModel = GalleryViewModel(GalleryRepository(contentResolver))
                viewModel.imageViewerFlow(startPosition, ids.size)
            }

            source.cachedIn(lifecycleScope)
                .combine(removedUris){data,removed->
                    data.filter { it.uri !in removed }
                }
                .collectLatest { Adatper.submitData(it) }


        }
        var isPositionSet = false
        Adatper.addOnPagesUpdatedListener {
            if (!isPositionSet && Adatper.itemCount > startPosition) {
                isPositionSet = true
                viewpager2.post {
                    viewpager2.setCurrentItem(startPosition, false)
                }
            }
            showDateAndTime(viewpager2)
        }


    }



    private fun setupBottomAppBar(){
        val viewpager2= findViewById<ViewPager2>(R.id.viewpager)
        val bottomBar  = findViewById<BottomNavigationView>(R.id.photoBottomBar)

        bottomBar.setOnItemSelectedListener { item->
            val imageUri = Adatper.peek(viewpager2.currentItem)?.uri
            when(item.itemId){
                R.id.share_image->{
                    imageUri?.let { shareImage(it) }
                }
                R.id.delete_image->{
                    imageUri?.let {uri->
                        imageToDelete=uri
                        mediaDeleter.requestDelete(uri,deleteLauncher)
                    }
                }
                R.id.open_image->{
                    imageUri?.let {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(it, "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(Intent.createChooser(intent, "Open with"))
                    }
                }
            }
            true

        }
    }
    fun shareImage(imageUri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        startActivity(Intent.createChooser(shareIntent, "Share image"))
    }
    suspend fun queryAllImageIds(contentResolver: ContentResolver): LongArray =
        withContext(Dispatchers.IO) {
            val ids = ArrayList<Long>()
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                null, null,
                "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media._ID} DESC"
            )?.use {
                while (it.moveToNext()) ids.add(it.getLong(0))
            }
            ids.toLongArray()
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

    override fun onResume() {
        super.onResume()
        if (!::Adatper.isInitialized || Adatper.itemCount == 0) return
        val viewpager2 = findViewById<ViewPager2>(R.id.viewpager)
        val uri = Adatper.peek(viewpager2.currentItem)?.uri ?: return


        lifecycleScope.launch {
            if (!ImageUtil.uriExists(this@imageViewerActivity,uri)) removedUris.update { it + uri }
        }

    }
    val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val uri = imageToDelete
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                onImageDeleted(uri,"image moved to trash")
            }
        }
        imageToDelete = null
    }


    private fun onImageDeleted(uri: Uri,message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        removedUris.update { it + uri }
    }



}