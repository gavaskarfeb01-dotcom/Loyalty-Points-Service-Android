package com.gavaskar.loyalty.login

data class AuthToken(val value: String)

interface AuthRepository {
    suspend fun login(email: String, password: String): Result<AuthToken>
}

interface TokenStore {
    suspend fun saveToken(token: AuthToken)
}
