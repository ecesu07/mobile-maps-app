package com.ege.sehirrehberi.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ege.sehirrehberi.R

/**
 * Alt menüdeki profil simgesi: içinde kullanıcının baş harfi olan daire.
 * Profil sekmesi seçiliyken çevresinde pembe–turkuaz halka belirir.
 * (Menü tüm simgeleri tek renge boyar; setTintList burada bilerek uygulanmadığı için renkler korunur.)
 */
class AvatarDrawable(context: Context, private val letter: String) : Drawable() {

    private val density = context.resources.displayMetrics.density
    private val startColor = ContextCompat.getColor(context, R.color.grad_start)
    private val endColor = ContextCompat.getColor(context, R.color.grad_end)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.brand) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.figtree_medium)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val outer = minOf(b.width(), b.height()) / 2f
        val selected = android.R.attr.state_checked in state
        val inner = if (selected) outer - 3.5f * density else outer - density
        canvas.drawCircle(cx, cy, inner, fill)
        if (selected) {
            ring.shader = LinearGradient(
                b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), startColor, endColor, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, outer - density, ring)
        }
        text.textSize = inner * 1.15f
        canvas.drawText(letter, cx, cy - (text.ascent() + text.descent()) / 2, text)
    }

    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        ring.alpha = alpha
        text.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
