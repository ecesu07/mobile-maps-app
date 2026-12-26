package com.ege.sehirrehberi.ui.common

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemPlaceRowBinding
import com.ege.sehirrehberi.util.statusColor
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventShort
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.isPastEvent
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.shortLabel
import com.ege.sehirrehberi.util.visibleIf

/**
 * Küçük fotoğraflı satır kartı: Mekanlar ve Profil > Eklediklerim listelerinde kullanılır.
 * Bir ekrana daha çok mekan sığar; Kaydedilenler ise büyük fotoğraflı [PlaceAdapter] kullanır.
 *
 * @param onClick  Karta dokunulunca (detaya git); ikinci değer kartın fotoğrafıdır
 * @param onMenu   null değilse kartta menü butonu görünür (Eklediklerim)
 */
class PlaceRowAdapter(
    private val onClick: (PlaceItem, View) -> Unit,
    private val onMenu: ((View, PlaceItem) -> Unit)? = null
) : ListAdapter<PlaceItem, PlaceRowAdapter.VH>(Diff) {

    inner class VH(val b: ItemPlaceRowBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: PlaceItem) {
            val p = item.data
            val place = p.place
            val res = b.root.resources

            b.ivPhoto.loadPhoto(place.photos.firstOrNull(), small = true)
            b.ivPhoto.transitionName = "photo_${item.id}" // Detaya geçişte fotoğraf büyür (bkz. PhotoTransition.kt)
            b.ivFavorite.visibleIf(p.isFavorite)

            b.ivCategory.setImageResource(place.category.iconRes)
            b.ivCategory.imageTintList = ColorStateList.valueOf(place.category.color)
            b.tvCategory.setText(place.category.labelRes)

            // Saatleri bilinen mekanlarda: Açık / Kapalı
            b.tvStatus.visibleIf(item.status != null)
            item.status?.let {
                b.tvStatus.text = it.shortLabel(b.root.context)
                b.tvStatus.setTextColor(it.statusColor(b.root.context))
            }

            b.tvName.text = place.name
            b.tvSubtitle.text = place.address

            // Etkinliklerde puan yerine tarih gösterilir
            val event = place.eventTime
            b.tvEventDate.visibleIf(event != null)
            b.groupRating.visibleIf(event == null)
            if (event != null) {
                b.tvEventDate.text =
                    if (event.isPastEvent()) res.getString(R.string.event_ended_format, event.formatEventShort())
                    else event.formatEventShort()
            }
            b.tvRating.text = if (p.reviewCount > 0) p.avgRating.formatRating() else "–"
            b.tvReviews.text = res.getQuantityString(R.plurals.review_count, p.reviewCount, p.reviewCount)

            b.tvDistance.visibleIf(item.distanceMeters != null)
            item.distanceMeters?.let { b.tvDistance.text = it.formatDistance() }

            b.root.setOnClickListener { onClick(item, b.ivPhoto) }
            b.btnMenu.visibleIf(onMenu != null)
            b.btnMenu.setOnClickListener { v -> onMenu?.invoke(v, item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemPlaceRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    private object Diff : DiffUtil.ItemCallback<PlaceItem>() {
        override fun areItemsTheSame(a: PlaceItem, b: PlaceItem) = a.id == b.id
        override fun areContentsTheSame(a: PlaceItem, b: PlaceItem) = a == b
    }
}
