package com.ghostalex07.kirkify.core.di

import com.ghostalex07.kirkify.core.server.ServerConfig
import com.ghostalex07.kirkify.core.server.ServerEnvironment

/**
 * Manual dependency container.
 *
 * Phase 1 has two collaborators, both pure and testable, so Hilt would add a
 * compiler plugin, generated code and build time without removing real
 * complexity. Phase 2 can add repositories here and keep the same call sites.
 */
interface AppContainer {
    val serverConfig: ServerConfig
}

class DefaultAppContainer(
    override val serverConfig: ServerConfig,
) : AppContainer {
    val environment: ServerEnvironment get() = serverConfig.environment
}
