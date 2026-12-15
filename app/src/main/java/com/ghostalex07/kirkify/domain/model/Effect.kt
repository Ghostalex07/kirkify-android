package com.ghostalex07.kirkify.domain.model

/**
 * One casting effect.
 *
 * [id] is the wire identifier used by the Kirkify backend and must never be
 * renamed independently of the server. Labels are presentation-only.
 */
data class Effect(
    val id: String,
    val displayName: String,
    val monogram: String,
    val tagline: String,
)
