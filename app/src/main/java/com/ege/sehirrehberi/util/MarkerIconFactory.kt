package com.ege.sehirrehberi.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory

/**
 * YUVARLAK HARİTA PİNLERİ
 *
 * Gereksinim: Mekanlar "kategorilerine göre farklı pin ikonlarıyla" gösterilmeli.
 * Her pin, kategori renginde bir daire (çevresinde beyaz halka) + içinde beyaz piktogram
 * + altında küçük bir sivri uçtan oluşur.
 *
 * SEÇİLİ pin ise genişleyip mekanın adını yazan bir hapa dönüşür:
 *   [ ikon | Kampüs Kahve Durağı ]
 *        ▼
 *
 * Canvas ile Bitmap'e çizilir. Çizilen pinler önbellekte tutulur ve sekme değiştirince yeniden çizilmez.
 */
class MarkerIconFactory(private val context: Context) {

    private val d = context.resources.displayMetrics.density
    /** Pinler temaya ve ekran yoğunluğuna göre çizilir; önbellek anahtarı ikisini de içerir. */
    private val look = "${context.isNightMode()}|${context.resources.displayMetrics.densityDpi}|"

    private fun cached(key: String, draw: () -> Bitmap): BitmapDescriptor =
        icons.get(look + key) ?: BitmapDescriptorFactory.fromBitmap(draw()).also { icons.put(look + key, it) }

    private val labelFont = ResourcesCompat.getFont(context, R.font.figtree_medium)

    /** Normal pin (önbellekli). */
    fun get(category: Category): BitmapDescriptor =
        cached("plain|$category") { drawSign(category, null) }

    /** Seçili pin: yanında mekan adı yazan geniş tabela. */
    fun getSelected(category: Category, name: String): BitmapDescriptor =
        BitmapDescriptorFactory.fromBitmap(drawSign(category, name))

    /** Küme: beyaz halkalı turkuaz daire, ortasında mekan sayısı (önbellekli). */
    fun getCluster(count: Int): BitmapDescriptor =
        cached("cluster|$count") { drawCluster(count) }

    private fun drawCluster(count: Int): Bitmap {
        val halo = 5 * d
        val r = 21 * d
        val size = ((r + halo) * 2).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val mid = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val fill = ContextCompat.getColor(context, R.color.action)

        paint.color = ColorUtils.setAlphaComponent(fill, 0x40)
        c.drawCircle(mid, mid, r + halo, paint)
        paint.color = ContextCompat.getColor(context, R.color.ui_card)
        c.drawCircle(mid, mid, r, paint)
        paint.color = fill
        c.drawCircle(mid, mid, r - 2.5f * d, paint)

        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.on_action)
            textSize = 16 * d
            typeface = labelFont
            textAlign = Paint.Align.CENTER
        }
        c.drawText(count.toString(), mid, mid - (text.descent() + text.ascent()) / 2, text)
        return bmp
    }

    private fun drawSign(category: Category, label: String?): Bitmap {
        val square = 36 * d            // kategori dairesinin çapı
        val radius = square / 2
        val border = 2.5f * d
        val tail = 8 * d               // alttaki sivri uç
        val shadow = 3 * d

        // Etiket metni ölçümü (seçili pin için)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            // Etiket zemini kart rengindedir (koyu temada koyu, açık temada beyaz): yazı da temaya göre
            color = ContextCompat.getColor(context, R.color.ui_text)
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

        // 2) Kart renginde çerçeve + sivri uç (ucun konumu kategori dairesinin ortası)
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.ui_card) }
        c.drawRoundRect(RectF(signRect).apply { inset(-border, -border) }, radius + border, radius + border, frame)
        val cx = left + square / 2
        val tailPath = Path().apply {
            moveTo(cx - 7 * d, top + square)
            lineTo(cx, top + square + tail)
            lineTo(cx + 7 * d, top + square)
            close()
        }
        c.drawPath(tailPath, frame)

        // 3) Kategori dairesi (renkli)
        val colorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = category.color }
        c.drawRoundRect(RectF(left, top, left + square, top + square), radius, radius, colorPaint)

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

    // ------------------------------------------------------------------ Altında ad yazan pin

    private val captionFont = ResourcesCompat.getFont(context, R.font.figtree_medium)

    private fun captionPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * d
        typeface = captionFont
        textAlign = Paint.Align.CENTER
    }

    /** Ad metni (en fazla ~120dp, sığmazsa "…" ile kısaltılır). */
    private fun captionText(name: String): String =
        TextUtils.ellipsize(name, captionPaint(), 120 * d, TextUtils.TruncateAt.END).toString()

    /**
     * Yakınlaşınca kullanılan pin: normal kare tabela + altında mekanın adı.
     * Ad, haritanın üstünde okunabilsin diye zemin renginde bir "hale" (kenar çizgisi) ile yazılır;
     * renkler temaya (açık/koyu) göre seçilir.
     */
    fun getCaptioned(category: Category, name: String): BitmapDescriptor =
        cached("named|$category|$name") { drawCaptioned(category, name) }

    private fun drawCaptioned(category: Category, name: String): Bitmap {
        val sign = drawSign(category, null)
        val text = captionText(name)
        val paint = captionPaint()
        val textWidth = paint.measureText(text)
        val halo = 3 * d
        val gap = 2 * d

        val w = maxOf(sign.width.toFloat(), textWidth + halo * 2 + 4 * d).toInt()
        val textHeight = paint.descent() - paint.ascent()
        val h = (sign.height + gap + textHeight + halo).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Tabela ortada üstte
        val signLeft = (w - sign.width) / 2f
        c.drawBitmap(sign, signLeft, 0f, null)

        // Ad: önce hale (zemin renginde kalın kenar), sonra yazı
        val baseline = sign.height + gap - paint.ascent()
        val haloPaint = TextPaint(paint).apply {
            style = Paint.Style.STROKE
            strokeWidth = halo * 2
            strokeJoin = Paint.Join.ROUND
            color = ContextCompat.getColor(context, R.color.ui_bg)
        }
        c.drawText(text, w / 2f, baseline, haloPaint)
        paint.color = ContextCompat.getColor(context, R.color.ui_text)
        c.drawText(text, w / 2f, baseline, paint)
        return bmp
    }

    /** Altında ad yazan pinin ucunun yatay konumu (oran): tabela bitmap'in ortasına yerleştirildiği için hesaplanır. */
    fun captionedAnchorX(name: String): Float {
        val square = 36 * d; val border = 2.5f * d; val shadow = 3 * d
        val signWidth = (square + border * 2 + shadow).toInt()
        val textWidth = captionPaint().measureText(captionText(name))
        val w = maxOf(signWidth.toFloat(), textWidth + 3 * d * 2 + 4 * d).toInt()
        val tipX = (w - signWidth) / 2f + border + square / 2
        return tipX / w
    }

    /** Altında ad yazan pinin ucunun dikey konumu (oran): ad metni pinin ALTINDA kalır. */
    fun captionedAnchorY(name: String): Float {
        val square = 36 * d; val border = 2.5f * d; val tail = 8 * d; val shadow = 3 * d
        val signHeight = (square + tail + border * 2 + shadow).toInt()
        val paint = captionPaint()
        val textHeight = paint.descent() - paint.ascent()
        val total = (signHeight + 2 * d + textHeight + 3 * d).toInt()
        return (border + square + tail) / total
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

    private companion object {
        /** Son kullanılan 150 pin görseli; tüm harita ekranları paylaşır. */
        val icons = LruCache<String, BitmapDescriptor>(150)
    }
}
