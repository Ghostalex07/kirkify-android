package com.ghostalex07.kirkify.core.di

import android.content.Context
import com.ghostalex07.kirkify.BuildConfig
import com.ghostalex07.kirkify.core.face.InsightFaceAlignmentEngine
import com.ghostalex07.kirkify.core.face.LandmarkFaceBlendEngine
import com.ghostalex07.kirkify.core.inference.AndroidBundleAssetSource
import com.ghostalex07.kirkify.core.inference.GhostFaceSwapEngine
import com.ghostalex07.kirkify.core.inference.LocalInferenceRuntime
import com.ghostalex07.kirkify.core.inference.PrivateBundleModelRepository
import com.ghostalex07.kirkify.core.inference.ScrfdFaceDetectionEngine
import com.ghostalex07.kirkify.data.photo.AndroidCameraCaptureStore
import com.ghostalex07.kirkify.core.processing.DefaultLocalPhotoProcessor
import com.ghostalex07.kirkify.data.photo.AndroidPhotoPreparer
import com.ghostalex07.kirkify.data.processing.AndroidLocalImageCodec
import com.ghostalex07.kirkify.data.processing.AndroidResultExporter
import com.ghostalex07.kirkify.data.processing.AndroidResultStore
import com.ghostalex07.kirkify.data.processing.PrivateEffectRepository
import com.ghostalex07.kirkify.domain.photo.CameraCaptureStore
import com.ghostalex07.kirkify.domain.photo.PhotoPreparer
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.LocalPhotoProcessor
import com.ghostalex07.kirkify.domain.processing.ResultExporter
import com.ghostalex07.kirkify.domain.processing.ResultStore
import java.io.File

/**
 * Manual dependency container for the fully local, offline app.
 *
 * No network client or remote repository is constructed. No framework is
 * needed for this small graph.
 */
interface AppContainer {
    val photoPreparer: PhotoPreparer
    val cameraCaptureStore: CameraCaptureStore
    val effectRepository: EffectRepository
    val localPhotoProcessor: LocalPhotoProcessor
    val resultStore: ResultStore
    val resultExporter: ResultExporter
}

class DefaultAppContainer(
    private val appContext: Context,
) : AppContainer {

    override val photoPreparer: PhotoPreparer by lazy {
        AndroidPhotoPreparer(appContext)
    }

    override val cameraCaptureStore: CameraCaptureStore by lazy {
        AndroidCameraCaptureStore(appContext)
    }

    private val modelRepository by lazy {
        PrivateBundleModelRepository(
            assetSource = AndroidBundleAssetSource(appContext.assets),
            modelsDir = File(appContext.filesDir, "models"),
            bundled = BuildConfig.PRIVATE_BUNDLE_BUNDLED,
            expectedManifestSha256 = BuildConfig.PRIVATE_BUNDLE_MANIFEST_SHA256,
            expectedBundleVersion = BuildConfig.PRIVATE_BUNDLE_VERSION,
        )
    }

    private val localInferenceRuntime by lazy {
        LocalInferenceRuntime(modelRepository)
    }

    override val effectRepository: EffectRepository by lazy {
        PrivateEffectRepository(modelRepository)
    }

    override val resultStore: ResultStore by lazy {
        AndroidResultStore(File(appContext.filesDir, "results"))
    }

    override val resultExporter: ResultExporter by lazy {
        AndroidResultExporter(appContext)
    }

    override val localPhotoProcessor: LocalPhotoProcessor by lazy {
        DefaultLocalPhotoProcessor(
            modelRepository = modelRepository,
            effectRepository = effectRepository,
            detectionEngine = ScrfdFaceDetectionEngine(localInferenceRuntime),
            alignmentEngine = InsightFaceAlignmentEngine(),
            swapEngine = GhostFaceSwapEngine(localInferenceRuntime),
            blendEngine = LandmarkFaceBlendEngine(),
            imageCodec = AndroidLocalImageCodec(),
            resultStore = resultStore,
        )
    }
}
