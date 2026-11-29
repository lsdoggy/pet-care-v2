package com.petcare.backend.notification

import com.petcare.backend.notification.dto.NotificationDto
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Sprint 6: notification feed endpoints. Layering: Controller -> [NotificationService] -> Repository.
 */
@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController(
    private val notificationService: NotificationService,
) {
    /** Per-user feed, newest first. */
    @GetMapping
    fun list(authentication: Authentication): List<NotificationDto> = notificationService.listForUser(authentication.name)

    /** Unread counter for the bell badge on web/mobile. */
    @GetMapping("/unread-count")
    fun unreadCount(authentication: Authentication): Long = notificationService.unreadCount(authentication.name)

    /** Mark a delivered notification as read (channel_status sent -> read). */
    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.OK)
    fun markRead(@PathVariable id: Long, authentication: Authentication): NotificationDto =
        notificationService.markRead(id, authentication.name)
}
