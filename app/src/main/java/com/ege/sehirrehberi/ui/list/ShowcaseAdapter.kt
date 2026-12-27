package com.ege.sehirrehberi.ui.list

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.databinding.ItemCategoryTileBinding
import com.ege.sehirrehberi.databinding.ItemPosterRankedBinding
import com.ege.sehirrehberi.databinding.ItemShowcaseBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.PosterAdapter
import com.ege.sehirrehberi.ui.common.bindPoster
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Section
import com.ege.sehirrehberi.util.visibleIf

/** Mekanlar ekranının üst kısmı; arama veya filtre varken gizlidir. */
data class Showcase(
    /** Tam genişlikte vitrin: en beğenilenler + ilk etkinlik */
    val hero: List<PlaceItem>,
    val top: List<PlaceItem>,
    val events: List<PlaceItem>,
    /** Konum bilinmiyorsa boş */
    val nearest: List<PlaceItem>
)

/**
 * Yana kayan sıraları ana listenin ilk öğesi olarak gösterir (ConcatAdapter ile birleştirilir, listeyle birlikte kayar):
 * kategoriler, rakamlı "en beğenilen 10", yaklaşan etkinlikler, sana en yakın.
 */
class ShowcaseAdapter(
    onClick: (PlaceItem, View) -> Unit,
    onCategory: (Category) -> Unit,
    private val onSeeAll: (Section) -> Unit
) : RecyclerView.Adapter<ShowcaseAdapter.VH>() {

    private var showcase: Showcase? = null
    private val posterPool = RecyclerView.RecycledViewPool()
    private val categories = CategoryAdapter(onCategory)
    private val top = RankedAdapter(onClick)
    private val events = PosterAdapter("event", R.dimen.poster_row_width, onClick = onClick)
    private val nearest = PosterAdapter("near", R.dimen.poster_row_width, onClick = onClick)

    fun submit(new: Showcase?) {
        val old = showcase
        showcase = new
        top.submitList(new?.top.orEmpty())
        events.submitList(new?.events.orEmpty())
        nearest.submitList(new?.nearest.orEmpty())
        when {
            old == null && new != null -> notifyItemInserted(0)
            old != null && new == null -> notifyItemRemoved(0)
            old != null && new != null && (old.top.isEmpty() != new.top.isEmpty() ||
                old.events.isEmpty() != new.events.isEmpty() || old.nearest.isEmpty() != new.nearest.isEmpty()) ->
                notifyItemChanged(0, Unit)
        }
    }

    class VH(val b: ItemShowcaseBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemCount() = if (showcase == null) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemShowcaseBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        b.recyclerEvents.setRecycledViewPool(posterPool) // İki sıra aynı kartları yeniden kullanır
        b.recyclerNearest.setRecycledViewPool(posterPool)
        b.recyclerCategories.adapter = categories
        b.recyclerTop.adapter = top
        b.recyclerEvents.adapter = events
        b.recyclerNearest.adapter = nearest
        val gap = (6 * parent.resources.displayMetrics.density).toInt()
        listOf(b.recyclerTop, b.recyclerEvents, b.recyclerNearest).forEach { it.addItemDecoration(RowSpacing(gap)) }
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = showcase ?: return
        val b = holder.b
        b.btnTopAll.setOnClickListener { onSeeAll(Section.TOP) }
        b.btnEventsAll.setOnClickListener { onSeeAll(Section.EVENTS) }
        b.btnNearestAll.setOnClickListener { onSeeAll(Section.NEAREST) }
        b.rowTop.visibleIf(s.top.isNotEmpty())
        b.recyclerTop.visibleIf(s.top.isNotEmpty())
        b.rowEvents.visibleIf(s.events.isNotEmpty())
        b.recyclerEvents.visibleIf(s.events.isNotEmpty())
        b.rowNearest.visibleIf(s.nearest.isNotEmpty())
        b.recyclerNearest.visibleIf(s.nearest.isNotEmpty())
    }

    private class CategoryAdapter(private val onClick: (Category) -> Unit) : RecyclerView.Adapter<CategoryAdapter.TileVH>() {
        class TileVH(val b: ItemCategoryTileBinding) : RecyclerView.ViewHolder(b.root)

        override fun getItemCount() = Category.entries.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            TileVH(ItemCategoryTileBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: TileVH, position: Int) {
            val category = Category.entries[position]
            holder.b.ivIcon.setImageResource(category.iconRes)
            holder.b.ivIcon.backgroundTintList = ColorStateList.valueOf(category.color)
            holder.b.tvLabel.setText(category.labelRes)
            holder.b.root.setOnClickListener { onClick(category) }
        }
    }

    /** Afişin arkasından 1, 2, 3... rakamı çıkar. */
    private class RankedAdapter(
        private val onClick: (PlaceItem, View) -> Unit
    ) : ListAdapter<PlaceItem, RankedAdapter.RankedVH>(PosterAdapter.Diff) {
        class RankedVH(val b: ItemPosterRankedBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            RankedVH(ItemPosterRankedBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: RankedVH, position: Int) {
            holder.bindNumber()
            holder.b.poster.bindPoster(getItem(position), "top", onClick)
        }

        /** Sıra değişince DiffUtil kartı taşır ama yeniden bağlamaz; rakamlar burada tazelenir. */
        override fun onCurrentListChanged(previousList: List<PlaceItem>, currentList: List<PlaceItem>) {
            if (previousList.map { it.id } != currentList.map { it.id }) notifyItemRangeChanged(0, currentList.size, Unit)
        }

        private fun RankedVH.bindNumber() {
            b.number.number = bindingAdapterPosition + 1
            b.poster.root.updateLayoutParams<FrameLayout.LayoutParams> { marginStart = b.number.posterOffset }
        }
    }

    private class RowSpacing(private val gap: Int) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(outRect: android.graphics.Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            outRect.set(gap, 0, gap, 0)
        }
    }
}
