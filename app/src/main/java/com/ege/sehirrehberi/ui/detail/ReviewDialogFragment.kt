package com.ege.sehirrehberi.ui.detail

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.DialogReviewBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Yorum yazma / düzenleme penceresi: 1-5 yıldız (RatingBar) + yorum metni.
 *
 * Neden DialogFragment? Normal AlertDialog ekran döndürülünce kaybolur.
 * DialogFragment ise Fragment olduğu için döndürmeden sonra otomatik yeniden
 * oluşturulur; seçilen yıldız ve yazılan metin de korunur.
 */
class ReviewDialogFragment : DialogFragment() {

    // Detay ekranıyla AYNI ViewModel örneği (ownerProducer = üst fragment)
    private val viewModel: PlaceDetailViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { PlaceDetailViewModel.Factory }
    )

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogReviewBinding.inflate(layoutInflater)
        val existing = viewModel.myReview.value?.review

        // İlk açılışta mevcut yorumu doldur (döndürmede view kendi durumunu korur)
        if (savedInstanceState == null && existing != null) {
            binding.ratingInput.rating = existing.rating.toFloat()
            binding.etComment.setText(existing.comment)
        }
        binding.ratingInput.setOnRatingBarChangeListener { _, rating, _ ->
            binding.tvRatingLabel.text = ratingLabel(rating.toInt())
        }
        binding.tvRatingLabel.text = ratingLabel(binding.ratingInput.rating.toInt())

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) R.string.review_write else R.string.review_edit)
            .setView(binding.root)
            .setPositiveButton(R.string.save, null) // Tıklamayı aşağıda kendimiz yönetiyoruz
            .setNegativeButton(R.string.cancel, null)
        if (existing != null) {
            builder.setNeutralButton(R.string.delete) { _, _ -> viewModel.deleteReview() }
        }
        val dialog = builder.create()

        // Kaydet'e basınca doğrulama: Yıldız seçilmediyse pencere kapanmasın
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val rating = binding.ratingInput.rating.toInt()
                if (rating < 1) {
                    binding.tvRatingLabel.text = getString(R.string.review_need_rating)
                    binding.tvRatingLabel.setTextColor(requireContext().getColor(R.color.error))
                } else {
                    viewModel.saveReview(rating, binding.etComment.text.toString())
                    dialog.dismiss()
                }
            }
        }
        return dialog
    }

    private fun ratingLabel(r: Int): String = when (r) {
        1 -> "Terrible"
        2 -> "Poor"
        3 -> "Okay"
        4 -> "Good"
        5 -> "Excellent"
        else -> getString(R.string.review_tap_stars)
    }

    companion object {
        const val TAG = "review_dialog"
    }
}
