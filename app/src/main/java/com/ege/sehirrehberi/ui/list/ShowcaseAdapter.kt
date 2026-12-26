package com.ege.sehirrehberi.ui.list

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.databinding.ItemShowcaseBinding
import com.ege.sehirrehberi.databinding.ItemShowcaseCardBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Section
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventShort
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.visibleIf

/** Mekanlar listesinin üstündeki vitrin: yaklaşan etkinlikler + öne çıkan mekanlar. */
data class Showcase(
    val events: List<PlaceItem>,
    /** Alt sırada ne var: en yakınlar mı, en beğenilenler mi? */
    val placesSection: Section,
    val places: List<PlaceItem>
)

/**
 * Vitrini ana listenin ilk öğesi olarak gösterir (ConcatAdapter ile birleştirilir, listeyle birlikte kayar).
 * Arama veya filtre varken gizlenir. İçinde yana kayan iki liste vardır.
 */
class ShowcaseAdapter(
    onClick: (PlaceItem, View) -> Unit,
    private val onSeeAll: (Section) -> Unit
) : RecyclerView.Adapter<ShowcaseAdapter.VH>() {

    private var showcase: Showcase? = null
    private val cardPool = RecyclerView.RecycledViewPool()
    private val events = CardAdapter("event", onClick)
    private val places = CardAdapter("top", onClick)

    fun submit(new: Showcase?) {
        val old = showcase
        showcase = new
        events.submitList(new?.events.orEmpty())
        places.submitList(new?.places.orEmpty())
        when {
            old == null && new != null -> notifyItemInserted(0)
            old != null && new == null -> notifyItemRemoved(0)
            old != null && new != null && (old.placesSection != new.placesSection ||
                old.events.isEmpty() != new.events.isEmpty() || old.places.isEmpty() != new.places.isEmpty()) ->
                notifyItemChanged(0, Unit)
        }
    }

    class VH(val b: ItemShowcaseBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemCount() = if (showcase == null) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemShowcaseBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        b.recyclerEvents.setRecycledViewPool(cardPool) // İki sıra aynı kartları yeniden kullanır
        b.recyclerPlaces.setRecycledViewPool(cardPool)
        b.recyclerEvents.adapter = events
        b.recyclerPlaces.adapter = places
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = showcase ?: return
        val b = holder.b
        b.btnEventsAll.setOnClickListener { onSeeAll(Section.EVENTS) }
        b.btnPlacesAll.setOnClickListener { onSeeAll(s.placesSection) }
        b.rowEvents.visibleIf(s.events.isNotEmpty())
        b.recyclerEvents.visibleIf(s.events.isNotEmpty())
        b.tvPlacesTitle.setText(s.placesSection.titleRes)
        b.rowPlaces.visibleIf(s.places.isNotEmpty())
        b.recyclerPlaces.visibleIf(s.places.isNotEmpty())
    }

    /** Yana kayan büyük fotoğraflı kart. [prefix]: aynı mekan iki listede varsa geçiş adları karışmasın. */
    private class CardAdapter(
        private val prefix: String,
        private val onClick: (PlaceItem, View) -> Unit
    ) : ListAdapter<PlaceItem, CardAdapter.CardVH>(Diff) {

        class CardVH(val b: ItemShowcaseCardBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            CardVH(ItemShowcaseCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: CardVH, position: Int) {
            val item = getItem(position)
            val place = item.data.place
            val b = holder.b
            b.ivPhoto.loadPhoto(place.photos.firstOrNull())
            b.ivPhoto.transitionName = "${prefix}_${item.id}"
            b.tvCategory.bindCategoryTag(place.category)
            b.tvName.text = place.name
            b.tvInfo.text = when {
                place.eventTime != null -> place.eventTime.formatEventShort()
                item.distanceMeters != null -> item.distanceMeters.formatDistance()
                else -> "★ " + item.data.avgRating.formatRating()
            }
            b.root.setOnClickListener { onClick(item, b.ivPhoto) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<PlaceItem>() {
        override fun areItemsTheSame(a: PlaceItem, b: PlaceItem) = a.id == b.id
        override fun areContentsTheSame(a: PlaceItem, b: PlaceItem) = a == b
    }
}
