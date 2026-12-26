package com.ege.sehirrehberi.util

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.ege.sehirrehberi.R

/**
 * Fotoğraf yüklenirken görünen, üzerinden ışık geçen zemin.
 *
 * Ayrı bir animasyon nesnesi yoktur: her çizimde bir sonraki kare istenir. Fotoğraf gelip bu zemin
 * ekrandan kalkınca çizilmez, animasyon da kendiliğinden durur. Zayıf telefonları yormamak için
 * saniyede ~30 kare çizilir; telefonda animasyonlar kapalıysa sabit durur.
 */
class ShimmerDrawable(context: Context) : Drawable() {

    private val base = ContextCompat.getColor(context, R.color.ui_card_highest)
    private val light = ContextCompat.getColor(context, R.color.ui_card_high)
    private val paint = Paint()
    private val shift = Matrix()
    private var shader: LinearGradient? = null
    private val animated = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()
    private val nextFrame = Runnable { invalidateSelf() }

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        val w = bounds.width().toFloat()
        shader = if (w <= 0f) null
        else LinearGradient(0f, 0f, w, w * 0.25f, intArrayOf(base, light, base), floatArrayOf(0.2f, 0.5f, 0.8f), Shader.TileMode.CLAMP)
        paint.shader = shader
    }

    override fun draw(canvas: Canvas) {
        val s = shader ?: return
        val progress = if (animated) (SystemClock.uptimeMillis() % PERIOD_MS) / PERIOD_MS.toFloat() else 0.5f
        shift.setTranslate(bounds.left + bounds.width() * (progress * 2f - 1f), bounds.top.toFloat())
        s.setLocalMatrix(shift)
        canvas.drawRect(bounds, paint)
        unscheduleSelf(nextFrame)
        if (animated) scheduleSelf(nextFrame, SystemClock.uptimeMillis() + FRAME_MS)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }

    @Deprecated("Android bu bilgiyi artık kullanmıyor")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    // Glide aynı fotoğrafı yeniden istediğimizde istekleri karşılaştırır: bu zeminler eş sayılmazsa
    // zaten görünen fotoğraf boşuna tekrar yüklenir.
    override fun equals(other: Any?) = other is ShimmerDrawable && other.base == base && other.light == light
    override fun hashCode() = 31 * base + light

    private companion object {
        const val PERIOD_MS = 1400L
        const val FRAME_MS = 33L
    }
}
