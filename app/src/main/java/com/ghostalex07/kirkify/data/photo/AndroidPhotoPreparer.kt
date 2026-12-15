package com.ghostalex07.kirkify.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.model.PhotoUpload
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationOutcome
import com.ghostalex07.kirkify.domain.photo.PhotoPreparer
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Tunable bounds for the Phase 3 preparation pipeline.
 *
 * Defaults are chosen for face-swap quality and mobile memory:
 * - 2560 px longest side keeps enough facial detail for the backend (whose
 *   output side is capped around 3000 px) without decoding full 48–200 MP
 *   bitmaps in memory; smaller sources are never upscaled.
 * - 10 MiB matches the verified backend limit exactly.
 * - JPEG quality walks down from 90, then resolution scales down in bounded
 *   steps to 1024 px; if even that cannot fit, preparation fails with a typed
 *   error instead of silently exceeding the limit or degrading forever.
 */
data class PhotoPreparerConfig(
    val maxSidePx: Int = 2560,
    val minSidePx: Int = 1024,
    val maxBytes: Long = PhotoUpload.MAX_BYTES,
    val qualities: List<Int> = listOf(90, 85, 80, 75, 70, 65, 60),
    val scaleFactor: Float = 0.8f,
    val maxSourcePixels: Long = 250_000_000L,
    val maxSourceSidePx: Int = 32_000,
) {
    init {
        require(maxSidePx > 0)
        require(minSidePx in 1..maxSidePx)
        require(maxBytes > 0)
        require(qualities.isNotEmpty() && qualities.all { it in 1..100 })
        require(scaleFactor > 0f && scaleFactor < 1f)
        require(maxSourcePixels > 0)
        require(maxSourceSidePx > 0)
    }
}

class AndroidPhotoPreparer(
    context: Context,
    private val sourceStore: PhotoSourceStore = AndroidPhotoSourceStore(context),
    private val config: PhotoPreparerConfig = PhotoPreparerConfig(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PhotoPreparer {

    private val appContext = context.applicationContext
    private val preparedDir: File
        get() = File(appContext.cacheDir, PREPARED_DIR)

    override suspend fun prepare(sourceUri: String): PhotoPreparationOutcome =
        withContext(ioDispatcher) {
            var working: Bitmap? = null
            var tempFile: File? = null
            var finalFile: File? = null

            try {
                currentCoroutineContext().ensureActive()
                val header = readHeader(sourceUri)
                if (header.isEmpty()) {
                    return@withContext PhotoPreparationOutcome.Failure(PhotoPreparationError.EmptyImage)
                }
                val declaredMime = runCatching { sourceStore.mimeType(sourceUri) }.getOrNull()
                val format = ImageFormatDetector.detect(header, declaredMime)
                if (format == SourceImageFormat.UNSUPPORTED) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.UnsupportedFormat,
                    )
                }
                if (format == SourceImageFormat.HEIC && Build.VERSION.SDK_INT < 28) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.HeicConversionFailed,
                    )
                }

                currentCoroutineContext().ensureActive()
                val bounds = readBounds(sourceUri)
                if (bounds == null || bounds.first <= 0 || bounds.second <= 0) {
                    val error = if (format == SourceImageFormat.HEIC) {
                        PhotoPreparationError.HeicConversionFailed
                    } else {
                        PhotoPreparationError.InvalidImage
                    }
                    return@withContext PhotoPreparationOutcome.Failure(error)
                }
                val (sourceWidth, sourceHeight) = bounds
                val sourcePixels = sourceWidth.toLong() * sourceHeight.toLong()
                if (sourceWidth > config.maxSourceSidePx ||
                    sourceHeight > config.maxSourceSidePx ||
                    sourcePixels > config.maxSourcePixels
                ) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.ImageDimensionsTooLarge,
                    )
                }

                val orientation = readOrientation(sourceUri)
                currentCoroutineContext().ensureActive()

                val decoded = decodeSampled(
                    uri = sourceUri,
                    sourceMaxSide = max(sourceWidth, sourceHeight),
                ) ?: return@withContext PhotoPreparationOutcome.Failure(
                    if (format == SourceImageFormat.HEIC) {
                        PhotoPreparationError.HeicConversionFailed
                    } else {
                        PhotoPreparationError.InvalidImage
                    },
                )
                working = decoded
                currentCoroutineContext().ensureActive()

                val oriented = applyOrientation(decoded, orientation)
                if (oriented !== decoded) {
                    checkNotNull(working).recycle()
                    working = oriented
                }
                currentCoroutineContext().ensureActive()

                val scaled = scaleDown(oriented, config.maxSidePx)
                if (scaled !== oriented) {
                    checkNotNull(working).recycle()
                    working = scaled
                }
                currentCoroutineContext().ensureActive()

                // JPEG has no alpha; transparent PNG/WebP/HEIC areas are
                // composited onto white so they do not turn black.
                val flattened = flattenOntoWhite(checkNotNull(working))
                if (flattened !== working) {
                    checkNotNull(working).recycle()
                    working = flattened
                }
                currentCoroutineContext().ensureActive()

                val dir = preparedDir
                if (!dir.mkdirs() && !dir.isDirectory) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.StorageError,
                    )
                }
                val directory = dir.canonicalFile
                val id = UUID.randomUUID().toString()
                val temp = File(directory, "prepared_$id.tmp")
                val target = File(directory, "prepared_$id.jpg")
                tempFile = temp
                finalFile = target

                var current = checkNotNull(working)
                var rounds = 0
                var fits = false
                while (!fits) {
                    currentCoroutineContext().ensureActive()
                    for (quality in config.qualities) {
                        currentCoroutineContext().ensureActive()
                        writeJpeg(current, quality, temp)
                        val length = temp.length()
                        if (length > 0 && length <= config.maxBytes) {
                            fits = true
                            break
                        }
                    }
                    if (fits) break

                    val longest = max(current.width, current.height)
                    if (longest <= config.minSidePx) break
                    val nextLongest = max(
                        config.minSidePx,
                        (longest * config.scaleFactor).roundToInt(),
                    )
                    if (nextLongest >= longest) break

                    val resized = scaleToLongest(current, nextLongest)
                    if (resized !== current) {
                        working?.recycle()
                        working = resized
                        current = resized
                    }
                    rounds += 1
                    if (rounds > MAX_RESIZE_ROUNDS) break
                }

                if (!fits) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.CannotFitSizeLimit,
                    )
                }

                // Re-check the final file, not just an estimate.
                val finalLength = temp.length()
                if (finalLength <= 0 || finalLength > config.maxBytes) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.CannotFitSizeLimit,
                    )
                }
                if (!temp.renameTo(target)) {
                    return@withContext PhotoPreparationOutcome.Failure(
                        PhotoPreparationError.StorageError,
                    )
                }
                tempFile = null
                finalFile = null

                PhotoPreparationOutcome.Success(
                    PreparedPhoto(
                        draft = PhotoDraft(
                            displayName = "photo.jpg",
                            mimeType = JPEG_MIME,
                            sizeBytes = finalLength,
                        ),
                        localPath = target.absolutePath,
                        widthPx = current.width,
                        heightPx = current.height,
                    ),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: OutOfMemoryError) {
                PhotoPreparationOutcome.Failure(PhotoPreparationError.ImageDimensionsTooLarge)
            } catch (error: SourceReadException) {
                PhotoPreparationOutcome.Failure(PhotoPreparationError.SourceUnavailable)
            } catch (error: StorageWriteException) {
                PhotoPreparationOutcome.Failure(PhotoPreparationError.StorageError)
            } catch (error: IOException) {
                PhotoPreparationOutcome.Failure(PhotoPreparationError.StorageError)
            } catch (error: SecurityException) {
                PhotoPreparationOutcome.Failure(PhotoPreparationError.SourceUnavailable)
            } finally {
                tempFile?.delete()
                finalFile?.delete()
                working?.recycle()
            }
        }

    override fun discard(photo: PreparedPhoto) {
        val file = File(photo.localPath)
        if (isOwnedPreparedFile(file)) file.delete()
    }

    override fun cleanupOrphans() {
        val dir = try {
            preparedDir.canonicalFile
        } catch (_: IOException) {
            return
        }
        val files = dir.listFiles() ?: return
        files.forEach { file ->
            if (file.isFile && file.name.startsWith(PREPARED_PREFIX) && isOwnedPreparedFile(file)) {
                file.delete()
            }
        }
    }

    private fun isOwnedPreparedFile(file: File): Boolean = runCatching {
        val dir = preparedDir.canonicalFile
        val candidate = file.canonicalFile
        candidate.parentFile == dir && candidate.name.startsWith(PREPARED_PREFIX)
    }.getOrDefault(false)

    private fun openSource(uri: String): InputStream {
        val stream = try {
            sourceStore.open(uri)
        } catch (error: Exception) {
            throw SourceReadException(error)
        }
        return stream ?: throw SourceReadException(null)
    }

    private fun readHeader(uri: String): ByteArray {
        try {
            openSource(uri).use { input ->
                val buffer = ByteArray(32)
                var total = 0
                while (total < buffer.size) {
                    val read = input.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                return buffer.copyOf(total)
            }
        } catch (error: IOException) {
            throw SourceReadException(error)
        } catch (error: RuntimeException) {
            throw SourceReadException(error)
        }
    }

    private fun readBounds(uri: String): Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            openSource(uri).use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
        } catch (error: IOException) {
            throw SourceReadException(error)
        } catch (error: RuntimeException) {
            throw SourceReadException(error)
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        return options.outWidth to options.outHeight
    }

    private fun readOrientation(uri: String): Int {
        return try {
            openSource(uri).use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        } catch (error: SourceReadException) {
            throw error
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun decodeSampled(uri: String, sourceMaxSide: Int): Bitmap? {
        var sample = 1
        while (sourceMaxSide / (sample * 2) >= config.maxSidePx && sample < MAX_SAMPLE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            openSource(uri).use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
        } catch (error: IOException) {
            throw SourceReadException(error)
        } catch (error: RuntimeException) {
            throw SourceReadException(error)
        }
    }

    private fun applyOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return source
        }
        return try {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } catch (_: IllegalArgumentException) {
            source
        }
    }

    private fun scaleDown(source: Bitmap, maxSidePx: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxSidePx) return source
        return scaleToLongest(source, maxSidePx)
    }

    private fun scaleToLongest(source: Bitmap, targetLongest: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (targetLongest >= longest) return source
        val scale = targetLongest.toFloat() / longest.toFloat()
        val width = max(1, (source.width * scale).roundToInt())
        val height = max(1, (source.height * scale).roundToInt())
        return source.scale(width, height, true)
    }

    private fun flattenOntoWhite(source: Bitmap): Bitmap {
        val flattened = createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flattened)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return flattened
    }

    private fun writeJpeg(bitmap: Bitmap, quality: Int, file: File) {
        try {
            FileOutputStream(file, false).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    throw IOException("JPEG encode failed")
                }
                output.flush()
            }
        } catch (error: IOException) {
            throw StorageWriteException(error)
        }
    }

    private class SourceReadException(cause: Throwable?) : Exception(cause)
    private class StorageWriteException(cause: Throwable?) : Exception(cause)

    private companion object {
        const val PREPARED_DIR = "prepared"
        const val PREPARED_PREFIX = "prepared_"
        const val JPEG_MIME = "image/jpeg"
        const val MAX_RESIZE_ROUNDS = 8
        const val MAX_SAMPLE = 32
    }
}
