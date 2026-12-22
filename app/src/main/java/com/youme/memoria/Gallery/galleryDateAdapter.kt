package com.youme.memoria.Gallery

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import androidx.paging.PagingData
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.google.android.material.card.MaterialCardView
import com.youme.memoria.Album.AlbumViewer.AlbumViewerAdapter
import com.youme.memoria.ImageLoading.ImagePagingAdapter
import com.youme.memoria.R
import com.youme.memoria.roomCach.AlbumPhotoEntity
import com.youme.memoria.roomCach.AlbumsList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.WeakHashMap

class GalleryDateAdapter(private val enableSelection : Boolean =false,private val onClick : (Uri)-> Unit,
                         private var onItemSelected : (selected: MutableSet<String>) -> Unit) :
    PagingDataAdapter<DateImageBlocks, GalleryDateAdapter.MyViewHolder>(DIFF_CALLBACK) {


    private val viewPool = RecyclerView.RecycledViewPool()
    private val activeGridAdapters = Collections.newSetFromMap(WeakHashMap<AlbumViewerAdapter, Boolean>())
    class MyViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val recyclerView: RecyclerView = itemView.findViewById<RecyclerView>(R.id.rec)
        val date: TextView = itemView.findViewById<TextView>(R.id.textView17)
        var gridAdapter: AlbumViewerAdapter? = null
    }
    val selectedUris  = mutableSetOf<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MyViewHolder {
        val holder = MyViewHolder(LayoutInflater.from(parent.context)
            .inflate(R.layout.data_image_items, parent, false))

        holder.gridAdapter = AlbumViewerAdapter(emptyList(), { selected, photos ->
            val blockUris = photos.mapTo(HashSet()) { it.uri }
            selectedUris.removeAll(blockUris)
            selectedUris.addAll(selected)
            onItemSelected(selectedUris)

        }, {pos->
            val block = getItem(holder.bindingAdapterPosition)
            block?.let { onClick(it.images[pos].uri) }
        },enableSelection , isGroupSelection = {selectedUris.isNotEmpty()})
        activeGridAdapters.add(holder.gridAdapter)
        holder.recyclerView.apply {
            this.layoutManager = GridLayoutManager(holder.itemView.context,3)
            adapter = holder.gridAdapter
            setRecycledViewPool(viewPool)
            setHasFixedSize(true)
        }
        return holder
    }

    override fun onBindViewHolder(holder: MyViewHolder, position: Int) {
        val dateBlock = getItem(position) ?: return


        holder.date.text = dateBlock.dataTaken

        holder.gridAdapter?.submitData(
            dateBlock.images.map {
                AlbumPhotoEntity("", it.uri.toString())
            },selectedUris
        )
    }
    override fun onBindViewHolder(
        holder: MyViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_CLEAR_SELECTION)) {
            holder.gridAdapter?.deselectAll()
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    override fun onViewRecycled(holder: MyViewHolder) {
        super.onViewRecycled(holder)
        holder.gridAdapter?.let { activeGridAdapters.remove(it) }
    }

    fun clearSelection(){
        selectedUris.clear()
        activeGridAdapters.forEach { it.deselectAll() }
        onItemSelected(selectedUris)
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount, PAYLOAD_CLEAR_SELECTION)
        }
    }

    companion object {
        private const val PAYLOAD_CLEAR_SELECTION = "payload_clear_selection"
        private val DIFF_CALLBACK =
            object : DiffUtil.ItemCallback<DateImageBlocks>() {

                override fun areItemsTheSame(
                    oldItem: DateImageBlocks,
                    newItem: DateImageBlocks
                ): Boolean {
                    return oldItem.dataTaken == newItem.dataTaken
                }

                override fun areContentsTheSame(
                    oldItem: DateImageBlocks,
                    newItem: DateImageBlocks
                ): Boolean {
                    return oldItem == newItem
                }
            }
    }

}