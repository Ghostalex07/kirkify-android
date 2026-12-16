package com.ghostalex07.kirkify.core.inference

import android.content.res.AssetManager
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ModelRepository
import com.ghostalex07.kirkify.domain.processing.PreparedModelBundle
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

fun interface BundleAssetSource {
    fun open(assetPath: String): InputStream
}

class AndroidBundleAssetSource(private val assets: AssetManager) : BundleAssetSource {
    override fun open(assetPath: String): InputStream = assets.open(assetPath)
}

/**
 * Offline private bundle verification and extraction to app-private storage.
 * Mirrors the mechanism validated in Phase 5.2.5: streaming SHA-256, size cap,
 * free-space margin, atomic rename, verified reuse and corruption repair.
 */
class PrivateBundleModelRepository(
    private val assetSource: BundleAssetSource,
    private val modelsDir: File,
    private val bundled: Boolean,
    private val expectedManifestSha256: String,
    private val expectedBundleVersion: String = "",
    private val freeSpaceProvider: (File) -> Long = { it.usableSpace },
    private val freeSpaceMarginBytes: Long = 64L * 1024L * 1024L,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ModelRepository {
    private val prepareMutex = Mutex()
    private var cached: PreparedModelBundle? = null

    override suspend fun prepare(): LocalProcessingResult<PreparedModelBundle> =
        withContext(ioDispatcher) {
            prepareMutex.withLock {
                cached?.let { return@withLock LocalProcessingResult.Success(it) }
                currentCoroutineContext().ensureActive()
                if (!bundled) {
                    return@withLock LocalProcessingResult.Failure(LocalProcessingError.ModelNotConfigured)
                }
                val result = prepareInternal()
                if (result is LocalProcessingResult.Success) cached = result.value
                result
            }
        }

    private suspend fun prepareInternal(): LocalProcessingResult<PreparedModelBundle> {
        val manifestAsset = MANIFEST_ASSET_PATH
        val manifestBytes = when (val read = readAssetBytes(manifestAsset, null, null, "bundle-manifest")) {
            is LocalProcessingResult.Success -> read.value
            is LocalProcessingResult.Failure -> return read
        }
        val manifestSha = Sha256.hex(manifestBytes)
        val expectedSha = Sha256.normalizeHex(expectedManifestSha256)
        if (expectedSha.isNotBlank() && Sha256.isValidHex64(expectedSha) && manifestSha != expectedSha) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelIntegrityMismatch("bundle-manifest", expectedSha, manifestSha),
            )
        }
        val manifest = try {
            parseManifest(String(manifestBytes, Charsets.UTF_8))
        } catch (error: IllegalArgumentException) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest(error.message ?: "Malformed bundle manifest"),
            )
        } catch (error: Exception) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest("Malformed bundle manifest"),
            )
        }
        if (expectedBundleVersion.isNotBlank() && manifest.bundleVersion != expectedBundleVersion) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest(
                    "Bundle version mismatch: expected $expectedBundleVersion, found ${manifest.bundleVersion}",
                ),
            )
        }
        val ghostEntry = manifest.files.firstOrNull { it.kind == KIND_GHOST }
            ?: return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest("Missing ghost model entry"),
            )
        val detectorEntry = manifest.files.firstOrNull { it.kind == KIND_DETECTOR }
            ?: return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest("Missing detector model entry"),
            )
        val effectManifestEntries = manifest.files.filter { it.kind == KIND_EFFECT_MANIFEST }
        val effectEmbeddingEntries = manifest.files.filter { it.kind == KIND_EFFECT_EMBEDDINGS }
        if (effectManifestEntries.size > 1 || effectEmbeddingEntries.size > 1) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest("Duplicate effect resource entries"),
            )
        }
        if (effectManifestEntries.isNotEmpty() != effectEmbeddingEntries.isNotEmpty()) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest(
                    "Effect manifest and embeddings must be present together",
                ),
            )
        }

        val preparedModels = mutableMapOf<String, File>()
        for (entry in manifest.files) {
            if (entry.kind != KIND_GHOST && entry.kind != KIND_DETECTOR) continue
            val result = when (val extraction = extractModel(entry)) {
                is LocalProcessingResult.Success -> extraction
                is LocalProcessingResult.Failure -> return extraction
            }
            preparedModels[entry.kind] = result.value
        }
        val ghostFile = preparedModels[KIND_GHOST] ?: return LocalProcessingResult.Failure(
            LocalProcessingError.InvalidManifest("Ghost model not prepared"),
        )
        val detectorFile = preparedModels[KIND_DETECTOR] ?: return LocalProcessingResult.Failure(
            LocalProcessingError.InvalidManifest("Detector model not prepared"),
        )

        var effectManifestJson: String? = null
        var effectEmbeddings: ByteArray? = null
        if (effectManifestEntries.isNotEmpty()) {
            val manifestEntry = effectManifestEntries.single()
            val embeddingEntry = effectEmbeddingEntries.single()
            val manifestRead = when (val read = readAssetBytes(manifestEntry.assetPath, manifestEntry.sizeBytes, manifestEntry.sha256, "effect-manifest")) {
                is LocalProcessingResult.Success -> read
                is LocalProcessingResult.Failure -> return read
            }
            val embeddingRead = when (val read = readAssetBytes(embeddingEntry.assetPath, embeddingEntry.sizeBytes, embeddingEntry.sha256, "effect-embeddings")) {
                is LocalProcessingResult.Success -> read
                is LocalProcessingResult.Failure -> return read
            }
            effectManifestJson = String(manifestRead.value, Charsets.UTF_8)
            effectEmbeddings = embeddingRead.value
        }
        // Validate all required entries have a known kind and cannot silently disappear.
        manifest.files.filter { it.required }.forEach { entry ->
            if (entry.kind !in KNOWN_KINDS) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.InvalidManifest("Unsupported bundle entry kind: ${entry.kind}"),
                )
            }
        }
        return LocalProcessingResult.Success(
            PreparedModelBundle(
                bundleVersion = manifest.bundleVersion,
                manifestSha256 = manifestSha,
                ghostModelPath = ghostFile.absolutePath,
                detectorModelPath = detectorFile.absolutePath,
                effectManifestJson = effectManifestJson,
                effectEmbeddings = effectEmbeddings,
            ),
        )
    }

    private suspend fun extractModel(entry: BundleEntry): LocalProcessingResult<File> {
        val dest = File(modelsDir, entry.fileName ?: return LocalProcessingResult.Failure(
            LocalProcessingError.InvalidManifest("Model entry is missing fileName"),
        ))
        if (!modelsDir.exists() && !modelsDir.mkdirs() && !modelsDir.isDirectory) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure("Could not create private model directory"),
            )
        }
        cleanupStaleTemps(entry.fileName)
        if (dest.isFile) {
            when (val verify = verifyExistingFile(dest, entry)) {
                is LocalProcessingResult.Success -> {
                    currentCoroutineContext().ensureActive()
                    return LocalProcessingResult.Success(dest)
                }
                is LocalProcessingResult.Failure -> {
                    if (!dest.delete() && dest.exists()) {
                        return LocalProcessingResult.Failure(
                            LocalProcessingError.StorageFailure("Could not remove corrupt model file"),
                        )
                    }
                }
            }
        }
        val available = try {
            freeSpaceProvider(modelsDir)
        } catch (error: Exception) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure(error.javaClass.simpleName),
            )
        }
        val required = entry.sizeBytes + freeSpaceMarginBytes
        if (available in 0 until required) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.InsufficientStorage(required, available),
            )
        }
        val temp = File(modelsDir, ".${entry.fileName}.${UUID.randomUUID()}.tmp")
        var source: InputStream? = null
        var out: FileOutputStream? = null
        try {
            source = try {
                assetSource.open(entry.assetPath)
            } catch (error: FileNotFoundException) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelMissing("model:${entry.kind}"),
                )
            } catch (error: IOException) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelUnreadable("model:${entry.kind}", error.javaClass.simpleName),
                )
            }
            out = FileOutputStream(temp)
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(Sha256.BUFFER_SIZE)
            var total = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = source.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                total += read
                if (total > entry.sizeBytes) {
                    throw SizeMismatch(entry.sizeBytes, total)
                }
                digest.update(buffer, 0, read)
                out.write(buffer, 0, read)
            }
            out.flush()
            out.fd.sync()
            out.close()
            out = null
            source.close()
            source = null
            if (total != entry.sizeBytes) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelSizeMismatch("model:${entry.kind}", entry.sizeBytes, total),
                )
            }
            val actualSha = Sha256.normalizeHex(digest.digest().joinToString("") { "%02x".format(it) })
            if (actualSha != entry.sha256) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelIntegrityMismatch("model:${entry.kind}", entry.sha256, actualSha),
                )
            }
            currentCoroutineContext().ensureActive()
            moveAtomic(temp, dest)
            return LocalProcessingResult.Success(dest)
        } catch (cancelled: CancellationException) {
            temp.delete()
            throw cancelled
        } catch (mismatch: SizeMismatch) {
            temp.delete()
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelSizeMismatch("model:${entry.kind}", mismatch.expected, mismatch.actual),
            )
        } catch (error: OutOfMemoryError) {
            temp.delete()
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: IOException) {
            temp.delete()
            return LocalProcessingResult.Failure(
                LocalProcessingError.StorageFailure(error.javaClass.simpleName),
            )
        } finally {
            quietClose(source)
            quietClose(out)
            if (temp.exists()) temp.delete()
        }
    }

    private suspend fun verifyExistingFile(file: File, entry: BundleEntry): LocalProcessingResult<Unit> {
        currentCoroutineContext().ensureActive()
        val length = try {
            file.length()
        } catch (error: SecurityException) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelUnreadable("model:${entry.kind}", "Security"),
            )
        }
        if (length != entry.sizeBytes) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelSizeMismatch("model:${entry.kind}", entry.sizeBytes, length),
            )
        }
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        try {
            file.inputStream().buffered(Sha256.BUFFER_SIZE).use { input ->
                val buffer = ByteArray(Sha256.BUFFER_SIZE)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) digest.update(buffer, 0, read)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: OutOfMemoryError) {
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: IOException) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelUnreadable("model:${entry.kind}", error.javaClass.simpleName),
            )
        }
        val actual = Sha256.normalizeHex(digest.digest().joinToString("") { "%02x".format(it) })
        if (actual != entry.sha256) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelIntegrityMismatch("model:${entry.kind}", entry.sha256, actual),
            )
        }
        return LocalProcessingResult.Success(Unit)
    }

    private suspend fun readAssetBytes(
        assetPath: String,
        expectedSize: Long?,
        expectedSha: String?,
        component: String,
    ): LocalProcessingResult<ByteArray> {
        currentCoroutineContext().ensureActive()
        val limit = expectedSize ?: MAX_MANIFEST_BYTES
        val bos = ByteArrayOutputStream()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        var total = 0L
        var source: InputStream? = null
        try {
            source = try {
                assetSource.open(assetPath)
            } catch (error: FileNotFoundException) {
                return LocalProcessingResult.Failure(LocalProcessingError.ModelMissing(component))
            } catch (error: IOException) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelUnreadable(component, error.javaClass.simpleName),
                )
            }
            val buffer = ByteArray(Sha256.BUFFER_SIZE)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = source.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                total += read
                if (total > limit) {
                    return LocalProcessingResult.Failure(
                        LocalProcessingError.ModelSizeMismatch(
                            component,
                            expectedSize ?: limit,
                            total,
                        ),
                    )
                }
                digest.update(buffer, 0, read)
                bos.write(buffer, 0, read)
            }
            if (expectedSize != null && total != expectedSize) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelSizeMismatch(component, expectedSize, total),
                )
            }
            val actualSha = Sha256.normalizeHex(digest.digest().joinToString("") { "%02x".format(it) })
            if (expectedSha != null) {
                val normalized = Sha256.normalizeHex(expectedSha)
                if (actualSha != normalized) {
                    return LocalProcessingResult.Failure(
                        LocalProcessingError.ModelIntegrityMismatch(component, normalized, actualSha),
                    )
                }
            }
            return LocalProcessingResult.Success(bos.toByteArray())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: OutOfMemoryError) {
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: IOException) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.ModelUnreadable(component, error.javaClass.simpleName),
            )
        } finally {
            quietClose(source)
        }
    }

    private fun cleanupStaleTemps(fileName: String) {
        if (!modelsDir.isDirectory) return
        modelsDir.listFiles().orEmpty().forEach { file ->
            if (file.isFile && file.name.startsWith(".$fileName.") && file.name.endsWith(".tmp")) {
                file.delete()
            }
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

    private fun parseManifest(json: String): BundleManifest {
        val root = JSONObject(json)
        val schema = root.optInt("schemaVersion", -1)
        require(schema == 1) { "Unsupported bundle schemaVersion" }
        val version = root.optString("bundleVersion", "").trim()
        require(version.matches(Regex("[A-Za-z0-9._-]{1,128}"))) { "Invalid bundleVersion" }
        val filesArray: JSONArray = root.optJSONArray("files")
            ?: throw IllegalArgumentException("Manifest files array missing")
        val entries = ArrayList<BundleEntry>()
        val keys = HashSet<String>()
        val paths = HashSet<String>()
        for (i in 0 until filesArray.length()) {
            val obj = filesArray.optJSONObject(i)
                ?: throw IllegalArgumentException("Manifest file entry $i is not an object")
            val path = obj.optString("path", "").trim()
            require(isSafeRelativePath(path)) { "Unsafe manifest path" }
            require(paths.add(path)) { "Duplicate manifest path" }
            val kind = obj.optString("kind", "").trim()
            require(kind.isNotBlank()) { "Missing entry kind" }
            val size = obj.optLong("sizeBytes", -1L)
            require(size > 0L) { "Invalid entry size" }
            val sha = Sha256.normalizeHex(obj.optString("sha256", ""))
            require(Sha256.isValidHex64(sha)) { "Invalid entry sha256" }
            val required = obj.optBoolean("required", true)
            val fileName = obj.optString("fileName", "").trim().takeIf { it.isNotEmpty() }
            if (kind == KIND_GHOST || kind == KIND_DETECTOR) {
                require(fileName != null && isSafeFileName(fileName)) { "Invalid model fileName" }
            }
            val key = obj.optString("key", path).trim()
            require(key.isNotBlank() && keys.add(key)) { "Duplicate/missing entry key" }
            entries += BundleEntry(
                key = key,
                path = path,
                assetPath = "private-bundle/$path",
                kind = kind,
                fileName = fileName,
                sizeBytes = size,
                sha256 = sha,
                required = required,
            )
        }
        require(entries.isNotEmpty()) { "Manifest has no files" }
        // Required entries must all use known kinds.
        require(entries.filter { it.required }.all { it.kind in KNOWN_KINDS }) {
            "Unknown required bundle entry kind"
        }
        return BundleManifest(version, entries)
    }

    private fun isSafeRelativePath(path: String): Boolean {
        if (path.isEmpty() || path.startsWith("/") || path.contains('\\')) return false
        val parts = path.split('/')
        return parts.none { it.isEmpty() || it == "." || it == ".." || it.contains(':') }
    }

    private fun isSafeFileName(name: String): Boolean =
        name.isNotEmpty() && !name.contains('/') && !name.contains('\\') && !name.contains("..") &&
            name.matches(Regex("[A-Za-z0-9._-]{1,128}"))

    private data class BundleManifest(val bundleVersion: String, val files: List<BundleEntry>)

    private data class BundleEntry(
        val key: String,
        val path: String,
        val assetPath: String,
        val kind: String,
        val fileName: String?,
        val sizeBytes: Long,
        val sha256: String,
        val required: Boolean,
    )

    private class SizeMismatch(val expected: Long, val actual: Long) : RuntimeException()

    companion object {
        const val MANIFEST_ASSET_PATH = "private-bundle/bundle-manifest.json"
        private const val MAX_MANIFEST_BYTES = 1L * 1024L * 1024L
        const val KIND_GHOST = "ghost_model"
        const val KIND_DETECTOR = "detector_model"
        const val KIND_EFFECT_MANIFEST = "effect_manifest"
        const val KIND_EFFECT_EMBEDDINGS = "effect_embeddings"
        const val KIND_TEST_IMAGE = "test_image"
        const val KIND_NOTICE = "notice"
        val KNOWN_KINDS = setOf(
            KIND_GHOST,
            KIND_DETECTOR,
            KIND_EFFECT_MANIFEST,
            KIND_EFFECT_EMBEDDINGS,
            KIND_TEST_IMAGE,
            KIND_NOTICE,
        )
    }
}
