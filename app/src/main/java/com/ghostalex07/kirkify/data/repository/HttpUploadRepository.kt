package com.ghostalex07.kirkify.data.repository

import com.ghostalex07.kirkify.core.server.ServerConfig
import com.ghostalex07.kirkify.data.remote.KirkifyApi
import com.ghostalex07.kirkify.data.remote.mapper.BackendStatusMapper
import com.ghostalex07.kirkify.data.remote.mapper.NetworkFailureMapper
import com.ghostalex07.kirkify.data.remote.mapper.UploadResponseMapper
import com.ghostalex07.kirkify.domain.model.BackendStatus
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.PhotoUpload
import com.ghostalex07.kirkify.domain.model.UploadError
import com.ghostalex07.kirkify.domain.repository.BackendStatusRepository
import com.ghostalex07.kirkify.domain.repository.UploadOutcome
import com.ghostalex07.kirkify.domain.repository.UploadRepository
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient

/**
 * Multipart upload over the verified `POST /api/upload` contract.
 *
 * Phase 2 does not expose this to the UI; Phase 4 will drive progress and state
 * transitions from it. Cancellation propagates as CoroutineCancellation and
 * closes the in-flight OkHttp call.
 */
class HttpUploadRepository(
    client: OkHttpClient,
    private val serverConfig: ServerConfig,
) : UploadRepository {

    private val baseUrl = serverConfig.configuredBaseUrl()
    private val api by lazy {
        baseUrl?.let { runCatching { KirkifyApi(client, it) }.getOrNull() }
    }

    override suspend fun upload(photo: PhotoUpload, effect: Effect): UploadOutcome {
        if (baseUrl == null) return UploadOutcome.Failure(UploadError.ServerNotConfigured)
        val api = api ?: return UploadOutcome.Failure(UploadError.UnknownError)

        validate(photo)?.let { return UploadOutcome.Failure(it) }
        val canonical = EffectCatalog.find(effect.id)
            ?: return UploadOutcome.Failure(UploadError.InvalidRequest)

        return try {
            val exchange = api.upload(photo, canonical)
            UploadResponseMapper(
                baseUrl = baseUrl,
                declaredMime = photo.mimeType.lowercase(Locale.US),
            ).map(exchange)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            UploadOutcome.Failure(NetworkFailureMapper.map(error))
        } catch (error: IllegalArgumentException) {
            // Malformed base URL or media type; configuration validation should
            // have caught it, so this is a defensive fallback.
            UploadOutcome.Failure(UploadError.UnknownError)
        }
    }

    private fun validate(photo: PhotoUpload): UploadError? {
        val mime = photo.mimeType.trim().lowercase(Locale.US)
        return when {
            photo.bytes.isEmpty() -> UploadError.InvalidImage
            photo.sizeBytes > PhotoUpload.MAX_BYTES -> UploadError.FileTooLarge
            mime !in PhotoUpload.SUPPORTED_MIME_TYPES -> UploadError.UnsupportedFormat
            else -> null
        }
    }
}

/** Readiness probe used by future diagnostics and the About screen. */
class HttpBackendStatusRepository(
    client: OkHttpClient,
    private val serverConfig: ServerConfig,
) : BackendStatusRepository {

    private val baseUrl = serverConfig.configuredBaseUrl()
    private val api by lazy {
        baseUrl?.let { runCatching { KirkifyApi(client, it) }.getOrNull() }
    }

    override suspend fun check(): BackendStatus {
        if (baseUrl == null) return BackendStatus.NotConfigured
        val api = api ?: return BackendStatus.Unreachable
        return try {
            BackendStatusMapper().map(api.health())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            BackendStatus.Unreachable
        } catch (error: IllegalArgumentException) {
            BackendStatus.Unreachable
        }
    }
}

/**
 * Used by builds without a valid endpoint. It makes configuration failure
 * explicit instead of throwing or silently inventing a host.
 */
class UnconfiguredUploadRepository : UploadRepository {
    override suspend fun upload(photo: PhotoUpload, effect: Effect): UploadOutcome =
        UploadOutcome.Failure(UploadError.ServerNotConfigured)
}

class UnconfiguredBackendStatusRepository : BackendStatusRepository {
    override suspend fun check(): BackendStatus = BackendStatus.NotConfigured
}
