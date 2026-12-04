package com.youme.memoria.imageViewer

import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.github.panpf.zoomimage.GlideZoomImageView
import com.github.panpf.zoomimage.util.OffsetCompat
import com.github.panpf.zoomimage.view.zoom.OnViewTapListener
import com.youme.memoria.ImageLoading.ImageUriItem
import com.youme.memoria.R
class ImagePagerAdapter(private val onclick : ()-> Unit,private val onDoubleClick : () -> Unit) :
    PagingDataAdapter<ImageUriItem, ImagePagerAdapter.ImageViewHolder>(DIFF_CALLBACK) {

    inner class ImageViewHolder(
        itemView: View
    ) : RecyclerView.ViewHolder(itemView) {
        val imageView: GlideZoomImageView = itemView.findViewById(R.id.imageView6)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ImageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_image, parent, false)
        return ImageViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: ImageViewHolder,
        position: Int
    ) {
        val item = getItem(position) ?: run {
            Glide.with(holder.imageView).clear(holder.imageView)
            return
        }

        holder.imageView.apply {
           onViewTapListener = OnViewTapListener { _, _->
               onclick()
           }
        }



        Glide.with(holder.imageView)
            .load(item.uri)
            .transition(DrawableTransitionOptions.withCrossFade(300))
            .into(holder.imageView)
    }

    override fun onViewRecycled(holder: ImageViewHolder) {
        super.onViewRecycled(holder)
        Glide.with(holder.imageView).clear(holder.imageView)
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ImageUriItem>() {
            override fun areItemsTheSame(oldItem: ImageUriItem, newItem: ImageUriItem): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: ImageUriItem, newItem: ImageUriItem): Boolean {
                return oldItem == newItem
            }
        }
    }
}