package com.ghostalex07.kirkify.domain.model

/**
 * User-facing failure vocabulary. These are domain values, not transport
 * exceptions: no HTTP stack trace, URL, header or backend wording reaches the
 * UI through this type.
 *
 * Every value below is mapped from behaviour verified in the original Express
 * service (`src/routes/upload.js`, `src/errors.js`, `src/middleware/`), except
 * [ServerNotConfigured], which is a client build condition, and [UnknownError],
 * the explicit fallback.
 */
sealed interface UploadError {

    /** No route/DNS/connection could be established. */
    data object NetworkUnavailable : UploadError

    /** Backend reachable but not ready (warming up, busy, restarting). */
    data class BackendUnavailable(val retryAfterSeconds: Long? = null) : UploadError

    /** The call exceeded the configured client timeout, or the backend replied 504. */
    data object RequestTimeout : UploadError

    /** Bytes were rejected as an image although the declared type was supported. */
    data object InvalidImage : UploadError

    /** Declared or detected format is not JPEG, PNG or WebP. */
    data object UnsupportedFormat : UploadError

    /** Upload exceeds 10 MiB, or the backend rejected pixel dimensions with 413. */
    data object FileTooLarge : UploadError

    /** Per-client rate limit (HTTP 429). */
    data class RateLimited(val retryAfterSeconds: Long? = null) : UploadError

    /** HTTP 422: the worker found no usable faces. */
    data object NoFacesDetected : UploadError

    /** HTTP 400: malformed request or an effect ID the backend rejects. */
    data object InvalidRequest : UploadError

    /** HTTP 5xx other than the verified 503/504 cases. */
    data object ServerError : UploadError

    /** This build has no valid backend endpoint. */
    data object ServerNotConfigured : UploadError

    /** Unparseable response, TLS/protocol failure, or an unclassified status. */
    data object UnknownError : UploadError
}
