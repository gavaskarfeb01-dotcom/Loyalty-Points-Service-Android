# Loyalty Points Login - Android

Minimal Android implementation for the consultant assessment login-screen component test track.

## Stack

- Kotlin
- Jetpack Compose + Material 3
- MVVM with `StateFlow` UI state and one-shot navigation events
- JUnit 4 + kotlinx-coroutines-test + Truth for deterministic ViewModel component tests

## Implemented behavior

- Email/password validation controls the login button state.
- Successful login emits a navigation event.
- Failed login attempts increment a failure counter.
- Three failed attempts lock the user out and prevent further service calls.
- Offline state shows an error and does not call the auth service.
- Remember-me persists the returned auth token through an injected `TokenStore`.

## Key files

- `LoginViewModel.kt` — validation, lockout, offline handling, auth orchestration.
- `LoginUiState.kt` — immutable UI state and derived button-enabled state.
- `LoginScreen.kt` — Compose UI bound to ViewModel state.
- `AuthRepository.kt` — injectable auth contract.
- `NetworkMonitor.kt` — injectable network status contract.
- `LoginViewModelTest.kt` — six deterministic component tests matching the assignment.

## Run tests

```bash
./gradlew testDebugUnitTest
```
