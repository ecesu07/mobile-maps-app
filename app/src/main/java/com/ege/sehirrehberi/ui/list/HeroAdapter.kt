package com.ege.sehirrehberi.ui.list

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemHeroBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.PosterAdapter
import com.ege.sehirrehberi.ui.common.metaLine
import com.ege.sehirrehberi.util.IntentUtils
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.pop
import com.ege.sehirrehberi.util.visibleIf

/** Mekanlar ekranının en üstündeki tam genişlikte vitrin (ViewPager2 sayfaları). */
class HeroAdapter(
    private val onClick: (PlaceItem, View) -> Unit,
    private val onToggleFavorite: (PlaceItem) -> Unit
) : ListAdapter<PlaceItem, HeroAdapter.VH>(PosterAdapter.Diff) {

    class VH(val b: ItemHeroBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemHeroBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val place = item.data.place
        val b = holder.b
        b.ivPhoto.loadPhoto(place.photos.firstOrNull())
        b.ivPhoto.transitionName = "hero_${item.id}"
        b.tvName.text = place.name
        b.tvMeta.text = item.metaLine(b.root.context, withCategory = true)
        b.tvDescription.text = place.description
        b.tvDescription.visibleIf(place.description.isNotBlank())
        b.root.setOnClickListener { onClick(item, b.ivPhoto) }
        b.btnOpen.setOnClickListener { onClick(item, b.ivPhoto) }

        val saved = item.data.isFavorite
        b.btnFavorite.setImageResource(if (saved) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
        b.btnFavorite.contentDescription =
            b.root.context.getString(if (saved) R.string.favorite_remove else R.string.favorite_add)
        b.btnFavorite.setOnClickListener {
            it.pop()
            onToggleFavorite(item)
        }
        b.btnDirections.setOnClickListener { IntentUtils.openDirections(it.context, place) }
    }
}
