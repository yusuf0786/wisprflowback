package com.wisprflowback.app.data.firebase

import android.content.Context
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await

data class AuthAccount(
    val uid: String,
    val email: String?,
    val displayName: String?
)

data class AuthState(
    val firebaseConfigured: Boolean = false,
    val account: AuthAccount? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AuthRepository(private val context: Context) {

    private val configured: Boolean
        get() = FirebaseRuntime.isConfigured(context)

    private val _state = MutableStateFlow(
        AuthState(
            firebaseConfigured = configured,
            account = readCurrentAccount()
        )
    )
    val state: StateFlow<AuthState> = _state.asStateFlow()

    init {
        if (configured) {
            runCatching {
                FirebaseAuth.getInstance().addAuthStateListener { auth ->
                    _state.update {
                        it.copy(firebaseConfigured = true, account = auth.currentUser?.toAccount())
                    }
                }
            }
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<AuthAccount> =
        authenticate(fallbackError = "Unable to sign in") {
            FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(email.trim(), password)
                .await()
        }

    suspend fun signUpWithEmail(email: String, password: String): Result<AuthAccount> =
        authenticate(fallbackError = "Unable to create account") {
            FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(email.trim(), password)
                .await()
        }

    fun signOut() {
        if (configured) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
        _state.update { it.copy(account = null, errorMessage = null) }
    }

    suspend fun deleteAccount(): Result<Unit> {
        if (!configured) return Result.success(Unit)
        return runCatching {
            val user = FirebaseAuth.getInstance().currentUser ?: return@runCatching
            user.delete().await()
            _state.update { it.copy(account = null, errorMessage = null) }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private suspend fun authenticate(
        fallbackError: String,
        action: suspend () -> AuthResult
    ): Result<AuthAccount> {
        if (!configured) {
            return Result.failure(
                IllegalStateException(
                    "Firebase is not configured yet. Add app/google-services.json to enable cloud accounts."
                )
            )
        }
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        return runCatching {
            val result = action()
            val account = result.user?.toAccount() ?: error("Authentication succeeded without user profile")
            _state.update { it.copy(account = account, isLoading = false, errorMessage = null) }
            account
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: fallbackError
                )
            }
        }
    }

    private fun readCurrentAccount(): AuthAccount? {
        if (!configured) return null
        return runCatching { FirebaseAuth.getInstance().currentUser?.toAccount() }.getOrNull()
    }

    private fun FirebaseUser.toAccount() = AuthAccount(
        uid = uid,
        email = email,
        displayName = displayName
    )
}
