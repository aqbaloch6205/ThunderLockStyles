package com.thunder.lockstyles.data.source.depth

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import com.thunder.lockstyles.domain.model.DepthModelState
import com.thunder.lockstyles.domain.model.ModelDownload
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/**
 * Finds the subject of a wallpaper with IS-Net (isnet-general-use) running on ONNX Runtime inside this app.
 *
 * Nothing here goes through Google Play services, so the SELinux "dlopen failed ... Permission denied" that hit the
 * ML Kit module cannot happen: libonnxruntime.so is loaded from this app's own native library directory.
 *
 * The model file (~170 MB) is not in the APK and is not fetched here: [DepthModel] owns it and its download, which the
 * user starts from the Depth tab. Without the file, [mask] returns null and nothing is downloaded behind their back.
 */
class SubjectSegmenter(private val model: DepthModel) {

    // After one failure to load or run the model it is left alone until the user retries, so wallpapers keep applying.
    private val brokenState = MutableStateFlow(false)

    val state: Flow<DepthModelState> = combine(model.state, brokenState) { download, broken ->
        when {
            download.ready && broken -> DepthModelState.UNAVAILABLE
            download.ready -> DepthModelState.READY
            download.active -> DepthModelState.DOWNLOADING
            download.phase == ModelDownload.Phase.PAUSED -> DepthModelState.PAUSED
            else -> DepthModelState.MISSING
        }
    }

    /** The model file is on the device and has not failed to run. */
    val usable: Boolean
        get() = model.file() != null && !brokenState.value

    fun reset() {
        brokenState.value = false
    }

    /** The raw subject mask of [bitmap] at the bitmap's own size, or null when the model is missing or fails. */
    suspend fun mask(bitmap: Bitmap): RawMask? = withContext(Dispatchers.Default) {
        if (brokenState.value) return@withContext null
        try {
            val file = withContext(Dispatchers.IO) { model.file() } ?: return@withContext null
            infer(file, bitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // UnsatisfiedLinkError, OrtException, OutOfMemoryError, a corrupt model file: all end up here, never in a crash.
            brokenState.value = true
            null
        }
    }

    private fun infer(model: File, bitmap: Bitmap): RawMask {
        val environment = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(THREADS)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            // The session is closed after every wallpaper: the model is big and wallpapers change rarely.
            environment.createSession(model.path, options).use { session ->
                val input = session.inputNames.first()
                val shape = longArrayOf(1, CHANNELS.toLong(), SIDE.toLong(), SIDE.toLong())
                OnnxTensor.createTensor(environment, preprocess(bitmap), shape).use { tensor ->
                    session.run(mapOf(input to tensor)).use { outputs ->
                        val output = outputs.get(0) as OnnxTensor
                        val small = normalized(output.floatBuffer)
                        return RawMask(bitmap.width, bitmap.height, Matte.resize(small, SIDE, SIDE, bitmap.width, bitmap.height))
                    }
                }
            }
        }
    }

    /** SIDE x SIDE, planar RGB, scaled by the brightest value then shifted by the ImageNet means (as rembg does for IS-Net). */
    private fun preprocess(bitmap: Bitmap): FloatBuffer {
        val scaled = if (bitmap.width == SIDE && bitmap.height == SIDE) bitmap else Bitmap.createScaledBitmap(bitmap, SIDE, SIDE, true)
        val pixels = IntArray(SIDE * SIDE)
        scaled.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        if (scaled !== bitmap) scaled.recycle()
        var brightest = 1
        for (pixel in pixels) {
            brightest = maxOf(brightest, (pixel shr 16) and 0xFF, (pixel shr 8) and 0xFF, pixel and 0xFF)
        }
        val plane = SIDE * SIDE
        val data = FloatArray(CHANNELS * plane)
        for (i in 0 until plane) {
            val pixel = pixels[i]
            data[i] = ((pixel shr 16) and 0xFF) / brightest.toFloat() - MEAN[0]
            data[plane + i] = ((pixel shr 8) and 0xFF) / brightest.toFloat() - MEAN[1]
            data[2 * plane + i] = (pixel and 0xFF) / brightest.toFloat() - MEAN[2]
        }
        return ByteBuffer.allocateDirect(data.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            rewind()
        }
    }

    /** Stretches the model output to the full 0..255 range, which also covers exports without a final sigmoid. */
    private fun normalized(output: FloatBuffer): ByteArray {
        val count = SIDE * SIDE
        val values = FloatArray(count)
        output.rewind()
        output.get(values, 0, count)
        var low = Float.MAX_VALUE
        var high = -Float.MAX_VALUE
        for (value in values) {
            if (value < low) low = value
            if (value > high) high = value
        }
        val range = (high - low).takeIf { it > MIN_RANGE } ?: return ByteArray(count)
        return ByteArray(count) { (((values[it] - low) / range) * 255f + 0.5f).toInt().coerceIn(0, 255).toByte() }
    }

    private companion object {
        const val SIDE = 1024
        const val CHANNELS = 3
        const val THREADS = 4
        const val MIN_RANGE = 1e-6f
        val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    }
}
