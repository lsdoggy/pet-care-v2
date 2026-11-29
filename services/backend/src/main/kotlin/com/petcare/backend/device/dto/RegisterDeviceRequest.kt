package com.petcare.backend.device.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.util.Locale

class RegisterDeviceRequest(
    @field:NotBlank(message = "Push token must not be empty")
    @field:Size(max = 512, message = "Push token must be at most 512 characters")
    val token: String?,

    @field:NotBlank(message = "Platform must not be empty")
    @field:Pattern(regexp = "(?i)^(ios|android|web)$", message = "Platform must be one of: ios, android, web")
    val platform: String?,
) {
    fun normalizedPlatform(): String = requireNotNull(platform).trim { it <= ' ' }.lowercase(Locale.getDefault())
}
