package com.ghostalex07.kirkify.core.face

import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.FaceQualityDecision
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.QualityPolicy

/**
 * Conservative, evidence-based quality decisions. Numeric guards are left
 * null until calibrated on authorized photos/devices (Phase 5.2.6 R2).
 */
class QualityPolicyEvaluator(private val policy: QualityPolicy = QualityPolicy()) {
    fun evaluate(aligned: AlignedFace): FaceQualityDecision {
        if (policy.rejectStrongProfile && aligned.templateIndex in policy.rejectTemplates) {
            return FaceQualityDecision(
                accepted = false,
                rejectionReason = FaceRejectReason.STRONG_PROFILE,
            )
        }
        policy.minEyeDistancePx?.let { min ->
            if (aligned.eyeDistancePx < min) {
                return FaceQualityDecision(
                    accepted = false,
                    rejectionReason = FaceRejectReason.FACE_TOO_SMALL,
                )
            }
        }
        policy.minInsideImageFraction?.let { min ->
            if (aligned.insideImageFraction < min) {
                return FaceQualityDecision(
                    accepted = false,
                    rejectionReason = FaceRejectReason.BORDER_CROP,
                )
            }
        }
        val warnings = mutableListOf<FaceWarning>()
        if (aligned.templateIndex == 1 || aligned.templateIndex == 3) {
            warnings += FaceWarning.MODERATE_YAW
        }
        if (aligned.templateIndex == 1 || aligned.templateIndex == 3 || aligned.templateIndex == 0 || aligned.templateIndex == 4) {
            warnings += FaceWarning.MANUAL_REVIEW_RECOMMENDED
        }
        policy.warnEyeDistancePx?.let { warn ->
            if (aligned.eyeDistancePx < warn) warnings += FaceWarning.SMALL_FACE_OR_LOW_RESOLUTION
        }
        policy.warnInsideImageFraction?.let { warn ->
            if (aligned.insideImageFraction < warn) warnings += FaceWarning.BORDER_CROP
        }
        return FaceQualityDecision(accepted = true, warnings = warnings.distinct())
    }
}
