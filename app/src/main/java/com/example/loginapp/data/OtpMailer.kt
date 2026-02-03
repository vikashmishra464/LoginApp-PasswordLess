package com.example.loginapp.data

interface OtpMailer {
    fun sendOtp(toEmail: String, otp: String): Result<Unit>
}
