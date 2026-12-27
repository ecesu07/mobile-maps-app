package com.ege.sehirrehberi.ui.profile

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ege.sehirrehberi.MainActivity
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.FragmentProfileBinding
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.common.PosterAdapter
import com.ege.sehirrehberi.ui.common.setupPosterGrid
import com.ege.sehirrehberi.util.onListReady
import com.ege.sehirrehberi.util.openPlaceDetail
import com.ege.sehirrehberi.util.visibleIf
import com.ege.sehirrehberi.util.waitForListOnReturn
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * PROFİL
 *
 *  - Ad, kullanıcı adı ve istatistikler (favori / eklenen / yorum)
 *  - Ayarlar (tema ve dil, bkz. SettingsSheet) ve çıkış
 *  - "Eklediklerim": kullanıcının eklediği mekanlar, menü butonundan düzenle / sil
 * (Favoriler ayrı sekmededir: SavedPlacesFragment)
 */
class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels { ProfileViewModel.Factory }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentProfileBinding.bind(view)

        waitForListOnReturn()
        val adapter = PosterAdapter(
            corner = PosterAdapter.Corner.Menu { v, item -> showOwnerMenu(v, item) },
            onClick = { item, photo -> openPlaceDetail(R.id.action_profile_to_detail, item.id, photo) }
        )
        binding.recycler.setHasFixedSize(true)
        binding.recycler.setupPosterGrid()
        binding.recycler.adapter = adapter
        setupActions()

        viewModel.user.observe(viewLifecycleOwner) { user ->
            if (user == null) return@observe
            binding.tvAvatar.text = user.displayName.firstOrNull()?.uppercase() ?: "?"
            binding.tvDisplayName.text = user.displayName
            binding.tvUsername.text = getString(R.string.username_format, user.username)
        }
        viewModel.favoriteCount.observe(viewLifecycleOwner) { binding.tvStatFavorites.text = it.toString() }
        viewModel.reviewCount.observe(viewLifecycleOwner) { binding.tvStatReviews.text = it.toString() }
        viewModel.mine.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list) { _binding?.let { onListReady(it.recycler) } }
            binding.tvStatAdded.text = list.size.toString()
            binding.tvEmpty.visibleIf(list.isEmpty())
        }
    }

    private fun setupActions() {
        binding.btnSettings.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(SettingsSheet.TAG) == null) {
                SettingsSheet().show(childFragmentManager, SettingsSheet.TAG)
            }
        }
        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.logout)
                .setMessage(R.string.logout_confirm)
                .setPositiveButton(R.string.logout) { _, _ ->
                    viewModel.logout()
                    (requireActivity() as MainActivity).resetNavigation() // Giriş ekranına dön
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    /** Eklediklerim listesindeki menü: Düzenle / Sil */
    private fun showOwnerMenu(anchor: View, item: PlaceItem) {
        PopupMenu(requireContext(), anchor).apply {
            menuInflater.inflate(R.menu.menu_owner_place, menu)
            setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.action_edit -> findNavController().navigate(
                        R.id.action_profile_to_edit, bundleOf("placeId" to item.id)
                    )
                    R.id.action_delete -> confirmDelete(item)
                }
                true
            }
        }.show()
    }

    private fun confirmDelete(item: PlaceItem) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_place_title)
            .setMessage(getString(R.string.delete_place_named, item.data.place.name))
            .setPositiveButton(R.string.delete) { _, _ -> viewModel.deletePlace(item.data.place) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }
}
