package com.ege.sehirrehberi.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemPlaceBinding
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventShort
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.visibleIf

/**
 * RECYCLERVIEW ADAPTER'I (hocanın istediği RecyclerView gereksinimi)
 *
 * Yakınımdakiler, Favorilerim ve Eklediklerim listelerinde ortak kullanılır.
 * ListAdapter + DiffUtil: Liste değiştiğinde sadece değişen satırları günceller,
 * böylece animasyonlu ve verimli çalışır.
 *
 * @param onClick  Karta dokunulunca (detaya git)
 * @param onMenu   null değilse kartta "⋮" menü butonu görünür (Favoriler / Eklediklerim)
 */
class PlaceAdapter(
    private val onClick: (PlaceItem) -> Unit,
    private val onMenu: ((View, PlaceItem) -> Unit)? = null
) : ListAdapter<PlaceItem, PlaceAdapter.VH>(Diff) {

    inner class VH(val b: ItemPlaceBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: PlaceItem) {
            val p = item.data
            val place = p.place
            val res = b.root.resources

            b.ivPhoto.loadPhoto(place.photos.firstOrNull())
            b.tvCategory.bindCategoryTag(place.category)
            b.ivFavorite.visibleIf(p.isFavorite)

            // Etkinliklerde tarih fotoğrafın üzerinde gösterilir
            b.tvEventDate.visibleIf(place.eventTime != null)
            place.eventTime?.let { b.tvEventDate.text = it.formatEventShort() }

            b.tvName.text = place.name
            b.tvSubtitle.text = place.address
            b.tvRating.text = if (p.reviewCount > 0) p.avgRating.formatRating() else "–"
            b.tvReviews.text = res.getQuantityString(R.plurals.review_count, p.reviewCount, p.reviewCount)

            b.tvDistance.visibleIf(item.distanceMeters != null)
            item.distanceMeters?.let { b.tvDistance.text = it.formatDistance() }

            b.root.setOnClickListener { onClick(item) }
            b.btnMenu.visibleIf(onMenu != null)
            b.btnMenu.setOnClickListener { v -> onMenu?.invoke(v, item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemPlaceBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    private object Diff : DiffUtil.ItemCallback<PlaceItem>() {
        override fun areItemsTheSame(a: PlaceItem, b: PlaceItem) = a.id == b.id
        override fun areContentsTheSame(a: PlaceItem, b: PlaceItem) = a == b
    }
}
