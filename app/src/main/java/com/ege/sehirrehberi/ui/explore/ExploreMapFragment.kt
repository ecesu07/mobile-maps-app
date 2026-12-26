package com.ege.sehirrehberi.ui.explore

import android.Manifest
import android.app.Activity
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.SearchView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.SehirRehberiApp
import com.ege.sehirrehberi.data.local.SeedData
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.databinding.FragmentExploreMapBinding
import com.ege.sehirrehberi.util.MarkerIconFactory
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.distanceTo
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventDate
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.isNightMode
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar

/**
 * EKRAN 2: KEŞFET - HARİTA (ExploreMapScreen) — Uygulamanın ana ekranı
 *
 *  - Google Maps SDK ile harita; uygulamanın renklerine boyanmış ÖZEL HARİTA STİLİ (res/raw/map_style_*.json)
 *  - Kullanıcının GERÇEK GPS konumu merkezde: açılışta izin istenir, GPS kapalıysa sistemin
 *    "Konumu aç" penceresi gösterilir, ardından taze konum alınıp harita kullanıcıya odaklanır
 *  - Mekanlar kategoriye göre farklı renk/simgeli "tabela" pinlerle gösterilir;
 *    seçilen pin mekanın adını yazan geniş bir tabelaya dönüşür
 *  - Üstte arama çubuğu (SearchView) + kategori filtre çipleri (ChipGroup)
 *  - Pine dokununca altta özet bilgi kartı, karta dokununca detay ekranı
 *  - "Add place" butonu: yeni mekan ekleme; haritaya UZUN basmak: o noktaya mekan ekleme (ek özellik)
 */
class ExploreMapFragment : Fragment(R.layout.fragment_explore_map) {

    private var _binding: FragmentExploreMapBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExploreViewModel by viewModels { ExploreViewModel.Factory }
    private val app get() = requireActivity().application as SehirRehberiApp

    private var map: GoogleMap? = null
    private lateinit var iconFactory: MarkerIconFactory
    /** Ekrandaki pinler: mekan id -> Marker (yeniden çizmeden güncelleyebilmek için) */
    private val markers = mutableMapOf<Long, Marker>()

    /** 1) Çalışma anında konum izni isteme (Android 6+ zorunlu). */
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            enableMyLocationLayer()
            ensureLocationServiceOn() // İzin verildi, şimdi GPS açık mı kontrol et
        } else {
            _binding?.let { Snackbar.make(it.root, R.string.location_denied, Snackbar.LENGTH_LONG).show() }
        }
    }

    /** 2) Telefonun GPS'i kapalıysa gösterilen sistem penceresinin ("Konumu aç") sonucu. */
    private val locationSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            app.locationTracker.restart() // GPS açıldı: taze konum al
        } else {
            _binding?.let {
                Snackbar.make(it.root, R.string.location_service_off, Snackbar.LENGTH_LONG)
                    .setAction(R.string.turn_on) { ensureLocationServiceOn(force = true) }
                    .show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentExploreMapBinding.bind(view)
        iconFactory = MarkerIconFactory(requireContext())

        setupChips()
        setupSearch()
        setupButtons()

        // Harita asenkron yüklenir; hazır olunca onMapReady çağrılır
        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync { googleMap -> onMapReady(googleMap) }

        // UYGULAMA AÇILIR AÇILMAZ kullanıcının gerçek GPS konumunu al:
        // izin yoksa iste, izin varsa GPS'in açık olduğundan emin ol.
        if (!app.locationTracker.hasPermission()) {
            if (!viewModel.permissionAsked) {
                viewModel.permissionAsked = true
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        } else {
            ensureLocationServiceOn()
        }

        // İlk konum aranırken haritanın üstünde "Finding your location…" göstergesi
        app.locationTracker.searching.observe(viewLifecycleOwner) { searching ->
            binding.layoutLocating.visibleIf(searching && app.locationTracker.location.value == null)
        }

        viewModel.selectedPlace.observe(viewLifecycleOwner) { renderSummaryCard(it) }
    }

    /**
     * GPS (konum servisi) açık mı? Kapalıysa Google'ın "Cihaz konumunu aç" penceresini gösterir.
     * Açıksa hemen taze bir konum ister. Döndürmede pencere tekrar açılmasın diye bir kez sorulur.
     */
    private fun ensureLocationServiceOn(force: Boolean = false) {
        if (viewModel.settingsAsked && !force) {
            app.locationTracker.start()
            return
        }
        viewModel.settingsAsked = true
        app.locationTracker.checkLocationSettings(
            onReady = { app.locationTracker.restart() },
            onNeedsResolution = { e ->
                if (_binding != null) {
                    locationSettingsLauncher.launch(IntentSenderRequest.Builder(e.resolution).build())
                }
            }
        )
    }

    // ------------------------------------------------------------------ Harita

    private fun onMapReady(googleMap: GoogleMap) {
        if (_binding == null) return
        map = googleMap

        // Uygulamanın paletine uygun harita stili (açık / koyu tema)
        val styleRes = if (requireContext().isNightMode()) R.raw.map_style_dark else R.raw.map_style_light
        googleMap.setMapStyle(MapStyleOptions.loadRawResourceStyle(requireContext(), styleRes))

        googleMap.uiSettings.apply {
            isZoomControlsEnabled = false
            isMyLocationButtonEnabled = false // Kendi butonumuzu kullanıyoruz
            isMapToolbarEnabled = false
            isCompassEnabled = true
        }
        // Üstteki arama alanı pusulayı kapatmasın
        binding.topBar.post {
            _binding?.let { googleMap.setPadding(0, it.topBar.height, 0, 0) }
        }
        enableMyLocationLayer()

        // Kamera: 1) döndürmeden geliyorsak eski konum, 2) kullanıcının konumu biliniyorsa orası,
        // 3) hiçbiri yoksa geçici olarak Ege Üniversitesi (GPS konumu gelince kullanıcıya kayar)
        val saved = viewModel.cameraPosition
        val known = app.locationTracker.location.value
        when {
            saved != null -> googleMap.moveCamera(CameraUpdateFactory.newCameraPosition(saved))
            known != null -> {
                viewModel.centeredOnUser = true
                googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(known.latitude, known.longitude), 15f))
            }
            else -> googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(SeedData.DEFAULT_LAT, SeedData.DEFAULT_LNG), 14f))
        }
        googleMap.setOnCameraIdleListener { viewModel.cameraPosition = googleMap.cameraPosition }

        googleMap.setOnMarkerClickListener { marker ->
            val id = marker.tag as? Long ?: return@setOnMarkerClickListener false
            viewModel.select(id)
            googleMap.animateCamera(CameraUpdateFactory.newLatLng(marker.position))
            true // true: varsayılan bilgi balonu açılmasın, kendi kartımızı gösteriyoruz
        }
        googleMap.setOnMapClickListener { viewModel.select(null) }
        googleMap.setOnMapLongClickListener { latLng -> openAddPlace(latLng) }

        // Veriler ve konum harita hazır olduktan sonra dinlenir
        viewModel.places.observe(viewLifecycleOwner) { renderMarkers(it) }
        viewModel.selectedId.observe(viewLifecycleOwner) { refreshMarkerIcons() }
        app.locationTracker.location.observe(viewLifecycleOwner) { loc ->
            // İlk GPS konumu geldiğinde haritayı BİR KEZ kullanıcının üzerine getir
            if (loc != null && !viewModel.centeredOnUser) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15f))
            }
            if (loc != null) _binding?.layoutLocating?.visibleIf(false)
            if (loc != null) viewModel.centeredOnUser = true
            renderSummaryCard(viewModel.selectedPlace.value) // mesafe bilgisini güncelle
        }
    }

    /** Haritada mavi "buradasınız" noktasını gösterir (izin varsa). */
    @SuppressLint("MissingPermission")
    private fun enableMyLocationLayer() {
        if (app.locationTracker.hasPermission()) map?.isMyLocationEnabled = true
    }

    /** Pinleri veriyle eşitler: yeni olanları ekler, silinenleri kaldırır. */
    private fun renderMarkers(places: List<PlaceWithStats>) {
        val googleMap = map ?: return
        val ids = places.map { it.place.id }.toSet()

        // Artık listede olmayan pinleri kaldır
        markers.keys.filter { it !in ids }.forEach { markers.remove(it)?.remove() }

        // Yeni pinleri ekle, var olanların konumunu güncelle
        places.forEach { p ->
            val pos = LatLng(p.place.latitude, p.place.longitude)
            val existing = markers[p.place.id]
            if (existing == null) {
                googleMap.addMarker(MarkerOptions().position(pos).title(p.place.name))?.let { marker ->
                    marker.tag = p.place.id
                    markers[p.place.id] = marker
                }
            } else {
                existing.position = pos
                existing.title = p.place.name
            }
        }
        refreshMarkerIcons()
    }

    /** Seçili pini isimli geniş tabela, diğerlerini küçük kare tabela olarak çizer. */
    private fun refreshMarkerIcons() {
        val selected = viewModel.selectedId.value
        viewModel.places.value?.forEach { p ->
            val marker = markers[p.place.id] ?: return@forEach
            if (p.place.id == selected) {
                marker.setIcon(iconFactory.getSelected(p.place.category, p.place.name))
                marker.setAnchor(iconFactory.anchorX(p.place.name), iconFactory.anchorY())
                marker.zIndex = 1f
            } else {
                marker.setIcon(iconFactory.get(p.place.category))
                marker.setAnchor(iconFactory.anchorX(null), iconFactory.anchorY())
                marker.zIndex = 0f
            }
        }
    }

    // ------------------------------------------------------------------ Üst kısım: Çipler ve arama

    private fun setupChips() {
        val group = binding.chipGroup
        // Tema renkleri (açık/koyu temada doğru renkleri almak için MaterialColors)
        val primary = MaterialColors.getColor(group, androidx.appcompat.R.attr.colorPrimary)
        val onPrimary = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOnPrimary)
        val surface = MaterialColors.getColor(group, com.google.android.material.R.attr.colorSurfaceContainerLowest)
        val ink = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOnSurface)
        val line = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOutlineVariant)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())

        // "All" + her kategori için bir çip. Sabit id'ler döndürmede seçimin korunmasını kolaylaştırır.
        val options: List<Category?> = listOf(null) + Category.entries
        options.forEachIndexed { index, category ->
            val chip = layoutInflater.inflate(R.layout.item_filter_chip, group, false) as Chip
            chip.id = CHIP_ID_BASE + index
            chip.text = category?.label ?: getString(R.string.filter_all)
            chip.setChipIconResource(category?.iconRes ?: R.drawable.ic_all)

            // Seçili çip kategori rengine boyanır (tabela gibi), seçili olmayan beyaz kalır
            val accent = category?.color ?: primary
            chip.chipBackgroundColor = ColorStateList(states, intArrayOf(accent, surface))
            // "All" çipi nane yeşili olduğu için üstündeki yazı koyu, kategori çiplerinde beyaz
            val onAccent = if (category == null) onPrimary else Color.WHITE
            chip.setTextColor(ColorStateList(states, intArrayOf(onAccent, ink)))
            chip.chipIconTint = ColorStateList(states, intArrayOf(onAccent, accent))
            chip.chipStrokeColor = ColorStateList(states, intArrayOf(accent, line))
            chip.tag = category
            group.addView(chip)
        }
        // Seçili çipi ViewModel'deki değere göre işaretle
        group.check(CHIP_ID_BASE + options.indexOf(viewModel.category))

        group.setOnCheckedStateChangeListener { g, checkedIds ->
            val chip = checkedIds.firstOrNull()?.let { g.findViewById<Chip>(it) }
            viewModel.setCategory(chip?.tag as? Category)
            viewModel.select(null)
        }
    }

    private fun setupSearch() {
        binding.searchView.setQuery(viewModel.currentQuery, false)
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setQuery(newText.orEmpty())
                return true
            }

            override fun onQueryTextSubmit(query: String?): Boolean {
                binding.searchView.clearFocus() // Klavyeyi kapat
                zoomToResults()
                return true
            }
        })
    }

    /** Arama sonuçlarının hepsini ekrana sığdıracak şekilde kamerayı ayarlar. */
    private fun zoomToResults() {
        val googleMap = map ?: return
        val results = viewModel.places.value.orEmpty()
        when {
            results.isEmpty() -> Snackbar.make(binding.root, R.string.search_no_result, Snackbar.LENGTH_SHORT).show()
            results.size == 1 -> {
                val p = results.first().place
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.latitude, p.longitude), 16f))
                viewModel.select(p.id)
            }
            else -> {
                val bounds = LatLngBounds.builder().apply {
                    results.forEach { include(LatLng(it.place.latitude, it.place.longitude)) }
                }.build()
                googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 150))
            }
        }
    }

    // ------------------------------------------------------------------ Butonlar ve özet kart

    private fun setupButtons() {
        binding.fabAdd.setOnClickListener { openAddPlace(null) }

        binding.btnMyLocation.setOnClickListener {
            val loc = app.locationTracker.location.value
            when {
                loc != null -> map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15f))
                !app.locationTracker.hasPermission() -> permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
                !app.locationTracker.isLocationServiceOn() -> ensureLocationServiceOn(force = true)
                else -> {
                    app.locationTracker.requestFreshLocation()
                    Snackbar.make(binding.root, R.string.location_waiting, Snackbar.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnCloseCard.setOnClickListener { viewModel.select(null) }
        binding.summaryCard.setOnClickListener {
            viewModel.selectedId.value?.let { id ->
                findNavController().navigate(R.id.action_explore_to_detail, bundleOf("placeId" to id))
            }
        }
    }

    private fun openAddPlace(latLng: LatLng?) {
        val args = if (latLng != null) {
            bundleOf("lat" to latLng.latitude.toFloat(), "lng" to latLng.longitude.toFloat())
        } else null
        findNavController().navigate(R.id.action_explore_to_add, args)
    }

    /** Alttaki özet kartı doldurur veya gizler. */
    private fun renderSummaryCard(p: PlaceWithStats?) {
        val b = _binding ?: return
        b.summaryCard.visibleIf(p != null)
        if (p == null) return
        val place = p.place

        b.ivCardPhoto.loadPhoto(place.photos.firstOrNull())
        b.tvCardCategory.bindCategoryTag(place.category)
        b.tvCardName.text = place.name
        b.tvCardRating.text = if (p.reviewCount > 0) p.avgRating.formatRating() else "–"
        b.tvCardReviews.text = resources.getQuantityString(R.plurals.review_count, p.reviewCount, p.reviewCount)

        // Etkinlikse tarih, değilse mesafe (konum biliniyorsa) veya adres
        val loc = app.locationTracker.location.value
        b.tvCardInfo.text = when {
            place.eventTime != null -> place.eventTime.formatEventDate()
            loc != null -> getString(R.string.distance_away, loc.distanceTo(place).formatDistance())
            else -> place.address
        }
        b.ivCardFavorite.visibleIf(p.isFavorite)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        markers.clear()
        map = null
        _binding = null
    }

    private companion object {
        const val CHIP_ID_BASE = 1000
    }
}
