package com.ghostalex07.kirkify.domain.model

/**
 * The canonical effect catalog.
 *
 * Order and IDs mirror the production web contract:
 * kirk, beast, tamames, speed, willyrex, netanyahu, vegeta777,
 * vinicius, yamal, rosalia, elonmusk, rubius, listo.
 *
 * The catalog is bundled so the app can render and validate a selection
 * without a network round trip. A later phase may add a remote catalog
 * endpoint, but this list remains the offline fallback.
 */
object EffectCatalog {

    val all: List<Effect> = listOf(
        Effect("kirk", "Kirk", "K", "The original casting"),
        Effect("beast", "Beast", "B", "Maximum chaos"),
        Effect("tamames", "Tamames", "T", "Prime-time energy"),
        Effect("speed", "Speed", "S", "Full throttle"),
        Effect("willyrex", "Willyrex", "W", "Block-building royalty"),
        Effect("netanyahu", "Netanyahu", "N", "Situation room"),
        Effect("vegeta777", "Vegeta777", "V", "Over nine thousand"),
        Effect("vinicius", "Vinícius", "V", "Samba step"),
        Effect("yamal", "Lamine Yamal", "Y", "Teenage wonder"),
        Effect("rosalia", "Rosalía", "R", "Motor soul"),
        Effect("elonmusk", "Elon Musk", "E", "Rocket man"),
        Effect("rubius", "El Rubius", "R", "Squad leader"),
        Effect("listo", "Listo", "L", "That's it, listo"),
    )

    val default: Effect = all.first()

    private val byId: Map<String, Effect> = all.associateBy(Effect::id)

    fun find(id: String): Effect? = byId[id]

    fun require(id: String): Effect =
        requireNotNull(find(id)) { "Unknown effect id: $id" }

    init {
        require(all.map(Effect::id).distinct().size == all.size) {
            "Effect ids must be unique"
        }
        require(all.isNotEmpty()) { "Effect catalog cannot be empty" }
    }
}
