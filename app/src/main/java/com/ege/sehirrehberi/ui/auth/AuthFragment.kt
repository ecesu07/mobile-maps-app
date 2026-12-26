package com.ege.sehirrehberi.ui.auth

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.ege.sehirrehberi.MainActivity
import com.ege.sehirrehberi.R
import com.ege.sehirrehberi.data.local.SeedData
import com.ege.sehirrehberi.databinding.FragmentAuthBinding
import com.ege.sehirrehberi.ui.auth.AuthViewModel.Field
import com.ege.sehirrehberi.ui.auth.AuthViewModel.Mode
import com.ege.sehirrehberi.ui.auth.AuthViewModel.State
import com.ege.sehirrehberi.util.visibleIf
import com.google.android.material.snackbar.Snackbar

/**
 * EKRAN 1: GİRİŞ / KAYIT (AuthScreen)
 * Üstteki iki parçalı seçiciyle (MaterialButtonToggleGroup) giriş ve kayıt modları arasında geçilir.
 * Kayıt modunda "Ad Soyad" ve "Şifre Tekrar" alanları görünür.
 */
class AuthFragment : Fragment(R.layout.fragment_auth) {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!.form // Form kartı <include id="form"> içinde
    private val viewModel: AuthViewModel by viewModels { AuthViewModel.Factory }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAuthBinding.bind(view)

        // Giriş / Kayıt seçici değişince ViewModel'e bildir
        binding.toggleMode.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId != -1) viewModel.setMode(if (checkedId == R.id.btn_mode_login) Mode.LOGIN else Mode.REGISTER)
        }

        binding.btnSubmit.setOnClickListener { submit() }
        binding.etConfirm.setOnEditorActionListener { _, id, _ -> (id == EditorInfo.IME_ACTION_DONE).also { if (it) submit() } }
        binding.etPassword.setOnEditorActionListener { _, id, _ ->
            (id == EditorInfo.IME_ACTION_DONE && viewModel.mode.value == Mode.LOGIN).also { if (it) submit() }
        }

        // Hoca kontrolü hızlı yapsın diye: demo hesap bilgilerini tek dokunuşla doldur
        binding.btnDemo.setOnClickListener {
            binding.toggleMode.check(R.id.btn_mode_login)
            binding.etUsername.setText("demo")
            binding.etPassword.setText(SeedData.DEMO_PASSWORD)
        }

        viewModel.mode.observe(viewLifecycleOwner) { mode -> renderMode(mode) }
        viewModel.state.observe(viewLifecycleOwner) { state -> renderState(state) }
    }

    private fun submit() {
        viewModel.submit(
            name = binding.etName.text.toString(),
            username = binding.etUsername.text.toString(),
            password = binding.etPassword.text.toString(),
            confirm = binding.etConfirm.text.toString()
        )
    }

    private fun renderMode(mode: Mode) {
        val register = mode == Mode.REGISTER
        // Döndürmeden sonra doğru modun seçili kalması için
        val buttonId = if (register) R.id.btn_mode_register else R.id.btn_mode_login
        if (binding.toggleMode.checkedRadioButtonId != buttonId) binding.toggleMode.check(buttonId)

        binding.tvFormTitle.setText(if (register) R.string.auth_title_register else R.string.auth_title_login)
        binding.tvFormSubtitle.setText(if (register) R.string.auth_subtitle_register else R.string.auth_subtitle_login)

        binding.tilName.visibleIf(register)
        binding.tilConfirm.visibleIf(register)
        binding.btnDemo.visibleIf(!register)
        binding.btnSubmit.setText(if (register) R.string.auth_submit_register else R.string.auth_login)
        binding.etPassword.imeOptions = if (register) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
    }

    private fun renderState(state: State) {
        // Önceki hataları temizle
        listOf(binding.tilName, binding.tilUsername, binding.tilPassword, binding.tilConfirm).forEach { it.error = null }

        binding.progress.visibleIf(state is State.Loading)
        binding.btnSubmit.isEnabled = state !is State.Loading

        when (state) {
            is State.Error -> {
                val target = when (state.field) {
                    Field.NAME -> binding.tilName
                    Field.USERNAME -> binding.tilUsername
                    Field.PASSWORD -> binding.tilPassword
                    Field.CONFIRM -> binding.tilConfirm
                    null -> null
                }
                if (target != null) target.error = state.message
                else Snackbar.make(requireView(), state.message, Snackbar.LENGTH_LONG).show()
            }
            State.Success -> (requireActivity() as MainActivity).resetNavigation() // Haritaya geç
            else -> Unit
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // Bellek sızıntısını önlemek için
    }
}
