package com.ghostalex07.kirkify.data.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ModelRepository
import com.ghostalex07.kirkify.domain.processing.PreparedModelBundle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivateEffectRepositoryTest {
    private class FakeModelRepository(
        var result: LocalProcessingResult<PreparedModelBundle>,
    ) : ModelRepository {
        override suspend fun prepare(): LocalProcessingResult<PreparedModelBundle> = result
    }

    private fun officialEntries(
        availability: String = "pending_resources",
        count: Int = 0,
        start: Int = 0,
        provenance: String? = null,
    ): JSONArray = JSONArray().apply {
        EffectCatalog.all.forEach { effect ->
            put(JSONObject().apply {
                put("effectId", effect.id)
                put("displayName", effect.displayName)
                put("availability", availability)
                put("reason", "portrait rights/resources not verified")
                put("isTestOnly", false)
                put("embeddingStartIndex", start)
                put("embeddingCount", count)
                if (provenance != null) put("provenance", provenance)
            })
        }
    }

    private fun fixtureEntry(
        id: String = "test_only_fixture",
        availability: String = "available_test_only",
        count: Int = 1,
        start: Int = 0,
        provenance: String? = "Authorized NASA public-domain test fixture",
        isTestOnly: Boolean = true,
    ): JSONObject = JSONObject().apply {
        put("effectId", id)
        put("displayName", "Test fixture (validation only)")
        put("availability", availability)
        put("reason", "test-only validation fixture")
        put("isTestOnly", isTestOnly)
        put("embeddingStartIndex", start)
        put("embeddingCount", count)
        if (provenance != null) put("provenance", provenance)
    }

    private fun manifest(
        effects: JSONArray,
    ): String = JSONObject().apply {
        put("schemaVersion", 1)
        put("version", "test-1")
        put("embeddingElementCount", 512)
        put("embeddingDtype", "float32-le")
        put("effects", effects)
    }.toString()

    private fun embeddingBytes(vararg vectors: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vectors.size * 512 * 4).order(ByteOrder.LITTLE_ENDIAN)
        val floatView = buffer.asFloatBuffer()
        vectors.forEach { v ->
            require(v.size == 512)
            floatView.put(v)
        }
        return buffer.array()
    }

    private fun bundle(json: String, bytes: ByteArray): PreparedModelBundle =
        PreparedModelBundle("test-1", "a".repeat(64), "/g", "/d", json, bytes)

    private fun repo(bundle: PreparedModelBundle) = PrivateEffectRepository(
        FakeModelRepository(LocalProcessingResult.Success(bundle)),
        Dispatchers.Unconfined,
    )

    @Test
    fun `manifest exposes 13 pending official effects and a separate test fixture`() = runBlocking {
        val vector = FloatArray(512) { it / 512f }
        val effects = officialEntries().apply { put(fixtureEntry()) }
        val repo = repo(bundle(manifest(effects), embeddingBytes(vector)))
        val stateResult = repo.state()
        assertTrue(stateResult is LocalProcessingResult.Success)
        val state = (stateResult as LocalProcessingResult.Success).value
        assertEquals(13, state.options.size)
        assertEquals(EffectCatalog.all.map { it.id }, state.options.map { it.effect.id })
        assertTrue(state.options.all { it.availability == EffectAvailability.PendingResources })
        assertFalse(state.options.any { it.isAvailable })
        val fixture = state.testFixture
        assertNotNull(fixture)
        fixture!!
        assertEquals("test_only_fixture", fixture.effect.id)
        assertEquals(EffectAvailability.AvailableTestOnly, fixture.availability)
        assertTrue(fixture.isTestOnly)
        assertTrue(fixture.isAvailable)
        assertFalse(EffectCatalog.all.any { it.id == fixture.effect.id })

        val setResult = repo.embeddingsFor("test_only_fixture")
        assertTrue(setResult is LocalProcessingResult.Success)
        val set = (setResult as LocalProcessingResult.Success).value
        assertTrue(set.isTestOnly)
        assertEquals(1, set.embeddings.size)
        assertEquals(vector[17], set.embeddings[0].values[17], 0f)
        assertEquals(EffectCatalog.all.first().id, "kirk")
        val unavailable = repo.embeddingsFor("kirk")
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (unavailable as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun `unbundled model repository yields pending official effects and no fixture`() = runBlocking {
        val repo = PrivateEffectRepository(
            FakeModelRepository(LocalProcessingResult.Failure(LocalProcessingError.ModelNotConfigured)),
            Dispatchers.Unconfined,
        )
        val state = (repo.state() as LocalProcessingResult.Success).value
        assertEquals(13, state.options.size)
        assertTrue(state.options.all { it.availability == EffectAvailability.PendingResources })
        assertNull(state.testFixture)
        assertNotNull(state.message)
        val embeddings = repo.embeddingsFor("kirk")
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (embeddings as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun `available private official effect with provenance and valid embedding loads`() = runBlocking {
        val vector = FloatArray(512) { 0.25f }
        val effects = officialEntries().apply {
            put(JSONObject().apply {
                put("effectId", "kirk")
                put("displayName", "Kirk")
                put("availability", "available_private")
                put("isTestOnly", false)
                put("embeddingStartIndex", 0)
                put("embeddingCount", 1)
                put("provenance", "authorized private test resource")
            } as Any)
        }
        // Replace the pending kirk entry with the available one.
        val fixed = JSONArray()
        for (i in 0 until effects.length()) {
            fixed.put(effects.getJSONObject(i))
        }
        // Remove duplicate kirk pending entry (the original first entry).
        val clean = JSONArray()
        for (i in 0 until fixed.length()) {
            val obj = fixed.getJSONObject(i)
            if (obj.getString("effectId") == "kirk" && obj.getString("availability") == "pending_resources") continue
            clean.put(obj)
        }
        val repo = repo(bundle(manifest(clean), embeddingBytes(vector)))
        val state = (repo.state() as LocalProcessingResult.Success).value
        val kirk = state.find("kirk")!!
        assertTrue(kirk.isAvailable)
        assertEquals(1, kirk.embeddingCount)
        val set = (repo.embeddingsFor("kirk") as LocalProcessingResult.Success).value
        assertEquals(1, set.embeddings.size)
        assertEquals(0.25f, set.embeddings[0].values[0], 0f)
    }

    @Test
    fun `invalid manifests return typed InvalidManifest`() = runBlocking {
        val validBytes = embeddingBytes(FloatArray(512) { 0.1f })
        val cases = listOf(
            // missing official effect
            manifest(JSONArray().put(fixtureEntry())),
            // available official without provenance
            manifest(JSONArray().apply {
                for (i in 0 until officialEntries().length()) put(officialEntries().getJSONObject(i))
                put(JSONObject().apply {
                    put("effectId", "kirk")
                    put("availability", "available_private")
                    put("isTestOnly", false)
                    put("embeddingCount", 1)
                })
            }),
            // official marked test only
            manifest(officialEntries().apply {
                put(fixtureEntry(id = "kirk", isTestOnly = true))
            }),
            // unknown non-test id
            manifest(officialEntries().apply {
                put(fixtureEntry(id = "unknown_effect", isTestOnly = false))
            }),
            // embedding range out of bounds
            manifest(officialEntries().apply {
                put(fixtureEntry(start = 5, count = 2))
            }),
        )
        for (json in cases) {
            val repo = repo(bundle(json, validBytes))
            val result = repo.state()
            assertTrue("Expected failure for $json", result is LocalProcessingResult.Failure)
            assertTrue((result as LocalProcessingResult.Failure).error is LocalProcessingError.InvalidManifest)
        }
    }

    @Test
    fun `non finite embedding is rejected`() = runBlocking {
        val vector = FloatArray(512) { 0.1f }.also { it[3] = Float.NaN }
        val repo = repo(bundle(
            manifest(officialEntries().apply { put(fixtureEntry()) }),
            embeddingBytes(vector),
        ))
        val result = repo.state()
        assertTrue((result as LocalProcessingResult.Failure).error is LocalProcessingError.InvalidManifest)
    }

    @Test
    fun `bundle without effect resources stays pending`() = runBlocking {
        val repo = PrivateEffectRepository(
            FakeModelRepository(
                LocalProcessingResult.Success(
                    PreparedModelBundle("test-1", "a".repeat(64), "/g", "/d", null, null),
                ),
            ),
            Dispatchers.Unconfined,
        )
        val state = (repo.state() as LocalProcessingResult.Success).value
        assertEquals(13, state.options.size)
        assertNull(state.testFixture)
        assertNotNull(state.message)
    }

    @Test
    fun `available private official effect with three embeddings loads all three`() = runBlocking {
        val vectors = arrayOf(
            FloatArray(512) { 0.1f },
            FloatArray(512) { 0.2f },
            FloatArray(512) { 0.3f },
        )
        val base = officialEntries()
        val clean = JSONArray()
        for (i in 0 until base.length()) {
            val obj = base.getJSONObject(i)
            if (obj.getString("effectId") == "kirk") continue
            clean.put(obj)
        }
        clean.put(JSONObject().apply {
            put("effectId", "kirk")
            put("displayName", "Kirk")
            put("availability", "available_private")
            put("isTestOnly", false)
            put("embeddingStartIndex", 0)
            put("embeddingCount", 3)
            put("provenance", "Private test resource only")
        })
        val repo = repo(bundle(manifest(clean), embeddingBytes(*vectors)))
        val state = (repo.state() as LocalProcessingResult.Success).value
        val kirk = state.find("kirk")!!
        assertTrue(kirk.isAvailable)
        assertEquals(3, kirk.embeddingCount)
        assertNull(state.testFixture)
        val set = (repo.embeddingsFor("kirk") as LocalProcessingResult.Success).value
        assertEquals(3, set.embeddings.size)
        assertEquals(0.1f, set.embeddings[0].values[0], 0f)
        assertEquals(0.2f, set.embeddings[1].values[0], 0f)
        assertEquals(0.3f, set.embeddings[2].values[0], 0f)
        assertFalse(EffectCatalog.all.filter { it.id != "kirk" }.any { state.find(it.id)?.isAvailable == true })
    }

    @Test
    fun `two available private effects load their own embedding ranges without fallback`() = runBlocking {
        val vectors = arrayOf(
            FloatArray(512) { 0.1f },
            FloatArray(512) { 0.2f },
            FloatArray(512) { 0.3f },
            FloatArray(512) { 0.4f },
            FloatArray(512) { 0.5f },
            FloatArray(512) { 0.6f },
        )
        val base = officialEntries()
        val clean = JSONArray()
        for (i in 0 until base.length()) {
            val obj = base.getJSONObject(i)
            val id = obj.getString("effectId")
            if (id == "kirk" || id == "beast") continue
            clean.put(obj)
        }
        clean.put(JSONObject().apply {
            put("effectId", "kirk")
            put("displayName", "Kirk")
            put("availability", "available_private")
            put("isTestOnly", false)
            put("embeddingStartIndex", 0)
            put("embeddingCount", 3)
            put("provenance", "Private Kirk test resource")
        })
        clean.put(JSONObject().apply {
            put("effectId", "beast")
            put("displayName", "Beast")
            put("availability", "available_private")
            put("isTestOnly", false)
            put("embeddingStartIndex", 3)
            put("embeddingCount", 3)
            put("provenance", "Private Beast/MrBeast test resource")
        })
        val repo = repo(bundle(manifest(clean), embeddingBytes(*vectors)))
        val state = (repo.state() as LocalProcessingResult.Success).value
        assertEquals(13, state.options.size)
        val kirk = state.find("kirk")!!
        val beast = state.find("beast")!!
        assertTrue(kirk.isAvailable)
        assertTrue(beast.isAvailable)
        assertEquals(3, kirk.embeddingCount)
        assertEquals(3, beast.embeddingCount)
        assertEquals(11, state.options.count { it.availability == EffectAvailability.PendingResources })
        assertEquals(EffectCatalog.all.map { it.id }, state.options.map { it.effect.id })
        assertNull(state.testFixture)

        val kirkSet = (repo.embeddingsFor("kirk") as LocalProcessingResult.Success).value
        val beastSet = (repo.embeddingsFor("beast") as LocalProcessingResult.Success).value
        assertEquals("kirk", kirkSet.effectId)
        assertEquals("beast", beastSet.effectId)
        assertEquals(3, kirkSet.embeddings.size)
        assertEquals(3, beastSet.embeddings.size)
        assertEquals(0.1f, kirkSet.embeddings[0].values[0], 0f)
        assertEquals(0.2f, kirkSet.embeddings[1].values[0], 0f)
        assertEquals(0.3f, kirkSet.embeddings[2].values[0], 0f)
        assertEquals(0.4f, beastSet.embeddings[0].values[0], 0f)
        assertEquals(0.5f, beastSet.embeddings[1].values[0], 0f)
        assertEquals(0.6f, beastSet.embeddings[2].values[0], 0f)

        for (disabledId in listOf("tamames", "speed", "listo")) {
            val disabled = repo.embeddingsFor(disabledId)
            assertTrue("Expected unavailable $disabledId", disabled is LocalProcessingResult.Failure)
            assertEquals(
                LocalProcessingError.EffectUnavailable,
                (disabled as LocalProcessingResult.Failure).error,
            )
        }
        val unknown = repo.embeddingsFor("not_an_effect")
        assertTrue(unknown is LocalProcessingResult.Failure)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (unknown as LocalProcessingResult.Failure).error,
        )
    }
}
