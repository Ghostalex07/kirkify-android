package com.ghostalex07.kirkify.data.photo

import android.content.Context
import androidx.core.content.FileProvider
import com.ghostalex07.kirkify.domain.photo.CameraCaptureStore
import com.ghostalex07.kirkify.domain.photo.CameraCaptureTarget
import java.io.File
import java.util.UUID

/**
 * Camera captures go into app-private `cacheDir/camera_captures/` and are
 * exposed to the system camera app only through a temporary FileProvider URI.
 * No public storage, media scan or gallery auto-save is involved.
 */
class AndroidCameraCaptureStore(
    context: Context,
    private val maxAgeMillis: Long = 60L * 60L * 1000L,
    private val clock: () -> Long = System::currentTimeMillis,
) : CameraCaptureStore {

    private val appContext = context.applicationContext
    private val authority = "${appContext.packageName}.fileprovider"

    private val directory: File
        get() = File(appContext.cacheDir, DIR_NAME)

    override fun newCaptureTarget(): CameraCaptureTarget? = runCatching {
        val dir = directory
        if (!dir.mkdirs() && !dir.isDirectory) return null
        val file = File(dir, "capture_${UUID.randomUUID()}.jpg")
        if (!file.createNewFile()) return null
        val uri = FileProvider.getUriForFile(appContext, authority, file)
        CameraCaptureTarget(uri = uri.toString(), path = file.absolutePath)
    }.getOrNull()

    override fun delete(target: CameraCaptureTarget) {
        val file = File(target.path)
        if (isOwned(file)) file.delete()
    }

    override fun cleanupAbandoned() {
        val dir = directory
        val files = dir.listFiles() ?: return
        val cutoff = clock() - maxAgeMillis
        files.forEach { file ->
            if (file.isFile && file.lastModified() <= cutoff && isOwned(file)) {
                file.delete()
            }
        }
    }

    private fun isOwned(file: File): Boolean = runCatching {
        val dir = directory.canonicalFile
        val candidate = file.canonicalFile
        candidate.parentFile == dir && candidate.name.startsWith("capture_")
    }.getOrDefault(false)

    private companion object {
        const val DIR_NAME = "camera_captures"
    }
}
