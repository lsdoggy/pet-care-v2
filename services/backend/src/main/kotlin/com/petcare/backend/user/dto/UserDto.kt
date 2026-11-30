package com.petcare.backend.user.dto

import com.petcare.backend.user.UserEntity
import java.time.Instant

@JvmRecord
data class UserDto(
    val id: Long,
    val email: String,
    /** Design Sprint 1: optional display name collected at sign-up. */
    val firstName: String?,
    /** Design Sprint 1: optional contact phone collected at sign-up. */
    val phone: String?,
    /** Sprint 6: profile push switch (Push On/Off). */
    val pushNotificationsEnabled: Boolean,
    /** Sprint 6: profile email switch (Email On/Off, opt-in). */
    val emailNotificationsEnabled: Boolean,
    val hourReminderEnabled: Boolean,
    val dayReminderEnabled: Boolean,
    val overdueReminderEnabled: Boolean,
    val lowStockNotificationEnabled: Boolean,
    val createdAt: Instant,
) {
    companion object {
        @JvmStatic
        fun from(entity: UserEntity): UserDto = UserDto(
            requireNotNull(entity.id),
            entity.email,
            entity.firstName,
            entity.phone,
            entity.pushNotificationsEnabled,
            entity.emailNotificationsEnabled,
            entity.hourReminderEnabled,
            entity.dayReminderEnabled,
            entity.overdueReminderEnabled,
            entity.lowStockNotificationEnabled,
            entity.createdAt,
        )
    }
}
