package com.petcare.backend.device.dto

import com.petcare.backend.device.UserDeviceEntity
import java.time.Instant

data class DeviceDto(
    val id: Long,
    val tokenPreview: String,
    val platform: String,
    val pushEnabled: Boolean,
    val createdAt: Instant,
    val lastSeenAt: Instant,
) {
    companion object {
        fun from(entity: UserDeviceEntity): DeviceDto = DeviceDto(
            id = requireNotNull(entity.getId()),
            tokenPreview = mask(entity.getToken()),
            platform = entity.getPlatform(),
            pushEnabled = entity.isPushEnabled(),
            createdAt = entity.getCreatedAt(),
            lastSeenAt = entity.getLastSeenAt(),
        )

        private fun mask(token: String): String =
            if (token.length <= 12) token else token.take(6) + "…" + token.takeLast(4)
    }
}
