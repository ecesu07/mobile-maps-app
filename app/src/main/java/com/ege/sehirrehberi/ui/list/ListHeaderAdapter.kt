package com.ege.sehirrehberi.ui.list

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemListHeaderBinding
import com.ege.sehirrehberi.util.visibleIf

/** Afiş ızgarasının başlığı: ne listeleniyor, kaç mekan var ve sıralama butonu. */
class ListHeaderAdapter(private val onSort: (View) -> Unit) : RecyclerView.Adapter<ListHeaderAdapter.VH>() {

    /** @param sort Sıralamanın adı; null ise buton gizlenir (bölümün kendi sırası var). */
    data class State(@StringRes val title: Int, val count: Int, @StringRes val sort: Int?)

    var state: State? = null
        set(value) {
            val old = field
            if (old == value) return
            field = value
            when {
                old == null -> notifyItemInserted(0)
                value == null -> notifyItemRemoved(0)
                else -> notifyItemChanged(0, Unit) // Unit: yanıp sönmeden güncelle
            }
        }

    class VH(val b: ItemListHeaderBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemCount() = if (state == null) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemListHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = state ?: return
        val b = holder.b
        b.tvTitle.setText(s.title)
        b.tvCount.text = b.root.resources.getQuantityString(R.plurals.place_count, s.count, s.count)
        b.chipSort.visibleIf(s.sort != null)
        s.sort?.let { b.chipSort.setText(it) }
        b.chipSort.setOnClickListener(onSort)
        b.chipSort.setOnCloseIconClickListener { onSort(b.chipSort) }
    }
}
