package com.ege.sehirrehberi.ui.detail

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.ReviewWithUser
import com.ege.sehirrehberi.databinding.ItemPhotoBinding
import com.ege.sehirrehberi.databinding.ItemReviewBinding
import com.ege.sehirrehberi.util.formatShortDate
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.visibleIf

/**
 * Detay ekranındaki fotoğraf galerisi (ViewPager2) için adapter.
 * ViewPager2 de içeride RecyclerView kullanır; bu yüzden RecyclerView.Adapter'dan türetilir.
 */
class PhotoPagerAdapter : RecyclerView.Adapter<PhotoPagerAdapter.VH>() {

    private var photos: List<String> = emptyList()

    fun submit(list: List<String>) {
        // Fotoğraf yoksa yer tutucu (placeholder) gösterilsin diye tek boş öğe
        val newList = list.ifEmpty { listOf("") }
        if (newList == photos) return
        photos = newList
        notifyDataSetChanged()
    }

    class VH(val b: ItemPhotoBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemPhotoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = photos.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.b.ivPhoto.loadPhoto(photos[position].ifEmpty { null })
    }
}

/**
 * Kullanıcı yorumları listesi (RecyclerView).
 * Giriş yapan kullanıcının kendi yorumu "Siz" etiketiyle vurgulanır.
 */
class ReviewAdapter(private val currentUserId: Long) :
    ListAdapter<ReviewWithUser, ReviewAdapter.VH>(Diff) {

    class VH(val b: ItemReviewBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val b = holder.b
        val ctx = b.root.context
        b.tvAvatar.text = item.userName.firstOrNull()?.uppercase() ?: "?"
        // Her kullanıcıya adına göre sabit bir avatar rengi
        val colors = ctx.resources.getIntArray(R.array.avatar_colors)
        b.tvAvatar.backgroundTintList = ColorStateList.valueOf(colors[Math.floorMod(item.userName.hashCode(), colors.size)])
        b.tvUser.text = item.userName
        b.tvMe.visibleIf(item.review.userId == currentUserId)
        b.rating.rating = item.review.rating.toFloat()
        b.tvDate.text = item.review.createdAt.formatShortDate()
        b.tvComment.text = item.review.comment
        b.tvComment.visibleIf(item.review.comment.isNotBlank())
    }

    private object Diff : DiffUtil.ItemCallback<ReviewWithUser>() {
        override fun areItemsTheSame(a: ReviewWithUser, b: ReviewWithUser) = a.review.id == b.review.id
        override fun areContentsTheSame(a: ReviewWithUser, b: ReviewWithUser) = a == b
    }
}
