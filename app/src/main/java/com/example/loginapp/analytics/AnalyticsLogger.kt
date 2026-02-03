package com.example.loginapp.analytics

import timber.log.Timber

object AnalyticsLogger {

    private const val TAG = "AuthAnalytics"

    fun logOtpGenerated(email: String) {
        Timber.tag(TAG).i("OTP generated for email=%s", maskEmail(email))
    }

    fun logOtpValidationSuccess(email: String) {
        Timber.tag(TAG).i("OTP validation success for email=%s", maskEmail(email))
    }

    fun logOtpValidationFailure(email: String, reason: String) {
        Timber.tag(TAG).w("OTP validation failure for email=%s reason=%s", maskEmail(email), reason)
    }

    fun logLogout(email: String, sessionDurationSeconds: Long) {
        Timber.tag(TAG).i("Logout email=%s sessionDurationSeconds=%d", maskEmail(email), sessionDurationSeconds)
    }

    private fun maskEmail(email: String): String {
        if (email.length < 3) return "***"
        val at = email.indexOf('@')
        return if (at > 2) "${email.take(2)}***${email.drop(at)}" else "***"
    }
}
