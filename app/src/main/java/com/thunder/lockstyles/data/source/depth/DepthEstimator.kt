package com.thunder.lockstyles.data.source.depth

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tells near from far with Depth Anything V2 (small) on ONNX Runtime, for wallpapers that have no single subject
 * (a landscape: cliffs, water, rocks). IS-Net looks for one object; this looks at distance, which is what the OEM
 * depth wallpapers do. The nearest layer becomes the "subject" the clock can go behind.
 *
 * The result is the same [RawMask] the subject model gives, so the cutout controls (sensitivity, edge, softness) and the
 * smart overlap work on it unchanged.
 */
class DepthEstimator(private val model: DepthModel) {

    /** A near-layer mask of [bitmap] at its own size, or null when the depth model is missing or fails. */
    suspend fun mask(bitmap: Bitmap): RawMask? = withContext(Dispatchers.Default) {
        try {
            val file = withContext(Dispatchers.IO) { model.depthFile() } ?: return@withContext null
            infer(file, bitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null // a missing library, a corrupt file or too little memory must never crash the app
        }
    }

    private fun infer(file: java.io.File, bitmap: Bitmap): RawMask? {
        val environment = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(THREADS)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            environment.createSession(file.path, options).use { session ->
                val input = session.inputNames.first()
                val shape = longArrayOf(1, CHANNELS.toLong(), SIDE.toLong(), SIDE.toLong())
                OnnxTensor.createTensor(environment, preprocess(bitmap), shape).use { tensor ->
                    session.run(mapOf(input to tensor)).use { outputs ->
                        val output = outputs.get(0) as OnnxTensor
                        val buffer = output.floatBuffer
                        val side = sqrt(buffer.remaining().toDouble()).toInt()
                        if (side < MIN_SIDE || side * side != buffer.remaining()) return null
                        val near = nearLayer(buffer, side)
                        return RawMask(bitmap.width, bitmap.height, Matte.resize(near, side, side, bitmap.width, bitmap.height))
                    }
                }
            }
        }
    }

    /** SIDE x SIDE, planar RGB, ImageNet mean / std (the size is a multiple of 14, as the model needs). */
    private fun preprocess(bitmap: Bitmap): FloatBuffer {
        val scaled = if (bitmap.width == SIDE && bitmap.height == SIDE) bitmap else Bitmap.createScaledBitmap(bitmap, SIDE, SIDE, true)
        val pixels = IntArray(SIDE * SIDE)
        scaled.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        if (scaled !== bitmap) scaled.recycle()
        val plane = SIDE * SIDE
        val data = FloatArray(CHANNELS * plane)
        for (i in 0 until plane) {
            val pixel = pixels[i]
            data[i] = (((pixel shr 16) and 0xFF) / 255f - MEAN[0]) / STD[0]
            data[plane + i] = (((pixel shr 8) and 0xFF) / 255f - MEAN[1]) / STD[1]
            data[2 * plane + i] = ((pixel and 0xFF) / 255f - MEAN[2]) / STD[2]
        }
        return ByteBuffer.allocateDirect(data.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            rewind()
        }
    }

    /**
     * The model gives relative inverse depth (bigger = nearer). It is stretched between its 2nd and 98th percentile,
     * split into near and far where the two groups are most different (Otsu), and turned into a soft 0..255 mask around
     * that split, so the sensitivity slider moves the split and the softness slider widens the edge.
     */
    private fun nearLayer(output: FloatBuffer, side: Int): ByteArray {
        val count = side * side
        val values = FloatArray(count)
        output.rewind()
        output.get(values, 0, count)
        val sorted = values.copyOf().also { it.sort() }
        val low = sorted[(count * LOW_PERCENTILE).toInt().coerceIn(0, count - 1)]
        val high = sorted[(count * HIGH_PERCENTILE).toInt().coerceIn(0, count - 1)]
        val range = (high - low).takeIf { it > MIN_RANGE } ?: return ByteArray(count)
        val level = IntArray(count) { (((values[it] - low) / range) * 255f + 0.5f).toInt().coerceIn(0, 255) }
        val split = otsu(level)
        val half = BLEND_HALF_WIDTH
        return ByteArray(count) {
            val x = ((level[it] - split) / half + 1f) / 2f
            val t = x.coerceIn(0f, 1f)
            (t * t * (3f - 2f * t) * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
        }
    }

    private fun otsu(level: IntArray): Int {
        val histogram = IntArray(256)
        for (value in level) histogram[value]++
        val total = level.size.toDouble()
        var sum = 0.0
        for (i in 0 until 256) sum += i * histogram[i].toDouble()
        var backgroundWeight = 0.0
        var backgroundSum = 0.0
        var best = 128
        var bestVariance = -1.0
        for (t in 0 until 256) {
            backgroundWeight += histogram[t]
            if (backgroundWeight == 0.0) continue
            val foregroundWeight = total - backgroundWeight
            if (foregroundWeight == 0.0) break
            backgroundSum += t * histogram[t].toDouble()
            val backgroundMean = backgroundSum / backgroundWeight
            val foregroundMean = (sum - backgroundSum) / foregroundWeight
            val variance = backgroundWeight * foregroundWeight * (backgroundMean - foregroundMean) * (backgroundMean - foregroundMean)
            if (variance > bestVariance) {
                bestVariance = variance
                best = t
            }
        }
        return best
    }

    private companion object {
        const val SIDE = 518
        const val MIN_SIDE = 14
        const val CHANNELS = 3
        const val THREADS = 4
        const val MIN_RANGE = 1e-6f
        const val LOW_PERCENTILE = 0.02f
        const val HIGH_PERCENTILE = 0.98f
        const val BLEND_HALF_WIDTH = 24f
        val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        val STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    }
}
