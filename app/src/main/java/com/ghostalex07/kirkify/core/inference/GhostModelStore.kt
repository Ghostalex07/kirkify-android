package com.ghostalex07.kirkify.core.inference

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class VerifiedGhostModel(
    val file: File,
    val sizeBytes: Long,
    val sha256: String,
    val verifyMillis: Long,
)

/**
 * Owns the app-private copy of the owner-provided GHOST model.
 *
 * The only source of a new copy is an explicitly supplied stream (the bundled
 * private asset in the owner's local build, or a test stream). Nothing is
 * downloaded. A verified existing model is never overwritten by an incomplete or
 * corrupt copy.
 */
class GhostModelStore(
    private val modelsDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val freeSpaceProvider: (File) -> Long = { it.usableSpace },
) {
    fun modelFile(spec: GhostModelSpec): File = File(modelsDir, spec.fileName)

    suspend fun verifyExisting(spec: GhostModelSpec): GhostPocResult<VerifiedGhostModel> =
        withContext(ioDispatcher) {
            currentCoroutineContext().ensureActive()
            verifyFile(modelFile(spec), spec)
        }

    /**
     * Installs [spec] from [openSource] into private storage. Existing corrupt or
     * partial files are only replaced after the new temporary copy has matching
     * size and SHA-256. Existing valid files are returned untouched.
     */
    suspend fun install(
        spec: GhostModelSpec,
        openSource: () -> InputStream,
    ): GhostPocResult<VerifiedGhostModel> = withContext(ioDispatcher) {
        currentCoroutineContext().ensureActive()

        val destination = modelFile(spec)
        val existing = verifyFile(destination, spec)
        if (existing is GhostPocResult.Success) return@withContext existing

        if (!modelsDir.exists() && !modelsDir.mkdirs() && !modelsDir.isDirectory) {
            return@withContext GhostPocResult.Failure(
                GhostPocError.StorageFailure("Could not create private model directory"),
            )
        }

        val available = try {
            freeSpaceProvider(modelsDir)
        } catch (error: Exception) {
            return@withContext GhostPocResult.Failure(
                GhostPocError.StorageFailure(error.safeDetail()),
            )
        }
        if (available in 0 until spec.expectedSizeBytes) {
            return@withContext GhostPocResult.Failure(
                GhostPocError.InsufficientStorage(spec.expectedSizeBytes, available),
            )
        }

        val temp = File(modelsDir, ".${spec.fileName}.${UUID.randomUUID()}.tmp")
        var source: InputStream? = null
        var destinationStream: java.io.FileOutputStream? = null
        try {
            source = try {
                openSource()
            } catch (error: IOException) {
                throw ModelSourceException(GhostPocError.ModelSourceUnavailable(error.safeDetail()))
            } catch (error: SecurityException) {
                throw ModelSourceException(GhostPocError.ModelSourceUnavailable(error.safeDetail()))
            }
            destinationStream = temp.outputStream()
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(Sha256.BUFFER_SIZE)
            var total = 0L

            while (true) {
                currentCoroutineContext().ensureActive()
                val read = source.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                total += read
                if (total > spec.expectedSizeBytes) {
                    throw ModelIntegrityException(
                        GhostPocError.ModelSizeMismatch(spec.expectedSizeBytes, total),
                    )
                }
                digest.update(buffer, 0, read)
                destinationStream.write(buffer, 0, read)
            }
            destinationStream.flush()
            destinationStream.fd.sync()
            destinationStream.close()
            destinationStream = null
            source.close()
            source = null

            if (total != spec.expectedSizeBytes) {
                throw ModelIntegrityException(
                    GhostPocError.ModelSizeMismatch(spec.expectedSizeBytes, total),
                )
            }
            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualSha256 != spec.normalizedSha256) {
                throw ModelIntegrityException(
                    GhostPocError.ModelIntegrityMismatch(spec.normalizedSha256, actualSha256),
                )
            }
            if (temp.length() != spec.expectedSizeBytes) {
                throw ModelIntegrityException(
                    GhostPocError.ModelSizeMismatch(spec.expectedSizeBytes, temp.length()),
                )
            }

            currentCoroutineContext().ensureActive()
            moveIntoPlace(temp, destination)

            GhostPocResult.Success(
                VerifiedGhostModel(
                    file = destination,
                    sizeBytes = destination.length(),
                    sha256 = actualSha256,
                    verifyMillis = 0L,
                ),
            )
        } catch (cancelled: CancellationException) {
            temp.delete()
            throw cancelled
        } catch (error: ModelIntegrityException) {
            temp.delete()
            GhostPocResult.Failure(error.error)
        } catch (error: ModelSourceException) {
            temp.delete()
            GhostPocResult.Failure(error.error)
        } catch (error: OutOfMemoryError) {
            temp.delete()
            GhostPocResult.Failure(GhostPocError.OutOfMemory)
        } catch (error: IOException) {
            temp.delete()
            GhostPocResult.Failure(GhostPocError.StorageFailure(error.safeDetail()))
        } catch (error: SecurityException) {
            temp.delete()
            GhostPocResult.Failure(GhostPocError.StorageFailure(error.safeDetail()))
        } catch (error: Exception) {
            temp.delete()
            GhostPocResult.Failure(GhostPocError.ModelSourceUnavailable(error.safeDetail()))
        } finally {
            quietClose(source)
            quietClose(destinationStream)
        }
    }

    /** Delete any leftover temporary model copies from interrupted installs. */
    suspend fun cleanupTempFiles(): Int = withContext(ioDispatcher) {
        if (!modelsDir.isDirectory) return@withContext 0
        var deleted = 0
        modelsDir.listFiles().orEmpty().forEach { file ->
            if (file.isFile && file.name.startsWith(".") && file.name.endsWith(".tmp")) {
                if (file.delete()) deleted++
            }
        }
        deleted
    }

    private suspend fun verifyFile(
        file: File,
        spec: GhostModelSpec,
    ): GhostPocResult<VerifiedGhostModel> {
        currentCoroutineContext().ensureActive()
        if (!file.exists()) return GhostPocResult.Failure(GhostPocError.ModelMissing)
        if (!file.isFile) {
            return GhostPocResult.Failure(GhostPocError.ModelUnreadable("Not a regular file"))
        }
        val started = System.nanoTime()
        val actualSize = try {
            file.length()
        } catch (error: SecurityException) {
            return GhostPocResult.Failure(GhostPocError.ModelUnreadable(error.safeDetail()))
        }
        if (actualSize != spec.expectedSizeBytes) {
            return GhostPocResult.Failure(
                GhostPocError.ModelSizeMismatch(spec.expectedSizeBytes, actualSize),
            )
        }
        val actualSha256 = try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(Sha256.BUFFER_SIZE)
            file.inputStream().buffered(Sha256.BUFFER_SIZE).use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: OutOfMemoryError) {
            return GhostPocResult.Failure(GhostPocError.OutOfMemory)
        } catch (error: IOException) {
            return GhostPocResult.Failure(GhostPocError.ModelUnreadable(error.safeDetail()))
        } catch (error: SecurityException) {
            return GhostPocResult.Failure(GhostPocError.ModelUnreadable(error.safeDetail()))
        }
        if (actualSha256 != spec.normalizedSha256) {
            return GhostPocResult.Failure(
                GhostPocError.ModelIntegrityMismatch(spec.normalizedSha256, actualSha256),
            )
        }
        return GhostPocResult.Success(
            VerifiedGhostModel(
                file = file,
                sizeBytes = actualSize,
                sha256 = actualSha256,
                verifyMillis = (System.nanoTime() - started) / 1_000_000L,
            ),
        )
    }

    private fun moveIntoPlace(temp: File, destination: File) {
        val source = temp.toPath()
        val target = destination.toPath()
        try {
            Files.move(
                source,
                target,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private class ModelIntegrityException(val error: GhostPocError) : Exception()

    private class ModelSourceException(val error: GhostPocError) : Exception()
}
