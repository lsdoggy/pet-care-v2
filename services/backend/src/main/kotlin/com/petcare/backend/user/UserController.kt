package com.petcare.backend.user

import com.petcare.backend.notification.dto.NotificationSettingsRequest
import com.petcare.backend.user.dto.UpdateProfileRequest
import com.petcare.backend.user.dto.UserDto
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users")
class UserController(
    private val userService: UserService,
) {
    @PostMapping("/me/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deactivate(authentication: Authentication) {
        userService.deactivate(authentication.name)
    }

    @GetMapping("/me")
    fun me(authentication: Authentication): UserDto = userService.findByEmail(authentication.name)

    @PatchMapping("/me")
    fun updateProfile(
        @Valid @RequestBody request: UpdateProfileRequest,
        authentication: Authentication,
    ): UserDto = userService.updateProfile(request, authentication.name)

    /** Sprint 6: notification preferences (Push On/Off, Email On/Off) in the profile. */
    @PatchMapping("/notification-settings")
    @ResponseStatus(HttpStatus.OK)
    fun updateNotificationSettings(
        @Valid @RequestBody request: NotificationSettingsRequest,
        authentication: Authentication,
    ): UserDto = userService.updateNotificationSettings(request, authentication.name)
}
