package com.ghostalex07.kirkify.data.processing

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.ResultExporter
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saves a processed result locally; API 29+ uses MediaStore without any permission. */
class AndroidResultExporter(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ResultExporter {
    private val appContext = context.applicationContext

    override suspend fun exportToGallery(photo: ProcessedPhoto): LocalProcessingResult<String> =
        withContext(ioDispatcher) {
            val source = File(photo.localPath)
            if (!source.isFile) {
                return@withContext LocalProcessingResult.Failure(
                    LocalProcessingError.ResultMissing(photo.resultId.value),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                exportViaMediaStore(source, photo.resultId.value)
            } else {
                exportToAppExternalPictures(source, photo.resultId.value)
            }
        }

    private fun exportViaMediaStore(source: File, resultId: String): LocalProcessingResult<String> {
        var uri: android.net.Uri? = null
        val name = "kirkify-$resultId.jpg"
        try {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Kirkify")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return LocalProcessingResult.Failure(
                    LocalProcessingError.StorageFailure("MediaStore insert failed"),
                )
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure("MediaStore output unavailable"),
            )
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return LocalProcessingResult.Success("${Environment.DIRECTORY_PICTURES}/Kirkify/$name")
        } catch (error: OutOfMemoryError) {
            try { uri?.let { appContext.contentResolver.delete(it, null, null) } } catch (_: Throwable) { }
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            try { uri?.let { appContext.contentResolver.delete(it, null, null) } } catch (_: Throwable) { }
            return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure(error.javaClass.simpleName),
            )
        }
    }

    private fun exportToAppExternalPictures(source: File, resultId: String): LocalProcessingResult<String> {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: File(appContext.filesDir, "exports")
        val dir = File(base, "Kirkify")
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure("Could not create export directory"),
            )
        }
        val dest = File(dir, "kirkify-$resultId.jpg")
        val temp = File(dir, ".kirkify-$resultId.jpg.tmp")
        try {
            source.inputStream().use { input ->
                FileOutputStream(temp).use { out ->
                    input.copyTo(out)
                    out.flush()
                    out.fd.sync()
                }
            }
            if (!temp.renameTo(dest)) {
                temp.delete()
                return LocalProcessingResult.Failure(
                    LocalProcessingError.StorageFailure("Could not finalize export"),
                )
            }
            return LocalProcessingResult.Success(dest.absolutePath)
        } catch (error: OutOfMemoryError) {
            temp.delete()
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            temp.delete()
            return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure(error.javaClass.simpleName),
            )
        }
    }
}
