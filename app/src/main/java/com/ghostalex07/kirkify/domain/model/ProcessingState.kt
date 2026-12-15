package com.ghostalex07.kirkify.domain.model

/**
 * Domain-level photo reference. Phase 1 never creates one: the picker is
 * intentionally not wired until the photo pipeline lands.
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
 * Every state the casting flow is designed to support. Phase 1 can only
 * reach [Idle]; the rest are architectural seams and are covered by tests.
 */
sealed interface ProcessingState {

    data object Idle : ProcessingState

    data class PreparingImage(val sourceName: String) : ProcessingState

    data class Preview(val photo: PhotoDraft) : ProcessingState

    data class Uploading(val progress: Float?) : ProcessingState

    data class Processing(val startedAtEpochMillis: Long?) : ProcessingState

    data class Result(val resultId: ResultId) : ProcessingState

    data class Error(
        val message: String,
        val retryable: Boolean,
    ) : ProcessingState

    data object Offline : ProcessingState

    data object BackendUnavailable : ProcessingState
}
