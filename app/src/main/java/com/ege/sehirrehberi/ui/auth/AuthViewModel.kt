package com.ege.sehirrehberi.ui.auth

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import com.ege.sehirrehberi.R
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ege.sehirrehberi.data.repository.AuthRepository
import com.ege.sehirrehberi.ui.common.app
import kotlinx.coroutines.launch

/**
 * Giriş/Kayıt ekranının durumunu tutar.
 * ViewModel ekran döndürüldüğünde YOK OLMAZ; seçili sekme (giriş/kayıt) ve
 * yükleniyor durumu korunur.
 */
class AuthViewModel(private val repo: AuthRepository) : ViewModel() {

    enum class Mode { LOGIN, REGISTER }
    enum class Field { NAME, USERNAME, PASSWORD, CONFIRM }

    /** Ekran durumu */
    sealed class State {
        data object Idle : State()
        data object Loading : State()
        data object Success : State()
        data class Error(@StringRes val messageRes: Int, val field: Field? = null) : State()
    }

    private val _mode = MutableLiveData(Mode.LOGIN)
    val mode: LiveData<Mode> = _mode

    private val _state = MutableLiveData<State>(State.Idle)
    val state: LiveData<State> = _state

    fun setMode(mode: Mode) {
        if (_mode.value != mode) {
            _mode.value = mode
            _state.value = State.Idle
        }
    }

    fun submit(name: String, username: String, password: String, confirm: String) {
        val isRegister = _mode.value == Mode.REGISTER

        // ---- Form doğrulama ----
        val error = when {
            isRegister && name.isBlank() -> State.Error(R.string.err_name_required, Field.NAME)
            username.trim().length < 3 -> State.Error(R.string.err_username_short, Field.USERNAME)
            !username.trim().matches(Regex("^[A-Za-z0-9_.]+$")) ->
                State.Error(R.string.err_username_chars, Field.USERNAME)
            password.length < 6 -> State.Error(R.string.err_password_short, Field.PASSWORD)
            isRegister && password != confirm -> State.Error(R.string.err_password_mismatch, Field.CONFIRM)
            else -> null
        }
        if (error != null) {
            _state.value = error
            return
        }

        // ---- Veritabanı işlemi (arka planda) ----
        _state.value = State.Loading
        viewModelScope.launch {
            val result = if (isRegister) repo.register(username, name, password) else repo.login(username, password)
            _state.value = when (result) {
                is AuthRepository.Result.Success -> State.Success
                is AuthRepository.Result.Error -> State.Error(result.messageRes)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AuthViewModel(app.authRepository) }
        }
    }
}
