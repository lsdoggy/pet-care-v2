package com.petcare.backend.task

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.CareTaskNotFoundException
import com.petcare.backend.error.InvalidRecurrenceRuleException
import com.petcare.backend.error.PetNotFoundException
import com.petcare.backend.food.FoodProductService
import com.petcare.backend.food.StockUnit
import com.petcare.backend.isJavaBlank
import com.petcare.backend.pet.PetEntity
import com.petcare.backend.pet.PetRepository
import com.petcare.backend.shopping.ShoppingListService
import com.petcare.backend.task.dto.CareTaskDto
import com.petcare.backend.task.dto.CreateTaskRequest
import com.petcare.backend.task.dto.UpdateTaskRequest
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CareTaskService(
    private val careTaskRepository: CareTaskRepository,
    private val petRepository: PetRepository,
    private val userRepository: UserRepository,
    private val foodProductService: FoodProductService,
    private val shoppingListService: ShoppingListService,
) {
    @Transactional(readOnly = true)
    fun listMyTasks(email: String): List<CareTaskDto> {
        val user = resolveUser(email)
        return toDtoList(careTaskRepository.findByOwnerIdOrderByDueAtAsc(user.persistedId))
    }

    /** Pending tasks of the current user, nearest due date first. */
    @Transactional(readOnly = true)
    fun listUpcoming(email: String): List<CareTaskDto> {
        val user = resolveUser(email)
        return toDtoList(careTaskRepository.findByOwnerIdAndStatusOrderByDueAtAsc(user.persistedId, CareTaskStatus.PENDING))
    }

    @Transactional(readOnly = true)
    fun getTask(id: Long, email: String): CareTaskDto {
        val task = loadOwnedTask(id, email)
        return toDto(task)
    }

    @Transactional
    fun createTask(request: CreateTaskRequest, email: String): CareTaskDto {
        val user = resolveUser(email)
        val pet = loadOwnedPet(requireNotNull(request.petId), user.persistedId)
        val task = CareTaskEntity(
            requireNotNull(pet.id),
            user.persistedId,
            requireNotNull(request.title).trim { it <= ' ' },
            requireNotNull(request.type),
            requireNotNull(request.dueAt),
            normalizeRule(request.recurrenceRule),
        )
        return toDto(careTaskRepository.save(task))
    }

    /** PATCH semantics: null fields keep their current values. */
    @Transactional
    fun updateTask(id: Long, request: UpdateTaskRequest, email: String): CareTaskDto {
        val task = loadOwnedTask(id, email)
        if (request.title != null && !request.title.isJavaBlank()) {
            task.title = request.title.trim { it <= ' ' }
        }
        if (request.type != null) {
            task.type = request.type
        }
        if (request.dueAt != null) {
            task.dueAt = request.dueAt
        }
        if (request.status != null) {
            task.status = request.status
        }
        if (request.recurrenceRule != null) {
            task.recurrenceRule = normalizeRule(request.recurrenceRule)
        }
        return toDto(task)
    }

    @Transactional
    fun deleteTask(id: Long, email: String) {
        loadOwnedTask(id, email)
        careTaskRepository.deleteById(id)
    }

    /**
     * Marks the task as done. If it carries a recurrence rule ("UNIT:N"),
     * a NEW pending task is created with due_at shifted by N units
     * (simplified logic from the sprint spec: "MONTHLY:1" -> +1 month).
     *
     * Sprint 5 (simplified feeding linkage, approved in plan item 3): completing a FOOD-type
     * task consumes stock — if the task title exactly matches (case-insensitively) one of the
     * owner's food products, that product's stock decreases by its daily_portion_grams (clamped at 0).
     */
    @Transactional
    fun completeTask(id: Long, email: String): CareTaskDto {
        val task = loadOwnedTask(id, email)
        if (task.status == CareTaskStatus.DONE) {
            // Idempotent completion — just return the current state.
            return toDto(task)
        }
        task.status = CareTaskStatus.DONE
        consumeFoodStockIfNeeded(task)

        val rule = task.recurrenceRule
        if (rule != null && !rule.isJavaBlank()) {
            val nextDueAt = applyRecurrence(task.dueAt, rule)
            val next = CareTaskEntity(
                task.petId,
                task.ownerId,
                task.title,
                task.type,
                nextDueAt,
                task.recurrenceRule,
            )
            return toDto(careTaskRepository.save(next))
        }
        return toDto(task)
    }

    /**
     * Best-effort stock consumption for feeding tasks; never blocks task completion.
     * Sprint 5 linkage (approved plan item 3): after the daily portion is consumed,
     * if the product's stock dropped to/below its reorder threshold, an OPEN shopping
     * item is created automatically — unless one already exists for that product or
     * under the same name (dedup guard from the sprint spec).
     */
    private fun consumeFoodStockIfNeeded(task: CareTaskEntity) {
        if (task.type != CareTaskType.FOOD) {
            return
        }
        val matches = foodProductService.findByOwnerAndExactName(task.ownerId, task.title)
        if (matches.isEmpty()) {
            return
        }
        val product = matches.first()
        val portion = product.dailyPortionGrams ?: 0
        if (product.unit == StockUnit.G && portion > 0) {
            foodProductService.addStockQuantity(product, -portion)
        }
        if (product.isLowStock() &&
            shoppingListService.findOpenItemForProduct(task.ownerId, requireNotNull(product.id)).isEmpty &&
            shoppingListService.findOpenItemsByName(task.ownerId, product.name).isEmpty()
        ) {
            shoppingListService.addOpenItemForProduct(product, 1)
        }
    }

    private fun toDtoList(tasks: List<CareTaskEntity>): List<CareTaskDto> {
        if (tasks.isEmpty()) {
            return emptyList()
        }
        // Batch-load pet names to avoid N+1 queries.
        val petIds = tasks.map(CareTaskEntity::petId).distinct()
        val petNames = petRepository.findAllById(petIds).associate { requireNotNull(it.id) to it.name }
        return tasks.map { CareTaskDto.from(it, petNames.getOrDefault(it.petId, "Unknown pet")) }
    }

    private fun toDto(task: CareTaskEntity): CareTaskDto {
        val petName = petRepository.findByIdAndDeletedFalse(task.petId)
            .map(PetEntity::name)
            .orElse("Unknown pet")
        return CareTaskDto.from(task, petName)
    }

    private fun loadOwnedTask(id: Long, email: String): CareTaskEntity {
        val user = resolveUser(email)
        val task = careTaskRepository.findById(id)
            .orElseThrow { CareTaskNotFoundException(id) }
        if (task.ownerId != user.persistedId) {
            // Do not leak existence of other users' tasks.
            throw AccessDeniedForResourceException("Care task not found: " + id)
        }
        return task
    }

    private fun loadOwnedPet(petId: Long, userId: Long): PetEntity {
        val pet = petRepository.findByIdAndDeletedFalse(petId)
            .orElseThrow { PetNotFoundException(petId) }
        if (pet.ownerId != userId) {
            throw AccessDeniedForResourceException("Pet not found: " + petId)
        }
        return pet
    }

    private fun resolveUser(email: String): UserEntity = userRepository.findByEmailIgnoreCase(email)
        .orElseThrow { AccessDeniedForResourceException("User not found") }

    companion object {
        /**
         * Supported recurrence units for the simplified "+interval" logic.
         * MONTHS/YEARS are calendar-based (Instant.plus throws on them), so we shift
         * via ZonedDateTime in UTC; DAYS/WEEKS are fixed-length and work on Instant.
         */
        private val RECURRENCE_UNITS: List<String> = listOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY")

        /** Parses "UNIT:N" (e.g. "MONTHLY:1") and shifts the given instant in UTC. */
        @JvmStatic
        fun applyRecurrence(dueAt: Instant, rule: String): Instant {
            val parts = java.util.regex.Pattern.compile(":").split(rule.trim { it <= ' ' }.uppercase(java.util.Locale.getDefault()))
            if (parts.size != 2 || !RECURRENCE_UNITS.contains(parts[0])) {
                throw InvalidRecurrenceRuleException(rule)
            }
            val interval = try {
                parts[1].toLong()
            } catch (e: NumberFormatException) {
                throw InvalidRecurrenceRuleException(rule)
            }
            if (interval <= 0) {
                throw InvalidRecurrenceRuleException(rule)
            }
            val utc = dueAt.atZone(ZoneOffset.UTC)
            return when (parts[0]) {
                "DAILY" -> utc.plus(interval, ChronoUnit.DAYS).toInstant()
                "WEEKLY" -> utc.plus(interval, ChronoUnit.WEEKS).toInstant()
                "MONTHLY" -> utc.plusMonths(interval).toInstant()
                "YEARLY" -> utc.plusYears(interval).toInstant()
                else -> throw InvalidRecurrenceRuleException(rule)
            }
        }

        /**
         * Clears the recurrence rule. Bean Validation treats "" as valid for optional
         * fields (and our pattern allows it), so an explicit empty string means "remove rule".
         */
        @JvmStatic
        fun normalizeRule(rule: String?): String? {
            if (rule == null || rule.isJavaBlank()) {
                return null
            }
            return rule.trim { it <= ' ' }.uppercase(java.util.Locale.getDefault())
        }
    }
}
