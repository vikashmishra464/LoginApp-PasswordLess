package com.example.loginapp.data

data class SmtpConfig(
    val senderEmail: String,
    val appPassword: String,
    val host: String = "smtp.gmail.com",
    val port: Int = 587
) {
    val isValid: Boolean
        get() = senderEmail.isNotBlank() && appPassword.isNotBlank()
}
