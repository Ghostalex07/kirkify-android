package com.ghostalex07.kirkify.core.inference

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GhostModelPreparationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `private model path lives under app files directory`() {
        val bytes = "config-test".toByteArray()
        val spec = GhostModelSpec(
            GhostModelSpec.DEFAULT_FILE_NAME,
            GhostModelSpec.DEFAULT_ASSET_PATH,
            bytes.size.toLong(),
            Sha256.hex(bytes),
        )
        val store = GhostModelPreparation.storeFor(context)
        val file = store.modelFile(spec)
        assertEquals(File(context.filesDir, "models"), file.parentFile)
        assertEquals(GhostModelSpec.DEFAULT_FILE_NAME, file.name)
        assertTrue(file.absolutePath.startsWith(context.filesDir.absolutePath))
    }

    @Test
    fun `missing bundled asset returns ModelSourceUnavailable and no fake model file`() = runBlocking {
        val bytes = "not-present-in-ci".toByteArray()
        val spec = GhostModelSpec(
            fileName = "phase51-missing-asset-test.onnx",
            assetPath = "private-models/does-not-exist.onnx",
            expectedSizeBytes = bytes.size.toLong(),
            expectedSha256 = Sha256.hex(bytes),
        )
        val store = GhostModelPreparation.storeFor(context)
        val result = GhostModelPreparation.prepareBundledModel(context, spec, store)
        assertTrue(result is GhostPocResult.Failure)
        assertTrue((result as GhostPocResult.Failure).error is GhostPocError.ModelSourceUnavailable)
        assertFalse(store.modelFile(spec).exists())
    }
}
