package com.ege.sehirrehberi.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.ege.sehirrehberi.R

/**
 * Mekan / etkinlik kategorileri.
 *
 * Her kategorinin:
 *  - labelRes : Ekranda görünen adı (strings.xml; cihaz diline göre Türkçe veya İngilizce)
 *  - iconRes  : Yol tabelası piktogramı gibi kullanılan vektör simge (pinlerde ve çiplerde)
 *  - color    : Pin ve etiket rengi (ARGB) — res/values/colors.xml'deki cat_* renkleriyle aynı
 *  - isEvent  : true ise bu kategori bir "etkinlik"tir (tarih/saat bilgisi olur, takvime eklenebilir)
 *
 * Veritabanında enum'un adı (name) String olarak saklanır (bkz. Converters).
 */
enum class Category(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val color: Int,
    val isEvent: Boolean
) {
    HISTORIC(R.string.cat_historic, R.drawable.ic_cat_historic, 0xFFA0673C.toInt(), false),
    MUSEUM(R.string.cat_museum, R.drawable.ic_cat_museum, 0xFFB4487F.toInt(), false),
    CAFE(R.string.cat_cafe, R.drawable.ic_cat_cafe, 0xFFE9803A.toInt(), false),
    WORKSPACE(R.string.cat_workspace, R.drawable.ic_cat_workspace, 0xFF3B7BFF.toInt(), false),
    RESTAURANT(R.string.cat_restaurant, R.drawable.ic_cat_restaurant, 0xFFF4515B.toInt(), false),
    PARK(R.string.cat_park, R.drawable.ic_cat_park, 0xFF27A777.toInt(), false),
    CONCERT(R.string.cat_concert, R.drawable.ic_cat_concert, 0xFF7A5CE0.toInt(), true),
    EXHIBITION(R.string.cat_exhibition, R.drawable.ic_cat_exhibition, 0xFFC98A00.toInt(), true);

    /** Çalışma saati olur mu? (Konserin yalnızca başlangıç saati vardır.) */
    val hasHours: Boolean get() = this != CONCERT
}
