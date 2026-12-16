package com.ghostalex07.kirkify.domain.photo

import com.ghostalex07.kirkify.domain.model.PhotoDraft

/**
 * Central, Compose-independent photo pipeline seam.
 *
 * Phase 3 implementation decodes through the platform, applies EXIF
 * orientation, downscales oversized images, converts HEIC/HEIF where the
 * platform decoder supports it, strips metadata and writes a JPEG no larger
 * than 10 MiB into app-private cache. No network access happens here.
 */
interface PhotoPreparer {
    suspend fun prepare(sourceUri: String): PhotoPreparationOutcome

    /** Deletes a prepared file owned by this preparer. Safe for unknown paths. */
    fun discard(photo: PreparedPhoto)

    /** Removes orphaned prepared files left by process death or crashes. */
    fun cleanupOrphans()
}

data class PreparedPhoto(
    val draft: PhotoDraft,
    val localPath: String,
    val widthPx: Int,
    val heightPx: Int,
)

sealed interface PhotoPreparationOutcome {
    data class Success(val photo: PreparedPhoto) : PhotoPreparationOutcome
    data class Failure(val error: PhotoPreparationError) : PhotoPreparationOutcome
}

/**
 * Typed preparation failures. [ImageDimensionsTooLarge] is about unsafe source
 * pixel dimensions; [CannotFitSizeLimit] is about the local 10 MiB prepared
 * output limit after all bounded compression/resize steps.
 */
sealed interface PhotoPreparationError {
    /** Missing URI/grant, unreadable source or security failure. */
    data object SourceUnavailable : PhotoPreparationError

    /** The source contains zero bytes. */
    data object EmptyImage : PhotoPreparationError

    /** Format is not JPEG, PNG, WebP or HEIC/HEIF. */
    data object UnsupportedFormat : PhotoPreparationError

    /** Declared type is supported but bytes/bounds could not be decoded. */
    data object InvalidImage : PhotoPreparationError

    /** Source dimensions are beyond the safety cap for on-device decoding. */
    data object ImageDimensionsTooLarge : PhotoPreparationError

    /** HEIC/HEIF decode or transcode failed on this device/platform. */
    data object HeicConversionFailed : PhotoPreparationError

    /** Output cannot be brought under the byte limit without excessive loss. */
    data object CannotFitSizeLimit : PhotoPreparationError

    /** App-private cache could not be written. */
    data object StorageError : PhotoPreparationError
}
