package com.ege.sehirrehberi.ui.list

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.databinding.FragmentNearbyListBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.PlaceRowAdapter
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Section
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Sort
import com.ege.sehirrehberi.util.bindFilter
import com.ege.sehirrehberi.util.onListReady
import com.ege.sehirrehberi.util.openPlaceDetail
import com.ege.sehirrehberi.util.visibleIf
import com.ege.sehirrehberi.util.waitForListOnReturn
import com.google.android.material.chip.Chip

/**
 * EK EKRAN: MEKANLAR (liste görünümü)
 * Haritaya alternatif olarak tüm mekanları RecyclerView'da listeler.
 *  - Arama kutusu ve kategori çipleri (kaydırırken üstte sabit kalır)
 *  - "Şu an açık" filtresi ve üstte yana kayan vitrin (yaklaşan etkinlikler, sana en yakın)
 *  - Sıralama butonu: en yakın / en iyi puan / A–Z
 *  - Arama, kategori veya sıralama değişince liste en baştan gösterilir
 * (Mesafe sınırı yalnızca harita ekranındaki Mesafe butonundadır.)
 */
class NearbyListFragment : Fragment(R.layout.fragment_nearby_list) {

    private var _binding: FragmentNearbyListBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NearbyListViewModel by viewModels { NearbyListViewModel.Factory }

    /** Seçim değişti: yeni liste gelince en başa kaydırılacak. */
    private var scrollToTopOnNextList = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNearbyListBinding.bind(view)

        viewModel.setCategoryLabels(Category.entries.associateWith { getString(it.labelRes) })

        waitForListOnReturn()
        val openDetail: (PlaceItem, View) -> Unit = { item, photo -> openPlaceDetail(R.id.action_list_to_detail, item.id, photo) }
        val showcaseAdapter = ShowcaseAdapter(openDetail, onSeeAll = { showSection(it) })
        val adapter = PlaceRowAdapter(openDetail).apply {
            // Geri dönünce kaydırma konumu, asıl liste gelene kadar beklensin (vitrin daha önce gelebilir)
            stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        }
        binding.recycler.setHasFixedSize(true) // Ekranı kaplar: içerik değişince yeniden ölçülmez
        binding.recycler.adapter = ConcatAdapter(showcaseAdapter, adapter)

        setupSearch()
        setupChips()
        setupSort()
        setupOpenNow()
        setupSection()

        viewModel.showcase.observe(viewLifecycleOwner) { showcaseAdapter.submit(it) }
        viewModel.items.observe(viewLifecycleOwner) { (list, options) ->
            adapter.submitList(list) {
                // Liste ekrana uygulandıktan SONRA en başa dön. Hemen kaydırılırsa RecyclerView
                // eski ilk kartı yerinde tutup yeni listeyi ortadan gösterir.
                if (scrollToTopOnNextList && options == viewModel.options && _binding != null) {
                    scrollToTopOnNextList = false
                    binding.recycler.scrollToPosition(0)
                }
                _binding?.let { onListReady(it.recycler) }
            }
            binding.tvEmpty.visibleIf(list.isEmpty())
            binding.tvCount.text = resources.getQuantityString(R.plurals.place_count, list.size, list.size)
        }
        viewModel.hasLocation.observe(viewLifecycleOwner) { has ->
            binding.cardNoLocation.visibleIf(!has)
        }
    }

    private fun setupSearch() {
        binding.searchView.setQuery(viewModel.options.query, false)
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String?): Boolean {
                val q = newText.orEmpty()
                if (q != viewModel.options.query) {
                    scrollToTopOnNextList = true
                    viewModel.setQuery(q)
                }
                return true
            }

            override fun onQueryTextSubmit(query: String?): Boolean {
                binding.searchView.clearFocus() // Klavyeyi kapat
                return true
            }
        })
    }

    private fun setupChips() {
        val group = binding.chipGroup
        val options: List<Category?> = listOf(null) + Category.entries // null = Tümü
        options.forEachIndexed { index, category ->
            val chip = layoutInflater.inflate(R.layout.item_filter_chip, group, false) as Chip
            chip.id = CHIP_ID_BASE + index
            chip.bindFilter(category)
            group.addView(chip)
        }
        group.check(CHIP_ID_BASE + options.indexOf(viewModel.options.category))
        group.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val category = options[id - CHIP_ID_BASE]
            if (category != viewModel.options.category) {
                scrollToTopOnNextList = true
                viewModel.setCategory(category)
                renderSection()
            }
        }
    }

    private fun setupSort() {
        renderSort()
        binding.chipSort.setOnClickListener { showSortMenu(it) }
        binding.chipSort.setOnCloseIconClickListener { showSortMenu(binding.chipSort) }
    }

    private fun setupOpenNow() {
        binding.chipOpen.isChecked = viewModel.options.openNow
        binding.chipOpen.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.options.openNow) {
                scrollToTopOnNextList = true
                viewModel.setOpenNow(checked)
            }
        }
    }

    /** "Tümünü gör": bölüm açıkken geri tuşu önce bölümü kapatır. */
    private val closeSectionOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = showSection(null)
    }

    private fun setupSection() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, closeSectionOnBack)
        binding.chipSection.closeIconContentDescription = getString(R.string.see_all_close)
        binding.chipSection.setOnClickListener { showSection(null) }
        binding.chipSection.setOnCloseIconClickListener { showSection(null) }
        renderSection()
    }

    private fun showSection(section: Section?) {
        scrollToTopOnNextList = true
        if (section != null) binding.chipGroup.check(CHIP_ID_BASE) // Kategori: Tümü
        viewModel.setSection(section)
        renderSection()
        binding.scrollChips.smoothScrollTo(0, 0)
    }

    private fun renderSection() {
        val section = viewModel.options.section
        closeSectionOnBack.isEnabled = section != null
        binding.chipSection.visibleIf(section != null)
        section?.let { binding.chipSection.setText(it.titleRes) }
        binding.chipSort.visibleIf(section == null) // Bölümün kendi sırası var
    }

    private fun renderSort() = binding.chipSort.setText(sortLabel(viewModel.options.sort))

    private fun sortLabel(sort: Sort) = when (sort) {
        Sort.DISTANCE -> R.string.sort_distance
        Sort.RATING -> R.string.sort_rating
        Sort.NAME -> R.string.sort_name
    }

    private fun showSortMenu(anchor: View) {
        PopupMenu(requireContext(), anchor).apply {
            Sort.entries.forEach { menu.add(0, it.ordinal, it.ordinal, sortLabel(it)) }
            menu.setGroupCheckable(0, true, true) // Tek seçimli: seçili olanın yanında işaret
            menu.findItem(viewModel.options.sort.ordinal)?.isChecked = true
            setOnMenuItemClickListener { item ->
                val sort = Sort.entries[item.itemId]
                if (sort != viewModel.options.sort) {
                    scrollToTopOnNextList = true
                    viewModel.setSort(sort)
                    renderSort()
                }
                true
            }
        }.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }

    private companion object {
        const val CHIP_ID_BASE = 3000
    }
}
