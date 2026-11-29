package com.petcare.backend.user.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

@JvmRecord
data class RegisterRequest(
    @field:NotBlank
    @field:Email
    @field:Size(max = 255)
    val email: String?,
    @field:NotBlank
    @field:Size(min = 8, max = 72)
    val password: String?,
    @field:Size(max = 80)
    val firstName: String?,
    @field:Pattern(regexp = "^\\+?[0-9 \\-()]{6,20}\$", message = "Phone number format is invalid")
    @field:Size(max = 20)
    val phone: String?,
    @field:Size(max = 64)
    val inviteCode: String?,
)
