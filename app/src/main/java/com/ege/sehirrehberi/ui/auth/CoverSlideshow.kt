package com.ege.sehirrehberi.ui.auth

import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.local.SeedPhotos
import com.ege.sehirrehberi.util.IntentUtils
import com.ege.sehirrehberi.util.PHOTO_TIMEOUT_MS
import com.ege.sehirrehberi.util.photoSource
import com.ege.sehirrehberi.util.visibleIf
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Giriş kapağındaki İzmir fotoğrafları: üst üste iki görsel sırayla kullanılır; yeni fotoğraf
 * arkadayken yüklenir, hazır olunca yumuşakça belirir. Yüklenemeyen fotoğraf atlanır (alttaki illüstrasyon kalır).
 */
class CoverSlideshow(root: View) {

    private val back: ImageView = root.findViewById(R.id.iv_cover_back)
    private val front: ImageView = root.findViewById(R.id.iv_cover_front)
    private val credit: TextView = root.findViewById(R.id.tv_cover_credit)
    private val photos = listOf(SeedPhotos.SAAT_1, SeedPhotos.ASANSOR_2, SeedPhotos.KORDON_2, SeedPhotos.AGORA_3)

    /** Çağıran coroutine iptal edilene kadar döner (ekran görünmezken durur). */
    suspend fun run() {
        var frontVisible = false
        front.alpha = 0f
        var i = 0
        while (true) {
            val photo = photos[i++ % photos.size]
            val target = if (frontVisible) back else front
            if (load(target, photo)) {
                front.animate().alpha(if (target === front) 1f else 0f).setDuration(FADE_MS).start()
                frontVisible = target === front
                showCredit(photo)
                delay(SHOW_MS)
            } else {
                delay(RETRY_MS)
            }
        }
    }

    private fun showCredit(photo: String) {
        val c = SeedPhotos.creditFor(photo)
        credit.visibleIf(c != null)
        credit.text = c?.let { credit.context.getString(R.string.photo_credit, it.author, it.license) }
        credit.setOnClickListener { v -> c?.let { IntentUtils.openWebsite(v.context, it.pageUrl) } }
    }

    private suspend fun load(target: ImageView, photo: String): Boolean = suspendCancellableCoroutine { done ->
        Glide.with(target).load(photoSource(photo)).centerCrop().timeout(PHOTO_TIMEOUT_MS)
            .listener(object : RequestListener<Drawable> {
                override fun onLoadFailed(e: GlideException?, model: Any?, t: Target<Drawable>, isFirstResource: Boolean): Boolean {
                    if (done.isActive) done.resume(false)
                    return true // Görsel olduğu gibi kalsın
                }

                override fun onResourceReady(
                    resource: Drawable, model: Any, t: Target<Drawable>, dataSource: DataSource, isFirstResource: Boolean
                ): Boolean {
                    if (done.isActive) done.resume(true)
                    return false
                }
            })
            .into(target)
    }

    private companion object {
        const val SHOW_MS = 6_000L
        const val RETRY_MS = 3_000L
        const val FADE_MS = 1_200L
    }
}
