package com.ege.sehirrehberi.ui.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.local.SeedPhotos
import com.ege.sehirrehberi.databinding.DialogPhotoViewerBinding
import com.ege.sehirrehberi.databinding.ItemPhotoFullBinding
import com.ege.sehirrehberi.util.IntentUtils
import com.ege.sehirrehberi.util.PHOTO_TIMEOUT_MS
import com.ege.sehirrehberi.util.photoSource
import com.ege.sehirrehberi.util.smallPhoto
import com.ege.sehirrehberi.util.visibleIf

/** TAM EKRAN FOTOĞRAF: kaydırarak gezme, iki parmakla veya çift dokunuşla yakınlaştırma (ZoomImageView). */
class PhotoViewerDialog : DialogFragment() {

    private var _binding: DialogPhotoViewerBinding? = null
    private val binding get() = _binding!!
    private val photos: List<String> get() = requireArguments().getStringArrayList(ARG_PHOTOS).orEmpty()

    private val pageCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) = renderPage(position)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_FRAME, R.style.Theme_SehirRehberi_PhotoViewer)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogPhotoViewerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.pager.adapter = Pages(photos)
        binding.pager.registerOnPageChangeCallback(pageCallback)
        if (savedInstanceState == null) {
            val start = requireArguments().getInt(ARG_START)
            binding.pager.setCurrentItem(start, false)
            renderPage(start)
        }
        binding.btnClose.setOnClickListener { dismiss() }
    }

    private fun renderPage(position: Int) {
        val b = _binding ?: return
        b.tvCounter.visibleIf(photos.size > 1)
        b.tvCounter.text = getString(R.string.photo_counter, position + 1, photos.size)
        val credit = SeedPhotos.creditFor(photos.getOrNull(position))
        b.tvCredit.visibleIf(credit != null)
        b.tvCredit.text = credit?.let { getString(R.string.photo_credit, it.author, it.license) }
        b.tvCredit.setOnClickListener { credit?.let { IntentUtils.openWebsite(requireContext(), it.pageUrl) } }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.pager.unregisterOnPageChangeCallback(pageCallback)
        binding.pager.adapter = null
        _binding = null
    }

    private class Pages(private val photos: List<String>) : RecyclerView.Adapter<Pages.VH>() {
        class VH(val b: ItemPhotoFullBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemPhotoFullBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = photos.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            // Detaydaki küçük boy önbellekteyse önce o görünür; büyüğü yüklenemezse (internet yok) o kalır
            val glide = Glide.with(holder.b.ivFull)
            val small = photoSource(smallPhoto(photos[position]))
            glide.load(photoSource(photos[position])).timeout(PHOTO_TIMEOUT_MS)
                .thumbnail(glide.load(small).onlyRetrieveFromCache(true))
                .error(glide.load(small).timeout(PHOTO_TIMEOUT_MS))
                .into(holder.b.ivFull)
        }
    }

    companion object {
        const val TAG = "photo_viewer"
        private const val ARG_PHOTOS = "photos"
        private const val ARG_START = "start"

        fun newInstance(photos: List<String>, start: Int) = PhotoViewerDialog().apply {
            arguments = bundleOf(ARG_PHOTOS to ArrayList(photos), ARG_START to start)
        }
    }
}
