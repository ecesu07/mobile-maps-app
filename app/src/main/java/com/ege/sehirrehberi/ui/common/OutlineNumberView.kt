package com.ege.sehirrehberi.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ege.sehirrehberi.R

/** "En beğenilen 10" sırasındaki büyük kontur rakam: yalnızca kenar çizgisi çizilir, içi boştur. */
class OutlineNumberView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeJoin = Paint.Join.ROUND
        color = ContextCompat.getColor(context, R.color.ui_text_faint)
        typeface = ResourcesCompat.getFont(context, R.font.figtree_semibold)
        textSize = 150 * density
        letterSpacing = -0.08f
    }

    var number: Int = 1
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    /** Afiş, rakamın sağ kenarını biraz örtecek kadar içeriden başlar. */
    val posterOffset: Int get() = (paint.measureText(number.toString()) * 0.62f).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = (paint.measureText(number.toString()) + 2 * paint.strokeWidth).toInt()
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), getDefaultSize(suggestedMinimumHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawText(number.toString(), paint.strokeWidth, height - paint.strokeWidth, paint)
    }
}
