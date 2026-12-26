package com.ege.sehirrehberi.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemPlaceBinding
import com.ege.sehirrehberi.util.bindCategoryIcon
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventShort
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.isPastEvent
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.pop
import com.ege.sehirrehberi.util.visibleIf

/**
 * RECYCLERVIEW ADAPTER'I (Gereksinim 10: RecyclerView)
 *
 * Büyük fotoğraflı kart: Kaydedilenler ekranında kullanılır (satır görünümü: PlaceRowAdapter).
 * ListAdapter + DiffUtil: Liste değiştiğinde sadece değişen satırları günceller,
 * böylece animasyonlu ve verimli çalışır.
 *
 * @param onClick  Karta dokunulunca (detaya git); ikinci değer kartın fotoğrafıdır
 * @param onUnfavorite Sağ üstteki kalbe dokunulunca (kayıttan çıkar)
 */
class PlaceAdapter(
    private val onClick: (PlaceItem, View) -> Unit,
    private val onUnfavorite: (PlaceItem) -> Unit
) : ListAdapter<PlaceItem, PlaceAdapter.VH>(Diff) {

    inner class VH(val b: ItemPlaceBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: PlaceItem) {
            val p = item.data
            val place = p.place
            val res = b.root.resources

            b.ivPhoto.loadPhoto(place.photos.firstOrNull())
            b.ivPhoto.transitionName = "photo_${item.id}" // Detaya geçişte fotoğraf büyür (bkz. PhotoTransition.kt)
            b.ivCategory.bindCategoryIcon(place.category)
            b.tvCategory.bindCategoryTag(place.category)

            // Etkinliklerde tarih fotoğrafın üzerinde gösterilir
            b.tvEventDate.visibleIf(place.eventTime != null)
            place.eventTime?.let {
                b.tvEventDate.text = if (it.isPastEvent()) res.getString(R.string.event_ended_format, it.formatEventShort())
                else it.formatEventShort()
            }

            b.tvName.text = place.name
            b.tvSubtitle.text = place.address
            b.tvRating.text = if (p.reviewCount > 0) p.avgRating.formatRating() else "–"
            b.tvReviews.text = res.getQuantityString(R.plurals.review_count, p.reviewCount, p.reviewCount)

            b.tvDistance.visibleIf(item.distanceMeters != null)
            item.distanceMeters?.let { b.tvDistance.text = it.formatDistance() }

            b.root.setOnClickListener { onClick(item, b.ivPhoto) }
            b.btnFavorite.setOnClickListener { v ->
                v.pop()
                onUnfavorite(item)
            }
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
