package com.ege.sehirrehberi.ui.common

import android.content.Context
import android.graphics.Rect
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DimenRes
import androidx.core.content.ContextCompat
import androidx.core.text.buildSpannedString
import androidx.core.text.color
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.ItemPosterBinding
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
 * RECYCLERVIEW ADAPTER'I (Gereksinim 10: RecyclerView)
 *
 * Dikey afiş kartlar: Mekanlar ve Profil > Eklediklerim ızgaralarında, vitrinin yana kayan sıralarında.
 * ListAdapter + DiffUtil: liste değiştiğinde sadece değişen kartları günceller, böylece animasyonlu ve verimli çalışır.
 *
 * @param prefix  Aynı mekan ekranda iki yerde olabilir; fotoğraf geçişinin adları karışmasın
 * @param width   Yana kayan sırada kart genişliği; ızgarada null (sütunu doldurur)
 * @param onClick Karta dokunulunca (detaya git); ikinci değer kartın fotoğrafıdır
 * @param corner  Sağ üst köşedeki buton
 */
class PosterAdapter(
    private val prefix: String = "photo",
    @DimenRes private val width: Int? = null,
    private val corner: Corner? = null,
    private val onClick: (PlaceItem, View) -> Unit
) : ListAdapter<PlaceItem, PosterAdapter.VH>(Diff) {

    sealed interface Corner {
        /** Kalp: doluysa kayıtlı. Dokununca [onToggle] çağrılır. */
        class Favorite(val onToggle: (PlaceItem) -> Unit) : Corner
        /** Menü butonu (Eklediklerim: düzenle / sil). */
        class Menu(val onOpen: (View, PlaceItem) -> Unit) : Corner
    }

    class VH(val b: ItemPosterBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemPosterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        width?.let { b.root.layoutParams.width = parent.resources.getDimensionPixelSize(it) }
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val b = holder.b
        b.bindPoster(item, prefix, onClick)
        b.btnCorner.visibleIf(corner != null)
        when (corner) {
            is Corner.Favorite -> {
                val saved = item.data.isFavorite
                b.btnCorner.setImageResource(if (saved) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
                b.btnCorner.contentDescription =
                    b.root.context.getString(if (saved) R.string.favorite_remove else R.string.favorite_add)
                b.btnCorner.setOnClickListener {
                    it.pop()
                    corner.onToggle(item)
                }
            }
            is Corner.Menu -> {
                b.btnCorner.setImageResource(R.drawable.ic_more_vert)
                b.btnCorner.contentDescription = b.root.context.getString(R.string.more)
                b.btnCorner.setOnClickListener { corner.onOpen(it, item) }
            }
            null -> Unit
        }
    }

    object Diff : DiffUtil.ItemCallback<PlaceItem>() {
        override fun areItemsTheSame(a: PlaceItem, b: PlaceItem) = a.id == b.id
        override fun areContentsTheSame(a: PlaceItem, b: PlaceItem) = a == b
        /** Yalnızca bilgi değiştiyse (kalp, uzaklık) kart yanıp sönmesin. */
        override fun getChangePayload(a: PlaceItem, b: PlaceItem): Any = Unit
    }
}

/** Afişin fotoğrafı, adı ve bilgi satırı. */
fun ItemPosterBinding.bindPoster(item: PlaceItem, prefix: String, onClick: (PlaceItem, View) -> Unit) {
    val place = item.data.place
    ivPhoto.loadPhoto(place.photos.firstOrNull())
    ivPhoto.transitionName = "${prefix}_${item.id}" // Detaya geçişte fotoğraf büyür (bkz. PhotoTransition.kt)
    tvName.text = place.name
    tvMeta.text = item.metaLine(root.context)
    root.setOnClickListener { onClick(item, ivPhoto) }
}

/**
 * Kısa bilgi satırı: "★ 4,8 • 350 m • Açık"; etkinlikte "8 Oca 20:00 • 5,8 km".
 * @param withCategory Vitrindeki uzun hâli: "★ 4,8 • Müze • 350 m • Açık"
 */
fun PlaceItem.metaLine(context: Context, withCategory: Boolean = false): CharSequence {
    val event = data.place.eventTime
    val parts = buildList<CharSequence> {
        if (event != null) {
            add(if (event.isPastEvent()) context.getString(R.string.event_ended_format, event.formatEventShort()) else event.formatEventShort())
        } else if (data.reviewCount > 0) {
            add(buildSpannedString {
                color(ContextCompat.getColor(context, R.color.star)) { append("★ ") }
                append(data.avgRating.formatRating())
            })
        }
        if (withCategory) add(context.getString(data.place.category.labelRes))
        distanceMeters?.let { add(it.formatDistance()) }
        status?.let { s ->
            add(buildSpannedString { color(s.statusColor(context)) { append(s.shortLabel(context)) } })
        }
    }
    return buildSpannedString {
        parts.forEachIndexed { i, part ->
            if (i > 0) append(" • ")
            append(part)
        }
    }
}

/**
 * Izgara: dar ekranda 2, geniş ekranda (yatay mod, tablet) daha çok sütun.
 * @param isFullWidth Verilen sıradaki öğe tüm satırı kaplar mı? (vitrin, başlık)
 */
fun RecyclerView.setupPosterGrid(isFullWidth: (Int) -> Boolean = { false }) {
    val columns = (resources.configuration.screenWidthDp / 180).coerceAtLeast(2)
    layoutManager = GridLayoutManager(context, columns).apply {
        spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (isFullWidth(position)) columns else 1
        }
    }
    val density = resources.displayMetrics.density
    addItemDecoration(PosterSpacing(columns, edge = (20 * density).toInt(), gap = (14 * density).toInt(), bottom = (20 * density).toInt()))
}

/** Sütunlar eşit genişlikte kalacak şekilde kenar ve ara boşlukları paylaştırır. */
private class PosterSpacing(
    private val columns: Int, private val edge: Int, private val gap: Int, private val bottom: Int
) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val lp = view.layoutParams as GridLayoutManager.LayoutParams
        if (lp.spanSize != 1) return // Tüm satırı kaplayan öğenin boşluğu kendi içinde
        val perCell = (2 * edge + (columns - 1) * gap) / columns
        val left = edge + lp.spanIndex * (gap - perCell)
        outRect.set(left, 0, perCell - left, bottom)
    }
}
