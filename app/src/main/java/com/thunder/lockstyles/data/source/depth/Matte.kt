package com.thunder.lockstyles.data.source.depth

import com.thunder.lockstyles.domain.model.CutoutSettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A subject mask, one byte per pixel (0 = background, 255 = subject), row by row. */
class RawMask(val width: Int, val height: Int, val bytes: ByteArray) {
    init {
        require(bytes.size == width * height) { "mask is ${bytes.size} bytes, expected ${width * height}" }
    }
}

/**
 * Turns the model's raw alpha into a clean soft cutout: tone curve (sensitivity + softness), grow/shrink (edge)
 * and a light feather. Pure Kotlin on byte arrays so it can be unit tested without Android.
 */
object Matte {

    private const val REFERENCE_SIDE = 1600f
    private const val MAX_EDGE_PX = 6f
    private const val MAX_FEATHER_PX = 2.5f
    private const val MIN_WIDTH = 0.02f
    private const val MAX_WIDTH = 0.5f
    private const val THRESHOLD_SPAN = 0.9f
    private const val SOLID = 128

    fun refine(mask: RawMask, settings: CutoutSettings): ByteArray {
        val s = settings.coerced()
        val width = mask.width
        val height = mask.height
        var alpha = curve(mask.bytes, s.sensitivity, s.softness)
        val scale = max(width, height) / REFERENCE_SIDE
        val shift = (s.edge * MAX_EDGE_PX * scale).roundToInt()
        if (shift != 0) alpha = if (shift > 0) grow(alpha, width, height, shift) else shrink(alpha, width, height, -shift)
        val feather = (s.softness * MAX_FEATHER_PX * scale).roundToInt()
        if (feather > 0) alpha = blur(blur(alpha, width, height, feather), width, height, feather)
        return alpha
    }

    /** Share of pixels that are clearly subject, to tell "no subject in this wallpaper" from a real cutout. */
    fun coverage(alpha: ByteArray): Float {
        if (alpha.isEmpty()) return 0f
        var solid = 0
        for (value in alpha) if ((value.toInt() and 0xFF) >= SOLID) solid++
        return solid.toFloat() / alpha.size
    }

    /** Smoothstep around a threshold that sensitivity moves and softness widens. */
    internal fun curve(source: ByteArray, sensitivity: Float, softness: Float): ByteArray {
        val threshold = 0.5f + (0.5f - sensitivity) * THRESHOLD_SPAN
        val half = MIN_WIDTH + (MAX_WIDTH - MIN_WIDTH) * softness
        val table = ByteArray(256) { index ->
            val x = ((index / 255f - (threshold - half)) / (2f * half)).coerceIn(0f, 1f)
            (x * x * (3f - 2f * x) * 255f).roundToInt().coerceIn(0, 255).toByte()
        }
        return ByteArray(source.size) { table[source[it].toInt() and 0xFF] }
    }

    internal fun grow(source: ByteArray, width: Int, height: Int, radius: Int) = extreme(source, width, height, radius, true)

    internal fun shrink(source: ByteArray, width: Int, height: Int, radius: Int) = extreme(source, width, height, radius, false)

    /** Separable square max (dilate) or min (erode) filter. */
    private fun extreme(source: ByteArray, width: Int, height: Int, radius: Int, maximum: Boolean): ByteArray {
        val horizontal = ByteArray(source.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var best = source[row + x].toInt() and 0xFF
                for (dx in max(0, x - radius)..min(width - 1, x + radius)) {
                    val value = source[row + dx].toInt() and 0xFF
                    if (if (maximum) value > best else value < best) best = value
                }
                horizontal[row + x] = best.toByte()
            }
        }
        val output = ByteArray(source.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var best = horizontal[y * width + x].toInt() and 0xFF
                for (dy in max(0, y - radius)..min(height - 1, y + radius)) {
                    val value = horizontal[dy * width + x].toInt() and 0xFF
                    if (if (maximum) value > best else value < best) best = value
                }
                output[y * width + x] = best.toByte()
            }
        }
        return output
    }

    /** Separable box blur with clamped edges, using running sums so the cost does not grow with the radius. */
    internal fun blur(source: ByteArray, width: Int, height: Int, radius: Int): ByteArray {
        if (radius <= 0) return source
        val window = 2 * radius + 1
        val horizontal = ByteArray(source.size)
        for (y in 0 until height) {
            val row = y * width
            var sum = 0
            for (i in -radius..radius) sum += source[row + i.coerceIn(0, width - 1)].toInt() and 0xFF
            for (x in 0 until width) {
                horizontal[row + x] = ((sum + window / 2) / window).toByte()
                sum += (source[row + min(width - 1, x + radius + 1)].toInt() and 0xFF) - (source[row + max(0, x - radius)].toInt() and 0xFF)
            }
        }
        val output = ByteArray(source.size)
        for (x in 0 until width) {
            var sum = 0
            for (i in -radius..radius) sum += horizontal[i.coerceIn(0, height - 1) * width + x].toInt() and 0xFF
            for (y in 0 until height) {
                output[y * width + x] = ((sum + window / 2) / window).toByte()
                sum += (horizontal[min(height - 1, y + radius + 1) * width + x].toInt() and 0xFF) - (horizontal[max(0, y - radius) * width + x].toInt() and 0xFF)
            }
        }
        return output
    }

    /** Bilinear resize of a one-channel image. */
    fun resize(source: ByteArray, sourceWidth: Int, sourceHeight: Int, width: Int, height: Int): ByteArray {
        if (sourceWidth == width && sourceHeight == height) return source
        val output = ByteArray(width * height)
        val xRatio = sourceWidth.toFloat() / width
        val yRatio = sourceHeight.toFloat() / height
        for (y in 0 until height) {
            val fy = ((y + 0.5f) * yRatio - 0.5f).coerceIn(0f, (sourceHeight - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(sourceHeight - 1, y0 + 1)
            val wy = fy - y0
            for (x in 0 until width) {
                val fx = ((x + 0.5f) * xRatio - 0.5f).coerceIn(0f, (sourceWidth - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(sourceWidth - 1, x0 + 1)
                val wx = fx - x0
                val top = (source[y0 * sourceWidth + x0].toInt() and 0xFF) * (1 - wx) + (source[y0 * sourceWidth + x1].toInt() and 0xFF) * wx
                val bottom = (source[y1 * sourceWidth + x0].toInt() and 0xFF) * (1 - wx) + (source[y1 * sourceWidth + x1].toInt() and 0xFF) * wx
                output[y * width + x] = (top * (1 - wy) + bottom * wy).roundToInt().coerceIn(0, 255).toByte()
            }
        }
        return output
    }
}
