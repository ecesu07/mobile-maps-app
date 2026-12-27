package com.ege.sehirrehberi.ui.list

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.repository.LocationTracker
import com.ege.sehirrehberi.data.repository.PlaceRepository
import com.ege.sehirrehberi.ui.common.PlaceFilter
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.app
import com.ege.sehirrehberi.ui.common.minuteTicker
import com.ege.sehirrehberi.util.distanceTo
import com.ege.sehirrehberi.util.isOpen
import com.ege.sehirrehberi.util.isPastEvent
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "Mekanlar" listesi: Tüm mekanlar; arama, kategori ve "Şu an açık" ile süzülür, mesafe / puan / ada göre sıralanır.
 */
class NearbyListViewModel(
    private val repo: PlaceRepository,
    tracker: LocationTracker,
    private val userId: Long
) : ViewModel() {

    enum class Sort { DISTANCE, RATING, NAME }

    /** Vitrindeki "Tümünü gör" ile açılan bölüm. Kendi sırası vardır (tarih / uzaklık / puan). */
    enum class Section(@StringRes val titleRes: Int) {
        EVENTS(R.string.showcase_events), NEAREST(R.string.showcase_nearest), TOP(R.string.showcase_top)
    }

    /** Kullanıcının seçimleri. [labels]: kategorilerin ekrandaki adları (arama bunları da tarar). */
    data class Options(
        val query: String = "",
        val category: Category? = null,
        val openNow: Boolean = false,
        val sort: Sort = Sort.RATING,
        val section: Section? = null,
        val labels: Map<Category, String> = emptyMap()
    )

    private val _options = MutableStateFlow(Options())
    val options: Options get() = _options.value

    fun setQuery(q: String) = _options.update { it.copy(query = q) }
    fun setCategory(c: Category?) = _options.update { it.copy(category = c, section = null) } // Kategori seçmek bölümü kapatır
    fun setSection(s: Section?) = _options.update { it.copy(section = s) }
    fun setOpenNow(on: Boolean) = _options.update { it.copy(openNow = on) }
    fun setSort(s: Sort) = _options.update { it.copy(sort = s) }
    fun setCategoryLabels(labels: Map<Category, String>) = _options.update { it.copy(labels = labels) }

    /** Konum bilinmiyor mu? (Ekranda bilgi mesajı göstermek için) */
    val hasLocation: LiveData<Boolean> = tracker.location.map { it != null }

    /** Tüm mekanlar, uzaklık ve açık/kapalı durumuyla (dakikada bir ve konum değişince yenilenir). */
    private val all = combine(
        repo.observeAll(userId),
        tracker.location.asFlow(), // LiveData -> Flow (başlangıç değeri null olduğu için hemen yayar)
        minuteTicker()
    ) { places, loc, _ -> places.map { PlaceItem(it, loc?.distanceTo(it.place)) } }

    /** Süzülmüş liste ve hangi seçimlere göre hazırlandığı. */
    data class Listing(val places: List<PlaceItem>, val options: Options)

    val items: LiveData<Listing> = combine(all, _options) { places, o ->
        val list = (o.section?.let { inSection(places, it) } ?: places)
            .filter { p -> PlaceFilter.matches(p.data, o.query, o.category) { c -> o.labels[c].orEmpty() } }
            .filter { !o.openNow || it.status?.isOpen == true }
        if (o.section != null) return@combine Listing(list, o) // Bölüm zaten sıralı gelir
        val sorted = when (o.sort) {
            Sort.DISTANCE -> list.sortedBy { it.distanceMeters ?: Float.MAX_VALUE }
            Sort.RATING -> list.sortedWith(
                compareByDescending<PlaceItem> { it.data.avgRating }.thenByDescending { it.data.reviewCount }
            )
            // Alfabetik: Türkçe sıralama kuralıyla (Ç, Ğ, İ, Ö, Ş, Ü doğru yerde; büyük/küçük harf fark etmez)
            Sort.NAME -> list.sortedWith(compareBy(TURKISH_ORDER) { it.data.place.name })
        }
        Listing(sorted, o)
    }.distinctUntilChanged().flowOn(Dispatchers.Default).asLiveData() // Süzme ve sıralama arka planda

    /** Listenin üstündeki vitrin ve sıralar; arama veya filtre varken null (gizli). */
    val showcase: LiveData<Showcase?> = combine(all, _options) { places, o ->
        if (o.query.isNotBlank() || o.category != null || o.openNow || o.section != null) return@combine null
        val top = inSection(places, Section.TOP)
        val events = inSection(places, Section.EVENTS)
        Showcase(
            // Fotoğrafı olan en beğenilenler; araya ilk etkinlik girer
            hero = top.withPhoto().take(HERO_SIZE).toMutableList().apply {
                events.withPhoto().firstOrNull()?.let { add(minOf(1, size), it) }
            },
            top = top.take(TOP_SIZE),
            events = events.take(ROW_SIZE),
            nearest = inSection(places, Section.NEAREST).take(ROW_SIZE)
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default).asLiveData()

    /** Vitrinde en son görünen sayfa (detaydan dönünce aynı yerden devam eder). */
    var heroPage = 0

    fun toggleFavorite(item: PlaceItem) {
        viewModelScope.launch { repo.setFavorite(userId, item.id, !item.data.isFavorite) }
    }

    private fun List<PlaceItem>.withPhoto() = filter { it.data.place.photos.isNotEmpty() }

    private fun inSection(places: List<PlaceItem>, section: Section): List<PlaceItem> = when (section) {
        Section.EVENTS -> places
            .filter { p -> p.data.place.eventTime?.let { !it.isPastEvent() } == true }
            .sortedBy { it.data.place.eventTime }
        Section.NEAREST -> places
            .filter { it.data.place.eventTime == null && it.distanceMeters != null }
            .sortedBy { it.distanceMeters }
        Section.TOP -> places
            .filter { it.data.place.eventTime == null && it.data.reviewCount > 0 }
            .sortedWith(compareByDescending<PlaceItem> { it.data.avgRating }.thenByDescending { it.data.reviewCount })
    }

    companion object {
        private const val HERO_SIZE = 5
        private const val TOP_SIZE = 10
        private const val ROW_SIZE = 8
        private val TURKISH_ORDER: Collator = Collator.getInstance(Locale("tr", "TR")).apply { strength = Collator.SECONDARY }

        val Factory = viewModelFactory {
            initializer {
                NearbyListViewModel(app.placeRepository, app.locationTracker, app.session.currentUserId)
            }
        }
    }
}
