package com.ege.sehirrehberi.ui.detail

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.SheetReviewBinding
import com.ege.sehirrehberi.util.loadPhoto
import com.ege.sehirrehberi.util.pop
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * YORUM YAZMA / DÜZENLEME PANELİ (alttan açılan BottomSheet)
 *
 *  - Üstte yorum yapılan mekanın fotoğrafı ve adı
 *  - 5 büyük yıldız; seçilen puanın karşılığı ("Mükemmel") başlık olarak yazar
 *  - İsteğe bağlı yorum metni; kullanıcının yorumu varsa silme butonu
 *
 * Bir DialogFragment olduğu için ekran döndürülünce yeniden oluşturulur;
 * seçilen yıldız ve yazılan metin korunur.
 */
class ReviewDialogFragment : BottomSheetDialogFragment() {

    private var _binding: SheetReviewBinding? = null
    private val binding get() = _binding!!

    // Detay ekranıyla AYNI ViewModel örneği (ownerProducer = üst fragment)
    private val viewModel: PlaceDetailViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { PlaceDetailViewModel.Factory }
    )

    /** Seçilen puan (0: henüz seçilmedi). */
    private var rating = 0

    /** Mevcut yorum forma bir kez doldurulur; sonrasında kullanıcının yazdığı ezilmez. */
    private var filled = false

    private lateinit var stars: List<ImageButton>

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rating = savedInstanceState?.getInt(KEY_RATING) ?: 0
        filled = savedInstanceState?.getBoolean(KEY_FILLED) ?: false

        stars = listOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
        stars.forEachIndexed { i, star ->
            star.contentDescription = getString(R.string.rate_star, i + 1)
            star.setOnClickListener {
                rating = i + 1
                renderRating()
                // Seçilen yıldıza kadar hepsi sırayla zıplar
                stars.take(rating).forEachIndexed { k, s -> s.pop(delayMs = k * 45L, haptic = k == 0) }
            }
        }
        renderRating()

        viewModel.place.observe(viewLifecycleOwner) { p ->
            if (p == null) return@observe
            binding.tvPlaceName.text = p.place.name
            binding.ivPlacePhoto.loadPhoto(p.place.photos.firstOrNull(), small = true)
        }
        viewModel.myReview.observe(viewLifecycleOwner) { mine ->
            val existing = mine?.review
            binding.tvTitle.setText(if (existing == null) R.string.review_write else R.string.review_edit)
            binding.btnSend.setText(if (existing == null) R.string.save else R.string.save_changes)
            binding.btnDelete.visibleIf(existing != null)
            if (existing != null && !filled) {
                filled = true
                rating = existing.rating
                binding.etComment.setText(existing.comment)
                renderRating()
            }
        }

        binding.btnClose.setOnClickListener { dismiss() }
        binding.btnSend.setOnClickListener { send() }
        binding.btnDelete.setOnClickListener { confirmDelete() }
    }

    /** Puan seçilmediyse panel kapanmaz, ne yapılacağı yazılır. */
    private fun send() {
        if (rating < 1) {
            binding.tvRatingHint.setText(R.string.review_need_rating)
            binding.tvRatingHint.setTextColor(ContextCompat.getColor(requireContext(), R.color.error))
            return
        }
        viewModel.saveReview(rating, binding.etComment.text.toString())
        dismiss()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.review_delete_title)
            .setMessage(R.string.review_delete_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                viewModel.deleteReview()
                dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Yıldızları ve başlığı seçilen puana göre boyar. */
    private fun renderRating() {
        val on = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.star))
        val off = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ui_card_highest))
        stars.forEachIndexed { i, star ->
            star.imageTintList = if (i < rating) on else off
            star.isSelected = i < rating
        }
        binding.tvRatingLabel.setText(
            when (rating) {
                1 -> R.string.rating_1
                2 -> R.string.rating_2
                3 -> R.string.rating_3
                4 -> R.string.rating_4
                5 -> R.string.rating_5
                else -> R.string.review_question
            }
        )
        // İpucu yalnızca puan seçilene kadar gerekli; yer kaplamaya devam eder ki panel zıplamasın
        binding.tvRatingHint.visibility = if (rating == 0) View.VISIBLE else View.INVISIBLE
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED // Yatay ekranda da tam açılsın
        }
        // Klavye açılınca yazı alanı ve Gönder butonu görünür kalsın
        @Suppress("DEPRECATION")
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_RATING, rating)
        outState.putBoolean(KEY_FILLED, filled)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "review_dialog"
        private const val KEY_RATING = "rating"
        private const val KEY_FILLED = "filled"
    }
}
