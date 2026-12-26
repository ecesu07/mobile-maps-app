package com.ege.sehirrehberi.data.local

import androidx.room.withTransaction
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.Favorite
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.Review
import com.ege.sehirrehberi.data.model.User
import com.ege.sehirrehberi.util.PasswordHasher
import java.util.Calendar

/**
 * HAZIR VERİLER (hocanın "proje kontrolünün hızlı yapılabilmesi için" istediği madde)
 *
 * Uygulama ilk kez açıldığında veritabanı boşsa:
 *   - 3 kullanıcı
 *   - Ege Üniversitesi / Bornova çevresinde ve İzmir merkezde 17 mekan + etkinlik
 *   - Örnek yorumlar ve puanlar
 *   - Demo kullanıcı için birkaç favori
 * eklenir.
 *
 * Tüm metinler İngilizcedir (arayüz dili). Adresler gerçek Türkçe adreslerdir.
 *
 * Giriş bilgileri (hepsinin şifresi 123456):
 *   demo / 123456     ayse / 123456     mehmet / 123456
 */
object SeedData {

    const val DEMO_PASSWORD = "123456"

    /** Ege Üniversitesi kampüsü: konum izni yoksa haritanın açılacağı varsayılan merkez. */
    const val DEFAULT_LAT = 38.4565
    const val DEFAULT_LNG = 27.2265

    suspend fun seedIfEmpty(db: AppDatabase) {
        if (db.userDao().count() > 0) return // Daha önce eklenmiş, tekrar ekleme.

        db.withTransaction {
            // ---------- Kullanıcılar ----------
            val users = listOf(
                "demo" to "Demo User",
                "ayse" to "Ayşe Yılmaz",
                "mehmet" to "Mehmet Kaya"
            ).map { (u, name) ->
                db.userDao().insert(
                    User(username = u, passwordHash = PasswordHasher.hash(u, DEMO_PASSWORD), displayName = name)
                )
            }
            val (demo, ayse, mehmet) = users

            // ---------- Mekanlar ve etkinlikler ----------
            val places = listOf(
                Place(
                    name = "Campus Coffee Stop", category = Category.CAFE,
                    description = "A quick coffee between lectures at student-friendly prices. There is seating in the garden out back.",
                    latitude = 38.4578, longitude = 27.2252,
                    address = "Ege Üniversitesi Kampüsü, Erzene Mah., Bornova / İzmir",
                    openingHours = "Weekdays 8:00 AM – 10:00 PM\nWeekends 10:00 AM – 8:00 PM",
                    phone = "+902325550101", photos = photos("cafe", 1, 2, 3), ownerId = demo
                ),
                Place(
                    name = "Bornova Book Café", category = Category.CAFE,
                    description = "A quiet café where you can read from the shelves for as long as you like. Known for homemade cakes and filter coffee.",
                    latitude = 38.4627, longitude = 27.2172,
                    address = "Kazımdirik Mah., Bornova / İzmir",
                    openingHours = "Daily 9:00 AM – 11:00 PM",
                    phone = "+902325550102", website = "https://www.example.com", photos = photos("cafe", 2, 3), ownerId = ayse
                ),
                Place(
                    name = "Corner Roasters", category = Category.CAFE,
                    description = "Third-wave coffee shop with plenty of sockets and fast Wi-Fi. Good for a study session.",
                    latitude = 38.4535, longitude = 27.2185,
                    address = "Erzene Mah., Bornova / İzmir",
                    openingHours = "Daily 7:30 AM – 9:00 PM",
                    phone = "+902325550103", photos = photos("cafe", 3, 1), ownerId = mehmet
                ),
                Place(
                    name = "Ege University Central Library", category = Category.WORKSPACE,
                    description = "Large reading halls, bookable group study rooms and extended hours during exam weeks.",
                    latitude = 38.4590, longitude = 27.2295,
                    address = "Ege Üniversitesi Kampüsü, Bornova / İzmir",
                    openingHours = "Weekdays 8:00 AM – 11:00 PM\nWeekends 9:00 AM – 9:00 PM",
                    photos = photos("workspace", 1, 2), ownerId = demo
                ),
                Place(
                    name = "Bornova Cowork", category = Category.WORKSPACE,
                    description = "Desks by the day or month, a meeting room and free tea and coffee all day.",
                    latitude = 38.4555, longitude = 27.2120,
                    address = "Kazımdirik Mah., Bornova / İzmir",
                    openingHours = "Weekdays 9:00 AM – 8:00 PM",
                    phone = "+902325550105", photos = photos("workspace", 2, 3), ownerId = ayse
                ),
                Place(
                    name = "Quiet Corner Study Hall", category = Category.WORKSPACE,
                    description = "A silent study hall with individual desks and lockers for your things.",
                    latitude = 38.4610, longitude = 27.2230,
                    address = "Kızılay Mah., Bornova / İzmir",
                    openingHours = "Daily 8:00 AM – midnight",
                    photos = photos("workspace", 3, 1), ownerId = mehmet
                ),
                Place(
                    name = "Bornova Home Kitchen", category = Category.RESTAURANT,
                    description = "Affordable home-style Turkish dishes with a menu that changes daily. Busy around lunchtime.",
                    latitude = 38.4600, longitude = 27.2150,
                    address = "Kemalpaşa Cad., Bornova / İzmir",
                    openingHours = "Daily 11:00 AM – 9:00 PM",
                    phone = "+902325550107", photos = photos("restaurant", 1, 2), ownerId = ayse
                ),
                Place(
                    name = "Campus Pide & Lahmacun", category = Category.RESTAURANT,
                    description = "Pide and lahmacun from a wood-fired oven. 10% off with a student card.",
                    latitude = 38.4545, longitude = 27.2240,
                    address = "Erzene Mah., Bornova / İzmir",
                    openingHours = "Daily 10:00 AM – 11:00 PM",
                    phone = "+902325550108", photos = photos("restaurant", 2, 3), ownerId = mehmet
                ),
                Place(
                    name = "Bornova Grand Park", category = Category.PARK,
                    description = "One of the largest green spaces in Bornova, with walking paths, playgrounds and a pond.",
                    latitude = 38.4660, longitude = 27.2200,
                    address = "Kazımdirik Mah., Bornova / İzmir",
                    openingHours = "Open 24 hours",
                    photos = photos("park", 1, 2), ownerId = demo
                ),
                Place(
                    name = "Ege University Botanical Garden", category = Category.PARK,
                    description = "Home to hundreds of plant species. A calm place for a walk or taking photos.",
                    latitude = 38.4545, longitude = 27.2310,
                    address = "Ege Üniversitesi Kampüsü, Bornova / İzmir",
                    openingHours = "Weekdays 8:30 AM – 5:00 PM",
                    photos = photos("park", 2, 3), ownerId = ayse
                ),
                Place(
                    name = "Kültürpark", category = Category.PARK,
                    description = "A historic park in the heart of İzmir that also holds the fairgrounds. Wide paths for cycling and walking.",
                    latitude = 38.4310, longitude = 27.1445,
                    address = "Mimar Sinan Mah., Konak / İzmir",
                    openingHours = "Daily 6:00 AM – midnight",
                    photos = photos("park", 3, 1), ownerId = mehmet
                ),
                Place(
                    name = "Campus Winter Concert", category = Category.CONCERT,
                    description = "The university student orchestra's New Year concert. Entry is free, so come early for a seat.",
                    latitude = 38.4570, longitude = 27.2275,
                    address = "Ege Üniversitesi Kampüsü, Bornova / İzmir",
                    openingHours = "Doors open at 7:00 PM",
                    photos = photos("concert", 1, 2), eventTime = time(2027, 1, 8, 20, 0), ownerId = demo
                ),
                Place(
                    name = "Jazz Night at Bornova Stage", category = Category.CONCERT,
                    description = "Live music from local jazz bands.",
                    latitude = 38.4620, longitude = 27.2190,
                    address = "Kazımdirik Mah., Bornova / İzmir",
                    openingHours = "9:00 PM – midnight",
                    phone = "+902325550113", photos = photos("concert", 2, 3), eventTime = time(2026, 12, 30, 21, 0), ownerId = ayse
                ),
                Place(
                    name = "Acoustic Evening on Kordon", category = Category.CONCERT,
                    description = "An acoustic set by the sea, timed with the sunset.",
                    latitude = 38.4390, longitude = 27.1425,
                    address = "Kordon, Alsancak, Konak / İzmir",
                    openingHours = "8:30 PM – 10:30 PM",
                    photos = photos("concert", 3, 1), eventTime = time(2027, 1, 15, 20, 30), ownerId = mehmet
                ),
                Place(
                    name = "Young Photographers Show", category = Category.EXHIBITION,
                    description = "A group show of students' photographs of İzmir's streets.",
                    latitude = 38.4585, longitude = 27.2240,
                    address = "Ege Üniversitesi Kampüsü, Bornova / İzmir",
                    openingHours = "10:00 AM – 6:00 PM",
                    photos = photos("exhibition", 1, 2), eventTime = time(2026, 12, 26, 10, 0), ownerId = demo
                ),
                Place(
                    name = "Winter Painting Exhibition", category = Category.EXHIBITION,
                    description = "Work by contemporary painters from İzmir, on show for the winter season.",
                    latitude = 38.4295, longitude = 27.1470,
                    address = "Kültürpark içi, Konak / İzmir",
                    openingHours = "10:00 AM – 7:00 PM",
                    photos = photos("exhibition", 2, 3), eventTime = time(2027, 1, 5, 10, 0), ownerId = ayse
                ),
                Place(
                    name = "Digital Art Exhibition", category = Category.EXHIBITION,
                    description = "Projection pieces and interactive installations you can walk through.",
                    latitude = 38.4500, longitude = 27.2100,
                    address = "Kazımdirik Mah., Bornova / İzmir",
                    openingHours = "11:00 AM – 9:00 PM",
                    photos = photos("exhibition", 3, 1), eventTime = time(2027, 1, 20, 11, 0), ownerId = mehmet
                )
            )
            val placeIds = db.placeDao().insertAll(places)

            // ---------- Yorumlar ----------
            val comments = listOf(
                5 to "Lovely spot. I keep coming back.",
                4 to "Really nice, just a bit crowded when we went.",
                3 to "It was fine. Not quite what I expected.",
                5 to "Friendly staff. Will be back.",
                4 to "Good place to get some studying done.",
                2 to "A bit too pricey for what you get."
            )
            val reviewers = listOf(demo, ayse, mehmet)
            val now = System.currentTimeMillis()
            val reviews = mutableListOf<Review>()
            placeIds.forEachIndexed { i, placeId ->
                // Her mekana 2 farklı kullanıcıdan yorum (deterministik dağılım)
                for (k in 0..1) {
                    val (rating, text) = comments[(i + k * 3) % comments.size]
                    reviews += Review(
                        placeId = placeId,
                        userId = reviewers[(i + k + 1) % reviewers.size],
                        rating = rating,
                        comment = text,
                        createdAt = now - (i * 7 + k) * 3_600_000L
                    )
                }
            }
            db.reviewDao().insertAll(reviews)

            // ---------- Demo kullanıcının favorileri ----------
            db.favoriteDao().insertAll(
                listOf(0, 3, 8, 12).map { Favorite(userId = demo, placeId = placeIds[it]) }
            )
        }
    }

    /** assets/seed klasöründeki hazır görsellerin adreslerini üretir. */
    private fun photos(prefix: String, vararg n: Int) =
        n.map { "file:///android_asset/seed/${prefix}_$it.jpg" }

    /** Etkinlik tarihi üretir (ay 1-12). */
    private fun time(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        Calendar.getInstance().apply {
            set(y, m - 1, d, h, min, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
