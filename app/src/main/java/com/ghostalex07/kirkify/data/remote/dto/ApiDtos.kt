package com.ghostalex07.kirkify.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Verified success body of `POST /api/upload`:
 * `{"success":true,"outputPath":"/uploads/output/<file>","originalName":"..."}`.
 */
@Serializable
internal data class UploadResponseDto(
    val success: Boolean? = null,
    val outputPath: String? = null,
    val originalName: String? = null,
)

/**
 * Verified error body: `{"success":false,"error":"<human message>"}`.
 * The message is intentionally not surfaced by the domain layer.
 */
@Serializable
internal data class ApiErrorDto(
    val success: Boolean? = null,
    val error: String? = null,
)

/**
 * Verified `GET /healthz` body. `status` is `ok` or `starting`; the HTTP status
 * is 200 when the worker is ready and 503 while starting.
 */
@Serializable
internal data class HealthResponseDto(
    val status: String? = null,
    val version: String? = null,
    val pendingRequests: Int? = null,
    val activeUploads: Int? = null,
    val uptimeSeconds: Long? = null,
    val workerReady: Boolean? = null,
)
