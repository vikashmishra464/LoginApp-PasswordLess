package com.example.loginapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.loginapp.BuildConfig
import com.example.loginapp.analytics.AnalyticsLogger
import com.example.loginapp.data.OtpManager
import com.example.loginapp.data.OtpMailer
import com.example.loginapp.data.SmtpConfig
import com.example.loginapp.data.SmtpOtpMailer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class AuthViewModel(
    private val otpManager: OtpManager = OtpManager(),
    private val otpMailer: OtpMailer? = null
) : ViewModel() {

    private val mailer: OtpMailer
        get() = otpMailer ?: SmtpOtpMailer(
            SmtpConfig(
                senderEmail = BuildConfig.SMTP_SENDER_EMAIL.orEmpty(),
                appPassword = BuildConfig.SMTP_APP_PASSWORD.orEmpty()
            )
        )

    private val _state = MutableStateFlow<AuthState>(AuthState.Login())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private var otpCountdownJob: Job? = null

    fun onEmailChange(email: String) {
        _state.update { current ->
            when (current) {
                is AuthState.Login -> current.copy(email = email, error = null)
                else -> current
            }
        }
    }

    fun onOtpChange(otp: String) {
        val filtered = otp.filter { it.isDigit() }.take(6)
        _state.update { current ->
            when (current) {
                is AuthState.OtpSent -> current.copy(otpInput = filtered, error = null)
                else -> current
            }
        }
    }

    fun sendOtp() {
        val email = when (val s = _state.value) {
            is AuthState.Login -> s.email
            is AuthState.OtpSent -> s.email
            else -> null
        }?.trim()?.takeIf { it.isNotBlank() } ?: return

        _state.update { current ->
            when (current) {
                is AuthState.Login -> current.copy(isLoading = true, error = null)
                is AuthState.OtpSent -> current.copy(isLoading = true, error = null)
                else -> current
            }
        }

        viewModelScope.launch {
            otpCountdownJob?.cancel()
            val otp = otpManager.generateOtp(email)
            if (otp.isEmpty()) {
                _state.update { current ->
                    when (current) {
                        is AuthState.Login -> current.copy(isLoading = false, error = "Invalid email")
                        is AuthState.OtpSent -> current.copy(isLoading = false, error = "Invalid email")
                        else -> current
                    }
                }
                return@launch
            }
            val sendResult = withContext(Dispatchers.IO) { mailer.sendOtp(email, otp) }
            sendResult.onFailure { e ->
                _state.update { current ->
                    when (current) {
                        is AuthState.Login -> current.copy(isLoading = false, error = "Could not send email: ${e.message}")
                        is AuthState.OtpSent -> current.copy(isLoading = false, error = "Could not send email: ${e.message}")
                        else -> current
                    }
                }
                return@launch
            }
            AnalyticsLogger.logOtpGenerated(email)
            val attempts = otpManager.getAttemptsLeft(email)
            _state.value = AuthState.OtpSent(
                email = email,
                remainingSeconds = 60,
                attemptsLeft = attempts,
                isLoading = false
            )
            startOtpCountdown(email)
        }
    }

    private fun startOtpCountdown(email: String) {
        otpCountdownJob?.cancel()
        otpCountdownJob = viewModelScope.launch {
            var remaining = 60L
            while (remaining > 0) {
                delay(1000)
                remaining = otpManager.getRemainingSeconds(email)
                _state.update { current ->
                    if (current is AuthState.OtpSent && current.email.equals(email, ignoreCase = true))
                        current.copy(remainingSeconds = remaining)
                    else current
                }
            }
        }
    }

    fun verifyOtp() {
        val current = _state.value as? AuthState.OtpSent ?: return
        val email = current.email
        val userOtp = current.otpInput

        if (userOtp.length != 6) {
            _state.update { (it as? AuthState.OtpSent)?.copy(error = "Enter 6 digits") ?: it }
            return
        }

        _state.update { (it as? AuthState.OtpSent)?.copy(isLoading = true, error = null) ?: it }

        viewModelScope.launch {
            when (val result = otpManager.validateOtp(email, userOtp)) {
                is OtpManager.ValidationResult.Success -> {
                    AnalyticsLogger.logOtpValidationSuccess(email)
                    otpCountdownJob?.cancel()
                    _state.value = AuthState.Session(
                        email = email,
                        sessionStartMillis = System.currentTimeMillis()
                    )
                }
                is OtpManager.ValidationResult.Failure -> {
                    val reason = when (result.reason) {
                        OtpManager.OtpFailureReason.EXPIRED -> "OTP expired. Request a new one."
                        OtpManager.OtpFailureReason.INCORRECT -> "Wrong OTP. ${otpManager.getAttemptsLeft(email)} attempts left."
                        OtpManager.OtpFailureReason.NO_ATTEMPTS_LEFT -> "No attempts left. Request a new OTP."
                        OtpManager.OtpFailureReason.NO_OTP -> "Please request an OTP first."
                    }
                    AnalyticsLogger.logOtpValidationFailure(email, result.reason.name)
                    val attempts = otpManager.getAttemptsLeft(email)
                    _state.update { s ->
                        if (s is AuthState.OtpSent) s.copy(
                            isLoading = false,
                            error = reason,
                            attemptsLeft = attempts
                        ) else s
                    }
                }
            }
        }
    }

    fun resendOtp() {
        sendOtp()
    }

    fun logout() {
        val current = _state.value as? AuthState.Session ?: return
        val durationSeconds = (System.currentTimeMillis() - current.sessionStartMillis) / 1000
        AnalyticsLogger.logLogout(current.email, durationSeconds)
        _state.value = AuthState.Login(email = current.email)
    }
}
