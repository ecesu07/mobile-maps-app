package com.ege.sehirrehberi.ui.saved

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ege.sehirrehberi.MainActivity
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.databinding.FragmentSavedPlacesBinding
import com.ege.sehirrehberi.ui.common.PlaceAdapter
import com.ege.sehirrehberi.ui.common.PlaceItem
import com.ege.sehirrehberi.ui.saved.SavedPlacesViewModel.Tab
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout

/**
 * EKRAN 5: KAYDEDİLENLER VE PROFİL (SavedPlacesScreen)
 *
 *  - Profil kartı: ad, kullanıcı adı, istatistikler (favori / eklenen / yorum)
 *  - "Favorilerim" sekmesi: Favoriye alınan mekanlar (veritabanından → ÇEVRİMDIŞI çalışır)
 *  - "Eklediklerim" sekmesi: Kullanıcının eklediği noktalar, ⋮ menüsünden düzenle / sil
 *  - Karanlık tema anahtarı ve çıkış butonu
 */
class SavedPlacesFragment : Fragment(R.layout.fragment_saved_places) {

    private var _binding: FragmentSavedPlacesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SavedPlacesViewModel by viewModels { SavedPlacesViewModel.Factory }

    private lateinit var favoritesAdapter: PlaceAdapter
    private lateinit var mineAdapter: PlaceAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSavedPlacesBinding.bind(view)

        val openDetail: (PlaceItem) -> Unit = { item ->
            findNavController().navigate(R.id.action_saved_to_detail, bundleOf("placeId" to item.id))
        }
        favoritesAdapter = PlaceAdapter(onClick = openDetail, onMenu = { v, item -> showFavoriteMenu(v, item) })
        mineAdapter = PlaceAdapter(onClick = openDetail, onMenu = { v, item -> showOwnerMenu(v, item) })

        setupTabs()
        setupProfileActions()

        viewModel.user.observe(viewLifecycleOwner) { user ->
            if (user == null) return@observe
            binding.tvAvatar.text = user.displayName.firstOrNull()?.uppercase() ?: "?"
            binding.tvDisplayName.text = user.displayName
            binding.tvUsername.text = getString(R.string.username_format, user.username)
        }
        viewModel.favorites.observe(viewLifecycleOwner) { binding.tvStatFavorites.text = it.size.toString() }
        viewModel.mine.observe(viewLifecycleOwner) { binding.tvStatAdded.text = it.size.toString() }
        viewModel.reviewCount.observe(viewLifecycleOwner) { binding.tvStatReviews.text = it.toString() }

        viewModel.tab.observe(viewLifecycleOwner) { tab ->
            val index = tab.ordinal
            if (binding.tabs.selectedTabPosition != index) binding.tabs.getTabAt(index)?.select()
            binding.recycler.adapter = if (tab == Tab.FAVORITES) favoritesAdapter else mineAdapter
            binding.tvEmpty.setText(if (tab == Tab.FAVORITES) R.string.empty_favorites else R.string.empty_mine)
            binding.tvOfflineHint.visibleIf(tab == Tab.FAVORITES)
        }
        viewModel.visibleList.observe(viewLifecycleOwner) { list ->
            (binding.recycler.adapter as? PlaceAdapter)?.submitList(list)
            binding.tvEmpty.visibleIf(list.isEmpty())
        }
        // Her iki listeyi de güncel tut (sekme değişince anında görünsün)
        viewModel.favorites.observe(viewLifecycleOwner) { favoritesAdapter.submitList(it) }
        viewModel.mine.observe(viewLifecycleOwner) { mineAdapter.submitList(it) }
    }

    private fun setupTabs() {
        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) =
                viewModel.selectTab(if (tab.position == 0) Tab.FAVORITES else Tab.MINE)
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun setupProfileActions() {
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

    /** Favoriler listesindeki ⋮ menüsü */
    private fun showFavoriteMenu(anchor: View, item: PlaceItem) {
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, 1, 0, R.string.favorite_remove)
            setOnMenuItemClickListener {
                viewModel.removeFavorite(item.id)
                Snackbar.make(binding.root, R.string.favorite_removed, Snackbar.LENGTH_SHORT).show()
                true
            }
        }.show()
    }

    /** Eklediklerim listesindeki ⋮ menüsü: Düzenle / Sil */
    private fun showOwnerMenu(anchor: View, item: PlaceItem) {
        PopupMenu(requireContext(), anchor).apply {
            menuInflater.inflate(R.menu.menu_owner_place, menu)
            setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.action_edit -> findNavController().navigate(
                        R.id.action_saved_to_edit, bundleOf("placeId" to item.id)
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
