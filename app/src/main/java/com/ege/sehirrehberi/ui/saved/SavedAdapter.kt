package com.ege.sehirrehberi.ui.saved

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemSavedBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.PosterAdapter
import com.ege.sehirrehberi.util.bindCategoryIcon
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventShort
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.isPastEvent
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.pop
import com.ege.sehirrehberi.util.shortLabel
import com.ege.sehirrehberi.util.statusColor
import com.ege.sehirrehberi.util.visibleIf

/**
 * Kaydedilenler ekranının büyük fotoğraflı kartları: tek sütun, alt alta.
 * (Diğer ekranlardaki afiş kartlar: PosterAdapter)
 *
 * @param onClick  Karta dokunulunca (detaya git); ikinci değer kartın fotoğrafıdır
 * @param onUnfavorite Sağ üstteki kalbe dokunulunca (kayıttan çıkar)
 */
class SavedAdapter(
    private val onClick: (PlaceItem, View) -> Unit,
    private val onUnfavorite: (PlaceItem) -> Unit
) : ListAdapter<PlaceItem, SavedAdapter.VH>(PosterAdapter.Diff) {

    inner class VH(val b: ItemSavedBinding) : RecyclerView.ViewHolder(b.root) {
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

            b.tvStatus.visibleIf(item.status != null)
            item.status?.let {
                b.tvStatus.text = it.shortLabel(b.root.context)
                b.tvStatus.setTextColor(it.statusColor(b.root.context))
            }

            b.root.setOnClickListener { onClick(item, b.ivPhoto) }
            b.btnFavorite.setOnClickListener { v ->
                v.pop()
                onUnfavorite(item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemSavedBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))
}
