package com.ghostalex07.kirkify.data.processing

import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.EffectCatalogState
import com.ghostalex07.kirkify.domain.processing.EffectEmbeddingSet
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ModelRepository
import com.ghostalex07.kirkify.domain.processing.SourceEmbedding
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Loads the private effect manifest + raw 512-d embeddings. Official effects
 * without verified resources stay disabled/pending; a test-only fixture may be
 * exposed separately and is never one of the 13 production effects.
 */
class PrivateEffectRepository(
    private val modelRepository: ModelRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : EffectRepository {
    private val mutex = Mutex()
    private var cachedState: EffectCatalogState? = null
    private var cachedEmbeddings: Map<String, EffectEmbeddingSet> = emptyMap()

    override suspend fun state(): LocalProcessingResult<EffectCatalogState> = withContext(ioDispatcher) {
        mutex.withLock {
            cachedState?.let { return@withLock LocalProcessingResult.Success(it) }
            when (val result = loadStateLocked()) {
                is LocalProcessingResult.Success -> {
                    cachedState = result.value.state
                    cachedEmbeddings = result.value.embeddings
                    LocalProcessingResult.Success(result.value.state)
                }
                is LocalProcessingResult.Failure -> LocalProcessingResult.Failure(result.error)
            }
        }
    }

    override suspend fun embeddingsFor(effectId: String): LocalProcessingResult<EffectEmbeddingSet> =
        withContext(ioDispatcher) {
            mutex.withLock {
                if (cachedState == null) {
                    when (val loaded = loadStateLocked()) {
                        is LocalProcessingResult.Success -> {
                            cachedState = loaded.value.state
                            cachedEmbeddings = loaded.value.embeddings
                        }
                        is LocalProcessingResult.Failure -> return@withLock loaded
                    }
                }
                val state = cachedState
                val option = state?.find(effectId)
                if (option == null || !option.isAvailable) {
                    return@withLock LocalProcessingResult.Failure(LocalProcessingError.EffectUnavailable)
                }
                val set = cachedEmbeddings[effectId]
                    ?: return@withLock LocalProcessingResult.Failure(LocalProcessingError.EffectUnavailable)
                LocalProcessingResult.Success(set)
            }
        }

    private data class Loaded(
        val state: EffectCatalogState,
        val embeddings: Map<String, EffectEmbeddingSet>,
    )

    private suspend fun loadStateLocked(): LocalProcessingResult<Loaded> {
        val bundle = when (val prepared = modelRepository.prepare()) {
            is LocalProcessingResult.Success -> prepared.value
            is LocalProcessingResult.Failure -> {
                if (prepared.error is LocalProcessingError.ModelNotConfigured) {
                    return LocalProcessingResult.Success(
                        Loaded(
                            pendingState("Private effect resources are not installed in this build."),
                            emptyMap(),
                        ),
                    )
                }
                return prepared
            }
        }
        val manifestJson = bundle.effectManifestJson
        val embeddingBytes = bundle.effectEmbeddings
        if (manifestJson == null || embeddingBytes == null) {
            return LocalProcessingResult.Success(
                Loaded(
                    pendingState("This private bundle has no effect resources; all effects are disabled."),
                    emptyMap(),
                ),
            )
        }
        return try {
            val parsed = parseEffectManifest(manifestJson, embeddingBytes, bundle.bundleVersion)
            LocalProcessingResult.Success(parsed)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: OutOfMemoryError) {
            LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: IllegalArgumentException) {
            LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest(error.message ?: "Invalid effect manifest"),
            )
        } catch (error: Exception) {
            LocalProcessingResult.Failure(
                LocalProcessingError.InvalidManifest("Malformed effect manifest"),
            )
        }
    }

    private fun parseEffectManifest(
        json: String,
        embeddingBytes: ByteArray,
        bundleVersion: String,
    ): Loaded {
        val root = JSONObject(json)
        require(root.optInt("schemaVersion", -1) == 1) { "Unsupported effect manifest schemaVersion" }
        val manifestVersion = root.optString("version", "").trim()
        require(manifestVersion.matches(Regex("[A-Za-z0-9._-]{1,128}"))) { "Invalid effect manifest version" }
        require(root.optInt("embeddingElementCount", -1) == 512) { "Embedding element count must be 512" }
        require(root.optString("embeddingDtype", "") == "float32-le") { "Unsupported embedding dtype" }
        val vectorBytes = 512 * 4
        require(embeddingBytes.size % vectorBytes == 0) { "Embedding file size is not a multiple of 512 floats" }
        val vectorCount = embeddingBytes.size / vectorBytes
        val buffer = ByteBuffer.wrap(embeddingBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        val vectors = List(vectorCount) {
            FloatArray(512) { buffer.get() }
        }
        require(vectors.all { vector -> vector.all { it.isFinite() } }) {
            "Embedding vector contains non-finite values"
        }
        val array: JSONArray = root.optJSONArray("effects")
            ?: throw IllegalArgumentException("Missing effects array")
        val officialEntries = HashMap<String, JSONObject>()
        val testEntries = ArrayList<JSONObject>()
        val seen = HashSet<String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw IllegalArgumentException("Effect entry $i is not an object")
            val id = obj.optString("effectId", "").trim()
            require(id.isNotEmpty()) { "Missing effectId" }
            require(seen.add(id)) { "Duplicate effectId: $id" }
            val isTestOnly = obj.optBoolean("isTestOnly", false)
            if (id in EffectCatalog.all.map { it.id }) {
                require(!isTestOnly) { "Official effect cannot be marked test-only: $id" }
                officialEntries[id] = obj
            } else {
                require(isTestOnly && id.startsWith("test_")) {
                    "Unknown non-test effect id: $id"
                }
                testEntries += obj
            }
        }
        require(testEntries.size <= 1) { "At most one test-only fixture may be exposed" }
        require(officialEntries.keys.containsAll(EffectCatalog.all.map { it.id })) {
            "Effect manifest must define all 13 official effects (disabled/pending allowed)"
        }
        val options = ArrayList<EffectOption>(13)
        val embeddingSets = HashMap<String, EffectEmbeddingSet>()
        for (effect in EffectCatalog.all) {
            val obj = officialEntries.getValue(effect.id)
            val availability = parseAvailability(obj.optString("availability", "pending_resources"))
            require(availability != EffectAvailability.AvailableTestOnly) {
                "Official effect cannot be available_test_only: ${effect.id}"
            }
            val start = obj.optInt("embeddingStartIndex", 0)
            val count = obj.optInt("embeddingCount", 0)
            require(start >= 0 && count >= 0 && start + count <= vectorCount) {
                "Embedding range out of bounds for ${effect.id}"
            }
            val provenance = obj.optString("provenance", "").trim()
            val reason = obj.optString("statusReason", obj.optString("reason", "")).trim().ifEmpty {
                if (availability == EffectAvailability.AvailablePrivate) null else "Resources pending"
            }
            if (availability == EffectAvailability.AvailablePrivate) {
                require(count > 0) { "Available effect requires at least one embedding: ${effect.id}" }
                require(provenance.isNotEmpty()) { "Available effect requires provenance: ${effect.id}" }
            }
            options += EffectOption(
                effect = effect,
                availability = availability,
                statusReason = reason,
                isTestOnly = false,
                embeddingCount = count,
                provenance = provenance.ifEmpty { null },
            )
            if (availability == EffectAvailability.AvailablePrivate) {
                val embeddings = (start until start + count).map { SourceEmbedding(vectors[it]) }
                embeddingSets[effect.id] = EffectEmbeddingSet(
                    effectId = effect.id,
                    isTestOnly = false,
                    embeddings = embeddings,
                    provenance = provenance,
                )
            }
        }
        var testFixture: EffectOption? = null
        testEntries.firstOrNull()?.let { obj ->
            val id = obj.optString("effectId").trim()
            val displayName = obj.optString("displayName", "Test fixture (validation only)").trim()
                .ifEmpty { "Test fixture (validation only)" }
            val availability = parseAvailability(obj.optString("availability", "disabled"))
            require(availability != EffectAvailability.AvailablePrivate) {
                "Test fixture cannot be available_private"
            }
            val start = obj.optInt("embeddingStartIndex", 0)
            val count = obj.optInt("embeddingCount", 0)
            require(start >= 0 && count >= 0 && start + count <= vectorCount) {
                "Embedding range out of bounds for test fixture"
            }
            val provenance = obj.optString("provenance", "").trim()
            val reason = obj.optString("statusReason", obj.optString("reason", "")).trim().ifEmpty {
                "Test-only validation fixture; not an official effect"
            }
            if (availability == EffectAvailability.AvailableTestOnly) {
                require(count > 0) { "Available test fixture requires an embedding" }
                require(provenance.isNotEmpty()) { "Available test fixture requires provenance" }
            }
            val effect = Effect(
                id = id,
                displayName = displayName,
                monogram = "T",
                tagline = "Test-only validation fixture — not an official effect",
            )
            testFixture = EffectOption(
                effect = effect,
                availability = availability,
                statusReason = reason,
                isTestOnly = true,
                embeddingCount = count,
                provenance = provenance.ifEmpty { null },
            )
            if (availability == EffectAvailability.AvailableTestOnly) {
                val embeddings = (start until start + count).map { SourceEmbedding(vectors[it]) }
                embeddingSets[id] = EffectEmbeddingSet(
                    effectId = id,
                    isTestOnly = true,
                    embeddings = embeddings,
                    provenance = provenance,
                )
            }
        }
        return Loaded(
            state = EffectCatalogState(
                options = options,
                testFixture = testFixture,
                bundleVersion = bundleVersion,
                message = null,
            ),
            embeddings = embeddingSets,
        )
    }

    private fun parseAvailability(raw: String): EffectAvailability = when (raw) {
        "pending_resources" -> EffectAvailability.PendingResources
        "available_private" -> EffectAvailability.AvailablePrivate
        "available_test_only" -> EffectAvailability.AvailableTestOnly
        "disabled" -> EffectAvailability.Disabled
        else -> throw IllegalArgumentException("Unknown availability: $raw")
    }

    private fun pendingState(reason: String): EffectCatalogState =
        EffectCatalogState(
            options = EffectCatalog.all.map { effect ->
                EffectOption(
                    effect = effect,
                    availability = EffectAvailability.PendingResources,
                    statusReason = reason,
                    isTestOnly = false,
                    embeddingCount = 0,
                )
            },
            testFixture = null,
            bundleVersion = null,
            message = reason,
        )
}
