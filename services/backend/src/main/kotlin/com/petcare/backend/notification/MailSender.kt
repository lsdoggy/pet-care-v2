package com.petcare.backend.notification

/**
 * Sprint 6: email transport abstraction (implemented by [SmtpMailSender]).
 * Exception-free API: returns delivery success so the service can set channel_status.
 */
fun interface MailSender {
    fun send(to: String, subject: String, body: String): Boolean
}
