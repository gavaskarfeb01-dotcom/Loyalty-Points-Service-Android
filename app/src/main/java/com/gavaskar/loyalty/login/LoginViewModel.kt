package com.gavaskar.loyalty.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LoginEvent {
    data object NavigateHome : LoginEvent
}

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val tokenStore: TokenStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val editableState = MutableStateFlow(LoginUiState())
    private val events = Channel<LoginEvent>(capacity = Channel.BUFFERED)

    val uiState: StateFlow<LoginUiState> = combine(
        editableState,
        networkMonitor.isOnline,
    ) { state, isOnline ->
        state.copy(
            isOnline = isOnline,
            errorMessage = when {
                !isOnline -> "You are offline. Check your connection and try again."
                state.isLockedOut -> "Account locked after 3 failed attempts."
                else -> state.errorMessage
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, editableState.value)

    val loginEvents = events.receiveAsFlow()

    fun onEmailChanged(email: String) {
        editableState.update { it.copy(email = email.trim(), errorMessage = null) }
    }

    fun onPasswordChanged(password: String) {
        editableState.update { it.copy(password = password, errorMessage = null) }
    }

    fun onRememberMeChanged(rememberMe: Boolean) {
        editableState.update { it.copy(rememberMe = rememberMe) }
    }

    fun login() {
        val state = uiState.value
        if (!state.isOnline) {
            editableState.update { it.copy(errorMessage = "You are offline. Check your connection and try again.") }
            return
        }
        if (state.isLockedOut || !state.isLoginEnabled) return

        viewModelScope.launch {
            editableState.update { it.copy(isLoading = true, errorMessage = null) }

            val result = withContext(ioDispatcher) {
                authRepository.login(state.email, state.password)
            }

            result.fold(
                onSuccess = { token ->
                    if (state.rememberMe) {
                        withContext(ioDispatcher) { tokenStore.saveToken(token) }
                    }
                    editableState.update { it.copy(isLoading = false, failureCount = 0, errorMessage = null) }
                    events.send(LoginEvent.NavigateHome)
                },
                onFailure = {
                    editableState.update { current ->
                        val nextFailureCount = current.failureCount + 1
                        current.copy(
                            isLoading = false,
                            failureCount = nextFailureCount,
                            errorMessage = if (nextFailureCount >= LoginUiState.MAX_FAILURES) {
                                "Account locked after 3 failed attempts."
                            } else {
                                "Invalid email or password."
                            },
                        )
                    }
                },
            )
        }
    }
}
