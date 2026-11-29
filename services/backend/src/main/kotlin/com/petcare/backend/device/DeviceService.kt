package com.petcare.backend.device

import com.petcare.backend.device.dto.DeviceDto
import com.petcare.backend.device.dto.RegisterDeviceRequest
import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.DeviceNotFoundException
import com.petcare.backend.user.UserRepository
import java.util.Locale
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate

@Service
class DeviceService(
    private val deviceRepository: UserDeviceRepository,
    private val userRepository: UserRepository,
    transactionManager: PlatformTransactionManager,
) {
    private val registrationTransaction = TransactionTemplate(transactionManager).apply {
        propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
    }

    /** Refreshes an existing registration and transfers ownership when switching accounts. */
    fun register(request: RegisterDeviceRequest, email: String): DeviceDto {
        val token = requireNotNull(request.token).trim { it <= ' ' }
        val platform = request.normalizedPlatform()
        return try {
            registrationTransaction.execute { register(token, platform, email, null) }
        } catch (race: DataIntegrityViolationException) {
            // A concurrent first registration may have inserted the same token.
            registrationTransaction.execute { register(token, platform, email, race) }
        }
    }

    private fun register(
        token: String,
        platform: String,
        email: String,
        race: DataIntegrityViolationException?,
    ): DeviceDto {
        val userId = resolveUserId(email)
        val device = deviceRepository.findByToken(token).orElseGet {
            if (race != null) throw race
            deviceRepository.save(UserDeviceEntity(userId, token, platform))
        }
        device.register(userId, platform)
        return DeviceDto.from(device)
    }

    @Transactional(readOnly = true)
    fun listMyDevices(email: String): List<DeviceDto> =
        deviceRepository.findByUserId(resolveUserId(email)).map(DeviceDto::from)

    @Transactional
    fun unregister(deviceId: Long, email: String) {
        if (deviceRepository.deleteOwnedDevice(deviceId, resolveUserId(email)) == 0) {
            throw DeviceNotFoundException(deviceId)
        }
    }

    private fun resolveUserId(email: String): Long =
        userRepository.findByEmailIgnoreCase(email.trim { it <= ' ' }.lowercase(Locale.getDefault()))
            .orElseThrow { AccessDeniedForResourceException("User not found") }
            .persistedId
}
