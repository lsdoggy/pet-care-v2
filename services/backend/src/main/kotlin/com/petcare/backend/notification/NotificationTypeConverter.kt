package com.petcare.backend.notification

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class NotificationTypeConverter : AttributeConverter<NotificationType?, String?> {
    override fun convertToDatabaseColumn(value: NotificationType?): String? = value?.getValue()

    override fun convertToEntityAttribute(value: String?): NotificationType? = value?.let(NotificationType::fromValue)
}
