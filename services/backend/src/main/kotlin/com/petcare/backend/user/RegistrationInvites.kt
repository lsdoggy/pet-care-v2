package com.petcare.backend.user

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.HexFormat
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

@Service
class RegistrationInvites(
    private val jdbc: JdbcTemplate,
    @param:Value("\${app.registration.enabled:true}") private val enabled: Boolean,
) {
    fun redeem(code: String?) {
        if (!enabled) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Registration is closed")
        }
        if (code == null || !code.matches(Regex("[a-f0-9]{64}")) || jdbc.update("""
                        update registration_invites set redeemed_at = current_timestamp
                        where code_hash = ? and redeemed_at is null and revoked_at is null
                        """, hash(code)) != 1) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid or used invitation")
        }
    }

    companion object {
        private fun hash(code: String): String {
            try {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(code.toByteArray(StandardCharsets.US_ASCII)))
            } catch (e: NoSuchAlgorithmException) {
                throw IllegalStateException("SHA-256 is unavailable", e)
            }
        }
    }
}
