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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The Screens page (same idea as the Lock screen page in Thunder Styles): a list of lock screens, each made on a
 * wallpaper. The screen that is in use always mirrors the live clock and wallpaper, so edits made in the editor or on the
 * Clock / Wallpapers tabs show up here.
 */
private const val CARD_PIXELS = 720
private const val ADD_ANIMATION_MS = 380L
private const val WALLPAPER_DELAY_MS = 280L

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

    private val activation = Mutex()
    private var added = -1L

    private var entryCache: List<com.thunder.lockstyles.domain.model.WallpaperEntry>? = null

    init {
        viewModelScope.launch {
            list += repository.load()
            active = repository.activeId()
            syncActive()
            publish(loaded = true)
            // small pictures of every screen's wallpaper (light and dark) are decoded ahead so the cards and a theme change are
            // instant; the full size pictures (heavy) only for the screen in use, the others when they are swiped to
            val entries = entryCache ?: wallpapers.entries().also { entryCache = it }
            list.map { it.wallKey }.distinct().forEach { key ->
                entries.firstOrNull { it.key == key }?.let { entry ->
                    wallpapers.thumbnail(entry, true, CARD_PIXELS)
                    wallpapers.thumbnail(entry, false, CARD_PIXELS)
                }
            }
            list.firstOrNull { it.id == active }?.let { screen -> entries.firstOrNull { it.key == screen.wallKey }?.let(wallpapers::prefetch) }
        }
    }

    /** A card was swiped to: its wallpaper is decoded in the background so using it needs no decode. */
    fun onPageSettled(id: Long) {
        val screen = list.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { entryOf(screen.wallKey)?.let(wallpapers::prefetch) }
    }

    /** The screen in use takes the live clock and the current wallpaper. With no screens yet, the live one becomes the first. */
    private suspend fun syncActive() {
        val json = withContext(Dispatchers.Default) { bridge.export() } ?: return
        val key = stableKey()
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

    /** A wallpaper set outside the app cannot be brought back by key, so it is kept as a Gallery picture first. */
    private suspend fun stableKey(): String {
        val key = wallpapers.refreshKey()
        if (!key.startsWith("id:")) return key
        return wallpapers.saveCurrent()?.also { entryCache = null }?.key ?: key
    }

    private fun newId(): Long = (list.maxOfOrNull { it.id } ?: 0L) + 1L

    private fun persist() = repository.save(list, active)

    private fun publish(loaded: Boolean = true) {
        state.value = ScreensUiState(
            items = list.map { ScreenItem(it, faceOf(it)) },
            activeId = active,
            loaded = loaded,
            currentKey = wallpapers.currentKey.value,
            addedId = added
        )
    }

    private fun faceOf(screen: SavedScreen) = faceCache[screen.id]?.takeIf { it.first == screen.json }?.second
        ?: runCatching { JSONObject(screen.json).optString("face").takeIf { it.isNotEmpty() }?.let(ClockFaceJsonMapper::fromJson) }
            .getOrNull()
            .also { faceCache[screen.id] = screen.json to it }

    /** Puts a screen on the lock screen and the home screen: its wallpaper first, then its clock and layout. */
    private suspend fun activate(screen: SavedScreen, dark: Boolean) = activation.withLock {
        // composing the clock is the heavy part: off the UI thread (this also holds back wallpaper binding)
        withContext(Dispatchers.Default) { bridge.apply(screen.json) }
        val entry = entryOf(screen.wallKey)
        val root = runCatching { JSONObject(screen.json) }.getOrNull()
        if (root != null) {
            val composition = CompositionJsonMapper.fromJson(root.optString("composition").ifEmpty { null })
            wallpapers.bind(entry?.key ?: wallpapers.refreshKey(), WallpaperScreen(root.optInt("style"), composition))
        }
        active = screen.id
        persist()
        // the wallpaper goes last: setting it makes the system rebuild its colours and the launcher, so it waits for the
        // card animation to finish, and it is skipped when that wallpaper is already on
        if (entry != null) {
            if (wallpapers.currentKey.value != entry.key) delay(WALLPAPER_DELAY_MS)
            wallpapers.setWallpaper(entry, dark)
        }
    }

    fun onUse(id: Long, dark: Boolean) {
        val screen = list.firstOrNull { it.id == id } ?: return
        if (id == active) return
        // the card shows "In use" at once; the clock, layout and wallpaper are applied in the background
        active = id
        publish()
        viewModelScope.launch { activate(screen, dark) }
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
        viewModelScope.launch {
            // a new screen is made on the wallpaper that is current now (not on the one of the screen in view)
            val copy = source.copy(id = newId(), wallKey = stableKey())
            list += copy
            persist()
            added = copy.id
            publish()
            // the new card animates in before the editor takes over
            delay(ADD_ANIMATION_MS)
            added = -1L
            onCustomise(copy.id, dark, opened)
        }
    }

    fun onDelete(id: Long, dark: Boolean) {
        if (list.size <= 1) return
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        list.removeAt(index)
        faceCache.remove(id)
        // when the screen in use is deleted the one that takes its place shows "In use" at once
        val next = if (id == active) list[index.coerceAtMost(list.lastIndex)] else null
        if (next != null) active = next.id
        publish()
        viewModelScope.launch {
            if (next != null) activate(next, dark) else persist()
            publish()
        }
    }

    private suspend fun entryOf(key: String) =
        (entryCache ?: wallpapers.entries().also { entryCache = it }).firstOrNull { it.key == key }

    suspend fun wallpaper(key: String, dark: Boolean, width: Int): Bitmap? {
        val entry = entryOf(key) ?: return null
        return wallpapers.thumbnail(entry, dark, width)
    }
}
