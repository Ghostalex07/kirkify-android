package com.ghostalex07.kirkify.core.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerConfigTest {

    @Test
    fun `release build has no invented production url`() {
        val config = ServerConfig.fromBuildConfig(rawEnvironment = "production", rawBaseUrl = "")
        assertEquals(ServerEnvironment.PRODUCTION, config.environment)
        assertTrue(config.endpoint is ServerEndpoint.Unconfigured)
        assertFalse(config.isConfigured)
    }

    @Test
    fun `development build without a url is unconfigured`() {
        val config = ServerConfig.fromBuildConfig("development", "   ")
        assertEquals(ServerEnvironment.DEVELOPMENT, config.environment)
        assertTrue(config.endpoint is ServerEndpoint.Unconfigured)
    }

    @Test
    fun `https url is normalised with a trailing slash`() {
        val endpoint = ServerConfig.parseEndpoint(
            ServerEnvironment.PRODUCTION,
            "https://api.example.test/v1",
        )
        assertTrue(endpoint is ServerEndpoint.Configured)
        endpoint as ServerEndpoint.Configured
        assertEquals("https://api.example.test/v1/", endpoint.baseUrl)
    }

    @Test
    fun `production rejects cleartext http`() {
        val endpoint = ServerConfig.parseEndpoint(
            ServerEnvironment.PRODUCTION,
            "http://localhost:3000/",
        )
        assertTrue(endpoint is ServerEndpoint.Invalid)
        endpoint as ServerEndpoint.Invalid
        assertTrue(endpoint.reason.contains("HTTPS"))
    }

    @Test
    fun `development allows loopback http only`() {
        val loopback = ServerConfig.parseEndpoint(
            ServerEnvironment.DEVELOPMENT,
            "http://10.0.2.2:3000",
        )
        assertTrue(loopback is ServerEndpoint.Configured)
        loopback as ServerEndpoint.Configured
        assertEquals("http://10.0.2.2:3000/", loopback.baseUrl)

        val remote = ServerConfig.parseEndpoint(
            ServerEnvironment.DEVELOPMENT,
            "http://example.test/",
        )
        assertTrue(remote is ServerEndpoint.Invalid)
        remote as ServerEndpoint.Invalid
        assertTrue(remote.reason.contains("loopback"))
    }

    @Test
    fun `query fragments and malformed urls are rejected`() {
        assertTrue(
            ServerConfig.parseEndpoint(ServerEnvironment.PRODUCTION, "https://x.test/?a=1")
                is ServerEndpoint.Invalid,
        )
        assertTrue(
            ServerConfig.parseEndpoint(ServerEnvironment.PRODUCTION, "https://x.test/#frag")
                is ServerEndpoint.Invalid,
        )
        assertTrue(
            ServerConfig.parseEndpoint(ServerEnvironment.PRODUCTION, "not a url")
                is ServerEndpoint.Invalid,
        )
        assertTrue(
            ServerConfig.parseEndpoint(ServerEnvironment.PRODUCTION, "ftp://x.test/")
                is ServerEndpoint.Invalid,
        )
    }

    @Test
    fun `unknown environment strings fail closed to production`() {
        assertEquals(
            ServerEnvironment.PRODUCTION,
            ServerEnvironment.fromRaw("qa-preview"),
        )
    }

    @Test
    fun `https with a port keeps the port`() {
        val endpoint = ServerConfig.parseEndpoint(
            ServerEnvironment.DEVELOPMENT,
            "https://localhost:8443/base",
        )
        assertTrue(endpoint is ServerEndpoint.Configured)
        endpoint as ServerEndpoint.Configured
        assertEquals("https://localhost:8443/base/", endpoint.baseUrl)
    }

    @Test
    fun `testing environment allows loopback cleartext only`() {
        val loopback = ServerConfig.parseEndpoint(
            ServerEnvironment.TESTING,
            "http://127.0.0.1:8080/",
        )
        assertTrue(loopback is ServerEndpoint.Configured)

        val remote = ServerConfig.parseEndpoint(
            ServerEnvironment.TESTING,
            "http://staging.example.test/",
        )
        assertTrue(remote is ServerEndpoint.Invalid)
    }

    @Test
    fun `testing environment is parsed explicitly`() {
        assertEquals(ServerEnvironment.TESTING, ServerEnvironment.fromRaw("testing"))
        assertEquals(ServerEnvironment.TESTING, ServerEnvironment.fromRaw("test"))
    }

    @Test
    fun `urls with embedded credentials are rejected`() {
        val endpoint = ServerConfig.parseEndpoint(
            ServerEnvironment.PRODUCTION,
            "https://user:pass@api.example.test/",
        )
        assertTrue(endpoint is ServerEndpoint.Invalid)
        endpoint as ServerEndpoint.Invalid
        assertTrue(endpoint.reason.contains("credentials"))
    }

    @Test
    fun `configured base url is exposed only when valid`() {
        val configured = ServerConfig.fromBuildConfig(
            "production",
            "https://api.example.test/",
        )
        assertEquals("https://api.example.test/", configured.configuredBaseUrl())

        val unconfigured = ServerConfig.fromBuildConfig("production", "")
        assertEquals(null, unconfigured.configuredBaseUrl())

        val invalid = ServerConfig.fromBuildConfig("production", "http://api.example.test/")
        assertEquals(null, invalid.configuredBaseUrl())
    }

    @Test
    fun `development accepts ipv6 loopback`() {
        val endpoint = ServerConfig.parseEndpoint(
            ServerEnvironment.DEVELOPMENT,
            "http://[::1]:3000/",
        )
        assertTrue(endpoint is ServerEndpoint.Configured)
        endpoint as ServerEndpoint.Configured
        assertEquals("http://[::1]:3000/", endpoint.baseUrl)
    }

    @Test
    fun `host names are normalised to lower case`() {
        val endpoint = ServerConfig.parseEndpoint(
            ServerEnvironment.PRODUCTION,
            "https://API.Example.Test/",
        )
        endpoint as ServerEndpoint.Configured
        assertEquals("https://api.example.test/", endpoint.baseUrl)
    }
}
