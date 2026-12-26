package com.ege.sehirrehberi.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.SehirRehberiApp
import com.ege.sehirrehberi.databinding.SheetSettingsBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * AYARLAR PANELİ (alttan açılan BottomSheet)
 *
 *  - Tema: Koyu / Açık  -> SessionManager'a kaydedilir, AppCompat gece modu değişir
 *  - Dil : Türkçe / English              -> AppCompatDelegate.setApplicationLocales (uygulamaya özel dil)
 *
 * İki ayar da Activity'yi yeniden oluşturur; panel bir DialogFragment olduğu için
 * yeniden oluşturulduktan sonra AÇIK kalır ve kullanıcı değişikliği anında görür.
 * Uygulama dili Android 13+ cihazlarda sistem tarafından, eskilerde AppCompat tarafından saklanır
 * (AndroidManifest'teki AppLocalesMetadataHolderService).
 */
class SettingsSheet : BottomSheetDialogFragment() {

    private var _binding: SheetSettingsBinding? = null
    private val binding get() = _binding!!
    private val app get() = requireActivity().application as SehirRehberiApp

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ---- Tema ----
        // Önce mevcut durumu işaretle, sonra dinleyiciyi bağla (yoksa açılışta tetiklenir)
        binding.groupTheme.check(if (app.session.isDarkTheme) R.id.btn_theme_dark else R.id.btn_theme_light)
        binding.groupTheme.setOnCheckedChangeListener { _, checkedId ->
            val dark = checkedId == R.id.btn_theme_dark
            if (dark != app.session.isDarkTheme) app.session.isDarkTheme = dark
        }

        // ---- Dil ----
        val isTurkish = resources.configuration.locales[0].language == LANG_TR
        binding.groupLanguage.check(if (isTurkish) R.id.btn_lang_tr else R.id.btn_lang_en)
        binding.groupLanguage.setOnCheckedChangeListener { _, checkedId ->
            val tag = if (checkedId == R.id.btn_lang_tr) LANG_TR else LANG_EN
            if (tag != resources.configuration.locales[0].language) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
            }
        }
    }

    /** Yatay ekranda yükseklik az olduğu için panel yarım açılmasın, hep tam açılsın. */
    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "settings_sheet"
        private const val LANG_TR = "tr"
        private const val LANG_EN = "en"
    }
}
