package  com.youme.memoria.ImageLoading

import android.net.Uri
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.google.android.material.card.MaterialCardView
import com.youme.memoria.R
data class ImageUriItem(
    val id: Long,
    val uri: Uri,
    val width: Int,
    val height: Int
)  {
    val ratio: Float get() = if (width > 0) height.toFloat() / width.toFloat() else 1f
}
class ImageDiffCallback : DiffUtil.ItemCallback<ImageUriItem>() {
    override fun areItemsTheSame(old: ImageUriItem, new: ImageUriItem) = old.id == new.id
    override fun areContentsTheSame(old: ImageUriItem, new: ImageUriItem) = old == new
}

class ImagePagingAdapter(val spanCount: Int = 2,val onImageClick :(ImageView,Int) -> Unit,val onSelection : (MutableSet<Uri>)-> Unit) : PagingDataAdapter<ImageUriItem, ImagePagingAdapter.VH>(ImageDiffCallback()) {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view.findViewById(R.id.imageView)
        val checkMark: CheckBox = itemView.findViewById(R.id.checkBox)
        val box: MaterialCardView = itemView.findViewById(R.id.box)

    }

    val selectedUris = mutableSetOf<Uri>()


    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.image_layout, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position) ?: return
        val baseWidth = holder.itemView.resources.displayMetrics.widthPixels / spanCount
        holder.imageView.layoutParams.height = (baseWidth * item.ratio).toInt()
        val isSelected = selectedUris.contains(item.uri)
        holder.box.strokeWidth = if (isSelected) 4 else 0
        holder.checkMark.isVisible = isSelected


        Glide.with(holder.itemView.context)
            .load(item.uri)
            .error(R.drawable.baseline_broken_image_24)
            .transition(DrawableTransitionOptions.withCrossFade())
            .into(holder.imageView)
        holder.itemView.setOnLongClickListener {
            if (selectedUris.isEmpty()) {
                selectedUris.add(item.uri)
                onSelection(selectedUris)
            }

            notifyItemChanged(position)
            true
        }
        holder.itemView.setOnClickListener {
            if (selectedUris.isEmpty()) onImageClick(holder.imageView,position)
            else {
                if (selectedUris.contains(item.uri) ) selectedUris.remove(item.uri) else selectedUris.add(item.uri)
                onSelection(selectedUris)
                notifyItemChanged(position)
            }
        }
    }

    fun clearSelection(){
        selectedUris.clear()
        onSelection(selectedUris)
        notifyDataSetChanged()
    }
}