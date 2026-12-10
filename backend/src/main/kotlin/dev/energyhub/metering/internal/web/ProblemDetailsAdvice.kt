package dev.energyhub.metering.internal.web

import dev.energyhub.metering.ConflictReason
import dev.energyhub.metering.InvalidRequestException
import dev.energyhub.metering.MeterNotFoundException
import dev.energyhub.metering.ReadingConflictException
import dev.energyhub.metering.ReadingNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import java.net.URI

/**
 * RFC 9457 problem details for every error. Framework errors (404 for unknown routes, 405, 415, type
 * mismatches) go through [ResponseEntityExceptionHandler]; domain errors are mapped here. Messages
 * never include stack traces, SQL or constraint names.
 */
@RestControllerAdvice
class ProblemDetailsAdvice : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(ProblemDetailsAdvice::class.java)

    @ExceptionHandler(InvalidRequestException::class)
    fun invalid(e: InvalidRequestException): ProblemDetail =
        problem(HttpStatus.BAD_REQUEST, "validation-failed", "Request validation failed", "One or more fields are invalid.").also {
            it.setProperty("errors", e.violations)
        }

    @ExceptionHandler(MeterNotFoundException::class)
    fun meterNotFound(e: MeterNotFoundException): ProblemDetail =
        problem(HttpStatus.NOT_FOUND, "meter-not-found", "Meter not found", "No meter with id ${e.meterId} exists.")

    @ExceptionHandler(ReadingNotFoundException::class)
    fun readingNotFound(e: ReadingNotFoundException): ProblemDetail =
        problem(HttpStatus.NOT_FOUND, "reading-not-found", "Reading not found", "Meter ${e.meterId} has no reading ${e.readingId}.")

    @ExceptionHandler(ReadingConflictException::class)
    fun conflict(e: ReadingConflictException): ProblemDetail {
        val slug =
            when (e.reason) {
                ConflictReason.READING_ID_REUSED -> "reading-id-conflict"
                ConflictReason.INTERVAL_ALREADY_REPORTED -> "interval-conflict"
            }
        return problem(HttpStatus.CONFLICT, slug, "Reading conflicts with an existing reading", e.message ?: "Conflict")
    }

    @ExceptionHandler(Exception::class)
    fun unexpected(e: Exception): ProblemDetail {
        log.error("Unhandled exception", e)
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Internal error", "The request could not be processed.")
    }

    override fun handleHttpMessageNotReadable(
        ex: HttpMessageNotReadableException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val body =
            problem(
                HttpStatus.BAD_REQUEST,
                "malformed-request",
                "Malformed request body",
                "The request body is missing, not valid JSON, or has values of the wrong type.",
            )
        return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request)
    }

    private fun problem(
        status: HttpStatus,
        slug: String,
        title: String,
        detail: String,
    ): ProblemDetail =
        ProblemDetail.forStatusAndDetail(status, detail).also {
            it.type = URI.create("urn:energyhub:problem:$slug")
            it.title = title
        }
}
