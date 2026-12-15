package com.thunder.lockstyles.data.source.depth

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.thunder.lockstyles.domain.model.DepthModelState
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Finds the subject of a wallpaper with IS-Net (isnet-general-use) running on ONNX Runtime inside this app.
 *
 * Nothing here goes through Google Play services, so the SELinux "dlopen failed ... Permission denied" that hit the
 * ML Kit module cannot happen: libonnxruntime.so is loaded from this app's own native library directory.
 *
 * The model file is looked up in this order:
 *  1. /system_ext/etc/thunder/depth/isnet.onnx (or /product/etc/...), for ROMs that ship it next to the app
 *  2. assets/depth/isnet.onnx inside the APK, copied once to the app's no-backup files so ONNX Runtime can map it
 */
class SubjectSegmenter(private val context: Context) {

    private val stateFlow = MutableStateFlow(DepthModelState.CHECKING)

    val state: StateFlow<DepthModelState> = stateFlow.asStateFlow()

    // After one failure to load or run the model it is left alone until the user retries, so wallpapers keep applying.
    @Volatile
    private var broken = false

    fun reset() {
        broken = false
    }

    suspend fun check() {
        stateFlow.value = when {
            broken -> DepthModelState.UNAVAILABLE
            withContext(Dispatchers.IO) { modelAvailable() } -> DepthModelState.READY
            else -> DepthModelState.MISSING
        }
    }

    /** The raw subject mask of [bitmap] at the bitmap's own size, or null when the model is missing or fails. */
    suspend fun mask(bitmap: Bitmap): RawMask? = withContext(Dispatchers.Default) {
        if (broken) return@withContext null
        try {
            val model = withContext(Dispatchers.IO) { modelFile() }
            if (model == null) {
                stateFlow.value = DepthModelState.MISSING
                return@withContext null
            }
            val result = infer(model, bitmap)
            stateFlow.value = DepthModelState.READY
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // UnsatisfiedLinkError, OrtException, OutOfMemoryError, a corrupt model file: all end up here, never in a crash.
            broken = true
            stateFlow.value = DepthModelState.UNAVAILABLE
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

    private fun systemModel(): File? = SYSTEM_MODELS.map(::File).firstOrNull { it.isFile && it.length() > 0 }

    private fun bundledTarget(): File {
        val stamp = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        return File(File(context.noBackupFilesDir, MODEL_DIR), "isnet-$stamp.onnx")
    }

    /** Cheap check for the status row: nothing is copied here. */
    private fun modelAvailable(): Boolean =
        systemModel() != null || bundledTarget().isFile || runCatching { context.assets.list(MODEL_DIR)?.contains(MODEL_NAME) == true }.getOrDefault(false)

    private fun modelFile(): File? = systemModel() ?: bundledModel()

    @Synchronized
    private fun bundledModel(): File? {
        val target = bundledTarget()
        val directory = target.parentFile ?: return null
        if (target.isFile && target.length() > 0) return target
        return runCatching {
            directory.mkdirs()
            directory.listFiles()?.forEach { it.delete() }
            val partial = File(directory, "isnet.partial")
            context.assets.open(ASSET).use { input -> partial.outputStream().use { input.copyTo(it) } }
            if (!partial.renameTo(target)) error("cannot move the model into place")
            target
        }.getOrNull()
    }

    private companion object {
        const val MODEL_DIR = "depth"
        const val MODEL_NAME = "isnet.onnx"
        const val ASSET = "$MODEL_DIR/$MODEL_NAME"
        val SYSTEM_MODELS = listOf("/system_ext/etc/thunder/depth/isnet.onnx", "/product/etc/thunder/depth/isnet.onnx")
        const val SIDE = 1024
        const val CHANNELS = 3
        const val THREADS = 4
        const val MIN_RANGE = 1e-6f
        val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    }
}
