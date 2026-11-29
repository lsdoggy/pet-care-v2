package com.petcare.backend.device

import jakarta.persistence.LockModeType
import java.util.Optional
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface UserDeviceRepository : JpaRepository<UserDeviceEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByToken(token: String): Optional<UserDeviceEntity>

    fun findByUserIdAndPushEnabledTrue(userId: Long): List<UserDeviceEntity>

    fun findByUserId(userId: Long): List<UserDeviceEntity>

    @Modifying
    @Query("DELETE FROM UserDeviceEntity device WHERE device.id = :id AND device.userId = :userId")
    fun deleteOwnedDevice(@Param("id") id: Long, @Param("userId") userId: Long): Int
}
