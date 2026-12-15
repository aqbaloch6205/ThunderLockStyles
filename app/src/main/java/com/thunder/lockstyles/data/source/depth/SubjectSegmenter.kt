package com.thunder.lockstyles.data.source.depth

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.thunder.lockstyles.domain.model.DepthModelState
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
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
 * The model file (~170 MB) is not in the APK. It is looked up in this order:
 *  1. /system_ext/etc/thunder/depth/isnet.onnx (or /product/etc/...), for ROMs that ship it next to the app
 *  2. the app's no-backup files, downloaded once on first use (resumable, MD5 checked)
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
            withContext(Dispatchers.IO) { modelFile() } != null -> DepthModelState.READY
            else -> DepthModelState.MISSING
        }
    }

    /** The raw subject mask of [bitmap] at the bitmap's own size, or null when the model is missing or fails. */
    suspend fun mask(bitmap: Bitmap): RawMask? = withContext(Dispatchers.Default) {
        if (broken) return@withContext null
        try {
            val model = withContext(Dispatchers.IO) { modelFile() ?: download() }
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

    private fun downloaded() = File(File(context.noBackupFilesDir, MODEL_DIR), MODEL_NAME)

    private fun modelFile(): File? = systemModel() ?: downloaded().takeIf { it.isFile && it.length() > 0 }

    /** Fetches the model once. Resumes a partial file, and keeps only a file whose MD5 matches. Null on any failure. */
    private suspend fun download(): File? {
        stateFlow.value = DepthModelState.DOWNLOADING
        val target = downloaded()
        val directory = target.parentFile ?: return null
        val partial = File(directory, "$MODEL_NAME.part")
        val job = currentCoroutineContext()[Job]
        return try {
            directory.mkdirs()
            val have = if (partial.isFile) partial.length() else 0L
            val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                if (have > 0) setRequestProperty("Range", "bytes=$have-")
            }
            try {
                val resumed = connection.responseCode == HttpURLConnection.HTTP_PARTIAL
                if (connection.responseCode != HttpURLConnection.HTTP_OK && !resumed) error("HTTP ${connection.responseCode}")
                connection.inputStream.use { input ->
                    FileOutputStream(partial, resumed).use { output ->
                        val buffer = ByteArray(BUFFER)
                        while (true) {
                            if (job?.isActive == false) throw CancellationException("download cancelled")
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            if (md5(partial) != MODEL_MD5) {
                partial.delete()
                error("checksum mismatch")
            }
            if (!partial.renameTo(target)) error("cannot move the model into place")
            target
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null // network or disk trouble: the partial file stays so the next try resumes
        }
    }

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val MODEL_DIR = "depth"
        const val MODEL_NAME = "isnet.onnx"
        const val MODEL_URL = "https://github.com/danielgatis/rembg/releases/download/v0.0.0/isnet-general-use.onnx"
        const val MODEL_MD5 = "fc16ebd8b0c10d971d3513d564d01e29"
        const val TIMEOUT_MS = 30_000
        const val BUFFER = 64 * 1024
        val SYSTEM_MODELS = listOf("/system_ext/etc/thunder/depth/isnet.onnx", "/product/etc/thunder/depth/isnet.onnx")
        const val SIDE = 1024
        const val CHANNELS = 3
        const val THREADS = 4
        const val MIN_RANGE = 1e-6f
        val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    }
}
