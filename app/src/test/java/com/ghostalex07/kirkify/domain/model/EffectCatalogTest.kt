package com.ghostalex07.kirkify.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectCatalogTest {

    @Test
    fun `catalog preserves the official order and ids`() {
        assertEquals(
            listOf(
                "kirk",
                "beast",
                "tamames",
                "speed",
                "willyrex",
                "netanyahu",
                "vegeta777",
                "vinicius",
                "yamal",
                "rosalia",
                "elonmusk",
                "rubius",
                "listo",
            ),
            EffectCatalog.all.map(Effect::id),
        )
    }

    @Test
    fun `catalog contains thirteen unique effects`() {
        assertEquals(13, EffectCatalog.all.size)
        assertEquals(13, EffectCatalog.all.map(Effect::id).toSet().size)
        assertEquals(13, EffectCatalog.all.map(Effect::displayName).toSet().size)
    }

    @Test
    fun `default effect is kirk`() {
        assertEquals("kirk", EffectCatalog.default.id)
        assertEquals(EffectCatalog.all.first(), EffectCatalog.default)
    }

    @Test
    fun `every official id resolves and preserves its label`() {
        val expectedLabels = mapOf(
            "kirk" to "Kirk",
            "beast" to "Beast",
            "yamal" to "Lamine Yamal",
            "rosalia" to "Rosalía",
            "elonmusk" to "Elon Musk",
            "rubius" to "El Rubius",
        )
        EffectCatalog.all.forEach { effect ->
            assertNotNull(effect.id, EffectCatalog.find(effect.id))
            assertTrue(effect.monogram.isNotBlank())
            assertTrue(effect.tagline.isNotBlank())
            expectedLabels[effect.id]?.let { label ->
                assertEquals(label, effect.displayName)
            }
        }
        assertEquals("Lamine Yamal", EffectCatalog.require("yamal").displayName)
        assertEquals("Rosalía", EffectCatalog.require("rosalia").displayName)
    }

    @Test
    fun `unknown ids do not resolve`() {
        assertNull(EffectCatalog.find("not-an-effect"))
        assertNull(EffectCatalog.find("KIRK"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `require throws for unknown ids`() {
        EffectCatalog.require("unknown")
    }
}
