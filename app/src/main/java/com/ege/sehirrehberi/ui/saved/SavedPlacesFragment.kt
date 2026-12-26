package com.ege.sehirrehberi.ui.saved

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.FragmentSavedPlacesBinding
import com.ege.sehirrehberi.ui.common.PlaceAdapter
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.util.onListReady
import com.ege.sehirrehberi.util.openPlaceDetail
import com.ege.sehirrehberi.util.visibleIf
import com.ege.sehirrehberi.util.waitForListOnReturn
import com.google.android.material.snackbar.Snackbar

/**
 * EKRAN 5: KAYDEDİLENLER (SavedPlacesScreen)
 *
 * Kullanıcının kalbe dokunarak kaydettiği mekanlar. Veritabanından geldiği için ÇEVRİMDIŞI çalışır.
 * (Kullanıcının eklediği mekanlar ve hesap işlemleri Profil sekmesindedir: ProfileFragment)
 */
class SavedPlacesFragment : Fragment(R.layout.fragment_saved_places) {

    private var _binding: FragmentSavedPlacesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SavedPlacesViewModel by viewModels { SavedPlacesViewModel.Factory }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSavedPlacesBinding.bind(view)

        waitForListOnReturn()
        val adapter = PlaceAdapter(
            onClick = { item, photo -> openPlaceDetail(R.id.action_saved_to_detail, item.id, photo) },
            onUnfavorite = { item -> unfavorite(item) }
        )
        binding.recycler.setHasFixedSize(true)
        binding.recycler.adapter = adapter

        viewModel.favorites.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list) { _binding?.let { onListReady(it.recycler) } }
            binding.tvCount.text = resources.getQuantityString(R.plurals.place_count, list.size, list.size)
            binding.tvOfflineHint.visibleIf(list.isNotEmpty())
            binding.tvEmpty.visibleIf(list.isEmpty())
        }
    }

    /** Kalbe dokunuldu: hemen çıkarılır, yanlışlıkla basıldıysa "Geri al" ile döner. */
    private fun unfavorite(item: PlaceItem) {
        viewModel.setFavorite(item.id, false)
        Snackbar.make(binding.root, R.string.favorite_removed, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) { viewModel.setFavorite(item.id, true) }
            .setAnchorView(requireActivity().findViewById<View>(R.id.nav_container)) // Yüzen menünün üstünde dursun
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }
}
