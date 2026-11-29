package com.petcare.backend.notification.dto

import jakarta.validation.constraints.NotNull

/** PATCH /api/v1/users/notification-settings body (Sprint 6: profile Push/Email switches). */
@JvmRecord
data class NotificationSettingsRequest(
    @field:NotNull(message = "pushEnabled must be true or false")
    val pushEnabled: Boolean?,
    @field:NotNull(message = "emailEnabled must be true or false")
    val emailEnabled: Boolean?,
    val hourReminderEnabled: Boolean?,
    val dayReminderEnabled: Boolean?,
    val overdueReminderEnabled: Boolean?,
    val lowStockNotificationEnabled: Boolean?,
)
