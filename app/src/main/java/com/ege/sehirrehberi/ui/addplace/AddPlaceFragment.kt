package com.ege.sehirrehberi.ui.addplace

import android.Manifest
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.SehirRehberiApp
import com.ege.sehirrehberi.data.local.SeedData
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.databinding.FragmentAddPlaceBinding
import com.ege.sehirrehberi.ui.addplace.AddPlaceViewModel.Event
import com.ege.sehirrehberi.ui.addplace.AddPlaceViewModel.Field
import com.ege.sehirrehberi.util.MarkerIconFactory
import com.ege.sehirrehberi.util.formatEventDate
import com.ege.sehirrehberi.util.isNightMode
import com.ege.sehirrehberi.util.toast
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * EKRAN 4: YENİ MEKAN / ETKİNLİK EKLEME (AddPlaceScreen) — aynı ekran düzenleme için de kullanılır.
 *
 *  - Haritaya dokunarak nokta seçme (pin sürüklenebilir) veya "Mevcut Konumumu Kullan"
 *  - Seçilen noktanın adresi otomatik bulunur (Geocoder)
 *  - Fotoğraf yükleme (Android Photo Picker), kategori (simgeli çipler), açıklama, saatler, telefon...
 *  - Etkinlik kategorilerinde tarih + saat seçimi (MaterialDatePicker + MaterialTimePicker)
 */
class AddPlaceFragment : Fragment(R.layout.fragment_add_place) {

    private var _binding: FragmentAddPlaceBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AddPlaceViewModel by viewModels { AddPlaceViewModel.Factory }
    private val app get() = requireActivity().application as SehirRehberiApp

    private var map: GoogleMap? = null
    private var marker: Marker? = null
    private lateinit var iconFactory: MarkerIconFactory

    /** Android Photo Picker: Galeri izni GEREKTİRMEZ, en fazla 5 fotoğraf seçilebilir. */
    private val pickPhotos = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AddPlaceViewModel.MAX_PHOTOS)
    ) { uris -> if (uris.isNotEmpty()) viewModel.addPhotos(uris) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            app.locationTracker.start()
            toast(getString(R.string.location_waiting))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAddPlaceBinding.bind(view)
        iconFactory = MarkerIconFactory(requireContext())

        binding.toolbar.setTitle(if (viewModel.isEdit) R.string.edit_place else R.string.new_place)
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.btnSave.setText(if (viewModel.isEdit) R.string.save_changes else R.string.add_place)

        setupMap()
        setupCategory()
        setupPhotos()
        setupEventTime()

        binding.btnUseMyLocation.setOnClickListener { useMyLocation() }
        binding.btnSave.setOnClickListener {
            viewModel.save(
                name = binding.etName.text.toString(),
                description = binding.etDescription.text.toString(),
                address = binding.etAddress.text.toString(),
                hours = binding.etHours.text.toString(),
                phone = binding.etPhone.text.toString(),
                website = binding.etWebsite.text.toString()
            )
        }

        // Düzenleme modunda formu mevcut verilerle BİR KEZ doldur
        viewModel.editPlace.observe(viewLifecycleOwner) { p ->
            if (p != null && !viewModel.formPopulated) {
                viewModel.formPopulated = true
                binding.etName.setText(p.name)
                binding.etDescription.setText(p.description)
                binding.etAddress.setText(p.address)
                binding.etHours.setText(p.openingHours)
                binding.etPhone.setText(p.phone.orEmpty())
                binding.etWebsite.setText(p.website.orEmpty())
            }
        }

        viewModel.location.observe(viewLifecycleOwner) { latLng ->
            binding.tilLocationError.visibleIf(false)
            binding.tvCoords.text = latLng?.let {
                getString(R.string.selected_coords, String.format(Locale.US, "%.5f, %.5f", it.latitude, it.longitude))
            } ?: getString(R.string.no_location_selected)
            updateMarker(latLng)
        }
        viewModel.eventTime.observe(viewLifecycleOwner) { t -> binding.etEventTime.setText(t?.formatEventDate().orEmpty()) }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.btnSave.isEnabled = !saving
            binding.progress.visibleIf(saving)
        }

        collectEvents()
    }

    // ------------------------------------------------------------------ Harita ile konum seçme

    private fun setupMap() {
        val mapFragment = childFragmentManager.findFragmentById(R.id.add_map) as SupportMapFragment
        mapFragment.getMapAsync { googleMap ->
            if (_binding == null) return@getMapAsync
            map = googleMap
            val styleRes = if (requireContext().isNightMode()) R.raw.map_style_dark else R.raw.map_style_light
            googleMap.setMapStyle(MapStyleOptions.loadRawResourceStyle(requireContext(), styleRes))
            googleMap.uiSettings.isMapToolbarEnabled = false
            googleMap.uiSettings.isZoomControlsEnabled = true

            // Başlangıç: seçili nokta > kullanıcı konumu > Ege Üniversitesi
            val user = app.locationTracker.location.value
            val start = viewModel.location.value
                ?: user?.let { LatLng(it.latitude, it.longitude) }
                ?: LatLng(SeedData.DEFAULT_LAT, SeedData.DEFAULT_LNG)
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(start, 15f))
            updateMarker(viewModel.location.value)

            googleMap.setOnMapClickListener { viewModel.setLocation(it) }
            googleMap.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
                override fun onMarkerDragStart(m: Marker) {}
                override fun onMarkerDrag(m: Marker) {}
                override fun onMarkerDragEnd(m: Marker) = viewModel.setLocation(m.position)
            })
        }
    }

    private fun updateMarker(latLng: LatLng?) {
        val googleMap = map ?: return
        if (latLng == null) {
            marker?.remove(); marker = null
            return
        }
        val icon = iconFactory.get(viewModel.category.value ?: Category.CAFE)
        if (marker == null) {
            marker = googleMap.addMarker(
                MarkerOptions().position(latLng).draggable(true).icon(icon)
                    .anchor(iconFactory.anchorX(null), iconFactory.anchorY())
            )
        } else {
            marker?.position = latLng
            marker?.setIcon(icon)
        }
        googleMap.animateCamera(CameraUpdateFactory.newLatLng(latLng))
    }

    private fun useMyLocation() {
        val loc = app.locationTracker.location.value
        when {
            loc != null -> viewModel.setLocation(LatLng(loc.latitude, loc.longitude))
            !app.locationTracker.hasPermission() -> permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            else -> toast(getString(R.string.location_waiting))
        }
    }

    // ------------------------------------------------------------------ Form alanları

    /**
     * Kategori seçimi: Her kategori için simgeli bir çip. Seçili çip kategori rengine boyanır.
     * (Açılır liste yerine çip: tek dokunuşla seçim ve ekran döndürmede sorunsuz.)
     */
    private fun setupCategory() {
        val group = binding.chipGroupCategory
        val surface = MaterialColors.getColor(group, com.google.android.material.R.attr.colorSurfaceContainerLowest)
        val ink = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOnSurface)
        val line = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOutlineVariant)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())

        Category.entries.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_filter_chip, group, false) as Chip
            chip.id = CHIP_ID_BASE + category.ordinal
            chip.text = category.label
            chip.setChipIconResource(category.iconRes)
            chip.chipBackgroundColor = ColorStateList(states, intArrayOf(category.color, surface))
            chip.setTextColor(ColorStateList(states, intArrayOf(Color.WHITE, ink)))
            chip.chipIconTint = ColorStateList(states, intArrayOf(Color.WHITE, category.color))
            chip.chipStrokeColor = ColorStateList(states, intArrayOf(category.color, line))
            group.addView(chip)
        }

        group.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val category = Category.entries[id - CHIP_ID_BASE]
            if (viewModel.category.value != category) {
                binding.tvCategoryError.visibleIf(false)
                viewModel.setCategory(category)
            }
        }

        // ViewModel'deki seçimi çiplere yansıt (düzenleme modu ve döndürme için)
        viewModel.category.observe(viewLifecycleOwner) { c ->
            if (c != null && group.checkedChipId != CHIP_ID_BASE + c.ordinal) group.check(CHIP_ID_BASE + c.ordinal)
            binding.tilEventTime.visibleIf(c?.isEvent == true)
            updateMarker(viewModel.location.value) // Pin rengini kategoriye göre güncelle
        }
    }

    private fun setupPhotos() {
        val adapter = PhotoThumbAdapter(onRemove = { viewModel.removePhoto(it) })
        binding.recyclerPhotos.adapter = adapter
        binding.btnAddPhoto.setOnClickListener {
            pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        viewModel.photos.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.tvPhotoCount.text = getString(R.string.photo_count, list.size, AddPlaceViewModel.MAX_PHOTOS)
            val canAdd = list.size < AddPlaceViewModel.MAX_PHOTOS
            binding.btnAddPhoto.isEnabled = canAdd
            binding.btnAddPhoto.alpha = if (canAdd) 1f else 0.45f // Sınır dolunca "ekle" kutusu soluklaşır
            binding.recyclerPhotos.visibleIf(list.isNotEmpty())
        }
    }

    /** Etkinlik tarihi: önce tarih, ardından saat seçtirilir. */
    private fun setupEventTime() {
        binding.etEventTime.setOnClickListener { showDatePicker() }
        binding.tilEventTime.setEndIconOnClickListener { showDatePicker() }
        // Ekran döndürülürken açık kalan seçicilerin dinleyicilerini yeniden bağla
        (childFragmentManager.findFragmentByTag(TAG_DATE) as? MaterialDatePicker<Long>)?.let { attachDateListener(it) }
        (childFragmentManager.findFragmentByTag(TAG_TIME) as? MaterialTimePicker)?.let { attachTimeListener(it) }
    }

    private fun showDatePicker() {
        if (childFragmentManager.findFragmentByTag(TAG_DATE) != null) return
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.event_date)
            .setSelection(viewModel.eventTime.value ?: MaterialDatePicker.todayInUtcMilliseconds())
            .setCalendarConstraints(CalendarConstraints.Builder().setValidator(DateValidatorPointForward.now()).build())
            .build()
        attachDateListener(picker)
        picker.show(childFragmentManager, TAG_DATE)
    }

    private fun attachDateListener(picker: MaterialDatePicker<Long>) {
        picker.addOnPositiveButtonClickListener { utcMillis ->
            pendingDateUtc = utcMillis
            showTimePicker()
        }
    }

    /** Seçilen gün (UTC gece yarısı), saat seçicisi açıkken saklanır. */
    private var pendingDateUtc: Long
        get() = requireArguments().getLong(KEY_PENDING_DATE, MaterialDatePicker.todayInUtcMilliseconds())
        set(value) = requireArguments().putLong(KEY_PENDING_DATE, value)

    private fun showTimePicker() {
        val current = Calendar.getInstance().apply { viewModel.eventTime.value?.let { timeInMillis = it } }
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(viewModel.eventTime.value?.let { current.get(Calendar.HOUR_OF_DAY) } ?: 20)
            .setMinute(viewModel.eventTime.value?.let { current.get(Calendar.MINUTE) } ?: 0)
            .setTitleText(R.string.event_time)
            .build()
        attachTimeListener(picker)
        picker.show(childFragmentManager, TAG_TIME)
    }

    private fun attachTimeListener(picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener {
            // DatePicker UTC gününü verir; yerel saat dilimindeki aynı güne saat ekleyerek birleştir
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pendingDateUtc }
            val local = Calendar.getInstance().apply {
                set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), picker.hour, picker.minute, 0)
                set(Calendar.MILLISECOND, 0)
            }
            binding.tilEventTime.error = null
            viewModel.setEventTime(local.timeInMillis)
        }
    }

    // ------------------------------------------------------------------ ViewModel olayları

    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is Event.Error -> showError(event.field, event.message)
                        is Event.AddressFound -> {
                            // Kullanıcı adresi elle yazmadıysa otomatik doldur
                            if (binding.etAddress.text.isNullOrBlank()) binding.etAddress.setText(event.address)
                        }
                        is Event.Message -> Snackbar.make(binding.root, event.text, Snackbar.LENGTH_SHORT).show()
                        is Event.Saved -> {
                            toast(getString(if (event.wasEdit) R.string.place_updated else R.string.place_added))
                            if (event.wasEdit) findNavController().navigateUp()
                            else findNavController().navigate(R.id.action_add_to_detail, bundleOf("placeId" to event.placeId))
                        }
                    }
                }
            }
        }
    }

    private fun showError(field: Field, message: String) {
        when (field) {
            Field.NAME -> binding.tilName.error = message
            Field.CATEGORY -> {
                binding.tvCategoryError.text = message
                binding.tvCategoryError.visibleIf(true)
            }
            Field.DESCRIPTION -> binding.tilDescription.error = message
            Field.EVENT_TIME -> binding.tilEventTime.error = message
            Field.LOCATION -> {
                binding.tilLocationError.text = message
                binding.tilLocationError.visibleIf(true)
            }
        }
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        map = null
        marker = null
        _binding = null
    }

    private companion object {
        const val CHIP_ID_BASE = 2000
        const val TAG_DATE = "date_picker"
        const val TAG_TIME = "time_picker"
        const val KEY_PENDING_DATE = "pending_date"
    }
}
