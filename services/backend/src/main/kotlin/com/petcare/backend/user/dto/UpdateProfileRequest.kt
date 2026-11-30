package com.petcare.backend.user.dto

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** Editable profile fields; blank values clear the optional field. */
@JvmRecord
data class UpdateProfileRequest(
    @field:Size(max = 80)
    val firstName: String?,
    @field:Pattern(regexp = "^\$|^\\+?[0-9 \\-()]{6,20}\$", message = "Phone number format is invalid")
    @field:Size(max = 20)
    val phone: String?,
)
