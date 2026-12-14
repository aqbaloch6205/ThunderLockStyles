package com.thunder.lockstyles.data.source.depth

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.edit
import com.thunder.lockstyles.data.source.PrefKeys
import com.thunder.lockstyles.data.source.WallpaperContract
import com.thunder.lockstyles.data.source.RemoteLinkSource
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DepthStore(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PrefKeys.GROUP, Context.MODE_PRIVATE)
    private val preview = File(context.filesDir, PREVIEW_FILE)
    private val settingsState = MutableStateFlow(
        DepthSettings(
            prefs.getBoolean(PrefKeys.DEPTH_ENABLED, false),
            prefs.getFloat(PrefKeys.DEPTH_OPACITY, 1f),
            prefs.getBoolean(PrefKeys.DEPTH_WIDGETS_FRONT, true)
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
    }

    fun loadPreview() {
        if (subjectState.value == null && preview.isFile) subjectState.value = BitmapFactory.decodeFile(preview.path)
        if (subjectState.value != null && settingsState.value.enabled) statusState.value = DepthStatus.READY
    }

    fun clear() {
        preview.delete()
        subjectState.value = null
        prefs.edit { remove(PrefKeys.DEPTH_KEY) }
        RemoteLinkSource.deleteFile(WallpaperContract.DEPTH_FILE)
        RemoteLinkSource.edit { it.remove(PrefKeys.DEPTH_STAMP) }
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

    fun save(key: String, previewSubject: Bitmap, lockSubject: Bitmap?) {
        preview.outputStream().use { previewSubject.compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) }
        subjectState.value = previewSubject
        statusState.value = DepthStatus.READY
        val written = lockSubject != null && RemoteLinkSource.writeFile(WallpaperContract.DEPTH_FILE) {
            lockSubject.compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it)
        }
        prefs.edit { putString(PrefKeys.DEPTH_KEY, key) }
        RemoteLinkSource.edit {
            if (written) it.putLong(PrefKeys.DEPTH_STAMP, System.currentTimeMillis()) else it.remove(PrefKeys.DEPTH_STAMP)
        }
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
        const val FULL_QUALITY = 100
    }
}
