package com.thunder.lockstyles.ui.screens

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thunder.lockstyles.data.mapper.ClockFaceJsonMapper
import com.thunder.lockstyles.data.mapper.CompositionJsonMapper
import com.thunder.lockstyles.data.source.ScreenBridge
import com.thunder.lockstyles.domain.model.SavedScreen
import com.thunder.lockstyles.domain.model.WallpaperScreen
import com.thunder.lockstyles.domain.repository.SavedScreenRepository
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import com.thunder.lockstyles.domain.usecase.PendingEdit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The Screens page (same idea as the Lock screen page in Thunder Styles): a list of lock screens, each made on a
 * wallpaper. The screen that is in use always mirrors the live clock and wallpaper, so edits made in the editor or on the
 * Clock / Wallpapers tabs show up here.
 */
class ScreensViewModel(
    private val repository: SavedScreenRepository,
    private val bridge: ScreenBridge,
    private val wallpapers: WallpaperLibraryRepository,
    private val pendingEdit: PendingEdit
) : ViewModel() {

    private val list = ArrayList<SavedScreen>()
    private var active = -1L
    private val state = MutableStateFlow(ScreensUiState())
    val uiState: StateFlow<ScreensUiState> = state

    private val faceCache = HashMap<Long, Pair<String, com.thunder.lockstyles.domain.model.ClockFace?>>()

    init {
        viewModelScope.launch {
            list += repository.load()
            active = repository.activeId()
            syncActive()
            publish(loaded = true)
        }
    }

    /** The screen in use takes the live clock and the current wallpaper. With no screens yet, the live one becomes the first. */
    private suspend fun syncActive() {
        val json = bridge.export() ?: return
        val key = wallpapers.refreshKey()
        val index = list.indexOfFirst { it.id == active }
        if (index >= 0) {
            list[index] = list[index].copy(json = json, wallKey = key)
        } else {
            val first = SavedScreen(newId(), json, key)
            list.add(0, first)
            active = first.id
        }
        persist()
    }

    private fun newId(): Long = (list.maxOfOrNull { it.id } ?: 0L) + 1L

    private fun persist() = repository.save(list, active)

    private fun publish(loaded: Boolean = true) {
        state.value = ScreensUiState(
            items = list.map { ScreenItem(it, faceOf(it)) },
            activeId = active,
            loaded = loaded,
            currentKey = wallpapers.currentKey.value
        )
    }

    private fun faceOf(screen: SavedScreen) = faceCache[screen.id]?.takeIf { it.first == screen.json }?.second
        ?: runCatching { JSONObject(screen.json).optString("face").takeIf { it.isNotEmpty() }?.let(ClockFaceJsonMapper::fromJson) }
            .getOrNull()
            .also { faceCache[screen.id] = screen.json to it }

    /** Puts a screen on the lock screen and the home screen: its wallpaper first, then its clock and layout. */
    private suspend fun activate(screen: SavedScreen, dark: Boolean) {
        bridge.apply(screen.json) // also holds back wallpaper binding while the wallpaper changes
        wallpapers.entries().firstOrNull { it.key == screen.wallKey }?.let { wallpapers.setWallpaper(it, dark) }
        val root = runCatching { JSONObject(screen.json) }.getOrNull()
        if (root != null) {
            val composition = CompositionJsonMapper.fromJson(root.optString("composition").ifEmpty { null })
            wallpapers.bind(wallpapers.refreshKey(), WallpaperScreen(root.optInt("style"), composition))
        }
        active = screen.id
        persist()
    }

    fun onUse(id: Long, dark: Boolean) {
        val screen = list.firstOrNull { it.id == id } ?: return
        if (id == active) return
        viewModelScope.launch {
            activate(screen, dark)
            publish()
        }
    }

    /** Opens the editor on a screen: it becomes the live one first, then the Home page takes the request. */
    fun onCustomise(id: Long, dark: Boolean, opened: () -> Unit) {
        val screen = list.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            if (id != active) activate(screen, dark)
            pendingEdit.request()
            opened()
        }
    }

    /** A new screen starts as a copy of the one in view, on the same wallpaper, and goes straight to the editor. */
    fun onAdd(from: Long, dark: Boolean, opened: () -> Unit) {
        val source = list.firstOrNull { it.id == from } ?: list.lastOrNull() ?: return
        val copy = source.copy(id = newId())
        list += copy
        persist()
        publish()
        onCustomise(copy.id, dark, opened)
    }

    fun onDelete(id: Long, dark: Boolean) {
        if (list.size <= 1) return
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        list.removeAt(index)
        faceCache.remove(id)
        viewModelScope.launch {
            if (id == active) activate(list[index.coerceAtMost(list.lastIndex)], dark) else persist()
            publish()
        }
    }

    suspend fun wallpaper(key: String, dark: Boolean, width: Int): Bitmap? {
        val entry = wallpapers.entries().firstOrNull { it.key == key } ?: return null
        return wallpapers.thumbnail(entry, dark, width)
    }
}
