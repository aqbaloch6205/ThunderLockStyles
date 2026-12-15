package com.thunder.lockstyles.data.repository

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.thunder.lockstyles.data.source.FrameZoom
import com.thunder.lockstyles.data.source.depth.DepthStore
import com.thunder.lockstyles.data.source.depth.Matte
import com.thunder.lockstyles.data.source.depth.RawMask
import com.thunder.lockstyles.data.source.depth.SubjectSegmenter
import com.thunder.lockstyles.domain.model.DepthModelState
import com.thunder.lockstyles.domain.model.DepthStatus
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class DepthProcessor(
    private val store: DepthStore,
    private val segmenter: SubjectSegmenter
) {

    private val lock = Mutex()

    suspend fun process(frame: Bitmap?, scale: Float, key: String? = null, force: Boolean = false) = withContext(Dispatchers.Default) {
        lock.withLock {
            if (!store.settings.value.enabled) return@withLock
            val input = frame?.let(::limited) ?: return@withLock store.setStatus(DepthStatus.WAITING)
            val frameKey = key ?: keyOf(input)
            if (!force && frameKey == store.key) {
                store.loadPreview()
                return@withLock
            }
            if (force) segmenter.reset()
            extract(input, frameKey, scale)
        }
    }

    /**
     * Shapes the cutout again after a sensitivity / edge / softness change. The model output of this wallpaper is
     * cached, so this takes a moment; only a wallpaper without a cached mask runs the model.
     */
    suspend fun reshape(frame: Bitmap?, scale: Float) = withContext(Dispatchers.Default) {
        lock.withLock {
            if (!store.settings.value.enabled) return@withLock
            val input = frame?.let(::limited) ?: return@withLock
            val frameKey = keyOf(input)
            val mask = store.loadMask(frameKey)
            if (mask == null || mask.width != input.width || mask.height != input.height) extract(input, frameKey, scale) else publish(input, frameKey, mask, scale)
        }
    }

    private suspend fun extract(input: Bitmap, frameKey: String, scale: Float) {
        store.setStatus(DepthStatus.EXTRACTING)
        val mask = segmenter.mask(input)
        if (mask != null) {
            store.saveMask(frameKey, mask)
            publish(input, frameKey, mask, scale)
            return
        }
        store.clear()
        when (segmenter.state.value) {
            DepthModelState.UNAVAILABLE, DepthModelState.MISSING -> store.setStatus(DepthStatus.UNAVAILABLE)
            else -> store.setStatus(DepthStatus.NO_SUBJECT)
        }
    }

    private fun publish(input: Bitmap, frameKey: String, mask: RawMask, scale: Float) {
        val alpha = Matte.refine(mask, store.settings.value.cutout)
        if (Matte.coverage(alpha) < MIN_COVERAGE) {
            store.clearSubject()
            store.setStatus(DepthStatus.NO_SUBJECT)
            return
        }
        val subject = cutout(input, alpha)
        store.save(frameKey, FrameZoom.zoomed(subject, scale), subject)
    }

    private fun cutout(frame: Bitmap, alpha: ByteArray): Bitmap {
        val width = frame.width
        val height = frame.height
        val pixels = IntArray(width * height)
        frame.getPixels(pixels, 0, width, 0, 0, width, height)
        for (i in pixels.indices) pixels[i] = ((alpha[i].toInt() and 0xFF) shl 24) or (pixels[i] and 0x00FFFFFF)
        return createBitmap(width, height, Bitmap.Config.ARGB_8888).also { it.setPixels(pixels, 0, width, 0, 0, width, height) }
    }

    private fun limited(bitmap: Bitmap): Bitmap {
        val source = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        val longest = max(source.width, source.height)
        if (longest <= MAX_SIDE) return source
        val ratio = MAX_SIDE.toFloat() / longest
        return source.scale((source.width * ratio).roundToInt().coerceAtLeast(1), (source.height * ratio).roundToInt().coerceAtLeast(1))
    }

    private fun keyOf(bitmap: Bitmap): String {
        val buffer = ByteBuffer.allocate(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(buffer)
        return "${bitmap.width}x${bitmap.height}:" + CRC32().apply { update(buffer.array()) }.value
    }

    private companion object {
        const val MAX_SIDE = 1600
        const val MIN_COVERAGE = 0.015f
    }
}
