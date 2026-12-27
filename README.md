# Social City — Konum Tabanlı Sosyal Şehir Rehberi

Ege Üniversitesi Bilgisayar Mühendisliği · Mobil Programlama Dersi Projesi (2026-2027)

Kullanıcının konumuna göre yakınındaki mekanları ve etkinlikleri harita üzerinde gösterir. **Arayüz Türkçe ve İngilizcedir**: Profil sekmesindeki **Ayarlar**dan seçilir; seçilmediyse telefonun dili kullanılır (`values-tr/strings.xml`). Aynı yerden **Koyu / Açık (beyaz) tema** da seçilir. Koddaki açıklama satırları Türkçedir. Kullanıcılar bu yerlere yorum ve 1–5 yıldız puan bırakabilir, yeni mekan ekleyebilir ve beğendiklerini favorilere kaydedebilir.

---

## 1. Kurulum (ilk açılış)

1. **Android Studio Ladybug (2024.2) veya daha yeni** bir sürümle `SehirRehberi` klasörünü açın (*File → Open*).
2. Gradle senkronizasyonu kendiliğinden başlar ve kütüphaneleri indirir. İlk seferde birkaç dakika sürebilir.
3. **Google Maps API anahtarını ekleyin:**
   - Proje kök klasöründeki `local.properties` dosyasını açın. Android Studio bu dosyayı kendisi oluşturur.
   - En alta şu satırı ekleyin:
     ```
     MAPS_API_KEY=AIzaSy...sizin_anahtarınız
     ```
   - *File → Sync Project with Gradle Files* ile senkronize edin.
4. Emülatörde veya telefonda çalıştırın (▶).

### Java sürümü
Gradle 8.9, Java 25 ile çalışmaz. *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK* ayarını **Java 21** (ör. jbr-21 / temurin-21) yapın.

### Konum nasıl alınıyor?
Uygulama açılır açılmaz kullanıcının **gerçek GPS konumunu** alır:
1. Konum izni yoksa izin istenir.
2. Telefonun konum servisi (GPS) kapalıysa Google'ın **"Cihaz konumunu aç"** penceresi çıkar, tek dokunuşla açılır.
3. Önbellekteki eski konum yerine `getCurrentLocation` ile **taze** bir GPS konumu istenir. Beklerken haritada "Finding your location…" yazar.
4. Konum gelince harita kullanıcının üzerine kayar. Harita açıkken konum 5 saniyede bir, diğer ekranlarda pil tasarrufu için dakikada bir ve GPS kullanmadan güncellenir.

**Gerçek telefonda** bunlar kendiliğinden olur, hiçbir ayar gerekmez.

**Emülatörde** gerçek GPS donanımı yoktur. Emülatör, *Extended Controls → Location* bölümünde ne ayarlanmışsa onu "GPS konumu" olarak verir (varsayılan: Kaliforniya). Uygulamanın kodu iki durumda da aynıdır, değişen sadece konumun kaynağıdır.

> Hazır mekanlar İzmir'de olduğundan, İzmir dışındaysanız Liste ekranında mesafeler büyük görünür. Haritada mesafe "Sınırsız" seçiliyken tüm mekanlar görünür.

---

## 2. Hazır Hesaplar (Kontrol için)

| Kullanıcı adı | Şifre | Not |
|---|---|---|
| `elif` | `123456` | Elif Demir · 5 mekan ekledi, 4 favorisi var |
| `ayse` | `123456` | Ayşe Yılmaz · 11 mekan |
| `mehmet` | `123456` | Mehmet Kaya · 11 mekan |

Kişiler örnektir, gerçek birine ait değildir.

Hazır veriler: Konak, Alsancak, Bornova, Buca ve Balçova'dan **23 gerçek mekan ve 4 gerçek etkinlik**, 8 kategori (Tarihî yer, Müze, Kafe, Çalışma Alanı, Restoran, Park ve sahil, Konser, Sergi) ve **42 örnek yorum**. Uygulama ilk açılışta bunları otomatik olarak veritabanına ekler.

- **Dil:** Hazır mekan adları, açıklamalar ve yorumlar her iki dilde tanımlıdır. Ayarlar'dan dil değişince bunlar da yeni dile çevrilir (kullanıcının kendi eklediği veya düzenlediği metinlere dokunulmaz).
- **Gerçek olanlar:** Mekan bilgileri, konumlar ve fotoğraflar. Kaynaklar, fotoğrafçılar ve lisanslar `KAYNAKLAR.md` dosyasındadır.
- **Örnek olanlar:** Yorumlar ve puanlar. Gerçek kişilere ait değildir; bu yüzden özel işletmelere (Dostlar Fırını, Konak Pier) hazır yorum eklenmemiştir.
- **Fotoğraflar** ilk gösterimde internetten indirilir, sonra önbellekten açılır.
- **Etkinlik tarihleri gerçektir** (Ocak–Şubat 2027). Günü geçen etkinlikte "Sona erdi" yazar; yenileri `SeedData.kt` içindeki `PLACES` listesinin sonuna eklenir.
- **Yorumları** ayse ve mehmet yazmıştır; elif'in yorumu yoktur, böylece onun hesabıyla her mekanda "Yorum yaz" ile başlanabilir.
- Veritabanı sürümü 6: sürüm 4 ve 5'ten gelirken veriler korunur (`MIGRATION_4_5`, `MIGRATION_5_6`; sonuncusu eski `demo` hesabını `elif`e çevirir); daha eski sürümler silinip yeniden yüklenir.

---

## 3. Tasarım: "Aqua" arayüzü

Turkuazdan beyaza açılan gradyan zemin üzerinde beyaz haplar, büyük yuvarlak köşeli fotoğraflar, dik ve sade başlıklar ve pembeden turkuaza geçişli ana butonlar. Tüm renkler `values/colors.xml` (açık) ve `values-night/colors.xml` (koyu) dosyalarında aynı isimlerle durur.

| Öğe | Seçim | Nerede |
|---|---|---|
| Zemin | `#B4EEF6` → `#F4FBFD` gradyan + turkuaz ışık lekeleri | `drawable/bg_screen.xml` |
| Başlık yazı tipi | **Figtree** semibold (SIL OFL) | `font/figtree_semibold.ttf` |
| Metin yazı tipi | **Figtree** regular / medium (SIL OFL) | `font/figtree_*.ttf` |
| Kapak yazısı (vitrin, detay, giriş) | **Figtree** extrabold (SIL OFL) | `font/figtree_extrabold.ttf` |
| Ana buton, seçili öğe | Açık temada pembe–turkuaz geçiş ve turkuaz, koyu temada beyaz | `@drawable/bg_button_gradient`, `@color/action` |
| Vurgu | Turkuaz `#0B7F93` (koyu temada `#6FE3F0`) | `@color/accent` |
| Kategoriler | Kahve, mürdüm, turuncu, mavi, mercan, yeşil, mor, hardal | `Category.kt` ve `colors.xml` (`cat_*`) |

- **Tema:** Uygulama koyu, sinema havasında temayla açılır; Ayarlar'dan açık temaya geçilebilir.
- **Şekiller:** Butonlar, çipler ve arama kutusu tam hap; afişler 16dp, kartlar 30dp.
- **Alt menü:** İçeriğin üzerinde yüzen cam hap; yalnızca simgeler, seçili olan dolu ve koyu. Ortadaki geçişli "+" butonu her sekmeden mekan ekleme ekranını açar. Listeler `@dimen/nav_clearance` kadar alt boşluk bırakır.
- **Mekan kartı:** Film afişi gibi dikey (2:3) fotoğraf, sağ üstte kalp, altında ad ve "★ 4,8 • 350 m • Açık" satırı (`item_poster.xml`, `PosterAdapter`). Mekanlar ve Profil aynı kartı kullanır; Kaydedilenler tek sütunda büyük yatay fotoğraflı kartlarla gösterilir (`item_saved.xml`, `SavedAdapter`).
- **Detay ve profil:** Detayda ekranı kaplayan fotoğraf zemine erir (`bg_hero_fade`), ortada büyük başlık; altında cam şerit içinde üç istatistik ve yan yana cam butonlar.
- **Giriş ekranı:** Yavaşça değişen İzmir fotoğrafları üzerinde film afişi gibi büyük "SOCIAL CITY" yazısı (`CoverSlideshow`), form ve açılış animasyonu. İnternet yoksa şehir illüstrasyonu görünür.
- **Harita:** `res/raw/map_style_light.json` / `map_style_dark.json`; pinler beyaz halkalı daire (`MarkerIconFactory`).

## 4. Gereksinim Kontrol Listesi

| # | Gereksinim | Karşılandığı yer |
|---|---|---|
| 1 | Konum tabanlı şehir rehberi, yorum ve puan | Tüm uygulama |
| 2 | Google Maps SDK + GPS konum servisleri | `ExploreMapFragment`, `AddPlaceFragment`, `LocationTracker` (FusedLocationProvider) |
| 3.1 | **AuthScreen**: kayıt ve kullanıcı adı/şifre ile giriş; kullanıcının kendi konumunu paylaşabilmesi | `ui/auth/AuthFragment`; haritadaki **Konumumu paylaş** butonu (`IntentUtils.shareMyLocation`) |
| 3.2 | **ExploreMapScreen**: GPS merkezli harita, kategoriye göre farklı pinler, üstte filtre çipleri ve arama, altta özet kart | `ui/explore/ExploreMapFragment`, `MarkerIconFactory` |
| 3.3 | **PlaceDetailScreen**: fotoğraflar, ortalama puan, saatler, adres, "Yol Tarifi Al", yorumlar, 1–5 yıldız ekleme | `ui/detail/PlaceDetailFragment`, `ReviewDialogFragment` |
| 3.4 | **AddPlaceScreen**: + butonu, haritadan nokta seçme veya "Mevcut Konumumu Kullan", fotoğraf, kategori, açıklama | `ui/addplace/AddPlaceFragment` |
| 3.5 | **SavedPlacesScreen**: favoriler çevrimdışı görünür, kendi eklenen noktalar yönetilir | `ui/saved/SavedPlacesFragment` (favoriler) ve `ui/profile/ProfileFragment` (eklenen noktalar), Room |
| 4 | Back-end veya ArrayList | **Room (SQLite)**: kalıcı, ArrayList'ten daha güçlü |
| 5 | Hazır kullanıcı, mekan ve etkinlikler | `data/local/SeedData.kt` |
| 6 | Ek özellik | Aşağıdaki "Ek Özellikler" bölümü |
| 7 | Tasarım ve farklı widget'lar | Aşağıdaki "Kullanılan Widget'lar" bölümü |
| 8 | En az 5 ekran | 5 zorunlu ekran + Mekanlar listesi + Profil + yorum paneli + açılış ekranı |
| 9 | Ekran döndürmeden etkilenmeme | ViewModel + `layout-land` + `values-land` (aşağıda açıklandı) |
| 10 | RecyclerView | Mekan listeleri, yorumlar, fotoğraf önizlemeleri, ViewPager2 galeri |
| 11 | Örtülü intent ile harici uygulamalarla veri paylaşımı | `util/IntentUtils.kt`: Yol tarifi (Google Maps), Konumumu paylaş, Mekanı paylaş (WhatsApp vb.), Ara (Telefon), Web (Tarayıcı), Takvime Ekle (Takvim), Fotoğraf seçici |

### Ek Özellikler
- **Mekanlar listesi:** Tüm mekanlar size olan mesafeleriyle listelenir; arama, kategori çipleri ve en yakın, en yüksek puan veya A–Z (Türkçe alfabe) sıralaması vardır. Seçim değişince liste en baştan gösterilir.
- **Vitrin:** Mekanlar ekranının üstünde kendi kendine değişen tam genişlikte fotoğraflar (`HeroAdapter`, ViewPager2); altında kategoriler, rakamlı "İzmir'in en beğenilen 10'u", yaklaşan etkinlikler ve en yakınlar (`ShowcaseAdapter`, `ConcatAdapter`). "Tümünü gör" o bölümü listede açar; geri tuşu veya çipteki çarpı kapatır.
- **Şu an açık:** Saatleri bilinen mekanlarda "Açık · Kapanış 19:00" / "Kapalı · Yarın 09:00" yazar; haritada ve listede filtresi vardır. Saatler Türkiye saatine göre `OpeningHours` ile hesaplanır, resmî tatiller hesaba katılmaz. Saati bilinmeyen mekanda durum gösterilmez.
- **Saat seçimi:** Mekan eklerken çalışma saati yazılmaz, seçilir: Bilmiyorum, Saat seç (gün + açılış/kapanış), 7/24 açık, Açık alan. Hafta sonu gibi farklı saatli günler ayrı eklenir (`HoursForm`, `MaterialTimePicker`).
- **Pin kümeleme:** Uzaklaşınca yakın pinler sayılı bir dairede toplanır, yakınlaşınca dağılır; aynı noktadaki konserler liste olarak açılır (`MapClusters.kt`).
- **Fotoğraf geçişi ve tam ekran:** Karttaki fotoğraf büyüyerek detaya dönüşür (`PhotoTransition.kt`); detayda fotoğrafa dokununca tam ekran açılır, iki parmakla veya çift dokunuşla yakınlaşır (`PhotoViewerDialog`, `ZoomImageView`). Yüklenirken parlayan zemin görünür (`ShimmerDrawable`).
- **Haritada "çevre" sınırı:** Haritanın üstündeki **Mesafe** butonundan 500 m – 20 km seçilir. Kullanıcının etrafına o yarıçapta bir daire çizilir, dışındaki mekanlar gizlenir ve harita daireyi tam gösterecek şekilde yakınlaşır/uzaklaşır. Seçim kaydedilir. "Sınırsız" seçiliyken hepsi görünür.
- **Konumumu paylaş:** Haritadaki butonla anlık GPS konumu Google Maps linki olarak WhatsApp, SMS vb. ile gönderilir.
- **Ayarlar paneli (BottomSheet):** Profil sekmesindeki Ayarlar butonu. **Tema:** Koyu / Açık. **Dil:** Türkçe / English. Değişiklik anında uygulanır, panel açık kalır.
- **İki dil:** Türkçe ve İngilizce arayüz; tarih ve sayı biçimleri de seçilen dile göre (ör. "30 Ara 2026 Çar 21:00", "4,7").
- **İki tema:** Renkler `values/colors.xml` (açık) ve `values-night/colors.xml` (koyu) arasında aynı isimlerle değişir; harita stili de temaya göre seçilir.
- **Haritada mekan adları:** Yakınlaşınca (zoom ≥ 15) her pinin altında mekanın adı yazar; uzaktayken kalabalık olmasın diye gizlenir.
- **Ekleyen kullanıcı:** Detay ekranında ve haritadaki özet kartta mekanı kimin eklediği gösterilir ("Ayşe Yılmaz ekledi" / "Sen ekledin").
- **Animasyonlu açılış ekranı:** Android 12+ SplashScreen API; turkuaz daire içinde düşüp yerine oturan pin, çıkışta büyüyerek kaybolma. İlk açılışta hazır veriler yüklenene kadar bekler. Uygulama simgesi de aynı tasarımda (Android 13 tematik simge desteğiyle).
- **Giriş ekranı:** Yavaşça değişen İzmir fotoğrafları üzerinde film afişi gibi büyük "SOCIAL CITY" yazısı (`CoverSlideshow`), form ve açılış animasyonu. İnternet yoksa şehir illüstrasyonu görünür.
- **Fare tekerleğiyle yakınlaştırma:** Emülatörde veya fare bağlı cihazda tekerlek, imlecin olduğu noktaya doğru yakınlaştırır/uzaklaştırır (`WheelZoomLayout`; Keşfet ve Mekan Ekle haritaları).
- **Haritaya uzun basma:** Uzun basılan noktaya doğrudan mekan ekleme ekranı açılır.
- **Otomatik adres bulma:** Seçilen koordinattan açık adres bulunur (Geocoder); pin her taşındığında adres yenilenir.
- **Puan dağılımı:** Her mekan için 5★…1★ oranları çubuk grafikle gösterilir.
- **Etkinlik desteği:** Konser ve sergiler için tarih/saat seçimi ve "Takvime Ekle".
- **Düzenleme ve silme:** Sadece mekanı ekleyen kullanıcı yapabilir. Kural hem arayüzde (butonlar sadece sahibine görünür) hem veri katmanında (`PlaceRepository`, veritabanındaki sahibe bakarak) uygulanır.
- **Tek yorum kuralı:** Bir kullanıcı bir mekana tek yorum yapar. Tekrar yazarsa eski yorum güncellenir.
- **Hız:** Listeler fotoğrafın küçük boyunu indirir, detay önce onu gösterip büyüğünü üstüne getirir; zayıf internette 15 sn beklenir, bağlantı gelince devam edilir. Süzme ve sıralama arka planda yapılır, harita ve liste tek veritabanı sorgusunu paylaşır, pin görselleri önbellektedir. Keşfet haritası sekme değişince kapanmaz (`RetainedMap`). Eklenen fotoğraflar 1600 px'e küçültülür. **Release** derlemesinde R8 açıktır: *Build → Select Build Variant → release*.
- **Güvenlik:** Şifreler SHA-256 özeti (hash) olarak saklanır.
- **Açılış ekranı:** Android 12+ SplashScreen API ile.

### Kullanılan Widget'lar
- **Düzen:** CoordinatorLayout, AppBarLayout, CollapsingToolbarLayout, ConstraintLayout, NestedScrollView, HorizontalScrollView
- **Gezinme:** BottomNavigationView, MaterialToolbar, BottomSheet (Ayarlar ve yorum panelleri)
- **Liste ve galeri:** RecyclerView (ListAdapter + DiffUtil), ViewPager2 (fotoğraf galerisi)
- **Harita:** MapView ve SupportMapFragment (Google Maps), özel pin bitmap'leri, Circle (mesafe dairesi)
- **Girdi:** TextInputLayout (şifre göster/gizle, karakter sayacı, yardım metni), SearchView, ChipGroup / Chip (kategori filtresi ve seçimi), RadioGroup segment seçiciler (giriş/kayıt, tema, dil), RatingBar (ortalama puan), MaterialDatePicker, MaterialTimePicker, Android Photo Picker
- **Butonlar:** MaterialButton, FloatingActionButton, ImageButton
- **Geri bildirim:** MaterialAlertDialog, PopupMenu (mesafe ve sıralama seçimi, kart menüleri), Snackbar, Toast, CircularProgressIndicator, LinearProgressIndicator (puan dağılımı)
- **Görsel:** MaterialCardView, ShapeableImageView, Glide ile fotoğraf yükleme
---

## 5. Mimari

```
MVVM (Model – View – ViewModel)

 Fragment (View)  ──gözlemler──▶  ViewModel  ──çağırır──▶  Repository  ──▶  Room DAO  ──▶  SQLite
      ▲                              │                         │
      └──────── LiveData ◀───────────┘                         └──▶ FusedLocationProvider (GPS)
```

- **Tek Activity + Navigation Component:** Tüm ekranlar Fragment'tır (`res/navigation/nav_graph.xml`).
- **ViewModel:** Ekran durumu döndürmede korunur.
- **Repository:** Veri kaynağını soyutlar. ViewModel, DAO'yu doğrudan görmez.
- **Room + Flow:** Veritabanı değişince ekran kendiliğinden güncellenir. Örneğin yorum eklenince ortalama puan hemen değişir.
- **Basit DI:** `SehirRehberiApp` sınıfı veritabanı ve repository'leri bir kez oluşturur.

### Klasör yapısı
```
com.ege.sehirrehberi
├── SehirRehberiApp.kt        Uygulama sınıfı (DI + hazır veri)
├── MainActivity.kt           Tek Activity, alt menü, GPS başlat/durdur
├── data
│   ├── model                 Category (enum), Entities (User, Place, Review, Favorite)
│   ├── local                 AppDatabase, DAO'lar, TypeConverter'lar, SeedData, SeedPhotos
│   └── repository            AuthRepository, PlaceRepository, SessionManager, LocationTracker
├── ui
│   ├── auth                  1. Giriş / Kayıt
│   ├── explore               2. Harita (ana ekran)
│   ├── detail                3. Detay + yorum penceresi
│   ├── addplace              4. Mekan ekleme / düzenleme
│   ├── saved                 5. Kaydedilenler
│   ├── profile               Ek: Profil, eklenen mekanlar, Ayarlar paneli
│   ├── list                  Ek: Mekanlar listesi
│   └── common                Ortak adapter, filtre, ViewModel yardımcıları
└── util                      IntentUtils (örtülü intent), MarkerIconFactory, uzantılar
```

---

## 6. Ekran Döndürme Nasıl Çözüldü?

`AndroidManifest.xml` içinde **`configChanges` kullanılmadı**. Döndürmede Activity gerçekten yeniden oluşur. Veriler şu yollarla korunur:

| Korunan veri | Yöntem |
|---|---|
| Arama metni, seçili kategori, seçili pin, harita kamerası | `ExploreViewModel` |
| Giriş/Kayıt modu, hata mesajları | `AuthViewModel` |
| Seçilen konum, fotoğraflar, kategori, etkinlik tarihi | `AddPlaceViewModel` |
| Form alanlarındaki yazılar | EditText'lerin `id`'si olduğu için Android kendisi saklar |
| Açık yorum penceresi | `DialogFragment` (normal AlertDialog döndürmede kaybolur) |
| Tarih/saat seçici | Fragment etiketiyle bulunup dinleyiciler yeniden bağlanır |
| Navigasyon geçmişi | NavController kendi durumunu kaydeder |

Yatay düzen için: `layout-land/fragment_auth.xml` (illüstrasyon solda, form sağda) ve `values-land/dimens.xml` (detay fotoğrafı ile mekan ekleme haritası daha alçak).

---

## 7. Kontrolde Sorulabilecek Sorular (çalışma notu)

**S: Örtülü (implicit) intent ile açık (explicit) intent arasındaki fark nedir?**
Açık intent hangi sınıfın açılacağını belirtir. Örtülü intent ise sadece eylemi (`ACTION_VIEW`, `ACTION_SEND`) ve veriyi verir; işi yapabilen uygulamayı Android seçer. Bkz. `IntentUtils.kt`.

**S: Konum nasıl alınıyor?**
Açılışta izin istenir (`RequestMultiplePermissions`). GPS kapalıysa `SettingsClient.checkLocationSettings()` sistemin "Konumu aç" penceresini gösterir (`ResolvableApiException`). Ardından `getCurrentLocation()` ile taze bir konum alınır. Sonrasında `requestLocationUpdates()` ile harita açıkken 5 saniyede bir (en az 10 metre hareket edince), diğer ekranlarda dakikada bir güncellenir (`LocationTracker.setPrecise`). Uygulama arka plana geçince (`onStop`) pil tasarrufu için durdurulur. İzin çalışma anında `RequestMultiplePermissions` ile istenir.

**S: Neden ArrayList yerine Room?**
ArrayList bellekte tutulur ve uygulama kapanınca silinir. Room ise SQLite'a yazar. Bu sayede eklenen mekanlar kalıcı olur ve favoriler internetsiz görüntülenir.

**S: Ortalama puan nasıl hesaplanıyor?**
SQL içinde `AVG(r.rating)` ile hesaplanıyor (`Daos.kt` → `PLACE_WITH_STATS`). Sorgu `Flow` döndüğü için yorum eklenince ekran kendiliğinden güncellenir.

**S: Pinler neden farklı?**
`MarkerIconFactory`, Canvas üzerine beyaz halkalı, kategori renginde bir daire, beyaz bir piktogram ve altına sivri bir uç çizer. Sonra bunu `BitmapDescriptor`'a çevirir. Seçili pinde dairenin yanına mekan adı da yazılır. Normal ikonlar bir kez çizilip önbellekte tutulur.

**S: Harita neden farklı renkte?**
`GoogleMap.setMapStyle(MapStyleOptions.loadRawResourceStyle(...))` ile `res/raw` içindeki JSON stil dosyası uygulanır. Bu dosya deniz, kara, yol ve park renklerini belirler.

**S: RecyclerView'da DiffUtil ne işe yarar?**
Eski ve yeni listeyi karşılaştırır, sadece değişen satırları günceller. Bu hem daha hızlıdır hem de animasyonlu çalışır.

**S: Fotoğraflar nasıl saklanıyor?**
Photo Picker'dan gelen URI'ler geçici izinlidir. Bu yüzden fotoğraf `filesDir/photos` klasörüne kopyalanır ve dosya yolu veritabanına yazılır (`PlaceRepository.copyPhotoToInternal`).

**S: Şifre nasıl saklanıyor?**
Kullanıcı adı "tuz" olarak eklenir, SHA-256 özeti alınır ve sadece bu özet saklanır (`PasswordHasher.kt`).

**S: ViewModel neden döndürmede yok olmaz?**
ViewModel, Activity/Fragment'ın `ViewModelStore`'unda tutulur. Döndürme gibi yapılandırma değişikliklerinde bu depo korunur. Sadece ekran gerçekten kapanınca (`onCleared`) silinir.
