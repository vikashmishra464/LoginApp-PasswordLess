package com.example.loginapp.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class OtpManager(
    private val otpLength: Int = 6,
    private val expirySeconds: Long = 60,
    private val maxAttempts: Int = 3,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()

    private data class OtpEntry(
        val otp: String,
        val createdAtMillis: Long,
        var attemptsLeft: Int
    )

    private val storage = mutableMapOf<String, OtpEntry>()

    suspend fun generateOtp(email: String): String = mutex.withLock {
        val key = email.trim().lowercase()
        if (key.isBlank()) return@withLock ""

        val otp = (100_000..999_999).random().toString()
        storage[key] = OtpEntry(
            otp = otp,
            createdAtMillis = clock(),
            attemptsLeft = maxAttempts
        )
        otp
    }

    sealed class ValidationResult {
        data object Success : ValidationResult()
        data class Failure(val reason: OtpFailureReason) : ValidationResult()
    }

    enum class OtpFailureReason {
        EXPIRED,
        INCORRECT,
        NO_OTP,
        NO_ATTEMPTS_LEFT
    }

    suspend fun validateOtp(email: String, userOtp: String): ValidationResult = mutex.withLock {
        val key = email.trim().lowercase()
        val entry = storage[key] ?: return@withLock ValidationResult.Failure(OtpFailureReason.NO_OTP)

        if (entry.attemptsLeft <= 0) {
            return@withLock ValidationResult.Failure(OtpFailureReason.NO_ATTEMPTS_LEFT)
        }

        val now = clock()
        val elapsedSeconds = (now - entry.createdAtMillis) / 1000
        if (elapsedSeconds >= expirySeconds) {
            storage.remove(key)
            return@withLock ValidationResult.Failure(OtpFailureReason.EXPIRED)
        }

        if (entry.otp != userOtp.trim()) {
            entry.attemptsLeft--
            return@withLock ValidationResult.Failure(OtpFailureReason.INCORRECT)
        }

        storage.remove(key)
        ValidationResult.Success
    }

    suspend fun getRemainingSeconds(email: String): Long = mutex.withLock {
        val key = email.trim().lowercase()
        val entry = storage[key] ?: return@withLock 0
        val elapsed = (clock() - entry.createdAtMillis) / 1000
        (expirySeconds - elapsed).coerceAtLeast(0)
    }

    suspend fun getAttemptsLeft(email: String): Int = mutex.withLock {
        val key = email.trim().lowercase()
        storage[key]?.attemptsLeft ?: maxAttempts
    }
}
