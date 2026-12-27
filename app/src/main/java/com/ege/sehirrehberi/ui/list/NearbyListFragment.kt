package com.ege.sehirrehberi.ui.list

import android.animation.ValueAnimator
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupMenu
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.model.Category
import com.ege.sehirrehberi.databinding.FragmentNearbyListBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.PosterAdapter
import com.ege.sehirrehberi.ui.common.setupPosterGrid
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Section
import com.ege.sehirrehberi.ui.list.NearbyListViewModel.Sort
import com.ege.sehirrehberi.util.bindFilter
import com.ege.sehirrehberi.util.onListReady
import com.ege.sehirrehberi.util.openPlaceDetail
import com.ege.sehirrehberi.util.visibleIf
import com.ege.sehirrehberi.util.waitForListOnReturn
import com.google.android.material.chip.Chip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * EK EKRAN: MEKANLAR (liste görünümü)
 * Haritaya alternatif olarak tüm mekanları RecyclerView'da listeler.
 *  - Arama kutusu ve kategori çipleri (kaydırırken üstte sabit kalır)
 *  - En üstte tam genişlikte vitrin; altında kategoriler, "en beğenilen 10", etkinlikler ve en yakınlar
 *  - "Şu an açık" filtresi; afiş ızgarasında kalbe dokununca kaydedilir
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
        val showcaseAdapter = ShowcaseAdapter(
            onClick = openDetail,
            onCategory = { binding.chipGroup.check(CHIP_ID_BASE + 1 + it.ordinal) }, // Üstteki çiple aynı seçim
            onSeeAll = { showSection(it) }
        )
        val headerAdapter = ListHeaderAdapter(onSort = { showSortMenu(it) })
        val adapter = PosterAdapter(
            corner = PosterAdapter.Corner.Favorite { viewModel.toggleFavorite(it) },
            onClick = openDetail
        ).apply {
            // Geri dönünce kaydırma konumu, asıl liste gelene kadar beklensin (vitrin daha önce gelebilir)
            stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        }
        val all = ConcatAdapter(showcaseAdapter, headerAdapter, adapter)
        binding.recycler.setHasFixedSize(true) // Ekranı kaplar: içerik değişince yeniden ölçülmez
        binding.recycler.setupPosterGrid(isFullWidth = { all.getWrappedAdapterAndPosition(it).first !== adapter })
        binding.recycler.adapter = all

        setupHero(openDetail)
        setupSearch()
        setupChips()
        setupOpenNow()
        setupSection()

        viewModel.showcase.observe(viewLifecycleOwner) {
            showcaseAdapter.submit(it)
            renderHero(it?.hero.orEmpty())
        }
        viewModel.items.observe(viewLifecycleOwner) { (list, options) ->
            headerAdapter.state = ListHeaderAdapter.State(
                title = options.section?.titleRes ?: options.category?.labelRes ?: R.string.showcase_all,
                count = list.size,
                sort = if (options.section == null) sortLabel(options.sort) else null // Bölümün kendi sırası var
            ).takeIf { list.isNotEmpty() }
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
        }
        viewModel.hasLocation.observe(viewLifecycleOwner) { has ->
            binding.cardNoLocation.visibleIf(!has)
        }
    }

    // ------------------------------------------------------------------ Vitrin

    private var heroAdapter: HeroAdapter? = null

    private val heroPageCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            // Sayfalar henüz gelmeden bildirilen 0, dönüşte hatırlanan sayfayı ezmesin
            if ((heroAdapter?.itemCount ?: 0) == 0) return
            viewModel.heroPage = position
            renderDots()
        }
    }

    private fun setupHero(openDetail: (PlaceItem, View) -> Unit) {
        heroAdapter = HeroAdapter(openDetail, onToggleFavorite = { viewModel.toggleFavorite(it) })
        binding.pagerHero.adapter = heroAdapter
        binding.pagerHero.registerOnPageChangeCallback(heroPageCallback)

        // Ekran açıkken birkaç saniyede bir sonraki sayfaya geçer; kaydırılırken veya görünmüyorken bekler
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(HERO_DELAY_MS)
                    val pager = binding.pagerHero
                    val count = heroAdapter?.itemCount ?: 0
                    val visible = pager.getGlobalVisibleRect(Rect())
                    if (count > 1 && visible && pager.scrollState == ViewPager2.SCROLL_STATE_IDLE && animationsOn()) {
                        pager.currentItem = (pager.currentItem + 1) % count
                    }
                }
            }
        }
    }

    /** Kullanıcı telefonda animasyonları kapattıysa vitrin kendiliğinden kaymaz. */
    private fun animationsOn() = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    private fun renderHero(list: List<PlaceItem>) {
        binding.hero.visibleIf(list.isNotEmpty())
        val firstLoad = heroAdapter?.itemCount == 0
        val page = viewModel.heroPage
        heroAdapter?.submitList(list) {
            val b = _binding ?: return@submitList
            if (firstLoad && page in list.indices) b.pagerHero.setCurrentItem(page, false)
            renderDots()
        }
    }

    /** Sayfa noktaları: görünen sayfanınki uzun ve parlak. */
    private fun renderDots() {
        val b = _binding ?: return
        val count = heroAdapter?.itemCount ?: 0
        val d = resources.displayMetrics.density
        while (b.dotsHero.childCount > count) b.dotsHero.removeViewAt(0)
        while (b.dotsHero.childCount < count) {
            b.dotsHero.addView(View(requireContext()).apply { setBackgroundResource(R.drawable.bg_dot) })
        }
        for (i in 0 until count) {
            val selected = i == b.pagerHero.currentItem
            b.dotsHero.getChildAt(i).apply {
                alpha = if (selected) 0.9f else 0.35f
                layoutParams = LinearLayout.LayoutParams(((if (selected) 24 else 7) * d).toInt(), (7 * d).toInt()).apply {
                    marginStart = (3 * d).toInt()
                    marginEnd = (3 * d).toInt()
                }
            }
        }
    }

    // ------------------------------------------------------------------ Arama ve filtreler

    private fun setupSearch() {
        binding.searchView.setQuery(viewModel.options.query, false)
        // Yazmaya başlayınca vitrin yukarı kayar, sonuçlara yer açılır
        binding.searchView.setOnQueryTextFocusChangeListener { _, focused -> if (focused) _binding?.appBar?.setExpanded(false) }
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
    }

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
                }
                true
            }
        }.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        binding.pagerHero.unregisterOnPageChangeCallback(heroPageCallback)
        binding.pagerHero.adapter = null
        heroAdapter = null
        _binding = null
    }

    private companion object {
        const val CHIP_ID_BASE = 3000 // Tümü; kategoriler +1'den başlar
        const val HERO_DELAY_MS = 6_000L
    }
}
