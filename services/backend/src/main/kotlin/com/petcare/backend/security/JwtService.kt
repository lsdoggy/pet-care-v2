package com.petcare.backend.security

import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.Date
import javax.crypto.SecretKey
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

@Service
class JwtService(
    @Value("\${app.jwt.secret}") secret: String,
    @param:Value("\${app.jwt.expiration}") private val expiration: Duration,
    private val users: UserRepository,
) {
    private val key: SecretKey

    init {
        this.key = Keys.hmacShaKeyFor(secret.toByteArray(StandardCharsets.UTF_8))
    }

    fun generateToken(user: UserEntity): String {
        val now = Date()
        return Jwts.builder()
            .subject(user.email)
            .claim("uid", user.id)
            .claim("sv", user.sessionVersion)
            .issuedAt(now)
            .expiration(Date(now.getTime() + expiration.toMillis()))
            .signWith(key)
            .compact()
    }

    @Throws(JwtException::class)
    fun extractSubject(token: String): String {
        val claims = Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload()
        val version = claims.get("sv", Int::class.javaObjectType)
        return users.findByEmailIgnoreCase(claims.getSubject())
            .filter { user -> !user.isDeactivated() }
            .filter { user -> user.sessionVersion == (version ?: 0) }
            .map(UserEntity::email)
            .orElseThrow { JwtException("Invalid session") }
    }
}
