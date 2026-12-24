package com.wisprflowback.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.data.firebase.AuthRepository
import com.wisprflowback.app.data.firebase.AuthState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    val state: StateFlow<AuthState> = authRepository.state

    fun signIn(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (authRepository.signInWithEmail(email, password).isSuccess) onSuccess()
        }
    }

    fun signUp(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (authRepository.signUpWithEmail(email, password).isSuccess) onSuccess()
        }
    }

    fun signOut() = authRepository.signOut()

    fun clearError() = authRepository.clearError()
}
