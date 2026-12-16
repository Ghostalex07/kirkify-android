package com.ghostalex07.kirkify.core.inference

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivateBundleRepositoryTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var modelsDir: File
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        modelsDir = temp.newFolder("models")
        // Touch context only to ensure Robolectric environment for org.json is active.
        assertTrue(context.packageName.isNotEmpty())
    }

    private class FakeAssetSource(private val assets: MutableMap<String, ByteArray>) : BundleAssetSource {
        val opens = HashMap<String, Int>()
        override fun open(assetPath: String): InputStream {
            opens[assetPath] = (opens[assetPath] ?: 0) + 1
            val bytes = assets[assetPath] ?: throw FileNotFoundException(assetPath)
            return ByteArrayInputStream(bytes)
        }
    }

    private data class Entry(
        val key: String,
        val path: String,
        val bytes: ByteArray,
        val kind: String,
        val required: Boolean = true,
        val fileName: String? = null,
    )

    private fun entryJson(e: Entry): JSONObject = JSONObject().apply {
        put("key", e.key)
        put("path", e.path)
        put("kind", e.kind)
        put("sizeBytes", e.bytes.size.toLong())
        put("sha256", Sha256.hex(e.bytes))
        put("required", e.required)
        e.fileName?.let { put("fileName", it) }
    }

    private fun buildBundle(
        entries: List<Entry>,
        bundleVersion: String = "test-1",
        manifestOverride: ByteArray? = null,
    ): Pair<FakeAssetSource, String> {
        val manifest = JSONObject().apply {
            put("schemaVersion", 1)
            put("bundleVersion", bundleVersion)
            put("files", JSONArray().apply { entries.forEach { put(entryJson(it)) } })
        }
        val manifestBytes = manifestOverride ?: manifest.toString(2).toByteArray(Charsets.UTF_8)
        val assets = HashMap<String, ByteArray>()
        assets[PrivateBundleModelRepository.MANIFEST_ASSET_PATH] = manifestBytes
        entries.forEach { e -> assets["private-bundle/${e.path}"] = e.bytes }
        return FakeAssetSource(assets) to Sha256.hex(manifestBytes)
    }

    private fun standardEntries(
        ghost: ByteArray = "ghost-model-test-bytes".toByteArray(),
        detector: ByteArray = "detector-model-test".toByteArray(),
        effectManifest: ByteArray = "{\"schemaVersion\":1}".toByteArray(),
        embeddings: ByteArray = ByteArray(512 * 4),
    ) = listOf(
        Entry("ghost", "models/ghost.onnx", ghost, "ghost_model", fileName = "ghost_1_256.onnx"),
        Entry("detector", "models/scrfd.onnx", detector, "detector_model", fileName = "scrfd_10g_bnkps.onnx"),
        Entry("effects", "effects/effect-manifest.json", effectManifest, "effect_manifest", fileName = null),
        Entry("embeddings", "effects/effect_embeddings.bin", embeddings, "effect_embeddings", fileName = null),
    )

    private fun repo(
        source: FakeAssetSource,
        manifestSha: String,
        bundled: Boolean = true,
        expectedVersion: String = "test-1",
        freeSpace: Long = Long.MAX_VALUE,
        dir: File = modelsDir,
    ) = PrivateBundleModelRepository(
        assetSource = source,
        modelsDir = dir,
        bundled = bundled,
        expectedManifestSha256 = manifestSha,
        expectedBundleVersion = expectedVersion,
        freeSpaceProvider = { freeSpace },
        freeSpaceMarginBytes = 0L,
        ioDispatcher = Dispatchers.Unconfined,
    )

    @Test
    fun `unbundled build returns ModelNotConfigured`() = runBlocking {
        val result = repo(FakeAssetSource(mutableMapOf()), "", bundled = false).prepare()
        assertEquals(
            LocalProcessingError.ModelNotConfigured,
            (result as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun `valid bundle verifies manifest extracts models reads effects and reuses verified files`() = runBlocking {
        val entries = standardEntries()
        val (source, sha) = buildBundle(entries)
        val result = repo(source, sha).prepare()
        assertTrue("prepare failed: $result", result is LocalProcessingResult.Success)
        val bundle = (result as LocalProcessingResult.Success).value
        assertEquals("test-1", bundle.bundleVersion)
        assertEquals(sha, bundle.manifestSha256)
        assertTrue(File(bundle.ghostModelPath).isFile)
        assertTrue(File(bundle.detectorModelPath).isFile)
        assertEquals("ghost-model-test-bytes", File(bundle.ghostModelPath).readText())
        assertEquals("detector-model-test", File(bundle.detectorModelPath).readText())
        assertEquals("{\"schemaVersion\":1}", bundle.effectManifestJson)
        assertEquals(512 * 4, bundle.effectEmbeddings!!.size)
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })

        // A fresh repository on the same private models dir verifies and reuses existing files
        // without opening the model assets again.
        val (source2, _) = buildBundle(entries)
        val reuse = repo(source2, sha, dir = modelsDir).prepare()
        assertTrue(reuse is LocalProcessingResult.Success)
        assertNull(source2.opens["private-bundle/models/ghost.onnx"])
        assertNull(source2.opens["private-bundle/models/scrfd.onnx"])
    }

    @Test
    fun `corrupt existing same-size model is detected and re-extracted`() = runBlocking {
        val entries = standardEntries()
        val (source, sha) = buildBundle(entries)
        val first = repo(source, sha).prepare()
        assertTrue(first is LocalProcessingResult.Success)
        val ghostPath = File((first as LocalProcessingResult.Success).value.ghostModelPath)
        ghostPath.writeBytes("corrupted-same-size-xx".toByteArray()) // same length as original
        assertEquals("ghost-model-test-bytes".length, ghostPath.length().toInt())
        val (source2, _) = buildBundle(entries)
        val second = repo(source2, sha).prepare()
        assertTrue(second is LocalProcessingResult.Success)
        assertEquals("ghost-model-test-bytes", ghostPath.readText())
        assertEquals(1, source2.opens["private-bundle/models/ghost.onnx"])
    }

    @Test
    fun `corrupt asset hash returns integrity mismatch and cleans temp`() = runBlocking {
        val entries = standardEntries()
        val (source, sha) = buildBundle(entries)
        val wrongBytes = "ghost-model-test-bytez".toByteArray() // same length, different last byte
        source.let { s ->
            // replace bytes by opening a second source with same manifest but corrupted model asset
            val assets = HashMap<String, ByteArray>()
            // easiest: derive from source by re-building and swapping asset bytes
        }
        val manifest = JSONObject().apply {
            put("schemaVersion", 1)
            put("bundleVersion", "test-1")
            put("files", JSONArray().apply { entries.forEach { put(entryJson(it)) } })
        }.toString().toByteArray()
        val assets = HashMap<String, ByteArray>()
        assets[PrivateBundleModelRepository.MANIFEST_ASSET_PATH] = manifest
        entries.forEach { e ->
            assets["private-bundle/${e.path}"] = if (e.kind == "ghost_model") wrongBytes else e.bytes
        }
        val badSource = FakeAssetSource(assets)
        val result = repo(badSource, Sha256.hex(manifest)).prepare()
        assertTrue(result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue(error is LocalProcessingError.ModelIntegrityMismatch)
        assertFalse(File(modelsDir, "ghost_1_256.onnx").exists())
        assertFalse(modelsDir.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
    }

    @Test
    fun `manifest hash mismatch returns integrity mismatch`() = runBlocking {
        val (source, _) = buildBundle(standardEntries())
        val result = repo(source, "f".repeat(64)).prepare()
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue(error is LocalProcessingError.ModelIntegrityMismatch)
        assertEquals("bundle-manifest", (error as LocalProcessingError.ModelIntegrityMismatch).component)
    }

    @Test
    fun `unsafe manifest path is rejected`() = runBlocking {
        val badEntry = Entry("bad", "../evil.bin", byteArrayOf(1), "notice")
        val (source, sha) = buildBundle(listOf(
            Entry("ghost", "g.onnx", byteArrayOf(1), "ghost_model", fileName = "ghost.onnx"),
            Entry("detector", "d.onnx", byteArrayOf(2), "detector_model", fileName = "detector.onnx"),
            badEntry,
        ))
        val result = repo(source, sha).prepare()
        assertTrue((result as LocalProcessingResult.Failure).error is LocalProcessingError.InvalidManifest)
    }

    @Test
    fun `missing model asset returns ModelMissing`() = runBlocking {
        val entries = standardEntries()
        val (source, sha) = buildBundle(entries)
        val manifest = source.open(PrivateBundleModelRepository.MANIFEST_ASSET_PATH).use { it.readBytes() }
        val assets = HashMap<String, ByteArray>()
        assets[PrivateBundleModelRepository.MANIFEST_ASSET_PATH] = manifest
        entries.filter { it.kind != "ghost_model" }.forEach { e ->
            assets["private-bundle/${e.path}"] = e.bytes
        }
        val result = repo(FakeAssetSource(assets), sha).prepare()
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue(error is LocalProcessingError.ModelMissing)
        assertEquals("model:ghost_model", (error as LocalProcessingError.ModelMissing).component)
    }

    @Test
    fun `insufficient storage fails before copying`() = runBlocking {
        val (source, sha) = buildBundle(standardEntries())
        val result = repo(source, sha, freeSpace = 3L).prepare()
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue(error is LocalProcessingError.InsufficientStorage)
        assertFalse(File(modelsDir, "ghost_1_256.onnx").exists())
    }

    @Test
    fun `unpaired effect files are rejected and model-only bundle succeeds with null effects`() = runBlocking {
        val onlyManifest = listOf(
            Entry("ghost", "g.onnx", byteArrayOf(1), "ghost_model", fileName = "ghost.onnx"),
            Entry("detector", "d.onnx", byteArrayOf(2), "detector_model", fileName = "detector.onnx"),
            Entry("effects", "em.json", byteArrayOf(3), "effect_manifest"),
        )
        val (source, sha) = buildBundle(onlyManifest)
        val bad = repo(source, sha).prepare()
        assertTrue((bad as LocalProcessingResult.Failure).error is LocalProcessingError.InvalidManifest)

        val modelOnly = listOf(
            Entry("ghost", "g.onnx", byteArrayOf(1), "ghost_model", fileName = "ghost.onnx"),
            Entry("detector", "d.onnx", byteArrayOf(2), "detector_model", fileName = "detector.onnx"),
        )
        val (source2, sha2) = buildBundle(modelOnly)
        val ok = repo(source2, sha2).prepare()
        assertTrue(ok is LocalProcessingResult.Success)
        val bundle = (ok as LocalProcessingResult.Success).value
        assertNull(bundle.effectManifestJson)
        assertNull(bundle.effectEmbeddings)
    }
}
