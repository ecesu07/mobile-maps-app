package com.ege.sehirrehberi.ui.detail

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.SehirRehberiApp
import com.ege.sehirrehberi.data.model.PlaceWithStats
import com.ege.sehirrehberi.databinding.FragmentPlaceDetailBinding
import com.ege.sehirrehberi.util.IntentUtils
import com.ege.sehirrehberi.util.bindCategoryTag
import com.ege.sehirrehberi.util.distanceTo
import com.ege.sehirrehberi.util.formatDistance
import com.ege.sehirrehberi.util.formatEventDate
import com.ege.sehirrehberi.util.formatRating
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import kotlinx.coroutines.launch

/**
 * EKRAN 3: MEKAN / ETKİNLİK DETAYI (PlaceDetailScreen)
 *
 *  - Kayan fotoğraf galerisi (ViewPager2 + nokta göstergesi) — CollapsingToolbar içinde
 *  - Ortalama puan, puan dağılımı, çalışma saatleri, açık adres
 *  - "Yol Tarifi Al" → Google Maps (örtülü intent)
 *  - Ara / Paylaş / Web sitesi / Takvime ekle (örtülü intent'ler)
 *  - Kullanıcı yorumları (RecyclerView) + 1-5 yıldız yorum ekleme
 *  - Favoriye ekleme (FAB)
 *  - Mekanı ekleyen kişiyse: düzenle / sil menüsü
 */
class PlaceDetailFragment : Fragment(R.layout.fragment_place_detail) {

    private var _binding: FragmentPlaceDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PlaceDetailViewModel by viewModels { PlaceDetailViewModel.Factory }
    private val app get() = requireActivity().application as SehirRehberiApp

    private val photoAdapter = PhotoPagerAdapter()
    private var mediator: TabLayoutMediator? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlaceDetailBinding.bind(view)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_edit -> {
                    findNavController().navigate(R.id.action_detail_to_edit, bundleOf("placeId" to viewModel.placeId))
                    true
                }
                R.id.action_delete -> { confirmDelete(); true }
                else -> false
            }
        }

        // Fotoğraf galerisi + altındaki noktalar
        binding.pagerPhotos.adapter = photoAdapter
        mediator = TabLayoutMediator(binding.tabDots, binding.pagerPhotos) { _, _ -> }.also { it.attach() }

        // Yorumlar listesi
        val reviewAdapter = ReviewAdapter(viewModel.userId)
        binding.recyclerReviews.adapter = reviewAdapter
        binding.recyclerReviews.isNestedScrollingEnabled = false // NestedScrollView içinde akıcı kaydırma

        binding.fabFavorite.setOnClickListener { viewModel.toggleFavorite() }
        binding.btnWriteReview.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(ReviewDialogFragment.TAG) == null) {
                ReviewDialogFragment().show(childFragmentManager, ReviewDialogFragment.TAG)
            }
        }

        // ---- Verileri gözlemle ----
        viewModel.place.observe(viewLifecycleOwner) { p ->
            if (p == null) return@observe // Silinmiş olabilir
            render(p)
        }
        viewModel.reviews.observe(viewLifecycleOwner) { list ->
            reviewAdapter.submitList(list)
            binding.tvNoReviews.visibleIf(list.isEmpty())
        }
        viewModel.myReview.observe(viewLifecycleOwner) { mine ->
            binding.btnWriteReview.setText(if (mine == null) R.string.review_write else R.string.review_edit)
        }
        viewModel.ratingDistribution.observe(viewLifecycleOwner) { renderDistribution(it) }

        // Tek seferlik olaylar: sadece ekran görünürken toplanır
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is PlaceDetailViewModel.Event.Message ->
                            Snackbar.make(binding.root, event.text, Snackbar.LENGTH_SHORT).show()
                        PlaceDetailViewModel.Event.Deleted -> findNavController().navigateUp()
                    }
                }
            }
        }
    }

    private fun render(p: PlaceWithStats) {
        val place = p.place
        val ctx = requireContext()

        binding.collapsing.title = place.name
        photoAdapter.submit(place.photos)
        binding.tabDots.visibleIf(place.photos.size > 1)

        binding.tvName.text = place.name
        binding.tvCategory.bindCategoryTag(place.category)

        // Bilgi şeridi: puan | yorum sayısı | mesafe
        val ratingText = if (p.reviewCount > 0) p.avgRating.formatRating() else "–"
        binding.tvFactRating.text = ratingText
        binding.tvFactReviews.text = p.reviewCount.toString()
        binding.tvFactReviewsLabel.text = resources.getQuantityText(R.plurals.review_word, p.reviewCount)
        val loc = app.locationTracker.location.value
        binding.tvFactDistance.text = loc?.distanceTo(place)?.formatDistance() ?: "–"

        // Yorumlar bölümündeki puan özeti
        binding.tvAvgRating.text = ratingText
        binding.ratingAvg.rating = p.avgRating.toFloat()
        binding.tvRatingCount.text = resources.getQuantityString(R.plurals.review_count, p.reviewCount, p.reviewCount)

        // Favori butonu
        binding.fabFavorite.setImageResource(if (p.isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
        binding.fabFavorite.contentDescription =
            getString(if (p.isFavorite) R.string.favorite_remove else R.string.favorite_add)

        // Etkinlik kartı (sadece etkinliklerde)
        binding.cardEvent.visibleIf(place.eventTime != null)
        place.eventTime?.let { binding.tvEventDate.text = it.formatEventDate() }
        binding.btnCalendar.setOnClickListener { IntentUtils.addToCalendar(ctx, place) }

        // Bilgiler
        binding.tvAddress.text = place.address
        binding.tvHours.text = place.openingHours.ifBlank { getString(R.string.not_specified) }
        binding.rowPhone.visibleIf(!place.phone.isNullOrBlank())
        binding.tvPhone.text = place.phone
        binding.tvDescription.text = place.description

        // ---- Örtülü intent butonları ----
        binding.btnDirections.setOnClickListener { IntentUtils.openDirections(ctx, place) }
        binding.btnShare.setOnClickListener { IntentUtils.sharePlace(ctx, place) }
        binding.btnCall.isEnabled = !place.phone.isNullOrBlank()
        binding.btnCall.setOnClickListener { place.phone?.let { IntentUtils.dial(ctx, it) } }
        binding.btnWebsite.isEnabled = !place.website.isNullOrBlank()
        binding.btnWebsite.setOnClickListener { place.website?.let { IntentUtils.openWebsite(ctx, it) } }

        // Sadece mekanı ekleyen kullanıcı düzenleyip silebilir
        val isOwner = place.ownerId == viewModel.userId
        binding.toolbar.menu.findItem(R.id.action_edit)?.isVisible = isOwner
        binding.toolbar.menu.findItem(R.id.action_delete)?.isVisible = isOwner
    }

    /** 5★ ... 1★ yorum oranlarını yatay çubuklarla gösterir. */
    private fun renderDistribution(counts: IntArray) {
        val total = counts.sum().coerceAtLeast(1)
        // Her satır <include> ile eklenmiş view_rating_row.xml (yıldız etiketi + ilerleme çubuğu)
        val rows = listOf(binding.row5, binding.row4, binding.row3, binding.row2, binding.row1)
        rows.forEachIndexed { i, row ->
            row.tvStar.text = "${5 - i}"
            row.bar.setProgressCompat(counts[i] * 100 / total, true)
        }
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_place_title)
            .setMessage(R.string.delete_place_message)
            .setPositiveButton(R.string.delete) { _, _ -> viewModel.deletePlace() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        mediator?.detach()
        mediator = null
        binding.pagerPhotos.adapter = null
        _binding = null
    }
}
