package com.ghostalex07.kirkify.data.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.LocalImageCodec
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidLocalImageCodec(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LocalImageCodec {
    override suspend fun decodePrepared(
        path: String,
        expectedWidth: Int,
        expectedHeight: Int,
    ): LocalProcessingResult<ArgbImage> = withContext(ioDispatcher) {
        val file = File(path)
        if (!file.isFile) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("Prepared photo missing"),
            )
        }
        var bitmap: Bitmap? = null
        try {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            bitmap = BitmapFactory.decodeFile(path, options)
                ?: return@withContext LocalProcessingResult.Failure(
                    LocalProcessingError.InvalidInput("Prepared photo could not be decoded"),
                )
            if (expectedWidth > 0 && expectedHeight > 0 &&
                (bitmap.width != expectedWidth || bitmap.height != expectedHeight)
            ) {
                return@withContext LocalProcessingResult.Failure(
                    LocalProcessingError.InvalidInput("Prepared photo dimensions mismatch"),
                )
            }
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            LocalProcessingResult.Success(ArgbImage(bitmap.width, bitmap.height, pixels))
        } catch (error: OutOfMemoryError) {
            LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            LocalProcessingResult.Failure(LocalProcessingError.InvalidInput(error.javaClass.simpleName))
        } finally {
            bitmap?.recycle()
        }
    }

    override suspend fun encodeJpeg(
        image: ArgbImage,
        quality: Int,
    ): LocalProcessingResult<ByteArray> = withContext(ioDispatcher) {
        var bitmap: Bitmap? = null
        try {
            bitmap = Bitmap.createBitmap(image.pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
            val out = ByteArrayOutputStream()
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(1, 100), out)
            if (!ok) {
                return@withContext LocalProcessingResult.Failure(
                    LocalProcessingError.StorageFailure("JPEG encoding failed"),
                )
            }
            LocalProcessingResult.Success(out.toByteArray())
        } catch (error: OutOfMemoryError) {
            LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            LocalProcessingResult.Failure(LocalProcessingError.StorageFailure(error.javaClass.simpleName))
        } finally {
            bitmap?.recycle()
        }
    }
}
