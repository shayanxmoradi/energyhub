package dev.energyhub.metering.internal.web

import dev.energyhub.metering.MeteringService
import dev.energyhub.metering.ReadingRules
import dev.energyhub.metering.SubmissionResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.headers.Header
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.util.UUID

private const val PROBLEM_JSON = "application/problem+json"

@RestController
@RequestMapping("/api/v1/meters/{meterId}/readings", produces = [MediaType.APPLICATION_JSON_VALUE])
@Tag(name = "Readings", description = "Interval readings of an existing synthetic meter. Meters are never created by this API.")
class ReadingController(
    private val metering: MeteringService,
) {
    @PostMapping(consumes = [MediaType.APPLICATION_JSON_VALUE])
    @Operation(summary = "Submit an interval reading (idempotent per meter and readingId)")
    @ApiResponse(
        responseCode = "201",
        description = "Stored; the reading is durably persisted (no downstream processing is implied)",
        headers = [
            Header(
                name = "Location",
                description = "URL of the new reading",
                schema = Schema(type = "string", format = "uri-reference"),
            ),
        ],
    )
    @ApiResponse(responseCode = "200", description = "Identical replay; the existing reading is returned and nothing is written")
    @ApiResponse(
        responseCode = "400",
        description = "Invalid path, body or values",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "Unknown meter (meters are never created implicitly)",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "409",
        description = "readingId reused with different data, or the interval already has another reading",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "Temporary database condition (lock wait or pool exhaustion); retry, identical requests are safe. Retry-After is set",
        headers = [Header(name = "Retry-After", description = "Seconds to wait before retrying", schema = Schema(type = "integer"))],
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    fun submit(
        @Parameter(description = "Canonical UUID of an existing meter", schema = Schema(format = "uuid"))
        @PathVariable meterId: String,
        @RequestBody request: SubmitReadingRequest,
    ): ResponseEntity<ReadingResponse> =
        when (val result = metering.submit(ReadingRules.pathId("meterId", meterId), request.toInput())) {
            is SubmissionResult.Created -> {
                ResponseEntity
                    .status(HttpStatus.CREATED)
                    .location(URI.create("/api/v1/meters/${result.reading.meterId}/readings/${result.reading.readingId}"))
                    .body(ReadingResponse.from(result.reading))
            }

            is SubmissionResult.Replayed -> {
                ResponseEntity.ok(ReadingResponse.from(result.reading))
            }
        }

    @GetMapping("/{readingId}")
    @Operation(summary = "Get one reading")
    @ApiResponse(responseCode = "200", description = "The reading")
    @ApiResponse(
        responseCode = "400",
        description = "Malformed meterId or readingId",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "Unknown meter or unknown reading",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "Temporary database condition (lock wait or pool exhaustion); retry, identical requests are safe. Retry-After is set",
        headers = [Header(name = "Retry-After", description = "Seconds to wait before retrying", schema = Schema(type = "integer"))],
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    fun get(
        @Parameter(description = "Canonical UUID of an existing meter", schema = Schema(format = "uuid"))
        @PathVariable meterId: String,
        @Parameter(description = "Canonical UUID chosen by the client", schema = Schema(format = "uuid"))
        @PathVariable readingId: String,
    ): ReadingResponse =
        ReadingResponse.from(metering.get(ReadingRules.pathId("meterId", meterId), ReadingRules.pathId("readingId", readingId)))

    @GetMapping
    @Operation(
        summary = "List readings, oldest interval first, with bounded pagination",
        description =
            "Offset pagination without a snapshot: each request sees the data at its own time. Readings may arrive late " +
                "and out of order, so an earlier interval inserted between two page requests shifts later pages " +
                "and an item can appear twice or be missed. Clients needing a complete view should re-read, or filter " +
                "a closed from/to range and de-duplicate by readingId. from and to are compared exactly with the " +
                "stored microsecond interval starts, whatever sub-microsecond precision is supplied.",
    )
    @ApiResponse(responseCode = "200", description = "A page of readings")
    @ApiResponse(
        responseCode = "400",
        description = "Invalid paging or range parameters",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "Unknown meter",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "Temporary database condition (lock wait or pool exhaustion); retry, identical requests are safe. Retry-After is set",
        headers = [Header(name = "Retry-After", description = "Seconds to wait before retrying", schema = Schema(type = "integer"))],
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(implementation = ProblemResponse::class))],
    )
    fun list(
        @Parameter(description = "Canonical UUID of an existing meter", schema = Schema(format = "uuid"))
        @PathVariable meterId: String,
        @Parameter(description = "Zero-based page number", schema = Schema(minimum = "0", maximum = "100000", defaultValue = "0"))
        @RequestParam(required = false) page: Int?,
        @Parameter(description = "Page size", schema = Schema(minimum = "1", maximum = "100", defaultValue = "50"))
        @RequestParam(required = false) size: Int?,
        @Parameter(description = "Inclusive lower bound of intervalStart (ISO-8601 with offset)")
        @RequestParam(required = false) from: String?,
        @Parameter(description = "Exclusive upper bound of intervalStart; with from, at most 31 days")
        @RequestParam(required = false) to: String?,
    ): ReadingPageResponse = ReadingPageResponse.from(metering.list(ReadingRules.pathId("meterId", meterId), page, size, from, to))
}
