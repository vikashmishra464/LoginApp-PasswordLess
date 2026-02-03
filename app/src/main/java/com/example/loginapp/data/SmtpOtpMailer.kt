package com.example.loginapp.data

import java.util.Properties
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class SmtpOtpMailer(
    private val config: SmtpConfig
) : OtpMailer {

    override fun sendOtp(toEmail: String, otp: String): Result<Unit> {
        if (!config.isValid) {
            return Result.failure(IllegalStateException("SMTP not configured: set sender email and app password"))
        }
        if (toEmail.isBlank()) return Result.failure(IllegalArgumentException("Recipient email is blank"))

        return runCatching {
            val props = Properties().apply {
                put("mail.smtp.host", config.host)
                put("mail.smtp.port", config.port.toString())
                put("mail.smtp.auth", "true")
                put("mail.smtp.starttls.enable", "true")
            }

            val session = Session.getInstance(
                props,
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(config.senderEmail, config.appPassword)
                    }
                }
            )

            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(config.senderEmail, "LoginApp"))
                setRecipient(Message.RecipientType.TO, InternetAddress(toEmail.trim()))
                subject = "Your login code"
                setText(
                    "Your one-time code is: $otp\n\nIt expires in 60 seconds. Do not share this code.",
                    "UTF-8"
                )
            }

            Transport.send(message)
        }
    }
}
