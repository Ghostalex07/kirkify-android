package com.ghostalex07.kirkify.domain.repository

import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.PhotoUpload
import com.ghostalex07.kirkify.domain.model.UploadError
import com.ghostalex07.kirkify.domain.model.UploadResult

/**
 * Contract for the remote processing service.
 *
 * The transport is an implementation detail (Phase 2: OkHttp in
 * `data/remote`). Phase 2 does not call this from the UI: wiring the picker,
 * progress and result screen is Phase 4.
 */
interface UploadRepository {
    suspend fun upload(photo: PhotoUpload, effect: Effect): UploadOutcome
}

sealed interface UploadOutcome {
    data class Success(val result: UploadResult) : UploadOutcome
    data class Failure(val error: UploadError) : UploadOutcome
}
