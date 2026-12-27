package com.ege.sehirrehberi.ui.explore

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.ColorStateList
import android.location.Location
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.SearchView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.os.bundleOf
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navGraphViewModels
import com.ege.sehirrehberi.MainActivity
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.SehirRehberiApp
import com.ege.sehirrehberi.data.local.SeedData
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.databinding.FragmentExploreMapBinding
import com.ege.sehirrehberi.ui.common.RadiusOptions
import com.ege.sehirrehberi.util.IntentUtils
import com.ege.sehirrehberi.util.MapCluster
import com.ege.sehirrehberi.util.MarkerIconFactory
import com.ege.sehirrehberi.util.OpeningHours
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.bindFilter
import com.ege.sehirrehberi.util.clusterByScreenDistance
import com.ege.sehirrehberi.util.distanceTo
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventDate
import com.ege.sehirrehberi.util.formatEventShort
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.isPastEvent
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.shortLabel
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.Circle
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlin.math.cos
import kotlinx.coroutines.launch

/**
 * EKRAN 2: KEŞFET - HARİTA (ExploreMapScreen) — Uygulamanın ana ekranı
 *
 *  - Google Maps SDK ile harita; uygulamanın renklerine boyanmış ÖZEL HARİTA STİLİ (res/raw/map_style_*.json)
 *  - Kullanıcının GERÇEK GPS konumu merkezde: açılışta izin istenir, GPS kapalıysa sistemin
 *    "Konumu aç" penceresi gösterilir, ardından taze konum alınıp harita kullanıcıya odaklanır
 *  - Mekanlar kategoriye göre farklı renk/simgeli "tabela" pinlerle gösterilir;
 *    seçilen pin mekanın adını yazan geniş bir tabelaya dönüşür
 *  - Üstte arama çubuğu (SearchView) + kategori filtre çipleri (ChipGroup)
 *  - Yakın pinler sayılı kümelerde toplanır; yakınlaşınca dağılır
 *  - Pine dokununca altta özet bilgi kartı, karta dokununca detay ekranı
 *  - Haritaya UZUN basmak: o noktaya mekan ekleme (ek özellik)
 */
class ExploreMapFragment : Fragment(R.layout.fragment_explore_map) {

    private var _binding: FragmentExploreMapBinding? = null
    private val binding get() = _binding!!
    /** Oturum boyunca yaşar: sekme değiştirince arama, filtre ve kamera konumu kaybolmaz; çıkış yapınca sıfırlanır. */
    private val viewModel: ExploreViewModel by navGraphViewModels(R.id.nav_graph, factoryProducer = { ExploreViewModel.Factory })
    private val retainedMap get() = (requireActivity() as MainActivity).exploreMap
    private val app get() = requireActivity().application as SehirRehberiApp

    private var map: GoogleMap? = null
    private lateinit var iconFactory: MarkerIconFactory
    /** Ekrandaki pinler ve kümeler; anahtar içindeki mekanların id'leridir (yeniden çizmeden güncellemek için). */
    private var clusters: Map<String, MapCluster<PlaceWithStats>> = emptyMap()
    private val markers = mutableMapOf<String, Marker>()
    /** Her pinin son çizilen görünümü. */
    private val markerLooks = mutableMapOf<String, String>()
    /** Pinlerin altında mekan adları gösteriliyor mu? (Yakınlık seviyesine göre) */
    private var showNames = false
    /** Kümelerin en son hesaplandığı yakınlık. */
    private var clusteredZoom = Float.NaN

    /** Mesafe sınırı dairesi (sınır yoksa null). */
    private var radiusCircle: Circle? = null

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

        // Kategori adlarını ekranın dilinde ViewModel'e ver (arama bunları da tarar)
        viewModel.setCategoryLabels(Category.entries.associateWith { getString(it.labelRes) })

        setupCompactLayout()
        setupChips()
        setupRadiusChip()
        setupOpenNowChip()
        setupSearch()
        setupButtons()

        // Harita ilk seferde asenkron yüklenir, sekmeden dönünce hazırdır (bkz. RetainedMap)
        retainedMap.attach(binding.mapWheel, viewLifecycleOwner) { googleMap -> onMapReady(googleMap) }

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
            // Yanıt ekran kapandıktan sonra gelebilir; o zaman activity yoktur, dokunma
            onReady = { if (_binding != null) app.locationTracker.restart() },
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

        // Sekme değiştirip geri gelince aynı harita kullanılır (bkz. RetainedMap); üzerinde
        // önceki pinler ve daire durur. Elimizdeki referanslar sıfırlandığı için bunlar "sahipsiz" kalır
        // ve yenileri üstüne çizilirdi (çift daire / çift pin). Önce haritayı temizleyip baştan çiziyoruz.
        googleMap.clear()
        markers.clear()
        markerLooks.clear()
        clusters = emptyMap()
        radiusCircle = null
        binding.mapWheel.map = googleMap // Fare tekerleğiyle yakınlaştırma

        // Üstteki arama alanı pusulayı kapatmasın
        binding.topBar.post {
            // Alt boşluk: Google logosu ve sığdırılan alan yüzen alt menünün altında kalmasın
            _binding?.let { googleMap.setPadding(0, it.topBar.height, 0, resources.getDimensionPixelSize(R.dimen.nav_clearance)) }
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
        googleMap.setOnCameraIdleListener {
            viewModel.cameraPosition = googleMap.cameraPosition
            // Harita yalnızca kaydırıldıysa kümeler değişmez, yeniden hesaplanmaz
            if (googleMap.cameraPosition.zoom == clusteredZoom) return@setOnCameraIdleListener
            renderMarkers() // Yakınlık değişince kümeler dağılır veya birleşir
        }

        googleMap.setOnMarkerClickListener { marker ->
            val cluster = clusters[marker.tag as? String] ?: return@setOnMarkerClickListener false
            if (cluster.items.size > 1) openCluster(cluster)
            else {
                viewModel.select(cluster.items.first().place.id)
                googleMap.animateCamera(CameraUpdateFactory.newLatLng(marker.position))
            }
            true // true: varsayılan bilgi balonu açılmasın, kendi kartımızı gösteriyoruz
        }
        googleMap.setOnMapClickListener { viewModel.select(null) }
        googleMap.setOnMapLongClickListener { latLng -> openAddPlace(latLng) }

        // Veriler ve konum harita hazır olduktan sonra dinlenir
        viewModel.places.observe(viewLifecycleOwner) { renderMarkers() }
        viewModel.selectedId.observe(viewLifecycleOwner) { renderMarkers() }
        viewModel.radiusCircle.observe(viewLifecycleOwner) { renderRadiusCircle(it) }
        app.locationTracker.location.observe(viewLifecycleOwner) { loc ->
            // İlk GPS konumu geldiğinde haritayı BİR KEZ kullanıcının üzerine getir
            // (Mesafe sınırı seçiliyse bunu daireyi sığdırma işi yapar, bkz. renderRadiusCircle)
            if (loc != null && !viewModel.centeredOnUser && RadiusOptions.isNoLimit(viewModel.radiusKm.value)) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15f))
            }
            if (loc != null) _binding?.layoutLocating?.visibleIf(false)
            if (loc != null) viewModel.centeredOnUser = true
            renderSummaryCard(viewModel.selectedPlace.value) // mesafe bilgisini güncelle
        }
    }

    /**
     * "Çevre" dairesi: Mesafe butonundan bir sınır seçildiyse, kullanıcının etrafına
     * o yarıçapta yarı saydam bir daire çizilir; dışındaki mekanlar haritada gizlenir.
     */
    private fun renderRadiusCircle(circle: Pair<Location, Double>?) {
        val googleMap = map ?: return
        if (circle == null) {
            radiusCircle?.remove(); radiusCircle = null
            viewModel.fittedRadiusKm = null
            return
        }
        val (center, meters) = circle
        val latLng = LatLng(center.latitude, center.longitude)

        // Mesafe DEĞİŞTİYSE kamerayı dairenin tamamı görünecek şekilde ayarla
        // (konum her 5 sn güncellendiğinde veya ekran döndüğünde tekrar ayarlanmaz)
        val km = (meters / 1000).toFloat()
        if (viewModel.fittedRadiusKm != km) {
            viewModel.fittedRadiusKm = km
            fitCameraToCircle(latLng, meters)
        }
        val existing = radiusCircle
        if (existing == null) {
            val accent = ContextCompat.getColor(requireContext(), R.color.accent)
            radiusCircle = googleMap.addCircle(
                CircleOptions().center(latLng).radius(meters)
                    .strokeWidth(2f * resources.displayMetrics.density)
                    .strokeColor(accent)
                    .fillColor(ColorUtils.setAlphaComponent(accent, 0x1F))
            )
        } else {
            existing.center = latLng
            existing.radius = meters
        }
    }

    /** Kamerayı, [center] merkezli [meters] yarıçaplı dairenin tamamını gösterecek şekilde kaydırır. */
    private fun fitCameraToCircle(center: LatLng, meters: Double) {
        val dLat = Math.toDegrees(meters / EARTH_RADIUS_M)
        val dLng = dLat / cos(Math.toRadians(center.latitude))
        val bounds = LatLngBounds(
            LatLng(center.latitude - dLat, center.longitude - dLng),
            LatLng(center.latitude + dLat, center.longitude + dLng)
        )
        val padding = (40 * resources.displayMetrics.density).toInt()
        // Harita henüz ölçülmediyse (ilk açılış) çizim sonrasına ertele
        binding.root.post {
            val m = map ?: return@post
            if (_binding == null || binding.root.width == 0) return@post
            m.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding))
        }
    }

    // ------------------------------------------------------------------ Mesafe butonu

    /** Üstteki "Mesafe · 1 km" butonu: dokununca seçenek menüsü açılır. */
    private fun setupRadiusChip() {
        binding.chipRadius.setOnClickListener { showRadiusMenu(it) }
        binding.chipRadius.setOnCloseIconClickListener { showRadiusMenu(it) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.radiusKm.collect { renderRadiusChip(it) }
            }
        }
    }

    /** "Şu an açık" filtresi */
    private fun setupOpenNowChip() {
        binding.chipOpen.isChecked = viewModel.openNow
        binding.chipOpen.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.openNow) {
                viewModel.setOpenNow(checked)
                viewModel.select(null)
            }
        }
    }

    /** Sınır seçiliyse buton turkuaz olur, değilse sade kalır. */
    private fun renderRadiusChip(km: Float) {
        val chip = _binding?.chipRadius ?: return
        val limited = !RadiusOptions.isNoLimit(km)
        val value = if (limited) RadiusOptions.label(requireContext(), km) else getString(R.string.radius_unlimited)
        chip.text = getString(R.string.radius_chip, value)

        fun color(id: Int) = ContextCompat.getColor(requireContext(), id)
        val accent = color(R.color.action)
        val surface = color(R.color.ui_card)
        val ink = color(R.color.ui_text)
        val onAccent = color(R.color.on_action)
        chip.chipBackgroundColor = ColorStateList.valueOf(if (limited) accent else surface)
        chip.setTextColor(if (limited) onAccent else ink)
        chip.chipIconTint = ColorStateList.valueOf(if (limited) onAccent else accent)
        chip.closeIconTint = ColorStateList.valueOf(if (limited) onAccent else ink)
    }

    private fun showRadiusMenu(anchor: View) {
        val current = RadiusOptions.indexOf(viewModel.radiusKm.value)
        PopupMenu(requireContext(), anchor).apply {
            RadiusOptions.VALUES_KM.forEachIndexed { i, km ->
                menu.add(0, i, i, RadiusOptions.label(requireContext(), km))
            }
            menu.setGroupCheckable(0, true, true) // Tek seçimli: seçili mesafenin yanında işaret
            menu.findItem(current)?.isChecked = true
            setOnMenuItemClickListener { item ->
                val km = RadiusOptions.VALUES_KM[item.itemId]
                viewModel.setRadius(km)
                if (!RadiusOptions.isNoLimit(km) && app.locationTracker.location.value == null) {
                    // Konum bilinmeden daire çizilemez: kullanıcıyı bilgilendir
                    Snackbar.make(binding.root, R.string.radius_needs_location, Snackbar.LENGTH_LONG).show()
                }
                true
            }
        }.show()
    }

    /** Haritada mavi "buradasınız" noktasını gösterir (izin varsa). */
    @SuppressLint("MissingPermission")
    private fun enableMyLocationLayer() {
        if (app.locationTracker.hasPermission()) map?.isMyLocationEnabled = true
    }

    /**
     * Pinleri veriyle ve yakınlıkla eşitler: birbirine çok yakın düşen mekanlar, üstünde sayı yazan tek
     * bir küme dairesinde toplanır (bkz. clusterByScreenDistance). Seçili mekan hep kendi pinini alır.
     */
    private fun renderMarkers() {
        val googleMap = map ?: return
        val selected = viewModel.selectedId.value
        clusteredZoom = googleMap.cameraPosition.zoom
        // Yakınlaşınca pinlerin altında mekan adları görünür, uzaklaşınca kalabalık olmasın diye gizlenir
        showNames = clusteredZoom >= NAME_LABEL_ZOOM
        val (alone, rest) = viewModel.places.value.orEmpty().partition { it.place.id == selected }
        val groups = clusterPlaces(rest, googleMap.cameraPosition.zoom) + clusterPlaces(alone, MAX_CLUSTER_ZOOM)
        clusters = groups.associateBy { g -> g.items.joinToString("-") { it.place.id.toString() } }

        // Artık olmayan pinleri kaldır
        markers.keys.filter { it !in clusters }.forEach { key ->
            markers.remove(key)?.remove()
            markerLooks.remove(key)
        }
        clusters.forEach { (key, cluster) ->
            val pos = LatLng(cluster.lat, cluster.lng)
            val marker = markers[key]?.also { if (it.position != pos) it.position = pos }
                ?: googleMap.addMarker(MarkerOptions().position(pos))?.also { it.tag = key; markers[key] = it }
                ?: return@forEach
            renderMarkerLook(key, marker, cluster, selected)
        }
    }

    private fun clusterPlaces(places: List<PlaceWithStats>, zoom: Float) =
        clusterByScreenDistance(places, zoom) { it.place.latitude to it.place.longitude }

    /**
     * Küme: sayılı daire. Seçili pin: isimli geniş tabela. Diğerleri: yakınken (zoom ≥ 15) altında adı
     * yazan, uzaktayken sade pin. Görünüm değişmediyse simge yeniden çizilmez (titreme olmasın).
     */
    private fun renderMarkerLook(key: String, marker: Marker, cluster: MapCluster<PlaceWithStats>, selected: Long?) {
        val place = cluster.items.first().place
        val kind = when {
            cluster.items.size > 1 -> "cluster"
            place.id == selected -> "selected"
            showNames -> "named"
            else -> "plain"
        }
        val look = "$kind|${place.category}|${place.name}"
        if (markerLooks.put(key, look) == look) return

        marker.title = if (kind == "cluster") resources.getQuantityString(R.plurals.place_count, cluster.items.size, cluster.items.size)
        else place.name
        marker.zIndex = when (kind) { "selected" -> 2f; "cluster" -> 1f; else -> 0f }
        when (kind) {
            "cluster" -> {
                marker.setIcon(iconFactory.getCluster(cluster.items.size))
                marker.setAnchor(0.5f, 0.5f)
            }
            "selected" -> {
                marker.setIcon(iconFactory.getSelected(place.category, place.name))
                marker.setAnchor(iconFactory.anchorX(place.name), iconFactory.anchorY())
            }
            "named" -> {
                marker.setIcon(iconFactory.getCaptioned(place.category, place.name))
                marker.setAnchor(iconFactory.captionedAnchorX(place.name), iconFactory.captionedAnchorY(place.name))
            }
            else -> {
                marker.setIcon(iconFactory.get(place.category))
                marker.setAnchor(iconFactory.anchorX(null), iconFactory.anchorY())
            }
        }
    }

    /**
     * Kümeye dokunuldu: dağılacağı yakınlığa kadar yaklaşılır. Mekanlar aynı noktadaysa (ör. aynı salondaki
     * konserler) yaklaşmak işe yaramaz; o zaman liste açılır.
     */
    private fun openCluster(cluster: MapCluster<PlaceWithStats>) {
        val googleMap = map ?: return
        var zoom = googleMap.cameraPosition.zoom
        while (zoom < MAX_CLUSTER_ZOOM && clusterPlaces(cluster.items, zoom).size == 1) zoom += 0.5f
        if (clusterPlaces(cluster.items, zoom).size > 1) {
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(cluster.lat, cluster.lng), zoom + 0.3f))
            return
        }
        val items = cluster.items.sortedBy { it.place.eventTime ?: 0L }
        val names = items.map { p ->
            listOfNotNull(p.place.eventTime?.formatEventShort(), p.place.name).joinToString(" · ")
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(resources.getQuantityString(R.plurals.place_count, items.size, items.size))
            .setItems(names.toTypedArray()) { _, i -> viewModel.select(items[i].place.id) }
            .show()
    }

    // ------------------------------------------------------------------ Üst kısım: Çipler ve arama

    /**
     * Yatay modda yükseklik az: "Açık" ve "Mesafe" çipleri aramanın yanına taşınır, konum butonları
     * özet kartın üstüne değil sağ alt köşeye (dar alt menünün ve kartın yanına) yerleşir.
     */
    private fun setupCompactLayout() {
        if (!resources.getBoolean(R.bool.map_compact)) return
        val b = binding
        b.topBar.removeView(b.filterRow)
        b.searchRow.addView(b.filterRow)
        b.filterRow.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            marginStart = 0
            topMargin = 0
            marginEnd = (16 * resources.displayMetrics.density).toInt()
        }
        b.btnMyLocation.updateLayoutParams<ConstraintLayout.LayoutParams> {
            bottomToTop = ConstraintLayout.LayoutParams.UNSET
            bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
        }
    }

    private fun setupChips() {
        val group = binding.chipGroup
        // "All" + her kategori için bir çip. Sabit id'ler döndürmede seçimin korunmasını kolaylaştırır.
        val options: List<Category?> = listOf(null) + Category.entries
        options.forEachIndexed { index, category ->
            val chip = layoutInflater.inflate(R.layout.item_filter_chip, group, false) as Chip
            chip.id = CHIP_ID_BASE + index
            chip.bindFilter(category)
            chip.chipMinHeight = resources.getDimension(R.dimen.map_chip_height)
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
        binding.btnMyLocation.setOnClickListener {
            withLocation { loc ->
                map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15f))
            }
        }

        // Konumumu paylaş (örtülü intent): GPS konumu Google Maps linki olarak gönderilir
        binding.btnShareLocation.setOnClickListener {
            withLocation { loc -> IntentUtils.shareMyLocation(requireContext(), loc.latitude, loc.longitude) }
        }

        binding.btnCloseCard.setOnClickListener { viewModel.select(null) }
        binding.summaryCard.setOnClickListener {
            viewModel.selectedId.value?.let { id ->
                findNavController().navigate(R.id.action_explore_to_detail, bundleOf("placeId" to id))
            }
        }
    }

    /**
     * Konum biliniyorsa işlemi hemen yapar; bilinmiyorsa eksik olanı ister
     * (önce izin, sonra GPS'i açma, en son taze konum).
     */
    private fun withLocation(action: (Location) -> Unit) {
        val loc = app.locationTracker.location.value
        when {
            loc != null -> action(loc)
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

    /** Haritaya uzun basılan noktaya mekan ekleme ("+" butonu MainActivity'dedir). */
    private fun openAddPlace(latLng: LatLng) {
        val args = bundleOf("lat" to latLng.latitude.toFloat(), "lng" to latLng.longitude.toFloat())
        findNavController().navigate(R.id.action_explore_to_add, args)
    }

    /** Alttaki özet kartı doldurur veya gizler. */
    private fun renderSummaryCard(p: PlaceWithStats?) {
        val b = _binding ?: return
        b.summaryCard.visibleIf(p != null)
        if (p == null) return
        val place = p.place

        b.ivCardPhoto.loadPhoto(place.photos.firstOrNull(), small = true)
        b.tvCardCategory.bindCategoryTag(place.category)
        b.tvCardName.text = place.name
        b.tvCardRating.text = if (p.reviewCount > 0) p.avgRating.formatRating() else "–"
        b.tvCardReviews.text = resources.getQuantityString(R.plurals.review_count, p.reviewCount, p.reviewCount)

        // Etkinlikse tarih, değilse mesafe (konum biliniyorsa) veya adres
        val loc = app.locationTracker.location.value
        val info = when {
            place.eventTime != null ->
                if (place.eventTime.isPastEvent()) getString(R.string.event_ended_format, place.eventTime.formatEventDate())
                else place.eventTime.formatEventDate()
            loc != null -> getString(R.string.distance_away, loc.distanceTo(place).formatDistance())
            else -> place.address
        }
        // Saatleri biliniyorsa başına durumu: "Açık · 350 m uzakta"
        val status = OpeningHours.status(place.schedule)?.shortLabel(requireContext())
        b.tvCardInfo.text = listOfNotNull(status, info).joinToString(" · ")
        b.ivCardFavorite.visibleIf(p.isFavorite)

        // Mekanı kim ekledi?
        b.tvCardOwner.visibleIf(p.ownerName != null)
        b.tvCardOwner.text = if (place.ownerId == app.session.currentUserId) getString(R.string.added_by_you)
        else getString(R.string.added_by, p.ownerName.orEmpty())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        markers.clear()
        markerLooks.clear()
        clusters = emptyMap()
        radiusCircle = null
        // Bekleyen harita bu ekranı bellekte tutmasın
        map?.apply {
            setOnCameraIdleListener(null)
            setOnMarkerClickListener(null)
            setOnMapClickListener(null)
            setOnMapLongClickListener(null)
        }
        _binding?.mapWheel?.let { it.map = null; retainedMap.detach(it) }
        map = null
        _binding = null
    }

    private companion object {
        const val CHIP_ID_BASE = 1000
        const val EARTH_RADIUS_M = 6_371_000.0
        /** Bu yakınlıktan itibaren pinlerin altında adlar yazar (15 ≈ mahalle ölçeği). */
        const val NAME_LABEL_ZOOM = 15f
        /** Kümeler en çok bu yakınlığa kadar dağıtılmaya çalışılır. */
        const val MAX_CLUSTER_ZOOM = 20f
    }
}
