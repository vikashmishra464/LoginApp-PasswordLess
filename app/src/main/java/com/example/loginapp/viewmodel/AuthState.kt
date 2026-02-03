package com.example.loginapp.viewmodel

sealed class AuthState {

    data class Login(
        val email: String = "",
        val isLoading: Boolean = false,
        val error: String? = null
    ) : AuthState()

    data class OtpSent(
        val email: String,
        val otpInput: String = "",
        val remainingSeconds: Long = 0,
        val attemptsLeft: Int = 3,
        val isLoading: Boolean = false,
        val error: String? = null
    ) : AuthState()

    data class Session(
        val email: String,
        val sessionStartMillis: Long
    ) : AuthState()
}
