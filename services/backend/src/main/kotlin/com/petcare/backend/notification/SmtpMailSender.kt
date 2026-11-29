package com.petcare.backend.notification

import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component

/**
 * Sprint 6: SMTP email delivery via spring-boot-starter-mail (Gmail / Mailgun — see
 * spring.mail.* env vars in application.properties). When SMTP is not configured the
 * bean degrades gracefully: emails are logged and reported as NOT delivered, so the
 * notification row becomes "failed" and the retry pass picks it up later.
 */
@Component
class SmtpMailSender(
    private val mailSenderProvider: ObjectProvider<JavaMailSender>,
    @param:org.springframework.beans.factory.annotation.Value(
                                      "\${spring.mail.from:no-reply@petcare.local}") private val fromAddress: String,
) : MailSender {
    override fun send(to: String, subject: String, body: String): Boolean {
        val sender = mailSenderProvider.getIfAvailable()
        if (sender == null) {
            log.warn("SMTP not configured (spring.mail.host missing) — email skipped")
            return false
        }
        try {
            val message = SimpleMailMessage()
            message.setFrom(fromAddress)
            message.setTo(to)
            message.setSubject(subject)
            message.setText(body)
            sender.send(message)
            return true
        } catch (e: Exception) {
            log.error("SMTP send failed ({})", e.javaClass.simpleName)
            return false
        }
    }

    companion object {
        private val log: Logger = LoggerFactory.getLogger(SmtpMailSender::class.java)
    }
}
