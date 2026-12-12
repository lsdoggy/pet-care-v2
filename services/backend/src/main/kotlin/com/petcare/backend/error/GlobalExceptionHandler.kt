package com.petcare.backend.error

import io.jsonwebtoken.JwtException
import jakarta.validation.ConstraintViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.time.Instant

@RestControllerAdvice
class GlobalExceptionHandler {
    @JvmRecord
    data class FieldError(val field: String, val message: String?)

    @JvmRecord
    data class ApiError(
        val status: Int,
        val error: String,
        val message: String?,
        val details: List<FieldError>,
        val timestamp: Instant,
    )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ResponseEntity<ApiError> {
        val details = ex.bindingResult.fieldErrors.map { FieldError(it.field, it.defaultMessage) }
        return error(HttpStatus.BAD_REQUEST, "Validation failed", details)
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(ex: ConstraintViolationException): ResponseEntity<ApiError> {
        val details = ex.constraintViolations.map { FieldError(it.propertyPath.toString(), it.message) }
        return error(HttpStatus.BAD_REQUEST, "Validation failed", details)
    }

    @ExceptionHandler(BadCredentialsException::class)
    fun handleBadCredentials(): ResponseEntity<ApiError> =
        error(HttpStatus.UNAUTHORIZED, "Invalid email or password")

    @ExceptionHandler(JwtException::class)
    fun handleJwt(): ResponseEntity<ApiError> =
        error(HttpStatus.UNAUTHORIZED, "Invalid or expired token")

    @ExceptionHandler(EmailAlreadyRegisteredException::class)
    fun handleEmailExists(ex: EmailAlreadyRegisteredException): ResponseEntity<ApiError> =
        error(HttpStatus.CONFLICT, ex.message)

    // A shared 404 also hides resources that belong to another user.
    @ExceptionHandler(
        PetNotFoundException::class,
        CareTaskNotFoundException::class,
        AppointmentNotFoundException::class,
        RecordNotFoundException::class,
        FoodProductNotFoundException::class,
        ShoppingItemNotFoundException::class,
        DeviceNotFoundException::class,
        AccessDeniedForResourceException::class,
    )
    fun handleResourceNotFound(ex: RuntimeException): ResponseEntity<ApiError> =
        error(HttpStatus.NOT_FOUND, ex.message)

    @ExceptionHandler(InvalidPurchaseOperationException::class, InvalidStockException::class, InvalidFileException::class)
    fun handleInvalidRequest(ex: RuntimeException): ResponseEntity<ApiError> =
        error(HttpStatus.BAD_REQUEST, ex.message)

    @ExceptionHandler(InvalidRecurrenceRuleException::class)
    fun handleInvalidRecurrenceRule(ex: InvalidRecurrenceRuleException): ResponseEntity<ApiError> =
        error(
            HttpStatus.BAD_REQUEST, ex.message,
            listOf(FieldError("recurrenceRule", "Expected format UNIT:INTERVAL, e.g. MONTHLY:1, WEEKLY:2, DAILY:1, YEARLY:1")),
        )

    @ExceptionHandler(FutureBirthDateException::class)
    fun handleFutureBirthDate(ex: FutureBirthDateException): ResponseEntity<ApiError> =
        error(HttpStatus.BAD_REQUEST, ex.message, listOf(FieldError("birthDate", "Birth date cannot be in the future")))

    @ExceptionHandler(InvalidPetWeightException::class)
    fun handleInvalidPetWeight(ex: InvalidPetWeightException): ResponseEntity<ApiError> {
        val field = if (ex.message?.startsWith("Breed") == true) "breed" else "weightKg"
        return error(HttpStatus.BAD_REQUEST, ex.message, listOf(FieldError(field, ex.message)))
    }

    @ExceptionHandler(IdempotencyException::class)
    fun handleIdempotency(ex: IdempotencyException): ResponseEntity<ApiError> =
        error(ex.status, ex.message)

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleMaxUploadSize(): ResponseEntity<ApiError> =
        error(HttpStatus.PAYLOAD_TOO_LARGE, "Uploaded file is too large (max 5 MB)")

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNotFound(ex: NoResourceFoundException): ResponseEntity<ApiError> =
        error(HttpStatus.NOT_FOUND, "Resource not found: /${ex.resourcePath}")

    private fun error(
        status: HttpStatus,
        message: String?,
        details: List<FieldError> = emptyList(),
    ): ResponseEntity<ApiError> = ResponseEntity.status(status)
        .body(ApiError(status.value(), status.reasonPhrase, message, details, Instant.now()))
}
