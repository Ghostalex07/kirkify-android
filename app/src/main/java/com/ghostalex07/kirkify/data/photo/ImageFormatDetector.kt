package com.ghostalex07.kirkify.data.photo

import java.nio.charset.StandardCharsets

internal enum class SourceImageFormat {
    JPEG,
    PNG,
    WEBP,
    HEIC,
    UNSUPPORTED,
}

/**
 * Sniffs the actual bytes instead of trusting the declared MIME type. HEIC and
 * HEIF are recognized so they can be transcoded on platforms that can decode
 * them; AVIF is deliberately not treated as HEIC.
 */
internal object ImageFormatDetector {

    private val HEIF_BRANDS = setOf(
        "heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "heif",
    )
    private val AVIF_BRANDS = setOf("avif", "avis")

    fun detect(header: ByteArray, declaredMime: String?): SourceImageFormat {
        if (header.isEmpty()) return SourceImageFormat.UNSUPPORTED
        if (header.size >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) {
            return SourceImageFormat.JPEG
        }
        if (header.size >= 8 && header.copyOfRange(0, 8).contentEquals(PNG_SIGNATURE)) {
            return SourceImageFormat.PNG
        }
        if (header.size >= 12 &&
            ascii(header, 0, 4) == "RIFF" &&
            ascii(header, 8, 12) == "WEBP"
        ) {
            return SourceImageFormat.WEBP
        }
        if (header.size >= 12 && ascii(header, 4, 8) == "ftyp") {
            val brands = ftypBrands(header)
            if (brands.any { it in AVIF_BRANDS }) return SourceImageFormat.UNSUPPORTED
            if (brands.any { it in HEIF_BRANDS }) return SourceImageFormat.HEIC
            // Generic HEIF containers (mif1/msf1) without an AVIF brand are
            // treated as HEIC/HEIF and attempted; decode failure is typed.
            if ("mif1" in brands || "msf1" in brands) return SourceImageFormat.HEIC
            return SourceImageFormat.UNSUPPORTED
        }
        val mime = declaredMime?.lowercase().orEmpty()
        if (mime == "image/heic" || mime == "image/heif") return SourceImageFormat.HEIC
        return SourceImageFormat.UNSUPPORTED
    }

    private fun ftypBrands(header: ByteArray): Set<String> {
        val brands = mutableSetOf<String>()
        brands += ascii(header, 8, 12)
        val boxSize = ((header[0].toInt() and 0xFF) shl 24) or
            ((header[1].toInt() and 0xFF) shl 16) or
            ((header[2].toInt() and 0xFF) shl 8) or
            (header[3].toInt() and 0xFF)
        val end = minOf(header.size, if (boxSize >= 16) boxSize else header.size)
        var offset = 16
        while (offset + 4 <= end) {
            brands += ascii(header, offset, offset + 4)
            offset += 4
        }
        return brands
    }

    private fun ascii(bytes: ByteArray, start: Int, end: Int): String =
        String(bytes, start, end - start, StandardCharsets.US_ASCII)

    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )
}
