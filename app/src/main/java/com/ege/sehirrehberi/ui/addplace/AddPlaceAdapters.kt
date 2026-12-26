package com.ege.sehirrehberi.ui.addplace

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.databinding.ItemPhotoThumbBinding
import com.ege.sehirrehberi.util.loadPhoto

/**
 * Seçilen fotoğrafların küçük önizlemeleri (yatay RecyclerView). Sağ üstteki X ile kaldırılır.
 */
class PhotoThumbAdapter(private val onRemove: (String) -> Unit) :
    ListAdapter<String, PhotoThumbAdapter.VH>(object : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(a: String, b: String) = a == b
        override fun areContentsTheSame(a: String, b: String) = a == b
    }) {

    class VH(val b: ItemPhotoThumbBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemPhotoThumbBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val path = getItem(position)
        holder.b.ivThumb.loadPhoto(path, small = true)
        holder.b.btnRemove.setOnClickListener { onRemove(path) }
    }
}
