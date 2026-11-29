package com.petcare.backend.auth

import com.petcare.backend.user.UserService
import com.petcare.backend.user.dto.AuthResponse
import com.petcare.backend.user.dto.LoginRequest
import com.petcare.backend.user.dto.RegisterRequest
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.task.TaskExecutor
import org.springframework.core.task.TaskRejectedException
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val userService: UserService,
    @param:Qualifier("accessLinkExecutor") private val accessLinkExecutor: TaskExecutor,
) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRequest): AuthResponse = userService.register(request)

    @JvmRecord
    data class RestoreAccountRequest(
        val token: String?,
    )

    @PostMapping("/restore-account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun restore(@RequestBody request: RestoreAccountRequest) {
        userService.restore(request.token)
    }

    @JvmRecord
    data class AccessLinkRequest(
        @field:NotBlank
        @field:Email
        @field:Size(max = 255)
        val email: String?,
    )

    @JvmRecord
    data class ResetPasswordRequest(
        val token: String?,
        @field:NotBlank
        @field:Size(min = 8, max = 72)
        val password: String?,
    )

    @PostMapping("/request-access-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun requestAccessLink(@Valid @RequestBody request: AccessLinkRequest) {
        try {
            accessLinkExecutor.execute { userService.sendAccessLink(requireNotNull(request.email)) }
        } catch (e: TaskRejectedException) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email requests are temporarily unavailable")
        }
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun resetPassword(@Valid @RequestBody request: ResetPasswordRequest) {
        userService.resetPassword(request.token, requireNotNull(request.password))
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): AuthResponse = userService.login(request)
}
