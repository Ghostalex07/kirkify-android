package com.ghostalex07.kirkify.core.face

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.roundToInt

/** Standard sRGB <-> CIE LAB conversion (OpenCV-compatible channel ranges 0..255). */
object RgbLab {
    data class Lab(val l: Float, val a: Float, val b: Float)

    private const val XN = 0.95047
    private const val YN = 1.0
    private const val ZN = 1.08883
    private const val DELTA = 6.0 / 29.0

    private fun linearize(channel: Int): Double {
        val c = channel.coerceIn(0, 255) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun gammaEncode(value: Double): Int {
        val c = value.coerceIn(0.0, 1.0)
        val out = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1.0 / 2.4) - 0.055
        return (out * 255.0).roundToInt().coerceIn(0, 255)
    }

    private fun f(t: Double): Double =
        if (t > DELTA * DELTA * DELTA) cbrt(t) else t / (3.0 * DELTA * DELTA) + 4.0 / 29.0

    private fun fInv(t: Double): Double =
        if (t > DELTA) t * t * t else 3.0 * DELTA * DELTA * (t - 4.0 / 29.0)

    fun rgbToLab(r: Int, g: Int, b: Int): Lab {
        val rl = linearize(r)
        val gl = linearize(g)
        val bl = linearize(b)
        val x = 0.4124564 * rl + 0.3575761 * gl + 0.1804375 * bl
        val y = 0.2126729 * rl + 0.7151522 * gl + 0.0721750 * bl
        val z = 0.0193339 * rl + 0.1191920 * gl + 0.9503041 * bl
        val fx = f(x / XN)
        val fy = f(y / YN)
        val fz = f(z / ZN)
        val l = (116.0 * fy - 16.0) * 255.0 / 100.0
        val a = 500.0 * (fx - fy) + 128.0
        val bb = 200.0 * (fy - fz) + 128.0
        return Lab(l.toFloat(), a.toFloat(), bb.toFloat())
    }

    /** Returns packed RGB 0xRRGGBB. */
    fun labToRgb(lab: Lab): Int {
        val l = lab.l.toDouble().coerceIn(0.0, 255.0) * 100.0 / 255.0
        val a = lab.a.toDouble() - 128.0
        val b = lab.b.toDouble() - 128.0
        val fy = (l + 16.0) / 116.0
        val fx = fy + a / 500.0
        val fz = fy - b / 200.0
        val x = XN * fInv(fx)
        val y = YN * fInv(fy)
        val z = ZN * fInv(fz)
        val rl = 3.2404542 * x - 1.5371385 * y - 0.4985314 * z
        val gl = -0.9692660 * x + 1.8760108 * y + 0.0415560 * z
        val bl = 0.0556434 * x - 0.2040259 * y + 1.0572252 * z
        val r = gammaEncode(rl)
        val g = gammaEncode(gl)
        val bb = gammaEncode(bl)
        return (r shl 16) or (g shl 8) or bb
    }
}
