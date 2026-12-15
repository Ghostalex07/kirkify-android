package com.ghostalex07.kirkify.domain.model

import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError

/**
 * Domain-level photo metadata. Phase 3 populates it with the prepared JPEG's
 * type and final byte length (never a local path or source filename).
 */
data class PhotoDraft(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
)

/** Opaque result handle. A later phase swaps this for a cached image. */
@JvmInline
value class ResultId(val value: String)

/**
 * Every state the casting flow is designed to support. Phase 3 reaches
 * [Idle], [PreparingImage], [Preview] and [Error] for local photo preparation;
 * upload/processing/result states remain Phase 4 seams.
 */
sealed interface ProcessingState {

    data object Idle : ProcessingState

    data class PreparingImage(val sourceName: String) : ProcessingState

    data class Preview(val photo: PreparedPhoto) : ProcessingState

    data class Uploading(val progress: Float?) : ProcessingState

    data class Processing(val startedAtEpochMillis: Long?) : ProcessingState

    data class Result(val resultId: ResultId) : ProcessingState

    data class Error(
        val message: String,
        val retryable: Boolean,
        val preparationError: PhotoPreparationError? = null,
    ) : ProcessingState

    data object Offline : ProcessingState

    data object BackendUnavailable : ProcessingState
}
