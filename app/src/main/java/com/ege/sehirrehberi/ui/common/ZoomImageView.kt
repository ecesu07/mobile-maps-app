package com.ege.sehirrehberi.ui.common

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView

/**
 * Yakınlaştırılabilen fotoğraf: iki parmakla büyütme, çift dokunuşla büyüt / küçült, büyükken kaydırma.
 * Fotoğraf normal boydayken yatay kaydırma ViewPager2'ye bırakılır (sonraki fotoğrafa geçiş).
 */
class ZoomImageView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatImageView(context, attrs) {

    private val current = Matrix()
    private val values = FloatArray(9)
    private var fitScale = 1f
    private var zoom = 1f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoomBy(detector.scaleFactor, detector.focusX, detector.focusY)
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (zoom > 1.01f) fit() else zoomBy(DOUBLE_TAP_ZOOM, e.x, e.y)
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (zoom <= 1.01f) return false
            current.postTranslate(-distanceX, -distanceY)
            keepInside()
            return true
        }
    })

    init { scaleType = ScaleType.MATRIX }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        if (width > 0) fit()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fit()
    }

    /** Fotoğrafın tamamı ekrana sığar ve ortalanır. */
    private fun fit() {
        val d = drawable ?: return
        if (d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0 || width == 0 || height == 0) return
        fitScale = minOf(width / d.intrinsicWidth.toFloat(), height / d.intrinsicHeight.toFloat())
        zoom = 1f
        current.setScale(fitScale, fitScale)
        keepInside()
    }

    private fun zoomBy(factor: Float, x: Float, y: Float) {
        val target = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val f = target / zoom
        zoom = target
        current.postScale(f, f, x, y)
        keepInside()
    }

    /** Fotoğraf ekrandan küçükse ortalar, büyükse kenarlarında boşluk bırakmaz. */
    private fun keepInside() {
        val d = drawable ?: return
        current.getValues(values)
        val scale = values[Matrix.MSCALE_X]
        fun fix(size: Float, view: Float, pos: Float) =
            if (size <= view) (view - size) / 2 else pos.coerceIn(view - size, 0f)
        val x = fix(d.intrinsicWidth * scale, width.toFloat(), values[Matrix.MTRANS_X])
        val y = fix(d.intrinsicHeight * scale, height.toFloat(), values[Matrix.MTRANS_Y])
        current.postTranslate(x - values[Matrix.MTRANS_X], y - values[Matrix.MTRANS_Y])
        imageMatrix = current
    }

    @SuppressLint("ClickableViewAccessibility") // Dokunma yalnızca yakınlaştırma içindir, tıklama işlevi yok
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Büyükken veya iki parmakla dokununca ViewPager2 sayfa değiştirmesin
        parent?.requestDisallowInterceptTouchEvent(zoom > 1.01f || event.pointerCount > 1)
        scaleDetector.onTouchEvent(event)
        if (!scaleDetector.isInProgress) gestureDetector.onTouchEvent(event)
        return true
    }

    private companion object {
        const val MAX_ZOOM = 5f
        const val DOUBLE_TAP_ZOOM = 2.5f
    }
}
