package com.ege.sehirrehberi.data.local

import androidx.room.withTransaction
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.Favorite
import com.ege.sehirrehberi.data.model.Place
import com.ege.sehirrehberi.data.model.Review
import com.ege.sehirrehberi.data.model.User
import com.ege.sehirrehberi.util.OpeningHours
import com.ege.sehirrehberi.util.PasswordHasher
import java.util.Calendar
import java.util.TimeZone

/**
 * HAZIR VERİLER (Gereksinim 5: proje kontrolünün hızlı yapılabilmesi için)
 *
 * Uygulama ilk kez açıldığında veritabanı boşsa:
 *   - 3 kullanıcı
 *   - Konak, Alsancak, Bornova, Buca ve Balçova'dan 23 GERÇEK mekan ile 4 GERÇEK etkinlik
 *   - Örnek yorumlar ve puanlar (ayse ve mehmet'ten; elif'in yorumu yoktur,
 *     böylece bu hesapla giren her mekanda "Yorum yaz" ile başlayabilir)
 *   - elif için birkaç favori
 * eklenir.
 *
 * GERÇEK / ÖRNEK: Kişiler örnektir, gerçek birine ait değildir. Mekan bilgileri, konumlar ve fotoğraflar gerçektir (kaynaklar: KAYNAKLAR.md).
 * YORUMLAR VE PUANLAR ÖRNEKTİR. Bu yüzden özel işletmelere
 * (ör. fırın, alışveriş merkezi) hazır yorum eklenmez.
 *
 * İKİ DİL: Her metin Türkçe ve İngilizce olarak tanımlıdır (Txt). Veriler uygulamanın o anki
 * diliyle eklenir; kullanıcı Ayarlar'dan dili değiştirince [localize] hazır metinleri yeni dile çevirir.
 * TARİHLER: Etkinlikler gerçek olduğundan tarihleri sabittir. Günü geçince "Sona erdi" görünür;
 * listeyi güncel tutmak için PLACES'in sonundaki etkinlikleri yenileriyle değiştirin.
 *
 * Giriş bilgileri (hepsinin şifresi 123456):
 *   elif / 123456     ayse / 123456     mehmet / 123456
 */
object SeedData {

    /** Hazır hesapların ortak şifresi. */
    private const val PASSWORD = "123456"

    /** Demo hesabının yerini alan kişi (bkz. AppDatabase.MIGRATION_5_6). */
    const val ELIF_USERNAME = "elif"
    const val ELIF_NAME = "Elif Demir"
    fun elifPasswordHash() = PasswordHasher.hash(ELIF_USERNAME, PASSWORD)

    /** Ege Üniversitesi kampüsü: konum izni yoksa haritanın açılacağı varsayılan merkez. */
    const val DEFAULT_LAT = 38.4565
    const val DEFAULT_LNG = 27.2265

    /** Bir metnin İngilizce ve Türkçe hâli. */
    private class Txt(val en: String, val tr: String) {
        constructor(same: String) : this(same, same)
        fun get(turkish: Boolean) = if (turkish) tr else en
    }

    /** Etkinliğin Türkiye saatiyle başlangıcı ([month]: 1 = Ocak). */
    private class EventDate(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int) {
        fun toMillis(): Long =
            Calendar.getInstance(TimeZone.getTimeZone("Europe/Istanbul")).apply {
                clear()
                set(year, month - 1, day, hour, minute)
            }.timeInMillis
    }

    /** Hazır mekan tanımı (dile bağlı alanlar Txt). */
    private class SeedPlace(
        val name: Txt,
        val category: Category,
        val description: Txt,
        val lat: Double,
        val lng: Double,
        val address: String,
        val hours: Txt,
        val photos: List<String>,
        val owner: Int,                 // 0 = elif, 1 = ayse, 2 = mehmet
        val schedule: String? = null,   // Şu an açık mı? Bilinmiyorsa null (bkz. OpeningHours)
        val phone: String? = null,
        val website: String? = null,
        val event: EventDate? = null,   // Sadece etkinliklerde
        val favorite: Boolean = false,  // elif'in favorisi mi?
        val reviews: List<Pair<Int, Txt>> = emptyList() // Örnek yorumlar: ilki ayse, ikincisi mehmet
    )

    // Birden çok kayıtta geçen metinler
    private val OPEN_AIR = Txt("Open air, free to visit", "Açık alan, ücretsiz gezilir")
    private val CONCERT_HOURS = Txt("Starts at 8:00 PM", "Başlangıç 20:00")
    private const val AASSM_ADDRESS =
        "Ahmed Adnan Saygun Sanat Merkezi, Mithatpaşa Cad. No:1087, Konak / İzmir"
    private const val AASSM_PHONE = "+902324630685"

    private val PLACES = listOf(
        // ==================== KONAK ====================
        SeedPlace(
            Txt("İzmir Clock Tower", "İzmir Saat Kulesi"), Category.HISTORIC,
            Txt(
                "The symbol of the city, in the middle of Konak Square. It was built in 1901 to mark the 25th anniversary of Sultan Abdülhamid II's reign.",
                "Konak Meydanı'nın ortasındaki kule, şehrin simgesi. 1901'de II. Abdülhamid'in tahta çıkışının 25. yılı için yapıldı."
            ),
            38.41889, 27.12867, "Konak Meydanı, Konak / İzmir", OPEN_AIR,
            listOf(SeedPhotos.SAAT_1, SeedPhotos.SAAT_2), schedule = OpeningHours.OPEN_AIR, owner = 1, favorite = true,
            reviews = listOf(
                5 to Txt("Best around sunset, when the square fills with pigeons and people.", "En güzeli gün batımı; meydan güvercin ve insanla doluyor."),
                4 to Txt("Beautiful detail up close. Hard to get a photo without a crowd.", "Yakından işçiliği çok güzel. Kalabalıksız fotoğraf çekmek zor.")
            )
        ),
        SeedPlace(
            Txt("Kemeraltı Bazaar", "Kemeraltı Çarşısı"), Category.HISTORIC,
            Txt(
                "The historic market district between Mezarlıkbaşı and Konak Square. Inns, covered bazaars, mosques, synagogues and shops line the streets around Anafartalar Avenue.",
                "Mezarlıkbaşı ile Konak Meydanı arasındaki tarihî çarşı. Anafartalar Caddesi çevresindeki sokaklarda hanlar, bedestenler, camiler, sinagoglar ve dükkânlar sıralanır."
            ),
            38.41833, 27.13222, "Anafartalar Cad., Kemeraltı, Konak / İzmir",
            Txt("Shops set their own hours\nMany are closed on Sundays", "Saatler dükkâna göre değişir\nPazar günleri çoğu kapalıdır"),
            listOf(SeedPhotos.KEMERALTI_1, SeedPhotos.KEMERALTI_2, SeedPhotos.KEMERALTI_3), owner = 2,
            reviews = listOf(
                5 to Txt("Get lost in the side streets, that's the whole point.", "Ara sokaklarda kaybolun, işin güzelliği orada."),
                4 to Txt("Go on a weekday morning if you don't like crowds.", "Kalabalık sevmiyorsanız hafta içi sabah gidin.")
            )
        ),
        SeedPlace(
            Txt("Kızlarağası Inn", "Kızlarağası Hanı"), Category.HISTORIC,
            Txt(
                "An Ottoman inn built in 1744 by Hacı Beşir Ağa. Today its courtyard and arcades hold handicraft, jewellery and antique shops, plus places to sit for Turkish coffee.",
                "Hacı Beşir Ağa'nın 1744'te yaptırdığı Osmanlı hanı. Bugün avlusunda ve revaklarında el işi, takı ve antika dükkânları ile Türk kahvesi içilecek yerler var."
            ),
            38.42139, 27.13306, "871 Sok. No:19, Hisarönü, Kemeraltı, Konak / İzmir",
            Txt("About 9:00 AM – 7:00 PM\nMay be closed on Sundays", "Yaklaşık 09:00 – 19:00\nPazar günü kapalı olabilir"),
            listOf(SeedPhotos.KIZLARAGASI_1, SeedPhotos.KIZLARAGASI_2, SeedPhotos.KIZLARAGASI_3), schedule = "1-12|1-6|09:00-19:00;1-12|7-7|?", owner = 1,
            phone = "+902324845684", website = "https://www.kizlaragasihani.com.tr",
            reviews = listOf(
                5 to Txt("The courtyard is so calm after the noise of the bazaar.", "Çarşının gürültüsünden sonra avlusu çok dinlendirici."),
                4 to Txt("Nice for small gifts. Don't miss the upper floor.", "Küçük hediyeler için güzel. Üst katı da gezin.")
            )
        ),
        SeedPlace(
            Txt("Agora of Smyrna", "Smyrna Agorası"), Category.HISTORIC,
            Txt(
                "The marketplace of ancient Smyrna, right in the city centre. Founded in the Hellenistic period, it was rebuilt under Marcus Aurelius after the earthquake of AD 178.",
                "Antik Smyrna'nın çarşı meydanı, şehrin tam ortasında. Helenistik dönemde kuruldu, MS 178 depreminden sonra Marcus Aurelius döneminde yeniden yapıldı."
            ),
            38.41889, 27.13778, "816 Sok. No:29, Namazgah Mah., Konak / İzmir",
            Txt("Apr–Oct 8:00 AM – 7:00 PM\nNov–Mar 8:00 AM – 5:00 PM\nCheck before you go", "Nisan–Ekim 08:00 – 19:00\nKasım–Mart 08:00 – 17:00\nGitmeden önce teyit edin"),
            listOf(SeedPhotos.AGORA_1, SeedPhotos.AGORA_2, SeedPhotos.AGORA_3), schedule = "4-10|1-7|08:00-19:00;11-3|1-7|08:00-17:00", owner = 2, phone = "+902324890796",
            reviews = listOf(
                5 to Txt("Walking under the ancient arches is the best part.", "En etkileyici yeri antik kemerlerin altında yürümek."),
                4 to Txt("Very little shade, so bring water and a hat in summer.", "Gölge az, yazın su ve şapka alın.")
            )
        ),
        SeedPlace(
            Txt("Historic Elevator (Asansör)", "Tarihî Asansör"), Category.HISTORIC,
            Txt(
                "Built in 1907 by Nesim Levi Bayraklıoğlu to link two streets of Karataş that are otherwise joined by 155 steps. The terrace at the top looks out over the whole bay.",
                "Nesim Levi Bayraklıoğlu 1907'de, Karataş'ta aralarında 155 basamak olan iki sokağı bağlamak için yaptırdı. Üstteki terastan bütün körfez görünür."
            ),
            38.408798, 27.117489, "Dario Moreno Sok., Karataş, Konak / İzmir",
            Txt("Daily 8:00 AM – midnight", "Her gün 08:00 – 00:00"),
            listOf(SeedPhotos.ASANSOR_1, SeedPhotos.ASANSOR_2), schedule = "1-12|1-7|08:00-24:00", owner = 1, favorite = true,
            reviews = listOf(
                5 to Txt("The view of the bay from the top is unbeatable.", "Yukarıdan körfez manzarası eşsiz."),
                5 to Txt("Dario Moreno Street below is worth a slow walk too.", "Aşağıdaki Dario Moreno Sokağı da ağır ağır gezilmeye değer.")
            )
        ),
        SeedPlace(
            Txt("Kadifekale Castle", "Kadifekale"), Category.HISTORIC,
            Txt(
                "A hilltop castle 186 metres above the city, dating back to the 3rd century BC. The walls look out over İzmir and the bay.",
                "Şehrin 186 metre üstündeki tepede, geçmişi MÖ 3. yüzyıla uzanan kale. Surlarından İzmir ve körfez ayaklarınızın altında."
            ),
            38.41389, 27.14583, "Kadifekale, Konak / İzmir", OPEN_AIR,
            listOf(SeedPhotos.KADIFEKALE_1, SeedPhotos.KADIFEKALE_2, SeedPhotos.KADIFEKALE_3), schedule = OpeningHours.OPEN_AIR, owner = 2,
            reviews = listOf(
                4 to Txt("You can see the whole city from the walls.", "Surlardan bütün şehir görünüyor."),
                3 to Txt("Great view, but I wish there were more information signs.", "Manzara harika ama daha çok bilgi tabelası olsa iyi olurdu.")
            )
        ),
        SeedPlace(
            Txt("Konak Pier"), Category.RESTAURANT,
            Txt(
                "A stone and iron customs building on the water, dating from 1867 and often linked to Gustave Eiffel. After restoration it became a shopping centre with seafront restaurants and cafés.",
                "Denizin üstünde, 1867 tarihli taş ve demir gümrük binası; tasarımı çoğu zaman Gustave Eiffel ile anılır. Restorasyondan sonra deniz kenarında restoran ve kafeleri olan bir çarşıya dönüştü."
            ),
            38.42278, 27.12972, "Akdeniz Mah., Atatürk Cad. No:19, Konak / İzmir",
            Txt("Daily 10:00 AM – 10:00 PM\nRestaurants may close later", "Her gün 10:00 – 22:00\nRestoranlar daha geç kapanabilir"),
            listOf(SeedPhotos.PIER_1, SeedPhotos.PIER_2, SeedPhotos.PIER_3), schedule = "1-12|1-7|10:00-22:00", owner = 1
        ),
        SeedPlace(
            Txt("İzmir Archaeology Museum", "İzmir Arkeoloji Müzesi"), Category.MUSEUM,
            Txt(
                "Sculptures, ceramics and finds from ancient cities around İzmir, with more than 5,000 pieces. The museum opened in 1927 and has been in its current building in Bahribaba Park since 1984.",
                "İzmir çevresindeki antik kentlerden heykeller, seramikler ve buluntular; 5.000'den fazla eser. Müze 1927'de açıldı, 1984'ten beri Bahribaba Parkı'ndaki bugünkü binasında."
            ),
            38.41389, 27.12806, "Halil Rıfat Paşa Cad. No:4, Bahribaba Parkı, Konak / İzmir",
            Txt("Summer 8:30 AM – 7:00 PM\nWinter 8:30 AM – 5:00 PM\nCheck before you go", "Yaz 08:30 – 19:00\nKış 08:30 – 17:00\nGitmeden önce teyit edin"),
            listOf(SeedPhotos.ARKEOLOJI_1, SeedPhotos.ARKEOLOJI_2, SeedPhotos.ARKEOLOJI_3), schedule = "4-10|1-7|08:30-19:00;11-3|1-7|08:30-17:00", owner = 2, phone = "+902324837254",
            reviews = listOf(
                5 to Txt("The sculpture hall alone is worth the visit.", "Sadece heykel salonu için bile gidilir."),
                4 to Txt("Quiet and well laid out. Set aside at least an hour.", "Sakin ve düzenli. En az bir saat ayırın.")
            )
        ),
        SeedPlace(
            Txt("İzmir National Library", "İzmir Millî Kütüphanesi"), Category.WORKSPACE,
            Txt(
                "One of the city's oldest libraries, opened in 1912. The building by architect Tahsin Sermet Bey is a fine setting for reading and studying.",
                "1912'de açılan, şehrin en eski kütüphanelerinden biri. Mimar Tahsin Sermet Bey'in tasarladığı bina, okumak ve ders çalışmak için çok güzel bir ortam."
            ),
            38.41650, 27.12900, "Millî Kütüphane Cad. No:39, Konak / İzmir",
            Txt("8:30 AM – 5:30 PM\nClosed on Sundays", "08:30 – 17:30\nPazar kapalı"),
            listOf(SeedPhotos.MILLI_1, SeedPhotos.MILLI_2), schedule = "1-12|1-6|08:30-17:30", owner = 1, website = "https://www.izmirmillikutuphane.com",
            reviews = listOf(
                5 to Txt("The reading room makes you want to study.", "Okuma salonu insanda çalışma isteği uyandırıyor."),
                4 to Txt("Silent and beautiful, but it closes early.", "Sessiz ve çok güzel ama erken kapanıyor.")
            )
        ),

        // ==================== ALSANCAK ====================
        SeedPlace(
            Txt("Kordon Seafront", "Kordon"), Category.PARK,
            Txt(
                "The seafront between Cumhuriyet Square and Alsancak Port. Lawns, walking and cycling paths run between the sea and Atatürk Avenue, and locals gather here for the sunset.",
                "Cumhuriyet Meydanı ile Alsancak Limanı arasındaki sahil. Denizle Atatürk Caddesi arasında çimler, yürüyüş ve bisiklet yolları uzanır; İzmirliler gün batımında burada buluşur."
            ),
            38.43556, 27.13944, "Atatürk Cad., Alsancak, Konak / İzmir", OPEN_AIR,
            listOf(SeedPhotos.KORDON_1, SeedPhotos.KORDON_2, SeedPhotos.KORDON_3), schedule = OpeningHours.OPEN_AIR, owner = 0, favorite = true,
            reviews = listOf(
                5 to Txt("Grass, sea breeze and sunset. Nothing else needed.", "Çimler, imbat ve gün batımı. Başka bir şeye gerek yok."),
                4 to Txt("Great for cycling. Weekend evenings get packed.", "Bisiklet için harika. Hafta sonu akşamları çok kalabalık.")
            )
        ),
        SeedPlace(
            Txt("Kıbrıs Şehitleri Street", "Kıbrıs Şehitleri Caddesi"), Category.CAFE,
            Txt(
                "Alsancak's pedestrian street, once called Mesudiye Avenue. Cafés, bookshops, restaurants and shops line it and the side streets around it.",
                "Alsancak'ın eskiden Mesudiye Caddesi denen yaya caddesi. Caddede ve ara sokaklarında kafeler, kitapçılar, restoranlar ve mağazalar sıralanır."
            ),
            38.43778, 27.14333, "Kıbrıs Şehitleri Cad., Alsancak, Konak / İzmir",
            Txt("The street is always open\nCafés set their own hours", "Cadde her zaman açık\nSaatler kafeye göre değişir"),
            listOf(SeedPhotos.KIBRIS_1, SeedPhotos.KIBRIS_2), owner = 0,
            reviews = listOf(
                4 to Txt("The side streets have the nicest places to sit.", "Oturmak için en güzel yerler ara sokaklarda."),
                4 to Txt("Lively at any hour. Easy to meet friends here.", "Her saat canlı. Arkadaşlarla buluşmak için ideal.")
            )
        ),
        SeedPlace(
            Txt("Alsancak Dostlar Bakery", "Alsancak Dostlar Fırını"), Category.CAFE,
            Txt(
                "A bakery open since 1983 and known for boyoz, the flaky pastry İzmir eats for breakfast, usually with a boiled egg and tea.",
                "1983'ten beri açık, boyozuyla bilinen fırın. Boyoz, İzmir'in kahvaltıda genelde haşlanmış yumurta ve çayla yediği kat kat hamur işidir."
            ),
            38.439263, 27.143916, "Kıbrıs Şehitleri Cad. No:120, Alsancak, Konak / İzmir",
            Txt("Daily 6:30 AM – 9:00 PM", "Her gün 06:30 – 21:00"),
            listOf(SeedPhotos.BOYOZ_1), schedule = "1-12|1-7|06:30-21:00", owner = 2, phone = "+902324219202", website = "https://www.alsancakdostlarfirini.com"
        ),
        SeedPlace(
            Txt("Kültürpark"), Category.PARK,
            Txt(
                "A 420,000 m² park opened in 1936 on land left in ruins by the fire of 1922. It has hosted the İzmir International Fair ever since.",
                "1922 yangınında harap olan alanda 1936'da kurulan 420.000 m²'lik park. Kurulduğundan beri İzmir Enternasyonal Fuarı'na ev sahipliği yapıyor."
            ),
            38.42778, 27.14472, "Kültürpark, Alsancak, Konak / İzmir", OPEN_AIR,
            listOf(SeedPhotos.KULTURPARK_1, SeedPhotos.KULTURPARK_2, SeedPhotos.KULTURPARK_3), schedule = OpeningHours.OPEN_AIR, owner = 1, favorite = true,
            reviews = listOf(
                5 to Txt("Wonderful when the jacarandas are in bloom.", "Jakarandalar açınca bambaşka oluyor."),
                4 to Txt("The best place for a run in the middle of the city.", "Şehrin ortasında koşu için en iyi yer.")
            )
        ),
        SeedPlace(
            Txt("Alsancak Railway Station", "Alsancak Garı"), Category.HISTORIC,
            Txt(
                "One of the oldest railway stations in Türkiye, opened on 30 October 1858 as Punta station at the head of the İzmir–Eğirdir line. Trains still run from here.",
                "Türkiye'nin en eski garlarından. 30 Ekim 1858'de Punta Garı adıyla, İzmir–Eğirdir hattının başlangıcı olarak açıldı; trenler hâlâ buradan kalkıyor."
            ),
            38.43889, 27.14806, "Alsancak, Konak / İzmir",
            Txt("Depends on train times", "Tren saatlerine göre değişir"),
            listOf(SeedPhotos.GAR_1, SeedPhotos.GAR_2, SeedPhotos.GAR_3), owner = 2,
            reviews = listOf(
                4 to Txt("Lovely old building. The clock tower is my favourite part.", "Çok hoş eski bir bina. En sevdiğim yeri saat kulesi."),
                4 to Txt("Worth a look around while you wait for your train.", "Tren beklerken etrafına bakmaya değer.")
            )
        ),
        SeedPlace(
            Txt("Atatürk Museum", "Atatürk Müzesi"), Category.MUSEUM,
            Txt(
                "A seafront mansion built between 1875 and 1880, where Atatürk stayed on his visits to İzmir. It has been a museum since 1941 and entry is free.",
                "1875–1880 arasında yapılan, Atatürk'ün İzmir ziyaretlerinde kaldığı sahil konağı. 1941'den beri müze; giriş ücretsiz."
            ),
            38.43556, 27.14056, "Atatürk Cad. No:248, Alsancak, Konak / İzmir",
            Txt("Summer 8:30 AM – 7:00 PM\nWinter 8:30 AM – 5:30 PM\nCheck before you go", "Yaz 08:30 – 19:00\nKış 08:30 – 17:30\nGitmeden önce teyit edin"),
            listOf(SeedPhotos.ATATURK_1, SeedPhotos.ATATURK_2, SeedPhotos.ATATURK_3), schedule = "4-10|1-7|08:30-19:00;11-3|1-7|08:30-17:30", owner = 1, phone = "+902324648085",
            reviews = listOf(
                5 to Txt("Small but moving. The rooms are kept with real care.", "Küçük ama duygulandırıcı. Odalar özenle korunmuş."),
                5 to Txt("Easy to visit on a walk along the Kordon.", "Kordon'da yürürken kolayca uğranır.")
            )
        ),
        SeedPlace(
            Txt("Arkas Art Center", "Arkas Sanat Merkezi"), Category.MUSEUM,
            Txt(
                "Exhibitions in the historic French consulate building of 1906, open as an art centre since November 2011. The programme changes through the year.",
                "1906 tarihli eski Fransız Konsolosluğu binasında sergiler. Kasım 2011'den beri sanat merkezi; sergiler yıl içinde değişir."
            ),
            38.43208, 27.13681, "1380 Sok. No:1, Alsancak, Konak / İzmir",
            Txt("Tue–Sun 10:00 AM – 6:00 PM\nClosed on Mondays", "Salı–Pazar 10:00 – 18:00\nPazartesi kapalı"),
            listOf(SeedPhotos.ARKAS_1, SeedPhotos.ARKAS_2), schedule = "1-12|2-7|10:00-18:00", owner = 2, phone = "+902324646600", website = "https://www.arkassanatmerkezi.com",
            reviews = listOf(
                5 to Txt("The building is as impressive as the art inside.", "Bina, içindeki eserler kadar etkileyici."),
                4 to Txt("Check which exhibition is on before you go.", "Gitmeden önce hangi serginin olduğuna bakın.")
            )
        ),

        // ==================== BORNOVA ====================
        SeedPlace(
            Txt("Bornova Büyükpark"), Category.PARK,
            Txt(
                "Bornova's big green park, close to the centre and the university. A place to sit in the shade, walk or meet between classes.",
                "Bornova'nın merkeze ve üniversiteye yakın büyük yeşil parkı. Gölgede oturmak, yürümek ya da ders arası buluşmak için."
            ),
            38.46200, 27.21784, "Büyükpark, Bornova / İzmir", OPEN_AIR,
            listOf(SeedPhotos.BUYUKPARK_1, SeedPhotos.BUYUKPARK_2), schedule = OpeningHours.OPEN_AIR, owner = 0,
            reviews = listOf(
                5 to Txt("Big trees and plenty of shade, even in July.", "Ağaçları kocaman, temmuzda bile gölge var."),
                4 to Txt("Our regular meeting spot after class.", "Ders çıkışı hep burada buluşuyoruz.")
            )
        ),
        SeedPlace(
            Txt("Arkas Art Bornova (Mattheys Mansion)", "Arkas Sanat Bornova (Mattheys Köşkü)"), Category.MUSEUM,
            Txt(
                "A restored Levantine mansion that has shown the Arkas carpet collection since 2023. On display are Anatolian carpets woven between the 16th and 19th centuries.",
                "2023'ten beri Arkas Halı Koleksiyonu'nu ağırlayan, restore edilmiş Levanten köşkü. 16.–19. yüzyıllar arasında dokunmuş Anadolu halıları sergileniyor."
            ),
            38.46336, 27.22133, "Erzene Mah., Gençlik Cad. No:15, Bornova / İzmir",
            Txt("Check the website for hours", "Saatler için web sitesine bakın"),
            listOf(SeedPhotos.MATTHEYS_1, SeedPhotos.MATTHEYS_2), owner = 1, phone = "+908503070200", website = "https://arkassanatbornova.com",
            reviews = listOf(
                5 to Txt("I went for the carpets and fell for the garden.", "Halılar için gittim, bahçesine hayran kaldım."),
                4 to Txt("A calm museum that few people know about.", "Az bilinen, çok sakin bir müze.")
            )
        ),
        SeedPlace(
            Txt("Ege University Ethnography Museum", "Ege Üniversitesi Etnografya Müzesi"), Category.MUSEUM,
            Txt(
                "Traditional costumes, jewellery and folk instruments from Anatolia, the Balkans and the wider Turkic world. It is housed in a building from around 1900 known as the Sirkehane (vinegar house).",
                "Anadolu, Balkanlar ve Türk dünyasından geleneksel giysiler, takılar ve halk çalgıları. 1900'lerin başından kalan ve Sirkehane diye bilinen binada."
            ),
            38.46086, 27.21703, "Bornova / İzmir",
            Txt("Weekdays 9:00 AM – 4:00 PM\nClosed at weekends", "Hafta içi 09:00 – 16:00\nHafta sonu kapalı"),
            listOf(SeedPhotos.ETNOGRAFYA_1, SeedPhotos.ETNOGRAFYA_2), schedule = "1-12|1-5|09:00-16:00", owner = 0,
            reviews = listOf(
                4 to Txt("The costumes from different regions are fascinating.", "Farklı yörelerin kıyafetleri çok ilgi çekici."),
                4 to Txt("Only open on weekdays, so plan ahead.", "Sadece hafta içi açık, ona göre plan yapın.")
            )
        ),
        SeedPlace(
            Txt("Ege University Central Library", "Ege Üniversitesi Merkez Kütüphanesi"), Category.WORKSPACE,
            Txt(
                "A 12,000 m² library with room for more than 2,000 people: reading halls, group study rooms, individual desks, a computer room and Wi-Fi. It holds about 255,000 printed books.",
                "12.000 m²'lik, 2.000'den fazla kişilik kütüphane: okuma salonları, grup çalışma odaları, bireysel masalar, bilgisayar salonu ve kablosuz internet. Yaklaşık 255 bin basılı kitap var."
            ),
            38.45584, 27.22785, "Ege Üniversitesi Kampüsü, Bornova / İzmir",
            Txt("Open 24/7 during exam periods\nCheck the library website for other days", "Sınav dönemlerinde 7/24 açık\nDiğer günler için kütüphane sitesine bakın"),
            listOf(SeedPhotos.EGE_KUTUPHANE_1, SeedPhotos.EGE_KUTUPHANE_2), owner = 2, website = "https://kutuphane.ege.edu.tr",
            reviews = listOf(
                5 to Txt("A lifesaver in exam weeks.", "Sınav haftalarında hayat kurtarıyor."),
                4 to Txt("Come early if you want a desk by the window.", "Cam kenarında masa istiyorsanız erken gelin.")
            )
        ),

        // ==================== BUCA ====================
        SeedPlace(
            Txt("Buca Pond Park", "Buca Gölet"), Category.PARK,
            Txt(
                "A 167,000 m² park opened in 1999 around an artificial lake of about 30,000 m². It has an amphitheatre, a café and long walking paths.",
                "1999'da açılan 167.000 m²'lik park; ortasında yaklaşık 30.000 m²'lik yapay göl var. Amfitiyatrosu, kafeteryası ve uzun yürüyüş yolları bulunur."
            ),
            38.34694, 27.24056, "29 Ekim Mah., Buca / İzmir", OPEN_AIR,
            listOf(SeedPhotos.GOLET_1, SeedPhotos.GOLET_2, SeedPhotos.GOLET_3), schedule = OpeningHours.OPEN_AIR, owner = 0,
            reviews = listOf(
                5 to Txt("Perfect for a family picnic by the water.", "Su kenarında ailece piknik için birebir."),
                4 to Txt("The loop around the lake makes a good evening walk.", "Göl çevresindeki tur akşam yürüyüşü için güzel.")
            )
        ),
        SeedPlace(
            Txt("Buca Protestant Baptist Church", "Buca Protestan Baptist Kilisesi"), Category.HISTORIC,
            Txt(
                "A small stone church opened in 1834 for Buca's Anglican community and renewed in 1865. After years as a municipal cultural centre, it is a place of worship again.",
                "1834'te Buca'daki Anglikan topluluğu için açılan, 1865'te yenilenen küçük taş kilise. Yıllarca belediyenin kültür merkeziydi, bugün yeniden ibadete açık."
            ),
            38.38694, 27.17750, "Erdem Cad. No:23, Buca / İzmir",
            Txt("Active place of worship\nVisiting hours vary", "İbadete açık\nZiyaret saatleri değişebilir"),
            listOf(SeedPhotos.BUCA_KILISE_1, SeedPhotos.BUCA_KILISE_2), owner = 1,
            reviews = listOf(
                4 to Txt("The stonework is lovely and the garden is peaceful.", "Taş işçiliği hoş, bahçesi huzurlu."),
                4 to Txt("A good stop on a walk around old Buca.", "Eski Buca'yı gezerken güzel bir durak.")
            )
        ),

        // ==================== BALÇOVA ====================
        SeedPlace(
            Txt("İnciraltı Urban Forest", "İnciraltı Kent Ormanı"), Category.PARK,
            Txt(
                "A seaside urban forest east of the Çakalburnu Lagoon. Walk or cycle under the trees, sit by the water and look for the birds on the lagoon.",
                "Çakalburnu Lagünü'nün doğusunda, deniz kenarında kent ormanı. Ağaçların altında yürüyün, bisiklete binin, kıyıda oturup lagündeki kuşları izleyin."
            ),
            38.41130, 27.03404, "Bahçelerarası Mah., İnciraltı, Balçova / İzmir", OPEN_AIR,
            listOf(SeedPhotos.INCIRALTI_1, SeedPhotos.INCIRALTI_2, SeedPhotos.INCIRALTI_3), schedule = OpeningHours.OPEN_AIR, owner = 2,
            reviews = listOf(
                5 to Txt("Trees on one side, sea on the other.", "Bir yanı ağaç, bir yanı deniz."),
                4 to Txt("Bring binoculars if you like watching birds.", "Kuş izlemeyi seviyorsanız dürbün getirin.")
            )
        ),

        // ==================== ETKİNLİKLER (gerçek tarihler, kaynaklar README'de) ====================
        SeedPlace(
            Txt("İZDSO: Remembering Ahmed Adnan Saygun", "İZDSO: Ahmed Adnan Saygun'u Anma Konseri"), Category.CONCERT,
            Txt(
                "The İzmir State Symphony Orchestra, conducted by Ari Rasilainen, with pianist İlyun Bürkev. On the programme: Bartók, Beethoven's Piano Concerto No. 3 and Saygun's Symphony No. 4.",
                "İzmir Devlet Senfoni Orkestrası, şef Ari Rasilainen, piyanist İlyun Bürkev. Programda Bartók, Beethoven'in 3. Piyano Konçertosu ve Saygun'un 4. Senfonisi var."
            ),
            38.39694, 27.07833, AASSM_ADDRESS, CONCERT_HOURS,
            listOf(SeedPhotos.AASSM_1, SeedPhotos.AASSM_2), owner = 1, phone = AASSM_PHONE,
            website = "https://izdso.ktb.gov.tr/TR-474635/08-ocak-2027-konseri.html",
            event = EventDate(2027, 1, 8, 20, 0)
        ),
        SeedPlace(
            Txt("Fazıl Say: Beethoven", "Fazıl Say: Beethoven"), Category.CONCERT,
            Txt(
                "Pianist Fazıl Say plays Beethoven in İzmir, in the 200th year since the composer's death.",
                "Piyanist Fazıl Say, bestecinin ölümünün 200. yılında İzmir'de Beethoven çalıyor."
            ),
            38.39694, 27.07833, AASSM_ADDRESS, CONCERT_HOURS,
            listOf(SeedPhotos.AASSM_2, SeedPhotos.AASSM_1), owner = 2, phone = AASSM_PHONE,
            event = EventDate(2027, 1, 9, 20, 0)
        ),
        SeedPlace(
            Txt("İZDSO: Mozart, Haydn, Schubert, Schönberg"), Category.CONCERT,
            Txt(
                "An evening with the İzmir State Symphony Orchestra and Fedor Rudin, with works by Mozart, Haydn, Schubert and Schönberg.",
                "İzmir Devlet Senfoni Orkestrası ve Fedor Rudin ile Mozart, Haydn, Schubert ve Schönberg'den eserler."
            ),
            38.39694, 27.07833, AASSM_ADDRESS, CONCERT_HOURS,
            listOf(SeedPhotos.AASSM_1, SeedPhotos.AASSM_2), owner = 1, phone = AASSM_PHONE,
            website = "https://izdso.ktb.gov.tr/TR-474637/22-ocak-2027-konseri.html",
            event = EventDate(2027, 1, 22, 20, 0)
        ),
        SeedPlace(
            Txt("Lumina: The Art of Color and Light (last day)", "Lumina: Renk ve Işık Sanatı (son gün)"), Category.EXHIBITION,
            Txt(
                "83 works from the Centre Pompidou collection on colour and light, with artists such as Kandinsky, Braque and Vasarely. Open since 26 September 2026; the date shown is the last day.",
                "Centre Pompidou koleksiyonundan renk ve ışık üzerine 83 eser; Kandinsky, Braque ve Vasarely gibi sanatçılar. 26 Eylül 2026'dan beri açık; görünen tarih serginin son günüdür."
            ),
            38.44988, 27.17971, "Lucien Arkas Sanat Merkezi, Mistral İzmir, Ankara Asfaltı Cad., Çınarlı / İzmir",
            Txt("Until 14 February 2027\nTue–Sun 10:00 AM – 6:00 PM, closed on Mondays", "14 Şubat 2027'ye kadar\nSalı–Pazar 10:00 – 18:00, pazartesi kapalı"),
            listOf(SeedPhotos.MISTRAL_1, SeedPhotos.MISTRAL_2), owner = 2, website = "https://arkassanat.com",
            event = EventDate(2027, 2, 14, 10, 0)
        )
    )

    /** Hazır mekanların (İngilizce ad, Türkçe ad) ve saatleri; eski veritabanını yükseltmek için. */
    fun schedules(): List<Pair<Pair<String, String>, String>> =
        PLACES.mapNotNull { p -> p.schedule?.let { (p.name.en to p.name.tr) to it } }

    /** Veritabanı boşsa hazır verileri [turkish] diline göre ekler. */
    suspend fun seedIfEmpty(db: AppDatabase, turkish: Boolean) {
        if (db.userDao().count() > 0) return // Daha önce eklenmiş, tekrar ekleme.

        db.withTransaction {
            // ---------- Kullanıcılar ----------
            val users = listOf(
                ELIF_USERNAME to ELIF_NAME,
                "ayse" to "Ayşe Yılmaz",
                "mehmet" to "Mehmet Kaya"
            ).map { (u, name) ->
                db.userDao().insert(
                    User(username = u, passwordHash = PasswordHasher.hash(u, PASSWORD), displayName = name)
                )
            }
            val (elif, ayse, mehmet) = users

            // ---------- Mekanlar ve etkinlikler ----------
            val places = PLACES.map { p ->
                Place(
                    name = p.name.get(turkish),
                    category = p.category,
                    description = p.description.get(turkish),
                    latitude = p.lat,
                    longitude = p.lng,
                    address = p.address,
                    openingHours = p.hours.get(turkish),
                    schedule = p.schedule,
                    phone = p.phone,
                    website = p.website,
                    photos = p.photos,
                    eventTime = p.event?.toMillis(),
                    ownerId = users[p.owner]
                )
            }
            val placeIds = db.placeDao().insertAll(places)

            // ---------- Örnek yorumlar ----------
            // Yorumları ayse ve mehmet yazar; elif'in yorumu yoktur (bkz. sınıf açıklaması)
            val reviewers = listOf(ayse, mehmet)
            val now = System.currentTimeMillis()
            val reviews = PLACES.flatMapIndexed { i, p ->
                p.reviews.mapIndexed { k, (rating, text) ->
                    Review(
                        placeId = placeIds[i],
                        userId = reviewers[k],
                        rating = rating,
                        comment = text.get(turkish),
                        createdAt = now - (i * 7 + k * 30 + 1) * 3_600_000L
                    )
                }
            }
            db.reviewDao().insertAll(reviews)

            // ---------- elif'in favorileri ----------
            db.favoriteDao().insertAll(
                PLACES.indices.filter { PLACES[it].favorite }
                    .map { Favorite(userId = elif, placeId = placeIds[it]) }
            )
        }
    }

    /**
     * Hazır metinleri [turkish] diline çevirir (Ayarlar'dan dil değişince çağrılır).
     * Her metin, ancak hâlâ hazır verinin DİĞER dildeki hâliyse değiştirilir;
     * kullanıcının kendi eklediği veya düzenlediği metinlere dokunulmaz.
     */
    suspend fun localize(db: AppDatabase, turkish: Boolean) {
        fun Txt.from() = get(!turkish)
        fun Txt.to() = get(turkish)
        val placeDao = db.placeDao()
        db.withTransaction {
            PLACES.forEach { p ->
                if (p.name.en != p.name.tr) placeDao.translateName(p.name.from(), p.name.to())
                placeDao.translateDescription(p.description.from(), p.description.to())
                if (p.hours.en != p.hours.tr) placeDao.translateHours(p.hours.from(), p.hours.to())
                p.reviews.forEach { (_, text) -> db.reviewDao().translateComment(text.from(), text.to()) }
            }
        }
    }
}
