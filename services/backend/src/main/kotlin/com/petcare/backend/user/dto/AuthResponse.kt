package com.petcare.backend.user.dto

@JvmRecord
data class AuthResponse(
    val accessToken: String,
    val tokenType: String,
    val user: UserDto,
) {
    companion object {
        @JvmStatic
        fun of(accessToken: String, user: UserDto): AuthResponse = AuthResponse(accessToken, "Bearer", user)
    }
}
