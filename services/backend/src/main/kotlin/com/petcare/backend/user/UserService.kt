package com.petcare.backend.user

import com.petcare.backend.error.EmailAlreadyRegisteredException
import com.petcare.backend.isJavaBlank
import com.petcare.backend.notification.MailSender
import com.petcare.backend.notification.dto.NotificationSettingsRequest
import com.petcare.backend.security.JwtService
import com.petcare.backend.user.dto.AuthResponse
import com.petcare.backend.user.dto.LoginRequest
import com.petcare.backend.user.dto.RegisterRequest
import com.petcare.backend.user.dto.UpdateProfileRequest
import com.petcare.backend.user.dto.UserDto
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.HexFormat
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class UserService(
    private val repository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
    private val mailSender: MailSender,
    private val invites: RegistrationInvites,
    @param:Value("\${app.account.recovery-page:}") private val recoveryPage: String,
    @param:Value("\${app.account.password-reset-page:}") private val resetPage: String,
) {
    @Transactional
    fun register(request: RegisterRequest): AuthResponse {
        invites.redeem(request.inviteCode)
        val email = normalize(requireNotNull(request.email))
        if (repository.existsByEmailIgnoreCase(email)) {
            throw EmailAlreadyRegisteredException(email)
        }
        val user = repository.save(UserEntity(
            email,
            checkNotNull(passwordEncoder.encode(requireNotNull(request.password))),
            blankToNull(request.firstName),
            blankToNull(normalizePhone(request.phone)),
        ))
        return AuthResponse.of(jwtService.generateToken(user), UserDto.from(user))
    }

    @Transactional(readOnly = true)
    fun login(request: LoginRequest): AuthResponse {
        val user = repository.findByEmailIgnoreCase(normalize(requireNotNull(request.email)))
            .orElseThrow { BadCredentialsException("Invalid credentials") }
        if (user.isDeactivated() || !passwordEncoder.matches(request.password, user.passwordHash)) {
            throw BadCredentialsException("Invalid credentials")
        }
        return AuthResponse.of(jwtService.generateToken(user), UserDto.from(user))
    }

    @Transactional(readOnly = true)
    fun findByEmail(email: String): UserDto = repository.findByEmailIgnoreCase(normalize(email))
        .map(UserDto::from)
        .orElseThrow { BadCredentialsException("Invalid credentials") }

    @Transactional
    fun updateProfile(request: UpdateProfileRequest, email: String): UserDto {
        val user = repository.findByEmailIgnoreCase(normalize(email))
            .orElseThrow { BadCredentialsException("Invalid credentials") }
        if (request.firstName != null) {
            user.firstName = blankToNull(request.firstName)
        }
        if (request.phone != null) {
            user.phone = blankToNull(normalizePhone(request.phone))
        }
        return UserDto.from(user)
    }

    /** Sprint 6: profile switches — Push On/Off and Email On/Off. */
    @Transactional
    fun updateNotificationSettings(request: NotificationSettingsRequest, email: String): UserDto {
        val user = repository.findByEmailIgnoreCase(normalize(email))
            .orElseThrow { BadCredentialsException("Invalid credentials") }
        user.pushNotificationsEnabled = requireNotNull(request.pushEnabled)
        user.emailNotificationsEnabled = requireNotNull(request.emailEnabled)
        if (request.hourReminderEnabled != null) {
            user.hourReminderEnabled = request.hourReminderEnabled
        }
        if (request.dayReminderEnabled != null) {
            user.dayReminderEnabled = request.dayReminderEnabled
        }
        if (request.overdueReminderEnabled != null) {
            user.overdueReminderEnabled = request.overdueReminderEnabled
        }
        if (request.lowStockNotificationEnabled != null) {
            user.lowStockNotificationEnabled = request.lowStockNotificationEnabled
        }
        return UserDto.from(user)
    }

    @Transactional
    fun deactivate(email: String) {
        val user = repository.findForUpdateByEmailIgnoreCase(normalize(email))
            .filter { account -> !account.isDeactivated() }
            .orElseThrow { BadCredentialsException("Invalid credentials") }
        val page = httpsPage(recoveryPage)
        if (page == null) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Account recovery is unavailable")
        }
        val token = newToken()
        if (!sendRecovery(user, page, token)) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not send recovery email")
        }
        user.deactivate(hash(token), Instant.now().plus(RECOVERY_TTL))
    }

    @Transactional
    fun sendAccessLink(email: String) {
        val user = repository.findForUpdateByEmailIgnoreCase(normalize(email)).orElse(null) ?: return
        val recovering = user.isDeactivated()
        val page = httpsPage(if (recovering) recoveryPage else resetPage)
        if (page == null) {
            return
        }
        val ttl = if (recovering) RECOVERY_TTL else RESET_TTL
        val expiry = user.emailLinkExpiresAt()
        if (expiry != null && expiry.minus(ttl).plus(RESEND_DELAY).isAfter(Instant.now())) {
            return
        }
        val token = newToken()
        val sent = if (recovering) {
            sendRecovery(user, page, token)
        } else {
            mailSender.send(
                user.email,
                "Сброс пароля Pet Care",
                "Чтобы задать новый пароль, откройте ссылку:\n$page#$token",
            )
        }
        if (!sent) {
            return
        }
        val expiresAt = Instant.now().plus(ttl)
        if (recovering) {
            user.setRecoveryToken(hash(token), expiresAt)
        } else {
            user.setPasswordResetToken(hash(token), expiresAt)
        }
    }

    @Transactional
    fun restore(token: String?) {
        if (token == null || !validToken(token) || repository.restoreByRecoveryTokenHash(hash(token), Instant.now()) != 1) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid recovery link")
        }
    }

    @Transactional
    fun resetPassword(token: String?, password: String) {
        if (token == null || !validToken(token) || password.toByteArray(StandardCharsets.UTF_8).size > 72) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password reset request")
        }
        val passwordHash = checkNotNull(passwordEncoder.encode(password))
        if (repository.resetPassword(hash(token), passwordHash, Instant.now()) != 1) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password reset link")
        }
    }

    private fun sendRecovery(user: UserEntity, page: URI, token: String): Boolean = mailSender.send(
        user.email,
        "Восстановление аккаунта Pet Care",
        "Чтобы восстановить аккаунт, откройте ссылку и подтвердите восстановление:\n$page#$token",
    )

    companion object {
        private val RECOVERY_TTL: Duration = Duration.ofHours(24)

        private val RESET_TTL: Duration = Duration.ofMinutes(30)

        private val RESEND_DELAY: Duration = Duration.ofMinutes(1)

        private val RANDOM: SecureRandom = SecureRandom()

        private fun httpsPage(value: String): URI? {
            try {
                val page = URI.create(value)
                if ("https".equals(page.scheme, ignoreCase = true) && page.host != null &&
                    page.fragment == null && page.userInfo == null
                ) {
                    return page
                }
            } catch (ignored: IllegalArgumentException) {}
            return null
        }

        private fun newToken(): String {
            val secret = ByteArray(32)
            RANDOM.nextBytes(secret)
            return HexFormat.of().formatHex(secret)
        }

        private fun validToken(token: String?): Boolean = token != null && token.matches(Regex("[0-9a-f]{64}"))

        private fun hash(token: String): String {
            try {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.toByteArray(StandardCharsets.US_ASCII)))
            } catch (e: NoSuchAlgorithmException) {
                throw IllegalStateException("SHA-256 is unavailable", e)
            }
        }

        private fun normalize(email: String): String = email.trim { it <= ' ' }.lowercase(java.util.Locale.getDefault())

        /** Design Sprint 1: trim optional profile fields; empty strings become null. */
        private fun blankToNull(value: String?): String? {
            if (value == null || value.isJavaBlank()) {
                return null
            }
            return value.trim { it <= ' ' }
        }

        /** Design Sprint 1: strip visual separators from the phone number before storing. */
        private fun normalizePhone(phone: String?): String? {
            if (phone == null) {
                return null
            }
            return phone.replace(Regex("[\\s()\\-]"), "")
        }
    }
}
