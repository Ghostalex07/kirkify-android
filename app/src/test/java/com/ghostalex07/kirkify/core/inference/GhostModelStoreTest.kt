package com.ghostalex07.kirkify.core.inference

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GhostModelStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var modelsDir: File

    @Before
    fun setUp() {
        modelsDir = temp.newFolder("models")
    }

    private fun specFor(bytes: ByteArray, fileName: String = GhostModelSpec.DEFAULT_FILE_NAME) =
        GhostModelSpec(
            fileName = fileName,
            assetPath = GhostModelSpec.DEFAULT_ASSET_PATH,
            expectedSizeBytes = bytes.size.toLong(),
            expectedSha256 = Sha256.hex(bytes),
        )

    private fun store(freeSpace: Long = Long.MAX_VALUE) =
        GhostModelStore(modelsDir, Dispatchers.Unconfined) { freeSpace }

    @Test
    fun `missing model returns ModelMissing without creating files`() = runBlocking {
        val bytes = "integrity-test-payload".toByteArray()
        val result = store().verifyExisting(specFor(bytes))
        assertTrue(result is GhostPocResult.Failure)
        assertEquals(GhostPocError.ModelMissing, (result as GhostPocResult.Failure).error)
        assertFalse(File(modelsDir, GhostModelSpec.DEFAULT_FILE_NAME).exists())
    }

    @Test
    fun `install copies source to private storage and verifies hash`() = runBlocking {
        val bytes = "integrity-test-payload".toByteArray()
        var opened = 0
        val result = store().install(specFor(bytes)) {
            opened++
            ByteArrayInputStream(bytes)
        }
        assertTrue(result is GhostPocResult.Success)
        val verified = (result as GhostPocResult.Success).value
        assertEquals(1, opened)
        assertEquals(bytes.size.toLong(), verified.sizeBytes)
        assertEquals(Sha256.hex(bytes), verified.sha256)
        assertArrayEquals(bytes, verified.file.readBytes())
        assertEquals(modelsDir, verified.file.parentFile)
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `valid existing model is not overwritten and source is not opened`() = runBlocking {
        val bytes = "valid-model-bytes".toByteArray()
        val spec = specFor(bytes)
        val first = store().install(spec) { ByteArrayInputStream(bytes) }
        assertTrue(first is GhostPocResult.Success)

        var opened = 0
        val second = store().install(spec) {
            opened++
            ByteArrayInputStream("different".toByteArray())
        }
        assertTrue(second is GhostPocResult.Success)
        assertEquals(0, opened)
        assertArrayEquals(bytes, File(modelsDir, spec.fileName).readBytes())
    }

    @Test
    fun `truncated existing file is detected by size mismatch`() = runBlocking {
        val bytes = "full-length-bytes".toByteArray()
        val spec = specFor(bytes)
        File(modelsDir, spec.fileName).writeBytes(bytes.copyOf(bytes.size - 2))
        val result = store().verifyExisting(spec)
        assertTrue(result is GhostPocResult.Failure)
        val error = (result as GhostPocResult.Failure).error
        assertTrue(error is GhostPocError.ModelSizeMismatch)
        assertEquals(spec.expectedSizeBytes, (error as GhostPocError.ModelSizeMismatch).expectedBytes)
        assertEquals(spec.expectedSizeBytes - 2, error.actualBytes)
    }

    @Test
    fun `corrupt same-size existing file is detected by SHA-256 mismatch`() = runBlocking {
        val bytes = "full-length-bytes".toByteArray()
        val spec = specFor(bytes)
        val corrupted = bytes.copyOf().also { it[0] = (it[0] + 1).toByte() }
        File(modelsDir, spec.fileName).writeBytes(corrupted)
        val result = store().verifyExisting(spec)
        assertTrue(result is GhostPocResult.Failure)
        val error = (result as GhostPocResult.Failure).error
        assertTrue(error is GhostPocError.ModelIntegrityMismatch)
        assertEquals(spec.normalizedSha256, (error as GhostPocError.ModelIntegrityMismatch).expectedSha256)
        assertEquals(Sha256.hex(corrupted), error.actualSha256)
    }

    @Test
    fun `corrupt source fails without creating destination and cleans temp`() = runBlocking {
        val valid = "expected-model-bytes".toByteArray()
        val spec = specFor(valid)
        val wrongHash = valid.copyOf().also { it[0] = (it[0] + 1).toByte() }
        val result = store().install(spec) { ByteArrayInputStream(wrongHash) }
        assertTrue(result is GhostPocResult.Failure)
        assertTrue((result as GhostPocResult.Failure).error is GhostPocError.ModelIntegrityMismatch)
        assertFalse(File(modelsDir, spec.fileName).exists())
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `truncated source fails with size mismatch and cleans temp`() = runBlocking {
        val valid = "expected-model-bytes".toByteArray()
        val spec = specFor(valid)
        val result = store().install(spec) { ByteArrayInputStream(valid.copyOf(4)) }
        assertTrue(result is GhostPocResult.Failure)
        assertTrue((result as GhostPocResult.Failure).error is GhostPocError.ModelSizeMismatch)
        assertFalse(File(modelsDir, spec.fileName).exists())
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `oversized source fails with size mismatch and does not replace existing corrupt file`() = runBlocking {
        val valid = "expected-model-bytes".toByteArray()
        val spec = specFor(valid)
        val destination = File(modelsDir, spec.fileName)
        destination.writeBytes("corrupt-old".toByteArray())
        val oversized = valid + "extra".toByteArray()
        val result = store().install(spec) { ByteArrayInputStream(oversized) }
        assertTrue(result is GhostPocResult.Failure)
        assertTrue((result as GhostPocResult.Failure).error is GhostPocError.ModelSizeMismatch)
        assertArrayEquals("corrupt-old".toByteArray(), destination.readBytes())
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `verified install replaces corrupt existing file`() = runBlocking {
        val valid = "replacement-model-bytes".toByteArray()
        val spec = specFor(valid)
        val destination = File(modelsDir, spec.fileName)
        destination.writeBytes("corrupt-old".toByteArray())
        val result = store().install(spec) { ByteArrayInputStream(valid) }
        assertTrue(result is GhostPocResult.Success)
        assertArrayEquals(valid, destination.readBytes())
    }

    @Test
    fun `insufficient space returns typed error and leaves no partial file`() = runBlocking {
        val valid = "expected-model-bytes".toByteArray()
        val spec = specFor(valid)
        val result = store(freeSpace = valid.size - 1L)
            .install(spec) { ByteArrayInputStream(valid) }
        assertTrue(result is GhostPocResult.Failure)
        val error = (result as GhostPocResult.Failure).error
        assertTrue(error is GhostPocError.InsufficientStorage)
        assertEquals(spec.expectedSizeBytes, (error as GhostPocError.InsufficientStorage).requiredBytes)
        assertEquals(valid.size - 1L, error.availableBytes)
        assertFalse(File(modelsDir, spec.fileName).exists())
    }

    @Test
    fun `unavailable source returns typed error and closes stream`() = runBlocking {
        val valid = "expected-model-bytes".toByteArray()
        val spec = specFor(valid)
        val result = store().install(spec) { throw IOException("asset not present") }
        assertTrue(result is GhostPocResult.Failure)
        assertTrue((result as GhostPocResult.Failure).error is GhostPocError.ModelSourceUnavailable)
    }

    @Test
    fun `source stream is closed on success and cancellation`() = runBlocking {
        val valid = "stream-close-bytes".toByteArray()
        val spec = specFor(valid)
        var closed = false
        val stream = object : InputStream() {
            private val inner = ByteArrayInputStream(valid)
            override fun read(): Int = inner.read()
            override fun read(b: ByteArray, off: Int, len: Int): Int = inner.read(b, off, len)
            override fun close() {
                closed = true
            }
        }
        assertTrue(store().install(spec) { stream } is GhostPocResult.Success)
        assertTrue(closed)

        closed = false
        val cancelledStream = object : InputStream() {
            override fun read(): Int = throw CancellationException("cancelled during copy")
            override fun close() {
                closed = true
            }
        }
        val cancelled = runCatching {
            store().install(specFor("other-bytes".toByteArray())) { cancelledStream }
        }
        assertTrue(cancelled.exceptionOrNull() is CancellationException)
        assertTrue(closed)
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `cleanupTempFiles removes only leftover temp files`() = runBlocking {
        val staleTemp = File(modelsDir, ".${GhostModelSpec.DEFAULT_FILE_NAME}.stale.tmp").apply {
            writeText("partial")
        }
        val keep = File(modelsDir, "keep.bin").apply { writeText("keep") }
        val removed = store().cleanupTempFiles()
        assertEquals(1, removed)
        assertFalse(staleTemp.exists())
        assertTrue(keep.exists())
    }
}
