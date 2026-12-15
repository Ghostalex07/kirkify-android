package com.ghostalex07.kirkify.data.photo

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageFormatDetectorTest {

    private fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    private fun ascii(text: String): ByteArray = text.toByteArray(Charsets.US_ASCII)

    @Test
    fun `detects supported image signatures`() {
        assertEquals(
            SourceImageFormat.JPEG,
            ImageFormatDetector.detect(bytes(0xFF, 0xD8, 0xFF, 0xE0), null),
        )
        assertEquals(
            SourceImageFormat.PNG,
            ImageFormatDetector.detect(
                bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
                null,
            ),
        )
        val webp = "RIFF".toByteArray() + ByteArray(4) + "WEBP".toByteArray()
        assertEquals(SourceImageFormat.WEBP, ImageFormatDetector.detect(webp, null))
    }

    @Test
    fun `detects heic and heif containers`() {
        val heic = bytes(0, 0, 0, 0x1C) + ascii("ftypheic") + ByteArray(4) + ascii("mif1heic")
        assertEquals(SourceImageFormat.HEIC, ImageFormatDetector.detect(heic, "image/heic"))

        val heif = bytes(0, 0, 0, 0x18) + ascii("ftypmif1") + ByteArray(4) + ascii("mif1")
        assertEquals(SourceImageFormat.HEIC, ImageFormatDetector.detect(heif, "image/heif"))
    }

    @Test
    fun `avif is not treated as heic`() {
        val avif = bytes(0, 0, 0, 0x18) + ascii("ftypavif") + ByteArray(4) + ascii("mif1avif")
        assertEquals(SourceImageFormat.UNSUPPORTED, ImageFormatDetector.detect(avif, "image/avif"))
    }

    @Test
    fun `gif and random bytes are unsupported`() {
        assertEquals(
            SourceImageFormat.UNSUPPORTED,
            ImageFormatDetector.detect(ascii("GIF89a") + ByteArray(10), "image/gif"),
        )
        assertEquals(
            SourceImageFormat.UNSUPPORTED,
            ImageFormatDetector.detect(ascii("hello world"), "text/plain"),
        )
        assertEquals(SourceImageFormat.UNSUPPORTED, ImageFormatDetector.detect(ByteArray(0), null))
    }

    @Test
    fun `declared heic mime is accepted when bytes are not recognized`() {
        assertEquals(
            SourceImageFormat.HEIC,
            ImageFormatDetector.detect(ascii("not-really-an-image"), "image/heic"),
        )
    }
}
