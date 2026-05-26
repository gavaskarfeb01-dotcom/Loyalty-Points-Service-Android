package com.gavaskar.loyalty.login

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val rememberMe: Boolean = false,
    val isOnline: Boolean = true,
    val isLoading: Boolean = false,
    val failureCount: Int = 0,
    val errorMessage: String? = null,
) {
    val isLockedOut: Boolean = failureCount >= MAX_FAILURES

    val isLoginEnabled: Boolean = email.isValidEmail() &&
        password.length >= MIN_PASSWORD_LENGTH &&
        isOnline &&
        !isLoading &&
        !isLockedOut

    companion object {
        const val MAX_FAILURES = 3
        const val MIN_PASSWORD_LENGTH = 6
    }
}

internal fun String.isValidEmail(): Boolean = contains("@") && substringAfter("@").contains(".")
