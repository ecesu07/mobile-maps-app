# Roam — Konum Tabanlı Sosyal Şehir Rehberi

Ege Üniversitesi Bilgisayar Mühendisliği · Mobil Programlama Dersi Projesi (2026-2027)

Kullanıcının konumuna göre yakınındaki mekanları ve etkinlikleri harita üzerinde gösterir. **Arayüz dili İngilizcedir**; koddaki açıklama satırları Türkçedir. Kullanıcılar bu yerlere yorum ve 1–5 yıldız puan bırakabilir, yeni mekan ekleyebilir ve beğendiklerini favorilere kaydedebilir.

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

### API anahtarı nerede?
- https://console.cloud.google.com → anahtarı oluşturduğunuz projeyi seçin
- **APIs & Services → Credentials** (*API'ler ve Hizmetler → Kimlik Bilgileri*). Anahtar **API Keys** bölümünde listelenir.
- **APIs & Services → Library** bölümünde **"Maps SDK for Android"** etkin olmalı. Etkin değilse harita gri görünür.
- Anahtarda **Android uygulaması kısıtlaması** varsa şunları ekleyin:
  - Paket adı: `com.ege.sehirrehberi`
  - SHA-1 parmak izi: Android Studio'da sağdaki **Gradle** paneli → *app → Tasks → android → signingReport* çalıştırılarak alınır. Alternatif olarak terminalde `./gradlew signingReport` komutu kullanılabilir.

### Java sürümü
Gradle 8.9, Java 25 ile çalışmaz. *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK* ayarını **Java 21** (ör. jbr-21 / temurin-21) yapın.

### Konum nasıl alınıyor?
Uygulama açılır açılmaz kullanıcının **gerçek GPS konumunu** alır:
1. Konum izni yoksa izin istenir.
2. Telefonun konum servisi (GPS) kapalıysa Google'ın **"Cihaz konumunu aç"** penceresi çıkar, tek dokunuşla açılır.
3. Önbellekteki eski konum yerine `getCurrentLocation` ile **taze** bir GPS konumu istenir. Beklerken haritada "Finding your location…" yazar.
4. Konum gelince harita kullanıcının üzerine kayar. Uygulama açık kaldığı sürece konum 5 saniyede bir güncellenir.

**Gerçek telefonda** bunlar kendiliğinden olur, hiçbir ayar gerekmez.

**Emülatörde** gerçek GPS donanımı yoktur. Emülatör, *Extended Controls → Location* bölümünde ne ayarlanmışsa onu "GPS konumu" olarak verir (varsayılan: Kaliforniya). Uygulamanın kodu iki durumda da aynıdır, değişen sadece konumun kaynağıdır.

> Hazır mekanlar İzmir'de olduğundan, İzmir dışındaysanız Liste ekranında mesafeler büyük görünür. Slider en sağda ("Any distance") olduğunda hepsi listelenir.

---

## 2. Hazır Hesaplar (Kontrol için)

| Kullanıcı adı | Şifre | Not |
|---|---|---|
| `demo` | `123456` | 5 mekan ekledi, 4 favorisi var |
| `ayse` | `123456` | |
| `mehmet` | `123456` | |

Giriş ekranındaki **"Use the demo account"** butonu bilgileri tek dokunuşla doldurur.

Hazır veriler (İngilizce): Bornova / Ege Üniversitesi çevresinde ve İzmir merkezde **17 mekan ve etkinlik**, 6 kategori (Café, Study space, Restaurant, Park, Concert, Exhibition) ve **34 yorum**. Uygulama ilk açılışta bunları otomatik olarak veritabanına ekler. Veritabanı sürümü 2'ye yükseltildiği için eski Türkçe veriler silinip İngilizce veriler yüklenir.

---

## 3. Tasarım: Marvie UI Kit (Dark theme)

Arayüz, Figma Community'deki **"Marvie iOS UI Kit (Dark theme)"** tasarım diline uyarlandı. Renkler kitin önizlemesinden piksel ölçümüyle alındı.

| Öğe | Seçim | Neden |
|---|---|---|
| Yazı tipi | **Inter** (`res/font`) | Kitteki temiz, modern sans-serif'e en yakın açık lisanslı yazı tipi. Türkçe harfler (İ, ı, ş, ğ) dahil |
| Zemin | `#22343C`, kartlar `#30444E` | Kitin koyu tema zemini |
| Ana renk | Nane yeşili `#3ED598` | Butonlar, seçili segment/çip, alt menü göstergesi |
| Vurgu | Mercan `#FF565E`, sarı `#FFC542`, mor `#755FE2` | Kapak alanı, favori, istatistik kutuları, etkinlik |
| Kategoriler | Turuncu, mavi, mercan, nane, mor, sarı | Kitin vurgu renklerinden; pin ve etiketlerde |

- **Yalnızca koyu tema:** Kit tek temalı olduğu için uygulama her zaman koyu açılır (`values/themes.xml`). Eski açık/koyu anahtarı kaldırıldı.
- **Şekiller:** Hap yerine "squircle" (yumuşak köşeli kare): butonlar ve alanlar 14dp, renkli kutular 22dp, kartlar 24dp, fotoğraflar 18dp.
- **Renkli kutular (tile):** Detaydaki puan / yorum / mesafe ve profildeki istatistikler sarı, mercan ve nane renkli kutularda.
- **Alt menü:** Kenarlardan boşluklu, yuvarlak köşeli koyu kutu; yalnızca simgeler, seçili simge nane yeşili dairede.
- **Segment kontrolleri:** Giriş/Kayıt, sıralama ve profil sekmeleri koyu kızak içinde nane yeşili seçili kutu (`Roam.Segment`).
- **Formlar:** Çerçevesiz, koyu dolgulu metin alanları; fotoğraf eklemek için kesikli çerçeveli "ekle" kutusu.
- **Giriş ekranı:** Mercan kapak alanı, yarı saydam döndürülmüş kareler (`art_marvie_hero.xml`), beyaz logo kutusu.
- **Harita:** `res/raw/map_style_dark.json` ile Google haritası aynı palete boyanır; pinler koyu kart çerçeveli (`MarkerIconFactory`).

## 4. Gereksinim Kontrol Listesi

| # | Hocanın istediği | Karşılandığı yer |
|---|---|---|
| 1 | Konum tabanlı şehir rehberi, yorum ve puan | Tüm uygulama |
| 2 | Google Maps SDK + GPS konum servisleri | `ExploreMapFragment`, `AddPlaceFragment`, `LocationTracker` (FusedLocationProvider) |
| 3.1 | **AuthScreen**: kayıt ve kullanıcı adı/şifre ile giriş | `ui/auth/AuthFragment` |
| 3.2 | **ExploreMapScreen**: GPS merkezli harita, kategoriye göre farklı pinler, üstte filtre çipleri ve arama, altta özet kart | `ui/explore/ExploreMapFragment`, `MarkerIconFactory` |
| 3.3 | **PlaceDetailScreen**: fotoğraflar, ortalama puan, saatler, adres, "Yol Tarifi Al", yorumlar, 1–5 yıldız ekleme | `ui/detail/PlaceDetailFragment`, `ReviewDialogFragment` |
| 3.4 | **AddPlaceScreen**: + butonu, haritadan nokta seçme veya "Mevcut Konumumu Kullan", fotoğraf, kategori, açıklama | `ui/addplace/AddPlaceFragment` |
| 3.5 | **SavedPlacesScreen**: favoriler çevrimdışı görünür, kendi eklenen noktalar yönetilir | `ui/saved/SavedPlacesFragment` (Room) |
| 4 | Back-end veya ArrayList | **Room (SQLite)**: kalıcı, ArrayList'ten daha güçlü |
| 5 | Hazır kullanıcı, mekan ve etkinlikler | `data/local/SeedData.kt` |
| 6 | Ek özellik | Aşağıdaki "Ek Özellikler" bölümü |
| 7 | Tasarım ve farklı widget'lar | Aşağıdaki "Kullanılan Widget'lar" bölümü |
| 8 | En az 5 ekran | 5 zorunlu ekran + Yakınımdakiler listesi + yorum penceresi + açılış ekranı |
| 9 | Ekran döndürmeden etkilenmeme | ViewModel + `layout-land` + `values-land` (aşağıda açıklandı) |
| 10 | RecyclerView | Mekan listeleri, yorumlar, fotoğraf önizlemeleri, ViewPager2 galeri |
| 11 | Örtülü intent ile harici uygulamalarla veri paylaşımı | `util/IntentUtils.kt`: Yol tarifi (Google Maps), Paylaş (WhatsApp vb.), Ara (Telefon), Web (Tarayıcı), Takvime Ekle (Takvim), Fotoğraf seçici |

### Ek Özellikler
- **Yakınımdakiler listesi:** Slider ile 1–50 km yarıçap filtresi. Mesafe, puan veya ada göre sıralama.
- **Haritaya uzun basma:** Uzun basılan noktaya doğrudan mekan ekleme ekranı açılır.
- **Otomatik adres bulma:** Seçilen koordinattan açık adres bulunur (Geocoder).
- **Puan dağılımı:** Her mekan için 5★…1★ oranları çubuk grafikle gösterilir.
- **Etkinlik desteği:** Konser ve sergiler için tarih/saat seçimi ve "Takvime Ekle".
- **Düzenleme ve silme:** Sadece mekanı ekleyen kullanıcı yapabilir.
- **Tek yorum kuralı:** Bir kullanıcı bir mekana tek yorum yapar. Tekrar yazarsa eski yorum güncellenir.
- **Güvenlik:** Şifreler SHA-256 özeti (hash) olarak saklanır.
- **Açılış ekranı:** Android 12+ SplashScreen API ile.

### Kullanılan Widget'lar
MaterialToolbar, CollapsingToolbarLayout, MaterialButtonToggleGroup (giriş/kayıt seçici), AppBarLayout, CoordinatorLayout, ConstraintLayout, BottomNavigationView, FloatingActionButton, ExtendedFloatingActionButton, SearchView, ChipGroup/Chip, MaterialCardView, RecyclerView, ViewPager2, TabLayout (sekme + sayfa noktaları), RatingBar, Slider, MaterialButtonToggleGroup, MaterialSwitch, TextInputLayout (Outlined, password toggle, counter, helper text), simgeli seçim çipleri, MaterialDatePicker, MaterialTimePicker, MaterialAlertDialog, DialogFragment, PopupMenu, Snackbar, Toast, CircularProgressIndicator, LinearProgressIndicator, ShapeableImageView, NestedScrollView, HorizontalScrollView.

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
│   ├── local                 AppDatabase, DAO'lar, TypeConverter'lar, SeedData
│   └── repository            AuthRepository, PlaceRepository, SessionManager, LocationTracker
├── ui
│   ├── auth                  1. Giriş / Kayıt
│   ├── explore               2. Harita (ana ekran)
│   ├── detail                3. Detay + yorum penceresi
│   ├── addplace              4. Mekan ekleme / düzenleme
│   ├── saved                 5. Kaydedilenler ve Profil
│   ├── list                  Ek: Yakınımdakiler listesi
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
Açılışta izin istenir (`RequestMultiplePermissions`). GPS kapalıysa `SettingsClient.checkLocationSettings()` sistemin "Konumu aç" penceresini gösterir (`ResolvableApiException`). Ardından `getCurrentLocation()` ile taze bir konum alınır. Sonrasında `requestLocationUpdates()` ile 5 saniyede bir ya da 10 metre hareket edince güncellenir. Uygulama arka plana geçince (`onStop`) pil tasarrufu için durdurulur. İzin çalışma anında `RequestMultiplePermissions` ile istenir.

**S: Neden ArrayList yerine Room?**
ArrayList bellekte tutulur ve uygulama kapanınca silinir. Room ise SQLite'a yazar. Bu sayede eklenen mekanlar kalıcı olur ve favoriler internetsiz görüntülenir.

**S: Ortalama puan nasıl hesaplanıyor?**
SQL içinde `AVG(r.rating)` ile hesaplanıyor (`Daos.kt` → `PLACE_WITH_STATS`). Sorgu `Flow` döndüğü için yorum eklenince ekran kendiliğinden güncellenir.

**S: Pinler neden farklı?**
`MarkerIconFactory`, Canvas üzerine kategori renginde yuvarlak köşeli bir kare, beyaz bir piktogram ve altına sivri bir uç çizer. Sonra bunu `BitmapDescriptor`'a çevirir. Seçili pinde karenin yanına mekan adı da yazılır. Normal ikonlar bir kez çizilip önbellekte tutulur.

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

---

## 8. Teslim

- Proje klasörü ve rapor zip'lenir. Dosya adı numaraların alt çizgiyle birleşimidir, örnek: `05180000650_05180000888.zip`
- EgeDers'e yüklenir.
- Zip'lemeden önce `build` ve `.gradle` klasörlerini silin. Dosya küçülür.
- **`local.properties` dosyasını zip'e koymayın.** API anahtarınız içinde.
