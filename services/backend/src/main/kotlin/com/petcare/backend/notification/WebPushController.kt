package com.petcare.backend.notification

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/web-push")
class WebPushController(
    private val subscriptions: WebPushSubscriptions,
) {
    @GetMapping("/config")
    fun config(): Map<String, String> = mapOf("publicKey" to subscriptions.publicKey())

    @PostMapping("/status")
    fun status(@Valid @RequestBody request: EndpointRequest, auth: Authentication): Map<String, Boolean> = mapOf("subscribed" to subscriptions.isSubscribed(auth.name, requireNotNull(request.endpoint)))

    @PutMapping("/subscription")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun subscribe(@Valid @RequestBody request: EndpointRequest, auth: Authentication) {
        subscriptions.subscribe(auth.name, requireNotNull(request.endpoint))
    }

    @DeleteMapping("/subscription")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun unsubscribe(@Valid @RequestBody request: EndpointRequest, auth: Authentication) {
        subscriptions.unsubscribe(auth.name, requireNotNull(request.endpoint))
    }

    @JvmRecord
    data class EndpointRequest(
        @field:NotBlank
        @field:Size(max = 2048)
        val endpoint: String?,
    )
}
