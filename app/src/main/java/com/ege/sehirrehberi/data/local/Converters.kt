package com.ege.sehirrehberi.data.local

import androidx.room.TypeConverter
import com.ege.sehirrehberi.data.model.Category
import org.json.JSONArray

/**
 * Room yalnızca temel tipleri (Int, String, Long...) saklayabilir.
 * TypeConverter'lar enum ve liste gibi tipleri String'e çevirip geri dönüştürür.
 */
class Converters {

    // Category enum <-> String ("CAFE")
    @TypeConverter
    fun fromCategory(c: Category): String = c.name

    @TypeConverter
    fun toCategory(s: String): Category = Category.valueOf(s)

    // List<String> <-> JSON metni (["a","b"])
    @TypeConverter
    fun fromList(list: List<String>): String = JSONArray(list).toString()

    @TypeConverter
    fun toList(json: String): List<String> {
        val arr = JSONArray(json)
        return List(arr.length()) { arr.getString(it) }
    }
}
