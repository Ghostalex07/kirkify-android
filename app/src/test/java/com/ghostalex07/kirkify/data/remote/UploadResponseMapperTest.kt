package com.ghostalex07.kirkify.data.remote

import com.ghostalex07.kirkify.data.remote.dto.UploadResponseDto
import com.ghostalex07.kirkify.data.remote.mapper.BackendStatusMapper
import com.ghostalex07.kirkify.data.remote.mapper.UploadResponseMapper
import com.ghostalex07.kirkify.domain.model.BackendStatus
import com.ghostalex07.kirkify.domain.model.UploadError
import com.ghostalex07.kirkify.domain.repository.UploadOutcome
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadResponseMapperTest {

    private val baseUrl = "https://api.example.test/"

    private fun map(
        code: Int,
        body: String,
        retryAfter: Long? = null,
        mime: String = "image/jpeg",
    ): UploadOutcome = UploadResponseMapper(baseUrl, mime)
        .map(HttpExchange(code, body, retryAfter))

    @Test
    fun `verified success body resolves an absolute result url`() {
        val outcome = map(
            200,
            """{"success":true,"outputPath":"/uploads/output/kirkified_abc.jpg","originalName":"photo.jpg"}""",
        )

        assertTrue(outcome is UploadOutcome.Success)
        val result = (outcome as UploadOutcome.Success).result
        assertEquals("/uploads/output/kirkified_abc.jpg", result.outputPath)
        assertEquals(
            "https://api.example.test/uploads/output/kirkified_abc.jpg",
            result.resultUrl,
        )
        assertEquals("photo.jpg", result.originalName)
        assertEquals(result.outputPath, result.resultId.value)
    }

    @Test
    fun `unknown additive fields are ignored`() {
        val outcome = map(
            200,
            """{"success":true,"outputPath":"/uploads/output/x.jpg","futureField":42}""",
        )
        assertTrue(outcome is UploadOutcome.Success)
    }

    @Test
    fun `success without output path is an unknown error`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.UnknownError),
            map(200, """{"success":true}"""),
        )
    }

    @Test
    fun `success false is an unknown error`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.UnknownError),
            map(200, """{"success":false,"error":"nope"}"""),
        )
    }

    @Test
    fun `paths outside the output prefix are rejected`() {
        val outcome = map(
            200,
            """{"success":true,"outputPath":"https://evil.test/x.jpg"}""",
        )
        assertEquals(UploadOutcome.Failure(UploadError.UnknownError), outcome)
    }

    @Test
    fun `dot segments cannot escape the output directory`() {
        val outcome = map(
            200,
            """{"success":true,"outputPath":"/uploads/output/../../secret.jpg"}""",
        )
        assertEquals(UploadOutcome.Failure(UploadError.UnknownError), outcome)
    }

    @Test
    fun `original name is reduced to a bounded basename`() {
        val outcome = map(
            200,
            """{"success":true,"outputPath":"/uploads/output/x.jpg","originalName":"../../a/b/name\u0000.jpg"}""",
        )
        val result = (outcome as UploadOutcome.Success).result
        assertEquals("name.jpg", result.originalName)
    }

    @Test
    fun `missing original name stays null`() {
        val outcome = map(200, """{"success":true,"outputPath":"/uploads/output/x.jpg"}""")
        assertNull((outcome as UploadOutcome.Success).result.originalName)
    }

    @Test
    fun `verified status codes map to domain errors`() {
        assertEquals(UploadOutcome.Failure(UploadError.InvalidRequest), map(400, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.RequestTimeout), map(408, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.FileTooLarge), map(413, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.NoFacesDetected), map(422, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.ServerError), map(500, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.RequestTimeout), map(504, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.ServerError), map(502, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.UnknownError), map(418, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.UnknownError), map(404, "{}"))
        assertEquals(UploadOutcome.Failure(UploadError.UnknownError), map(302, "{}"))
    }

    @Test
    fun `415 means invalid bytes when the declared type is supported`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.InvalidImage),
            map(415, """{"success":false,"error":"Unsupported image format"}""", mime = "image/jpeg"),
        )
    }

    @Test
    fun `415 means unsupported format when the declared type is not supported`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.UnsupportedFormat),
            map(415, "{}", mime = "image/heic"),
        )
    }

    @Test
    fun `429 carries retry after seconds`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.RateLimited(12)),
            map(429, "{}", retryAfter = 12),
        )
        assertEquals(
            UploadOutcome.Failure(UploadError.RateLimited(null)),
            map(429, "{}"),
        )
    }

    @Test
    fun `503 carries retry after seconds`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.BackendUnavailable(5)),
            map(503, """{"success":false,"error":"warming"}""", retryAfter = 5),
        )
    }

    @Test
    fun `malformed json is an unknown error`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.UnknownError),
            map(200, """{"success":true"""),
        )
    }

    @Test
    fun `non-json body is an unknown error`() {
        assertEquals(
            UploadOutcome.Failure(UploadError.UnknownError),
            map(200, "<html>oops</html>"),
        )
    }

    @Test
    fun `health body maps ready and starting`() {
        val mapper = BackendStatusMapper()
        assertEquals(
            BackendStatus.Ready("1.2.0"),
            mapper.map(HttpExchange(200, """{"status":"ok","version":"1.2.0","workerReady":true}""", null)),
        )
        assertEquals(
            BackendStatus.Starting,
            mapper.map(HttpExchange(503, """{"status":"starting","workerReady":false}""", 5)),
        )
        assertEquals(
            BackendStatus.Starting,
            mapper.map(HttpExchange(200, """{"status":"starting"}""", null)),
        )
        assertEquals(
            BackendStatus.Unreachable,
            mapper.map(HttpExchange(500, "{}", null)),
        )
        assertEquals(
            BackendStatus.Unreachable,
            mapper.map(HttpExchange(200, "not json", null)),
        )
    }

    @Test
    fun `serialization rejects a wrong root type`() {
        val decoded = runCatching {
            KirkifyJson.instance.decodeFromString<UploadResponseDto>("[]")
        }
        assertTrue(decoded.exceptionOrNull() is SerializationException)
    }
}
