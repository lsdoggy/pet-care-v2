package com.petcare.backend.device

import com.petcare.backend.device.dto.DeviceDto
import com.petcare.backend.device.dto.RegisterDeviceRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/devices")
class DeviceController(private val deviceService: DeviceService) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterDeviceRequest, authentication: Authentication): DeviceDto =
        deviceService.register(request, authentication.name)

    @GetMapping
    fun list(authentication: Authentication): List<DeviceDto> =
        deviceService.listMyDevices(authentication.name)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun unregister(@PathVariable("id") id: Long, authentication: Authentication) {
        deviceService.unregister(id, authentication.name)
    }
}
