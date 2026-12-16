package com.ghostalex07.kirkify.domain.model

import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto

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
 * Every state the local casting flow uses. The UI never has a remote upload or
 * backend state: preparation, preview, local processing, result and typed
 * local errors only.
 */
sealed interface ProcessingState {

    data object Idle : ProcessingState

    data class PreparingImage(val sourceName: String) : ProcessingState

    data class Preview(val photo: PreparedPhoto) : ProcessingState

    data class LocalProcessing(val stage: PipelineStage) : ProcessingState

    data class Completed(val result: ProcessedPhoto) : ProcessingState

    data class LocalError(val error: LocalProcessingError) : ProcessingState

    data class Error(
        val message: String,
        val retryable: Boolean,
        val preparationError: PhotoPreparationError? = null,
    ) : ProcessingState
}
