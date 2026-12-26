package com.ege.sehirrehberi.ui.list

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.FragmentNearbyListBinding
import com.ege.sehirrehberi.ui.common.PlaceAdapter
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Companion.MAX_RADIUS_KM
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Sort
import com.ege.sehirrehberi.util.visibleIf

/**
 * EK EKRAN: YAKINIMDAKİLER (liste görünümü)
 * Haritaya alternatif olarak tüm mekanları RecyclerView'da listeler.
 *  - Slider: arama yarıçapı (1-50 km)
 *  - MaterialButtonToggleGroup: sıralama ölçütü
 */
class NearbyListFragment : Fragment(R.layout.fragment_nearby_list) {

    private var _binding: FragmentNearbyListBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NearbyListViewModel by viewModels { NearbyListViewModel.Factory }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNearbyListBinding.bind(view)

        val adapter = PlaceAdapter(onClick = { item ->
            findNavController().navigate(R.id.action_list_to_detail, bundleOf("placeId" to item.id))
        })
        binding.recycler.adapter = adapter

        // ---- Yarıçap Slider'ı ----
        binding.sliderRadius.value = viewModel.radiusKm.value
        updateRadiusLabel(viewModel.radiusKm.value)
        binding.sliderRadius.setLabelFormatter { v -> if (v >= MAX_RADIUS_KM) getString(R.string.radius_all) else "${v.toInt()} km" }
        binding.sliderRadius.addOnChangeListener { _, value, _ ->
            viewModel.radiusKm.value = value
            updateRadiusLabel(value)
        }

        // ---- Sıralama butonları ----
        val sortButtons = mapOf(
            Sort.DISTANCE to R.id.btn_sort_distance,
            Sort.RATING to R.id.btn_sort_rating,
            Sort.NAME to R.id.btn_sort_name
        )
        binding.toggleSort.check(sortButtons.getValue(viewModel.sort.value))
        binding.toggleSort.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId != -1) {
                viewModel.sort.value = sortButtons.entries.first { it.value == checkedId }.key
                binding.recycler.scrollToPosition(0)
            }
        }

        // ---- Veriler ----
        viewModel.items.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibleIf(list.isEmpty())
            binding.tvCount.text = resources.getQuantityString(R.plurals.place_count, list.size, list.size)
        }
        viewModel.hasLocation.observe(viewLifecycleOwner) { has ->
            binding.cardNoLocation.visibleIf(!has)
            binding.sliderRadius.isEnabled = has
        }
    }

    private fun updateRadiusLabel(value: Float) {
        binding.tvRadius.text = if (value >= MAX_RADIUS_KM) getString(R.string.radius_all)
        else getString(R.string.radius_value, value.toInt())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
