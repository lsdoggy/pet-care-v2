package com.petcare.backend.user.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@JvmRecord
data class LoginRequest(
    @field:NotBlank
    @field:Email
    @field:Size(max = 255)
    val email: String?,
    @field:NotBlank
    val password: String?,
)
