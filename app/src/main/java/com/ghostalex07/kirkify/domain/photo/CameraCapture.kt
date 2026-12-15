package com.ghostalex07.kirkify.domain.photo

/** A fresh app-private file and its temporary content URI for the camera app. */
data class CameraCaptureTarget(
    val uri: String,
    val path: String,
)

/**
 * Temporary camera capture storage. The file is app-private cache, never
 * public storage, and is removed after preparation, cancel or error.
 */
interface CameraCaptureStore {
    /** Returns null when private cache cannot be prepared. */
    fun newCaptureTarget(): CameraCaptureTarget?

    fun delete(target: CameraCaptureTarget)

    /** Removes abandoned capture files from previous crashes/process death. */
    fun cleanupAbandoned()
}

sealed interface PhotoSelectionError {
    /** Photo picker activity could not be opened on this device. */
    data object PickerUnavailable : PhotoSelectionError

    /** No camera app accepted the capture intent. */
    data object CameraUnavailable : PhotoSelectionError

    /** App-private cache could not create a capture file. */
    data object CaptureStorageUnavailable : PhotoSelectionError
}
