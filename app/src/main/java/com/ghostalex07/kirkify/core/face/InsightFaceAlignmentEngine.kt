package com.ghostalex07.kirkify.core.face

import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.DetectedFace
import com.ghostalex07.kirkify.domain.processing.FaceAlignmentEngine
import com.ghostalex07.kirkify.domain.processing.FaceBox
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure Kotlin reproduction of InsightFace 0.2.1 five-template alignment and
 * GHOST 224 -> 256 target preprocessing validated in Phase 5.2.2A/5.2.2B.
 */
class InsightFaceAlignmentEngine : FaceAlignmentEngine {
    override fun align(image: ArgbImage, face: DetectedFace): LocalProcessingResult<AlignedFace> {
        if (face.landmarks.size != 5) {
            return LocalProcessingResult.Failure(LocalProcessingError.AlignmentFailed("Expected 5 landmarks"))
        }
        face.landmarks.forEach { p ->
            if (!p.x.isFinite() || !p.y.isFinite()) {
                return LocalProcessingResult.Failure(
                    LocalProcessingError.AlignmentFailed("Non-finite landmarks"),
                )
            }
        }
        val fit = FaceGeometry.bestTemplate(face.landmarks)
            ?: return LocalProcessingResult.Failure(
                LocalProcessingError.AlignmentFailed("Degenerate landmark geometry"),
            )
        val inverse = fit.matrix.invertOrNull()
            ?: return LocalProcessingResult.Failure(
                LocalProcessingError.AlignmentFailed("Non-invertible transform"),
            )

        val crop = ByteArray(224 * 224 * 3)
        var blackPixels = 0
        for (y in 0 until 224) {
            for (x in 0 until 224) {
                val source = inverse.map(LocalPoint(x.toFloat(), y.toFloat()))
                val rgb = if (source.x.isFinite() && source.y.isFinite()) {
                    FaceGeometry.sampleArgbBilinear(image, source.x, source.y, borderZero = true)
                } else {
                    0
                }
                val offset = (y * 224 + x) * 3
                val r = (rgb shr 16) and 0xFF
                val g = (rgb shr 8) and 0xFF
                val b = rgb and 0xFF
                crop[offset] = r.toByte()
                crop[offset + 1] = g.toByte()
                crop[offset + 2] = b.toByte()
                if (rgb == 0) blackPixels++
            }
        }
        val target = FaceGeometry.resizeRgbBilinear(crop, 224, 224, 256, 256)
        val mappedLandmarks = face.landmarks.map(fit.matrix::map)
        val corners = listOf(
            LocalPoint(face.box.x1, face.box.y1),
            LocalPoint(face.box.x2, face.box.y1),
            LocalPoint(face.box.x2, face.box.y2),
            LocalPoint(face.box.x1, face.box.y2),
        ).map(fit.matrix::map)
        var bx1 = corners.minOf { it.x }
        var by1 = corners.minOf { it.y }
        var bx2 = corners.maxOf { it.x }
        var by2 = corners.maxOf { it.y }
        bx1 = max(0f, min(223f, bx1))
        by1 = max(0f, min(223f, by1))
        bx2 = max(bx1 + 1f, min(224f, bx2))
        by2 = max(by1 + 1f, min(224f, by2))
        val mappedBox = FaceBox(bx1, by1, bx2, by2)

        var insideCount = 0
        for (y in 0 until 224) {
            for (x in 0 until 224) {
                val source = inverse.map(LocalPoint(x.toFloat(), y.toFloat()))
                if (source.x >= 0f && source.y >= 0f &&
                    source.x <= (image.width - 1).toFloat() &&
                    source.y <= (image.height - 1).toFloat()
                ) {
                    insideCount++
                }
            }
        }
        val insideFraction = insideCount.toFloat() / (224f * 224f)
        val blackFraction = blackPixels.toFloat() / (224f * 224f)

        val p0 = face.landmarks[0]
        val p1 = face.landmarks[1]
        val p2 = face.landmarks[2]
        val eyeDistance = sqrt((p1.x - p0.x) * (p1.x - p0.x) + (p1.y - p0.y) * (p1.y - p0.y))
        if (!eyeDistance.isFinite() || eyeDistance <= 0f) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.AlignmentFailed("Degenerate eye distance"),
            )
        }
        val eyeMidX = (p0.x + p1.x) / 2f
        val yawProxy = (p2.x - eyeMidX) / max(eyeDistance, 1e-6f)

        return LocalProcessingResult.Success(
            AlignedFace(
                crop224Rgb = crop,
                target256Rgb = target,
                forwardM = fit.matrix,
                inverseM = inverse,
                templateIndex = fit.templateIndex,
                mappedLandmarks = mappedLandmarks,
                mappedBox = mappedBox,
                insideImageFraction = insideFraction,
                blackBorderFraction = blackFraction,
                eyeDistancePx = eyeDistance,
                yawProxy = yawProxy,
                alignmentErrorSum = fit.errorSum,
            ),
        )
    }
}
