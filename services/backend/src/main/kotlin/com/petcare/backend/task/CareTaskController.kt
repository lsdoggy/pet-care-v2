package com.petcare.backend.task

import com.petcare.backend.task.dto.CareTaskDto
import com.petcare.backend.task.dto.CreateTaskRequest
import com.petcare.backend.task.dto.UpdateTaskRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/tasks")
class CareTaskController(
    private val careTaskService: CareTaskService,
) {
    /** All tasks of the currently authenticated user, ordered by due date. */
    @GetMapping
    fun list(authentication: Authentication): List<CareTaskDto> = careTaskService.listMyTasks(authentication.name)

    /** Pending tasks of the current user, nearest due_at first (UTC). */
    @GetMapping("/upcoming")
    fun upcoming(authentication: Authentication): List<CareTaskDto> = careTaskService.listUpcoming(authentication.name)

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long, authentication: Authentication): CareTaskDto =
        careTaskService.getTask(id, authentication.name)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: CreateTaskRequest, authentication: Authentication): CareTaskDto =
        careTaskService.createTask(request, authentication.name)

    @PatchMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateTaskRequest,
        authentication: Authentication,
    ): CareTaskDto = careTaskService.updateTask(id, request, authentication.name)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long, authentication: Authentication) {
        careTaskService.deleteTask(id, authentication.name)
    }

    /** Marks the task as done; if it has a recurrence rule, spawns the next pending task. */
    @PostMapping("/{id}/complete")
    fun complete(@PathVariable id: Long, authentication: Authentication): CareTaskDto =
        careTaskService.completeTask(id, authentication.name)
}
