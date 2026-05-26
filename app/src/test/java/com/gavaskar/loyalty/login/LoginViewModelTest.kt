package com.gavaskar.loyalty.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun validationEnablesAndDisablesLoginButton() = runTest {
        val viewModel = buildViewModel()

        assertThat(viewModel.uiState.value.isLoginEnabled).isFalse()

        viewModel.onEmailChanged("bad-email")
        viewModel.onPasswordChanged("secret1")
        runCurrent()
        assertThat(viewModel.uiState.value.isLoginEnabled).isFalse()

        viewModel.onEmailChanged("traveler@example.com")
        viewModel.onPasswordChanged("secret1")
        runCurrent()

        assertThat(viewModel.uiState.value.isLoginEnabled).isTrue()
    }

    @Test
    fun successfulLoginEmitsNavigationEvent() = runTest {
        val authRepository = FakeAuthRepository(result = Result.success(AuthToken("session-token")))
        val viewModel = buildViewModel(authRepository = authRepository)

        enterValidCredentials(viewModel)
        viewModel.login()
        advanceUntilIdle()

        assertThat(viewModel.loginEvents.first()).isEqualTo(LoginEvent.NavigateHome)
        assertThat(authRepository.calls).isEqualTo(1)
    }

    @Test
    fun failedLoginIncrementsFailureCount() = runTest {
        val authRepository = FakeAuthRepository(result = Result.failure(IllegalArgumentException("Nope")))
        val viewModel = buildViewModel(authRepository = authRepository)

        enterValidCredentials(viewModel)
        viewModel.login()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.failureCount).isEqualTo(1)
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Invalid email or password.")
        assertThat(authRepository.calls).isEqualTo(1)
    }

    @Test
    fun locksOutAfterThreeFailedLogins() = runTest {
        val authRepository = FakeAuthRepository(result = Result.failure(IllegalArgumentException("Nope")))
        val viewModel = buildViewModel(authRepository = authRepository)
        enterValidCredentials(viewModel)

        repeat(3) {
            viewModel.login()
            advanceUntilIdle()
        }

        assertThat(viewModel.uiState.value.failureCount).isEqualTo(3)
        assertThat(viewModel.uiState.value.isLockedOut).isTrue()
        assertThat(viewModel.uiState.value.isLoginEnabled).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Account locked after 3 failed attempts.")

        viewModel.login()
        advanceUntilIdle()
        assertThat(authRepository.calls).isEqualTo(3)
    }

    @Test
    fun offlineShowsMessageAndDoesNotCallAuthService() = runTest {
        val networkMonitor = FakeNetworkMonitor(isOnline = false)
        val authRepository = FakeAuthRepository(result = Result.success(AuthToken("session-token")))
        val viewModel = buildViewModel(
            authRepository = authRepository,
            networkMonitor = networkMonitor,
        )

        enterValidCredentials(viewModel)
        viewModel.login()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isOnline).isFalse()
        assertThat(viewModel.uiState.value.isLoginEnabled).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("You are offline. Check your connection and try again.")
        assertThat(authRepository.calls).isEqualTo(0)
    }

    @Test
    fun rememberMePersistsTokenOnSuccess() = runTest {
        val token = AuthToken("remembered-token")
        val tokenStore = FakeTokenStore()
        val viewModel = buildViewModel(
            authRepository = FakeAuthRepository(result = Result.success(token)),
            tokenStore = tokenStore,
        )

        enterValidCredentials(viewModel)
        viewModel.onRememberMeChanged(true)
        viewModel.login()
        advanceUntilIdle()

        assertThat(tokenStore.savedTokens).containsExactly(token)
    }

    private fun TestScope.buildViewModel(
        authRepository: FakeAuthRepository = FakeAuthRepository(Result.success(AuthToken("session-token"))),
        networkMonitor: FakeNetworkMonitor = FakeNetworkMonitor(isOnline = true),
        tokenStore: FakeTokenStore = FakeTokenStore(),
    ): LoginViewModel = LoginViewModel(
        authRepository = authRepository,
        networkMonitor = networkMonitor,
        tokenStore = tokenStore,
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    private fun TestScope.enterValidCredentials(viewModel: LoginViewModel) {
        viewModel.onEmailChanged("traveler@example.com")
        viewModel.onPasswordChanged("secret1")
        runCurrent()
    }
}

private class FakeAuthRepository(
    private val result: Result<AuthToken>,
) : AuthRepository {
    var calls = 0
        private set

    override suspend fun login(email: String, password: String): Result<AuthToken> {
        calls += 1
        return result
    }
}

private class FakeNetworkMonitor(isOnline: Boolean) : NetworkMonitor {
    override val isOnline = MutableStateFlow(isOnline)
}

private class FakeTokenStore : TokenStore {
    val savedTokens = mutableListOf<AuthToken>()

    override suspend fun saveToken(token: AuthToken) {
        savedTokens += token
    }
}
