package com.ghostalex07.kirkify.domain.repository

import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.model.ResultId

/**
 * Contract for the remote processing service. Phase 2 provides the OkHttp
 * implementation; Phase 1 only fixes the boundary so the UI cannot depend on
 * transport details.
 */
interface UploadRepository {
    suspend fun upload(photo: PhotoDraft, effect: Effect): UploadOutcome
}

sealed interface UploadOutcome {
    data class Success(val resultId: ResultId) : UploadOutcome
    data class Rejected(val code: UploadErrorCode, val retryAfterSeconds: Long? = null) : UploadOutcome
    data object Offline : UploadOutcome
    data object BackendUnavailable : UploadOutcome
}

/**
 * Machine-readable failures the client must map. Values intentionally match
 * the backend vocabulary where it exists today; unknown values are tolerated
 * by the future mapper.
 */
enum class UploadErrorCode {
    INVALID_IMAGE,
    UNSUPPORTED_FORMAT,
    IMAGE_TOO_LARGE,
    NO_FACES,
    RATE_LIMITED,
    SERVER_ERROR,
    TIMEOUT,
    UNKNOWN,
}
