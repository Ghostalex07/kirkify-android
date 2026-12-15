package com.ghostalex07.kirkify.data.remote.mapper

import com.ghostalex07.kirkify.data.remote.HttpExchange
import com.ghostalex07.kirkify.data.remote.KirkifyJson
import com.ghostalex07.kirkify.data.remote.dto.HealthResponseDto
import com.ghostalex07.kirkify.data.remote.dto.UploadResponseDto
import com.ghostalex07.kirkify.domain.model.BackendStatus
import com.ghostalex07.kirkify.domain.model.PhotoUpload
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.model.UploadError
import com.ghostalex07.kirkify.domain.model.UploadResult
import com.ghostalex07.kirkify.domain.repository.UploadOutcome
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Turns verified HTTP responses into domain outcomes.
 *
 * Status mapping is derived from the current Express service:
 * 400 NO_FILE/INVALID_EFFECT, 413 upload limit or IMAGE_TOO_LARGE, 415
 * unsupported/invalid bytes, 422 NO_FACES_DETECTED, 429 per-client rate limit,
 * 503 warming/busy, 504 worker timeout, 500 generic. The backend exposes only a
 * human string in `error`, not a stable machine code, so this mapper keys on the
 * HTTP status and never shows the raw message.
 */
internal class UploadResponseMapper(
    private val baseUrl: String,
    private val declaredMime: String,
) {
    fun map(exchange: HttpExchange): UploadOutcome {
        if (exchange.code == HTTP_OK) return parseSuccess(exchange.body)
        return UploadOutcome.Failure(mapStatus(exchange))
    }

    private fun parseSuccess(body: String): UploadOutcome {
        val dto = try {
            KirkifyJson.instance.decodeFromString<UploadResponseDto>(body)
        } catch (error: SerializationException) {
            return UploadOutcome.Failure(UploadError.UnknownError)
        } catch (error: IllegalArgumentException) {
            return UploadOutcome.Failure(UploadError.UnknownError)
        }

        if (dto.success != true) return UploadOutcome.Failure(UploadError.UnknownError)
        val outputPath = dto.outputPath?.trim().orEmpty()
        if (!OUTPUT_PATH.matches(outputPath) || outputPath.contains("..")) {
            return UploadOutcome.Failure(UploadError.UnknownError)
        }

        val base = baseUrl.toHttpUrlOrNull()
            ?: return UploadOutcome.Failure(UploadError.UnknownError)
        val resolved = base.resolve(outputPath)
            ?: return UploadOutcome.Failure(UploadError.UnknownError)
        if (!resolved.isSameOriginAs(base)) {
            return UploadOutcome.Failure(UploadError.UnknownError)
        }

        return UploadOutcome.Success(
            UploadResult(
                resultId = ResultId(outputPath),
                outputPath = outputPath,
                resultUrl = resolved.toString(),
                originalName = sanitizeOriginalName(dto.originalName),
            ),
        )
    }

    private fun mapStatus(exchange: HttpExchange): UploadError = when (exchange.code) {
        400 -> UploadError.InvalidRequest
        408 -> UploadError.RequestTimeout
        413 -> UploadError.FileTooLarge
        415 -> if (declaredMime.lowercase() in PhotoUpload.SUPPORTED_MIME_TYPES) {
            UploadError.InvalidImage
        } else {
            UploadError.UnsupportedFormat
        }
        422 -> UploadError.NoFacesDetected
        429 -> UploadError.RateLimited(exchange.retryAfterSeconds)
        500 -> UploadError.ServerError
        503 -> UploadError.BackendUnavailable(exchange.retryAfterSeconds)
        504 -> UploadError.RequestTimeout
        in 500..599 -> UploadError.ServerError
        else -> UploadError.UnknownError
    }

    private fun HttpUrl.isSameOriginAs(other: HttpUrl): Boolean =
        scheme == other.scheme && host == other.host && port == other.port

    private fun sanitizeOriginalName(raw: String?): String? {
        val name = raw
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.filterNot { it.isISOControl() }
            ?.trim()
            ?.take(120)
        return name?.takeIf { it.isNotEmpty() }
    }

    private companion object {
        const val HTTP_OK = 200
        val OUTPUT_PATH = Regex("^/uploads/output/[A-Za-z0-9][A-Za-z0-9._-]*$")
    }
}

internal class BackendStatusMapper {
    fun map(exchange: HttpExchange): BackendStatus {
        if (exchange.code == 503) return BackendStatus.Starting
        if (exchange.code != 200) return BackendStatus.Unreachable

        val dto = try {
            KirkifyJson.instance.decodeFromString<HealthResponseDto>(exchange.body)
        } catch (error: SerializationException) {
            return BackendStatus.Unreachable
        } catch (error: IllegalArgumentException) {
            return BackendStatus.Unreachable
        }

        return when {
            dto.status == "ok" && dto.workerReady != false ->
                BackendStatus.Ready(dto.version?.trim()?.takeIf { it.isNotEmpty() })
            dto.status == "starting" -> BackendStatus.Starting
            else -> BackendStatus.Unreachable
        }
    }
}
