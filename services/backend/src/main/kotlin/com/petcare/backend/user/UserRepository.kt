package com.petcare.backend.user

import jakarta.persistence.LockModeType
import java.time.Instant
import java.util.Optional
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface UserRepository : JpaRepository<UserEntity, Long> {
    fun findByEmailIgnoreCase(email: String): Optional<UserEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findForUpdateByEmailIgnoreCase(email: String): Optional<UserEntity>

    @Modifying
    @Query("""
                update UserEntity u set u.recoveryTokenHash = null, u.recoveryTokenExpiresAt = null
                where u.recoveryTokenHash = :hash and u.recoveryTokenExpiresAt > :now
                """)
    fun restoreByRecoveryTokenHash(hash: String, now: Instant): Int

    @Modifying
    @Query("""
                update UserEntity u set u.passwordHash = :passwordHash, u.sessionVersion = u.sessionVersion + 1,
                    u.passwordResetTokenHash = null, u.passwordResetTokenExpiresAt = null
                where u.passwordResetTokenHash = :hash and u.recoveryTokenHash is null
                    and u.passwordResetTokenExpiresAt > :now
                """)
    fun resetPassword(hash: String, passwordHash: String, now: Instant): Int

    fun existsByEmailIgnoreCase(email: String): Boolean
}
