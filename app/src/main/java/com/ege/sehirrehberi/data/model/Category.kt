package com.ege.sehirrehberi.data.model

import androidx.annotation.DrawableRes
import com.ege.sehirrehberi.R

/**
 * Mekan / etkinlik kategorileri.
 *
 * Her kategorinin:
 *  - label   : Ekranda görünen (İngilizce) adı
 *  - iconRes : Yol tabelası piktogramı gibi kullanılan vektör simge (pinlerde ve çiplerde)
 *  - color   : Pin ve etiket rengi (ARGB) — res/values/colors.xml'deki cat_* renkleriyle aynı
 *  - isEvent : true ise bu kategori bir "etkinlik"tir (tarih/saat bilgisi olur, takvime eklenebilir)
 *
 * Veritabanında enum'un adı (name) String olarak saklanır (bkz. Converters).
 */
enum class Category(
    val label: String,
    @DrawableRes val iconRes: Int,
    val color: Int,
    val isEvent: Boolean
) {
    CAFE("Café", R.drawable.ic_cat_cafe, 0xFFFF974A.toInt(), false),
    WORKSPACE("Study space", R.drawable.ic_cat_workspace, 0xFF3B7BFF.toInt(), false),
    RESTAURANT("Restaurant", R.drawable.ic_cat_restaurant, 0xFFFF565E.toInt(), false),
    PARK("Park", R.drawable.ic_cat_park, 0xFF3ED598.toInt(), false),
    CONCERT("Concert", R.drawable.ic_cat_concert, 0xFF755FE2.toInt(), true),
    EXHIBITION("Exhibition", R.drawable.ic_cat_exhibition, 0xFFFFC542.toInt(), true)
}
