package com.ege.sehirrehberi.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextUtils
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory

/**
 * YOL TABELASI TARZI HARİTA PİNLERİ
 *
 * Hoca "kategorilerine göre farklı pin ikonlarıyla" göstermemizi istedi.
 * Her pin, kategori renginde köşeleri yuvarlatılmış kare bir tabela + içinde beyaz piktogram
 * + altında küçük bir sivri uçtan oluşur.
 *
 * SEÇİLİ pin ise genişleyip mekanın adını yazan bir tabelaya dönüşür:
 *   [ ikon | Kampüs Kahve Durağı ]
 *        ▼
 *
 * Canvas ile Bitmap'e çizilir; normal pinler önbellekte (cache) tutulur.
 */
class MarkerIconFactory(private val context: Context) {

    private val d = context.resources.displayMetrics.density
    private val cache = mutableMapOf<Category, BitmapDescriptor>()
    private val labelFont = ResourcesCompat.getFont(context, R.font.inter_semibold)

    /** Normal pin (önbellekli). */
    fun get(category: Category): BitmapDescriptor =
        cache.getOrPut(category) { BitmapDescriptorFactory.fromBitmap(drawSign(category, null)) }

    /** Seçili pin: yanında mekan adı yazan geniş tabela. */
    fun getSelected(category: Category, name: String): BitmapDescriptor =
        BitmapDescriptorFactory.fromBitmap(drawSign(category, name))

    private fun drawSign(category: Category, label: String?): Bitmap {
        val square = 36 * d            // kategori karesi
        val radius = 12 * d
        val border = 2.5f * d
        val tail = 8 * d               // alttaki sivri uç
        val shadow = 3 * d

        // Etiket metni ölçümü (seçili pin için)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f * d
            typeface = labelFont
        }
        val maxLabel = 170 * d
        val text = label?.let { TextUtils.ellipsize(it, textPaint, maxLabel, TextUtils.TruncateAt.END).toString() }
        val labelWidth = text?.let { textPaint.measureText(it) + 22 * d } ?: 0f

        val w = (square + labelWidth + border * 2 + shadow).toInt()
        val h = (square + tail + border * 2 + shadow).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val left = border
        val top = border
        val signRect = RectF(left, top, left + square + labelWidth, top + square)

        // 1) Gölge
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40061521 }
        c.drawRoundRect(RectF(signRect).apply { offset(0f, shadow) }, radius, radius, shadowPaint)

        // 2) Marvie kart renginde çerçeve + sivri uç (ucun konumu kategori karesinin ortası)
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.marvie_card) }
        c.drawRoundRect(RectF(signRect).apply { inset(-border, -border) }, radius + border, radius + border, frame)
        val cx = left + square / 2
        val tailPath = Path().apply {
            moveTo(cx - 7 * d, top + square)
            lineTo(cx, top + square + tail)
            lineTo(cx + 7 * d, top + square)
            close()
        }
        c.drawPath(tailPath, frame)

        // 3) Etiket alanı (koyu kart) ve kategori karesi (renkli)
        val colorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = category.color }
        c.drawRoundRect(RectF(left, top, left + square, top + square), radius, radius, colorPaint)
        if (labelWidth > 0) {
            // Kare ile metin arasını düz kenar yapmak için karenin sağ yarısını tekrar boya
            c.drawRect(left + square - radius, top, left + square, top + square, colorPaint)
        }

        // 4) Beyaz piktogram
        ContextCompat.getDrawable(context, category.iconRes)?.mutate()?.let { icon ->
            val pad = (8 * d).toInt()
            icon.setTint(Color.WHITE)
            icon.setBounds((left + pad).toInt(), (top + pad).toInt(), (left + square - pad).toInt(), (top + square - pad).toInt())
            icon.draw(c)
        }

        // 5) Mekan adı
        if (text != null) {
            val baseline = top + square / 2 - (textPaint.descent() + textPaint.ascent()) / 2
            c.drawText(text, left + square + 11 * d, baseline, textPaint)
        }
        return bmp
    }

    /**
     * Pinin "ucu" bitmap içinde nerede? Marker'ın anchor değeri bu oranla verilir,
     * böylece pinin sivri ucu tam konumu gösterir (etiketli pinde uç sol tarafta kalır).
     */
    fun anchorX(name: String?): Float {
        val square = 36 * d
        val border = 2.5f * d
        if (name == null) return (border + square / 2) / (square + border * 2 + 3 * d)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13.5f * d; typeface = labelFont }
        val text = TextUtils.ellipsize(name, textPaint, 170 * d, TextUtils.TruncateAt.END).toString()
        val total = square + textPaint.measureText(text) + 22 * d + border * 2 + 3 * d
        return (border + square / 2) / total
    }

    /** Pinin ucunun dikey konumu (alttaki gölge payı hariç). */
    fun anchorY(): Float {
        val square = 36 * d; val border = 2.5f * d; val tail = 8 * d; val shadow = 3 * d
        return (border + square + tail) / (square + tail + border * 2 + shadow)
    }
}
