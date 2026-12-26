package com.ege.sehirrehberi.data.local

/** Bir fotoğrafın sahibi, lisansı ve Wikimedia Commons sayfası. */
class PhotoCredit(val author: String, val license: String, val pageUrl: String)

/**
 * HAZIR MEKANLARIN GERÇEK FOTOĞRAFLARI (Wikimedia Commons)
 *
 * Fotoğraflar uygulamaya gömülü değildir; Glide ilk gösterimde internetten indirir, sonra önbellekten açar.
 * Lisansların çoğu (CC BY, CC BY-SA) fotoğrafçının adının gösterilmesini ister. Bu yüzden detay
 * ekranı her fotoğrafın üstüne [creditFor] ile ad ve lisans yazar. Tam liste: KAYNAKLAR.md
 *
 * Yeni fotoğraf eklerken: Commons'taki dosya sayfasından adı, yazarı ve lisansı aynen alın.
 */
object SeedPhotos {

    private const val THUMBS = "https://upload.wikimedia.org/wikipedia/commons/thumb/"
    private const val PAGES = "https://commons.wikimedia.org/wiki/File:"

    private val credits = mutableMapOf<String, PhotoCredit>()

    /** Fotoğrafın künyesi; kullanıcının eklediği fotoğraflarda null döner. */
    fun creditFor(path: String?): PhotoCredit? = credits[path]

    val SAAT_1 = commons("2/20", "%C4%B0zmir_Saat_Kulesi_-_02.jpg", "Carlos Delgado", "CC BY-SA 3.0")
    val SAAT_2 = commons("9/90", "%C4%B0zmir_Saat_Kulesi_-_01.jpg", "Carlos Delgado", "CC BY-SA 3.0")
    val KEMERALTI_1 = commons("6/63", "TR_Izmir_asv2020-02_img06_Kemeralt%C4%B1.jpg", "A.Savin", "Free Art License")
    val KEMERALTI_2 = commons("d/de", "Kemeralt%C4%B1_market_01.jpg", "Francisco Anzola", "CC BY 2.0")
    val KEMERALTI_3 = commons("f/f2", "Izmir_Kemeralt%C4%B1_%C3%87ar%C5%9F%C4%B1s%C4%B1_5906.jpg", "Dosseman", "CC BY-SA 4.0")
    val KIZLARAGASI_1 = commons("a/af", "Izmir_K%C4%B1zlara%C4%9Fas%C4%B1_Han%C4%B1_5923.jpg", "Dosseman", "CC BY-SA 4.0")
    val KIZLARAGASI_2 = commons("f/f9", "Izmir_K%C4%B1zlara%C4%9Fas%C4%B1_Han%C4%B1_5918.jpg", "Dosseman", "CC BY-SA 4.0")
    val KIZLARAGASI_3 = commons("f/fd", "K%C4%B1zlara%C4%9Fas%C4%B1_Han%C4%B1_2019.jpg", "ozgur u", "CC0")
    val AGORA_1 = commons("3/31", "TR_Izmir_asv2020-02_img62_Smyrna_Agora.jpg", "A.Savin", "Free Art License")
    val AGORA_2 = commons("b/ba", "Agora_of_%C4%B0zmir%2C_July_2012.jpg", "31774 (Pixabay)", "CC0")
    val AGORA_3 = commons("8/84", "Smyrna_Agora.jpg", "Arkiyolok", "CC BY-SA 4.0")
    val ASANSOR_1 = commons("7/79", "Izmir_Asans%C3%B6r_%28October_2018%29.jpg", "Francisco Anzola", "CC BY 2.0")
    val ASANSOR_2 = commons("f/ff", "TR_Izmir_asv2020-02_img52_Asans%C3%B6r.jpg", "A.Savin", "Free Art License")
    val KADIFEKALE_1 = commons("b/b3", "Izmir_Kadifekale_view_from_wall_5679.jpg", "Dosseman", "CC BY-SA 4.0")
    val KADIFEKALE_2 = commons("5/5c", "Izmir_Kadifekale_entrance_5676.jpg", "Dosseman", "CC BY-SA 4.0")
    val KADIFEKALE_3 = commons("6/6a", "Izmir_Kadifekale_exterior_5675.jpg", "Dosseman", "CC BY-SA 4.0")
    val GAR_1 = commons("1/15", "TR_Izmir_asv2020-02_img19_Alsancak_Station.jpg", "A.Savin", "Free Art License")
    val GAR_2 = commons("b/b8", "Alsancak_Gar%C4%B1_2748_%284365848288%29.jpg", "Jeremy", "CC BY 2.0")
    val GAR_3 = commons("3/35", "Alsancak_Gar%C4%B1_-_3.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val BUCA_KILISE_1 = commons("1/15", "Buca_Protestan_Baptist_Kilisesi.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val BUCA_KILISE_2 = commons("d/d4", "Buca_Protestan_Baptist_Kilisesi_-_giri%C5%9F.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val ARKEOLOJI_1 = commons("a/ae", "%C4%B0zmir_Arkeoloji_M%C3%BCzesi%2C_2019_09.jpg", "Gargarapalvin", "CC BY-SA 4.0")
    val ARKEOLOJI_2 = commons("b/b5", "%C4%B0zmir_Arkeoloji_M%C3%BCzesi%2C_2019_05.jpg", "Gargarapalvin", "CC BY-SA 4.0")
    val ARKEOLOJI_3 = commons("c/ce", "Izmir_Archeology_Museum.jpg", "Quintucket", "CC BY-SA 3.0")
    val ATATURK_1 = commons("b/b6", "%C4%B0zmir_Atat%C3%BCrk_M%C3%BCzesi_2025.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val ATATURK_2 = commons("d/d7", "%C4%B0zmir_Atat%C3%BCrk_M%C3%BCzesi_-_%C4%B0%C3%A7_mekan_1.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val ATATURK_3 = commons("e/eb", "Atat%C3%BCrk-M%C3%BCzesi.jpg", "CelalTR4", "CC BY-SA 4.0")
    val ARKAS_1 = commons("1/1e", "Izmir_Akdeniz_Arkas_Sanat_Merkezi_6338.jpg", "Dosseman", "CC BY-SA 4.0")
    val ARKAS_2 = commons("c/c5", "ASM_Main_Salon.JPG", "Giacasso", "CC BY-SA 3.0")
    val MATTHEYS_1 = commons("e/e9", "Mattheys_K%C3%B6%C5%9Fk%C3%BC_-_Arka_bah%C3%A7e_2.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val MATTHEYS_2 = commons("9/98", "Mattheys_K%C3%B6%C5%9Fk%C3%BC_-_Arkas_Sanat_Bornova.jpg", "Ozlmktv", "CC BY-SA 4.0")
    val ETNOGRAFYA_1 = commons("b/b1", "Ege_%C3%9Cniversitesi_Etnografya_M%C3%BCzesi_2025.jpg", "Samizambak", "CC BY-SA 4.0")
    val ETNOGRAFYA_2 = commons("4/4a", "Bornova_etnografya_m%C3%BCzesi.jpg", "Samizambak", "CC BY-SA 4.0")
    val MILLI_1 = commons("e/e0", "%C4%B0zmir_National_Library%2C_2024_2.jpg", "Bluetime93", "CC BY-SA 4.0")
    val MILLI_2 = commons("6/6d", "%C4%B0zmir_Milli_K%C3%BCt%C3%BCphanesi_Aral%C4%B1k_2024_01.jpg", "Satirdan kahraman", "CC BY-SA 4.0")
    val EGE_KUTUPHANE_1 = commons("0/0c", "Ege_%C3%9Cniversitesi_K%C3%BCt%C3%BCphanesi1.jpg", "Satirdan kahraman", "CC BY-SA 4.0")
    val EGE_KUTUPHANE_2 = commons("b/be", "Ege_%C3%BCniversitesi_kamp%C3%BCs_i%C3%A7inde.jpg", "Ayratayrat", "CC BY-SA 4.0")
    val KORDON_1 = commons("3/3d", "CordonAlsancak2.jpg", "Egemen Bilek", "CC BY-SA 4.0")
    val KORDON_2 = commons("4/43", "Kordon_at_sunset_-_panoramio.jpg", "Merih Sezgin", "CC BY-SA 3.0")
    val KORDON_3 = commons("9/95", "%C4%B0zmir_Kordon.jpg", "raicem", "CC BY-SA 4.0")
    val KULTURPARK_1 = commons("b/b5", "View_of_the_K%C3%BClt%C3%BCrpark_park.jpg", "Ayratayrat", "CC BY-SA 4.0")
    val KULTURPARK_2 = commons("e/e4", "K%C3%BClt%C3%BCrpark%2C_September_2021.jpg", "BSRF", "CC BY-SA 4.0")
    val KULTURPARK_3 = commons("c/c3", "Pond_in_K%C3%BClt%C3%BCrpark_at_night.jpg", "BSRF", "CC BY-SA 4.0")
    val BUYUKPARK_1 = commons("a/a6", "Bornova_B%C3%BCy%C3%BCk_Park.jpg", "ToprakM", "CC BY-SA 4.0")
    val BUYUKPARK_2 = commons("f/f2", "Bornova_B%C3%BCy%C3%BCkpark.._-_panoramio.jpg", "Tutku Çetinel", "CC BY 3.0")
    val GOLET_1 = commons("5/59", "Buca_g%C3%B6let.jpg", "Samizambak", "CC BY-SA 4.0")
    val GOLET_2 = commons("5/51", "Buca_G%C3%B6let%2C_2017-04-30.jpg", "Kingbjelica", "CC BY-SA 4.0")
    val GOLET_3 = commons("3/3d", "BucaGolet11.jpg", "Chansey", "CC BY-SA 4.0")
    val INCIRALTI_1 = commons("2/2d", "Inciralt%C4%B1_Kent_Orman%C4%B1.jpg", "Michael ksk", "CC BY-SA 3.0")
    val INCIRALTI_2 = commons("5/5c", "Inciralti2.jpg", "Chansey", "CC BY-SA 4.0")
    val INCIRALTI_3 = commons("c/c1", "Cakalburnu_Lagoon_wetland_and_bird_habitat_Inciralti_Izmir_03.jpg", "Flyttblock", "CC BY-SA 4.0")
    val BOYOZ_1 = commons("7/73", "Boyoz_in_%C4%B0zmir.jpg", "BSRF", "CC BY-SA 4.0")
    val KIBRIS_1 = commons("7/71", "Kibris_Sehitleri_Caddesi.jpg", "Michael ksk", "CC BY-SA 3.0")
    val KIBRIS_2 = commons("a/ac", "K%C4%B1br%C4%B1s_Sehitleri_Caddesi.JPG", "Melankovic", "Public domain")
    val PIER_1 = commons("3/34", "Konak_Pier_2925.jpg", "Satirdan kahraman", "CC BY-SA 4.0")
    val PIER_2 = commons("4/42", "Konak_Pier_panoramic_view.jpg", "BSRF", "CC BY-SA 4.0")
    val PIER_3 = commons("d/db", "Izmir_Konak_Pier_5883.jpg", "Dosseman", "CC BY-SA 4.0")
    val AASSM_1 = commons("3/3a", "Ahmet_Adnan_Saygun_Art_Center_in_Izmir.jpg", "Enderender", "Public domain")
    val AASSM_2 = commons("f/fd", "Ahmed_Adnan_Saygun_Arts_Center.jpg", "Ilgazdoğa", "CC BY-SA 4.0")
    val MISTRAL_1 = commons("6/68", "Mistral_%C4%B0zmir.jpg", "BSRF", "CC BY-SA 4.0")
    val MISTRAL_2 = commons("d/db", "Mistral_%C4%B0zmir_Kuleleri.jpg", "BerkeKayalarr", "CC BY-SA 4.0")

    /** [dir] ve [file]: dosyanın Commons'taki klasörü ve (URL kodlu) adı. 960 px, Wikimedia'nın hazır boyutlarından biridir. */
    private fun commons(dir: String, file: String, author: String, license: String): String {
        val url = "$THUMBS$dir/$file/960px-$file"
        credits[url] = PhotoCredit(author, license, PAGES + file)
        return url
    }
}
