package com.ghostalex07.kirkify.data.processing

import com.ghostalex07.kirkify.core.inference.Sha256
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.ResultStore
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class AndroidResultStore(
    private val resultsDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ResultStore {
    override suspend fun saveJpeg(
        jpegBytes: ByteArray,
        effectId: String,
        width: Int,
        height: Int,
        facesDetected: Int,
        facesSwapped: Int,
        facesRejected: Int,
        rejectionReasons: List<FaceRejectReason>,
        warnings: List<FaceWarning>,
        isTestOnly: Boolean,
    ): LocalProcessingResult<ProcessedPhoto> = withContext(ioDispatcher) {
        if (jpegBytes.isEmpty()) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure("Empty result JPEG"),
            )
        }
        if (!resultsDir.exists() && !resultsDir.mkdirs() && !resultsDir.isDirectory) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure("Could not create results directory"),
            )
        }
        val token = UUID.randomUUID().toString()
        val resultId = ResultId("result-$token")
        val finalJpeg = File(resultsDir, "${resultId.value}.jpg")
        val finalMeta = File(resultsDir, "${resultId.value}.json")
        val tempJpeg = File(resultsDir, ".${resultId.value}.jpg.tmp")
        val tempMeta = File(resultsDir, ".${resultId.value}.json.tmp")
        try {
            writeBytesSynced(tempJpeg, jpegBytes)
            val metadata = JSONObject().apply {
                put("schemaVersion", 1)
                put("resultId", resultId.value)
                put("effectId", effectId)
                put("width", width)
                put("height", height)
                put("facesDetected", facesDetected)
                put("facesSwapped", facesSwapped)
                put("facesRejected", facesRejected)
                put("rejectionReasons", JSONArray().apply { rejectionReasons.forEach { put(it.name) } })
                put("warnings", JSONArray().apply { warnings.forEach { put(it.name) } })
                put("isTestOnly", isTestOnly)
                put("sizeBytes", jpegBytes.size.toLong())
                put("sha256", Sha256.hex(jpegBytes))
                put("createdAtEpochMs", System.currentTimeMillis())
            }
            writeBytesSynced(tempMeta, metadata.toString(2).toByteArray(Charsets.UTF_8))
            moveAtomic(tempJpeg, finalJpeg)
            moveAtomic(tempMeta, finalMeta)
            LocalProcessingResult.Success(
                ProcessedPhoto(
                    resultId = resultId,
                    localPath = finalJpeg.absolutePath,
                    width = width,
                    height = height,
                    effectId = effectId,
                    facesDetected = facesDetected,
                    facesSwapped = facesSwapped,
                    facesRejected = facesRejected,
                    rejectionReasons = rejectionReasons,
                    warnings = warnings,
                    isTestOnly = isTestOnly,
                ),
            )
        } catch (cancelled: CancellationException) {
            tempJpeg.delete(); tempMeta.delete(); finalJpeg.delete(); finalMeta.delete()
            throw cancelled
        } catch (error: OutOfMemoryError) {
            tempJpeg.delete(); tempMeta.delete(); finalJpeg.delete(); finalMeta.delete()
            LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            tempJpeg.delete(); tempMeta.delete(); finalJpeg.delete(); finalMeta.delete()
            LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure(error.javaClass.simpleName),
            )
        }
    }

    override fun delete(resultId: ResultId) {
        val safe = safeId(resultId.value)
        File(resultsDir, "$safe.jpg").delete()
        File(resultsDir, "$safe.json").delete()
    }

    override fun cleanupOrphans() {
        if (!resultsDir.isDirectory) return
        resultsDir.listFiles().orEmpty().forEach { file ->
            if (file.isFile && file.name.endsWith(".tmp")) file.delete()
        }
    }

    private fun safeId(value: String): String =
        if (value.matches(Regex("[A-Za-z0-9._-]+"))) value else "invalid"

    private fun writeBytesSynced(file: File, bytes: ByteArray) {
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
    }

    private fun moveAtomic(temp: File, dest: File) {
        try {
            Files.move(
                temp.toPath(),
                dest.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
