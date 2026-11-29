package com.petcare.backend.notification

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class ChannelStatusConverter : AttributeConverter<ChannelStatus?, String?> {
    override fun convertToDatabaseColumn(value: ChannelStatus?): String? = value?.getValue()

    override fun convertToEntityAttribute(value: String?): ChannelStatus? = value?.let(ChannelStatus::fromValue)
}
