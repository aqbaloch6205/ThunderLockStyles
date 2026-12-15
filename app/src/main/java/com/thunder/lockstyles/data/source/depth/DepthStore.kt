package com.thunder.lockstyles.data.source.depth

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.PorterDuffXfermode
import android.graphics.PorterDuff
import android.graphics.Paint
import android.graphics.Canvas
import android.graphics.BitmapFactory
import androidx.core.content.edit
import com.thunder.lockstyles.data.source.PrefKeys
import com.thunder.lockstyles.data.source.WallpaperContract
import com.thunder.lockstyles.data.source.RemoteLinkSource
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.asStateFlow

class DepthStore(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PrefKeys.GROUP, Context.MODE_PRIVATE)
    private val preview = File(context.filesDir, PREVIEW_FILE)
    private val maskFile = File(context.filesDir, MASK_FILE)
    private val lockRaw = File(context.filesDir, LOCK_RAW_FILE)
    private val clears = HashMap<String, RectF>()
    private var lockBitmap: Bitmap? = null
    private val settingsState = MutableStateFlow(
        DepthSettings(
            prefs.getBoolean(PrefKeys.DEPTH_ENABLED, false),
            prefs.getFloat(PrefKeys.DEPTH_OPACITY, 1f),
            prefs.getBoolean(PrefKeys.DEPTH_WIDGETS_FRONT, true),
            CutoutSettings(
                prefs.getFloat(PrefKeys.DEPTH_SENSITIVITY, CutoutSettings.DEFAULT_SENSITIVITY),
                prefs.getFloat(PrefKeys.DEPTH_EDGE, CutoutSettings.DEFAULT_EDGE),
                prefs.getFloat(PrefKeys.DEPTH_SOFTNESS, CutoutSettings.DEFAULT_SOFTNESS)
            ).coerced()
        )
    )
    private val subjectState = MutableStateFlow<Bitmap?>(null)
    private val statusState = MutableStateFlow(if (settingsState.value.enabled) DepthStatus.WAITING else DepthStatus.OFF)

    val status: StateFlow<DepthStatus> = statusState.asStateFlow()

    val settings: StateFlow<DepthSettings> = settingsState.asStateFlow()
    val subject: StateFlow<Bitmap?> = subjectState.asStateFlow()

    val key: String?
        get() = prefs.getString(PrefKeys.DEPTH_KEY, null)

    init {
        RemoteLinkSource.addBindListener { pushSettings() }
        ClockClear.sink = this
    }

    fun loadPreview() {
        if (subjectState.value == null && preview.isFile) subjectState.value = BitmapFactory.decodeFile(preview.path)
        if (subjectState.value != null && settingsState.value.enabled) statusState.value = DepthStatus.READY
    }

    fun clear() {
        preview.delete()
        maskFile.delete()
        forgetLock()
        subjectState.value = null
        prefs.edit { remove(PrefKeys.DEPTH_KEY) }
        RemoteLinkSource.deleteFile(WallpaperContract.DEPTH_FILE)
        RemoteLinkSource.edit { it.remove(PrefKeys.DEPTH_STAMP) }
    }

    /** Drops the shown cutout but keeps the cached model mask, so changing the controls can bring a subject back. */
    fun clearSubject() {
        preview.delete()
        forgetLock()
        subjectState.value = null
        prefs.edit { remove(PrefKeys.DEPTH_KEY) }
        RemoteLinkSource.deleteFile(WallpaperContract.DEPTH_FILE)
        RemoteLinkSource.edit { it.remove(PrefKeys.DEPTH_STAMP) }
    }

    private fun forgetLock() {
        synchronized(clears) {
            lockBitmap = null
            lockRaw.delete()
        }
    }

    fun setStatus(status: DepthStatus) {
        statusState.value = if (settingsState.value.enabled) status else DepthStatus.OFF
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(PrefKeys.DEPTH_ENABLED, enabled) }
        settingsState.value = settingsState.value.copy(enabled = enabled)
        statusState.value = when {
            !enabled -> DepthStatus.OFF
            subjectState.value != null -> DepthStatus.READY
            else -> DepthStatus.WAITING
        }
        pushSettings()
    }

    fun setOpacity(opacity: Float) {
        val value = opacity.coerceIn(0f, 1f)
        prefs.edit { putFloat(PrefKeys.DEPTH_OPACITY, value) }
        settingsState.value = settingsState.value.copy(opacity = value)
        pushSettings()
    }

    fun setWidgetsFront(front: Boolean) {
        prefs.edit { putBoolean(PrefKeys.DEPTH_WIDGETS_FRONT, front) }
        settingsState.value = settingsState.value.copy(widgetsFront = front)
        pushSettings()
    }

    fun setCutout(cutout: CutoutSettings) {
        val value = cutout.coerced()
        prefs.edit {
            putFloat(PrefKeys.DEPTH_SENSITIVITY, value.sensitivity)
            putFloat(PrefKeys.DEPTH_EDGE, value.edge)
            putFloat(PrefKeys.DEPTH_SOFTNESS, value.softness)
        }
        settingsState.value = settingsState.value.copy(cutout = value)
    }

    /** The model output is kept so the cutout controls can re-shape it without running the model again. */
    fun saveMask(key: String, mask: RawMask) {
        runCatching {
            DataOutputStream(GZIPOutputStream(maskFile.outputStream().buffered())).use {
                it.writeUTF(key)
                it.writeInt(mask.width)
                it.writeInt(mask.height)
                it.write(mask.bytes)
            }
        }.onFailure { maskFile.delete() }
    }

    fun loadMask(key: String): RawMask? {
        if (!maskFile.isFile) return null
        return runCatching {
            DataInputStream(GZIPInputStream(maskFile.inputStream().buffered())).use {
                if (it.readUTF() != key) return null
                val width = it.readInt()
                val height = it.readInt()
                val bytes = ByteArray(width * height)
                it.readFully(bytes)
                RawMask(width, height, bytes)
            }
        }.getOrNull()
    }

    fun save(key: String, previewSubject: Bitmap, lockSubject: Bitmap?, scale: Float = 1f) {
        preview.outputStream().use { previewSubject.compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) }
        subjectState.value = previewSubject
        statusState.value = DepthStatus.READY
        synchronized(clears) {
            lockBitmap = lockSubject
            if (lockSubject != null) {
                runCatching { lockRaw.outputStream().use { lockSubject.compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) } }
                prefs.edit { putFloat(LOCK_SCALE, scale) }
            } else {
                lockRaw.delete()
            }
            val written = lockSubject != null && writeLock(lockSubject, scale)
            prefs.edit { putString(PrefKeys.DEPTH_KEY, key) }
            stamp(written)
        }
    }

    /** The preview decided where the clock stays in front of the subject (null = nowhere) for this clock size. */
    fun setClockClear(mode: String, area: RectF?) {
        thread(name = "clock-clear") {
            synchronized(clears) {
                val before = clears[mode]
                if (area == null) clears.remove(mode) else clears[mode] = RectF(area)
                if (before == area) return@synchronized
                if (subjectState.value == null || !settingsState.value.enabled) return@synchronized
                val raw = lockBitmap ?: runCatching { BitmapFactory.decodeFile(lockRaw.path) }.getOrNull() ?: return@synchronized
                lockBitmap = raw
                stamp(writeLock(raw, prefs.getFloat(LOCK_SCALE, 1f)))
            }
        }
    }

    private fun stamp(written: Boolean) {
        RemoteLinkSource.edit {
            if (written) it.putLong(PrefKeys.DEPTH_STAMP, System.currentTimeMillis()) else it.remove(PrefKeys.DEPTH_STAMP)
        }
    }

    /** Writes the subject for the lockscreen, with the areas where the clock stays in front cleared. */
    private fun writeLock(raw: Bitmap, scale: Float): Boolean {
        val output = if (clears.isEmpty()) raw else cleared(raw, scale)
        val ok = RemoteLinkSource.writeFile(WallpaperContract.DEPTH_FILE) { output.compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) }
        if (output !== raw) output.recycle()
        return ok
    }

    private fun cleared(raw: Bitmap, scale: Float): Bitmap {
        val output = raw.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        val zoom = if (scale > 1f) scale else 1f
        // screen fraction -> position in the subject picture (the lockscreen zooms it around the centre)
        fun u(fraction: Float) = 0.5f + (fraction - 0.5f) / zoom
        for (area in clears.values) {
            canvas.drawRect(
                u(area.left) * output.width, u(area.top) * output.height,
                u(area.right) * output.width, u(area.bottom) * output.height, paint
            )
        }
        return output
    }

    private fun pushSettings() {
        val settings = settingsState.value
        RemoteLinkSource.edit {
            it.putBoolean(PrefKeys.DEPTH_ENABLED, settings.enabled)
            it.putFloat(PrefKeys.DEPTH_OPACITY, settings.opacity)
            it.putBoolean(PrefKeys.DEPTH_WIDGETS_FRONT, settings.widgetsFront)
        }
    }

    private companion object {
        const val PREVIEW_FILE = "depth_preview.png"
        const val MASK_FILE = "depth_mask.bin"
        const val LOCK_RAW_FILE = "depth_lock_raw.png"
        const val LOCK_SCALE = "depth_lock_scale"
        const val FULL_QUALITY = 100
    }
}
