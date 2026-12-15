package com.ghostalex07.kirkify.domain.photo

import com.ghostalex07.kirkify.domain.model.PhotoDraft

/**
 * Seam for decode, EXIF normalisation, HEIC transcode and downscale.
 * No implementation exists in Phase 1; photo selection is not wired.
 */
interface PhotoPreparer {
    suspend fun prepare(sourceUri: String): PreparedPhoto
}

data class PreparedPhoto(
    val draft: PhotoDraft,
    val localPath: String,
    val widthPx: Int,
    val heightPx: Int,
)
