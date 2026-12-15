package com.ghostalex07.kirkify.core.inference

import android.content.Context
import java.io.File

/** Android app-private model preparation helpers (not wired into the Phase 3 UI). */
object GhostModelPreparation {
    fun storeFor(context: Context): GhostModelStore =
        GhostModelStore(File(context.filesDir, "models"))

    /**
     * Verifies an existing app-private model, or copies the locally bundled
     * private asset into private storage with size/SHA-256 verification.
     * Never downloads anything.
     */
    suspend fun prepareBundledModel(
        context: Context,
        spec: GhostModelSpec,
        store: GhostModelStore = storeFor(context),
    ): GhostPocResult<VerifiedGhostModel> =
        store.install(spec) { context.assets.open(spec.assetPath) }
}
