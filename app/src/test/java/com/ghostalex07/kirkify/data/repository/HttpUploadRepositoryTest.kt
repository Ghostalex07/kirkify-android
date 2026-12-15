package com.ghostalex07.kirkify.data.repository

import com.ghostalex07.kirkify.core.network.HttpClientFactory
import com.ghostalex07.kirkify.core.server.ServerConfig
import com.ghostalex07.kirkify.domain.model.BackendStatus
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.PhotoUpload
import com.ghostalex07.kirkify.domain.model.UploadError
import com.ghostalex07.kirkify.domain.repository.UploadOutcome
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HttpUploadRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient

    private val photo = PhotoUpload(
        fileName = "photo.jpg",
        mimeType = "image/jpeg",
        bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x01, 0x02),
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = HttpClientFactory.create(appVersion = "test")
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun config(rawUrl: String = server.url("/").toString()): ServerConfig =
        ServerConfig.fromBuildConfig("testing", rawUrl)

    private fun repository(
        config: ServerConfig = config(),
        httpClient: OkHttpClient = client,
    ) = HttpUploadRepository(httpClient, config)

    private fun successBody(path: String = "/uploads/output/kirkified_abc.jpg") =
        """{"success":true,"outputPath":"$path","originalName":"photo.jpg"}"""

    @Test
    fun `posts multipart image and effect to the verified endpoint`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(200).body(successBody()).build())

        val outcome = repository().upload(photo, EffectCatalog.require("rosalia"))
        assertTrue(outcome is UploadOutcome.Success)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/upload", request.url.encodedPath)
        assertEquals("application/json", request.headers["Accept"])
        assertTrue(request.headers["User-Agent"].orEmpty().startsWith("Kirkify-Android/"))
        assertTrue((request.headers["X-Request-Id"].orEmpty()).length in 8..128)

        val body = request.body?.utf8().orEmpty()
        assertTrue(body.contains("name=\"image\"; filename=\"photo.jpg\""))
        assertTrue(body.contains("name=\"effect\""))
        assertTrue(body.contains("rosalia"))
        assertTrue(request.headers["Content-Type"].orEmpty().startsWith("multipart/form-data"))
    }

    @Test
    fun `file name is reduced to a safe basename in multipart`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(200).body(successBody()).build())
        val sneaky = PhotoUpload("../../evil\r\n.jpg", "image/jpeg", photo.bytes)

        repository().upload(sneaky, EffectCatalog.default)

        val body = server.takeRequest().body?.utf8().orEmpty()
        assertTrue(body.contains("filename=\"evil.jpg\""))
        assertFalse(body.contains("../../evil"))
    }

    @Test
    fun `success returns output path and resolved url`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(200).body(successBody()).build())

        val outcome = repository().upload(photo, EffectCatalog.default) as UploadOutcome.Success
        assertEquals("/uploads/output/kirkified_abc.jpg", outcome.result.outputPath)
        assertEquals(
            server.url("/uploads/output/kirkified_abc.jpg").toString(),
            outcome.result.resultUrl,
        )
    }

    @Test
    fun `429 maps to rate limited with retry after`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(429)
                .setHeader("Retry-After", "12")
                .body("""{"success":false,"error":"Too many uploads"}""")
                .build(),
        )

        assertEquals(
            UploadOutcome.Failure(UploadError.RateLimited(12)),
            repository().upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `503 maps to backend unavailable with retry after`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(503)
                .setHeader("Retry-After", "5")
                .body("""{"success":false,"error":"warming up"}""")
                .build(),
        )

        assertEquals(
            UploadOutcome.Failure(UploadError.BackendUnavailable(5)),
            repository().upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `415 maps to invalid image for a supported declared type`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(415)
                .body("""{"success":false,"error":"Unsupported image format"}""")
                .build(),
        )

        assertEquals(
            UploadOutcome.Failure(UploadError.InvalidImage),
            repository().upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `422 maps to no faces detected`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(422)
                .body("""{"success":false,"error":"No faces detected"}""")
                .build(),
        )

        assertEquals(
            UploadOutcome.Failure(UploadError.NoFacesDetected),
            repository().upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `malformed success body maps to unknown error`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(200).body("""{"success":true}""").build())

        assertEquals(
            UploadOutcome.Failure(UploadError.UnknownError),
            repository().upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `timeout maps to request timeout`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(200)
                .body(successBody())
                .bodyDelay(2, TimeUnit.SECONDS)
                .build(),
        )
        val shortClient = OkHttpClient.Builder()
            .readTimeout(150, TimeUnit.MILLISECONDS)
            .callTimeout(1, TimeUnit.SECONDS)
            .build()

        assertEquals(
            UploadOutcome.Failure(UploadError.RequestTimeout),
            repository(httpClient = shortClient).upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `refused connection maps to network unavailable`() = runBlocking {
        val url = server.url("/").toString()
        server.close()

        assertEquals(
            UploadOutcome.Failure(UploadError.NetworkUnavailable),
            repository(config(url)).upload(photo, EffectCatalog.default),
        )
    }

    @Test
    fun `cancellation cancels the in-flight call`() {
        server.enqueue(
            MockResponse.Builder()
                .code(200)
                .body(successBody())
                .headersDelay(10, TimeUnit.SECONDS)
                .build(),
        )

        runBlocking {
            val job = launch(Dispatchers.IO) {
                repository().upload(photo, EffectCatalog.default)
            }
            server.takeRequest(2, TimeUnit.SECONDS)
            job.cancel()
            withTimeout(5_000) { job.join() }
            assertTrue(job.isCancelled)
        }
    }

    @Test
    fun `unconfigured build fails before the network`() = runBlocking {
        val unconfigured = ServerConfig.fromBuildConfig("production", "")

        assertEquals(
            UploadOutcome.Failure(UploadError.ServerNotConfigured),
            repository(unconfigured).upload(photo, EffectCatalog.default),
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `invalid configuration fails before the network`() = runBlocking {
        val invalid = ServerConfig.fromBuildConfig("production", "http://example.test/")

        assertEquals(
            UploadOutcome.Failure(UploadError.ServerNotConfigured),
            repository(invalid).upload(photo, EffectCatalog.default),
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `unsupported format is rejected locally`() = runBlocking {
        assertEquals(
            UploadOutcome.Failure(UploadError.UnsupportedFormat),
            repository().upload(photo.copyForTest(mime = "image/heic"), EffectCatalog.default),
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `empty bytes are rejected locally`() = runBlocking {
        assertEquals(
            UploadOutcome.Failure(UploadError.InvalidImage),
            repository().upload(photo.copyForTest(bytes = ByteArray(0)), EffectCatalog.default),
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `files above ten mebibytes are rejected locally`() = runBlocking {
        val oversized = photo.copyForTest(bytes = ByteArray((10 * 1024 * 1024) + 1))

        assertEquals(
            UploadOutcome.Failure(UploadError.FileTooLarge),
            repository().upload(oversized, EffectCatalog.default),
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `unknown effect ids are rejected locally`() = runBlocking {
        val forged = Effect("custom", "Custom", "C", "forged")

        assertEquals(
            UploadOutcome.Failure(UploadError.InvalidRequest),
            repository().upload(photo, forged),
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `health maps ready and starting`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(200)
                .body("""{"status":"ok","version":"1.2.0","workerReady":true}""")
                .build(),
        )
        assertEquals(
            BackendStatus.Ready("1.2.0"),
            HttpBackendStatusRepository(client, config()).check(),
        )

        server.enqueue(
            MockResponse.Builder()
                .code(503)
                .body("""{"status":"starting","workerReady":false}""")
                .build(),
        )
        assertEquals(
            BackendStatus.Starting,
            HttpBackendStatusRepository(client, config()).check(),
        )
    }

    @Test
    fun `health is unreachable when the server is down`() = runBlocking {
        val url = server.url("/").toString()
        server.close()

        assertEquals(
            BackendStatus.Unreachable,
            HttpBackendStatusRepository(client, config(url)).check(),
        )
    }

    @Test
    fun `health is not configured without an endpoint`() = runBlocking {
        assertEquals(
            BackendStatus.NotConfigured,
            HttpBackendStatusRepository(
                client,
                ServerConfig.fromBuildConfig("production", ""),
            ).check(),
        )
    }

    @Test
    fun `health sends a get to healthz`() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .code(200)
                .body("""{"status":"ok","workerReady":true}""")
                .build(),
        )

        HttpBackendStatusRepository(client, config()).check()
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/healthz", request.url.encodedPath)
        assertFalse(request.headers["X-Request-Id"].isNullOrBlank())
    }

    private fun PhotoUpload.copyForTest(
        mime: String = mimeType,
        bytes: ByteArray = this.bytes,
    ) = PhotoUpload(fileName, mime, bytes)
}
