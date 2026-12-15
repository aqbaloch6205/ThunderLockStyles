package com.thunder.lockstyles.ui.screens

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thunder.lockstyles.core.Work
import com.thunder.lockstyles.data.mapper.ClockFaceJsonMapper
import com.thunder.lockstyles.data.mapper.CompositionJsonMapper
import com.thunder.lockstyles.data.repository.ScreenLibrary
import com.thunder.lockstyles.data.source.ScreenBridge
import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.SavedScreen
import com.thunder.lockstyles.domain.model.WallpaperScreen
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import com.thunder.lockstyles.domain.usecase.PendingEdit
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The Screens page: a list of lock screens, each with its own wallpaper. The screen in use mirrors the live clock and
 * wallpaper. The list lives in [ScreenLibrary] (shared with the editor's "Save as new screen"); this class only drives the
 * page: it parses faces and decodes pictures on worker threads and applies a screen in parts that run together.
 */
private const val CARD_PIXELS = 720
private const val ADD_ANIMATION_MS = 380L
private const val WALLPAPER_DELAY_MS = 280L
private const val MIN_BUSY_MS = 600L

class ScreensViewModel(
    private val library: ScreenLibrary,
    private val bridge: ScreenBridge,
    private val wallpapers: WallpaperLibraryRepository,
    private val pendingEdit: PendingEdit
) : ViewModel() {

    private val added = MutableStateFlow(-1L)
    private val busy = MutableStateFlow(false)
    private val faceCache = ConcurrentHashMap<Long, Pair<String, ClockFace?>>()
    private val activation = Mutex()

    val uiState: StateFlow<ScreensUiState> = combine(library.state, added, wallpapers.currentKey, busy) { s, addedId, key, working ->
        ScreensUiState(
            items = s.screens.map { ScreenItem(it, faceOf(it)) },
            activeId = s.activeId,
            loaded = s.loaded,
            currentKey = key,
            addedId = addedId,
            busy = working
        )
    }
        .flowOn(Work.compute)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ScreensUiState())

    init {
        viewModelScope.launch {
            // the saved list shows first (read on a worker thread); nothing is written over a screen until Save screen is used
            library.ensureLoaded()
            wallpapers.syncWithStyles()
            library.ensureFirst()
            // small pictures of every screen (light and dark) are decoded ahead, two at a time on the background threads
            library.warm(CARD_PIXELS)
            library.screen(library.state.value.activeId)?.let { screen -> library.entryOf(screen)?.let(wallpapers::prefetch) }
        }
    }

    /** A card was swiped to: its wallpaper is decoded in the background, so using it needs no decode. */
    fun onPageSettled(id: Long) {
        val screen = library.screen(id) ?: return
        viewModelScope.launch { library.entryOf(screen)?.let(wallpapers::prefetch) }
    }

    private fun faceOf(screen: SavedScreen): ClockFace? {
        faceCache[screen.id]?.takeIf { it.first == screen.json }?.let { return it.second }
        val face = runCatching {
            JSONObject(screen.json).optString("face").takeIf { it.isNotEmpty() }?.let(ClockFaceJsonMapper::fromJson)
        }.getOrNull()
        faceCache[screen.id] = screen.json to face
        return face
    }

    /**
     * Puts a screen on the lock screen and the home screen. The clock is composed while the wallpaper is looked up and its
     * pictures are decoded (two jobs at once); the wallpaper is set last, because setting it makes the system rebuild its
     * colours and the launcher.
     */
    private suspend fun activate(screen: SavedScreen, dark: Boolean) = activation.withLock {
        busy.value = true
        val started = SystemClock.uptimeMillis()
        try {
            applyScreen(screen, dark)
            wallpapers.awaitApplied()
            // the progress stays up a moment: the system rebuilds its colours and the launcher meanwhile, so the person sees
            // work being done instead of a stutter
            delay((MIN_BUSY_MS - (SystemClock.uptimeMillis() - started)).coerceAtLeast(0L))
        } finally {
            busy.value = false
        }
    }

    private suspend fun applyScreen(screen: SavedScreen, dark: Boolean) {
        val (_, entry) = Work.both(
            first = { bridge.apply(screen.json) },
            second = { library.entryOf(screen)?.also(wallpapers::prefetch) }
        )
        withContext(Work.compute) {
            val root = runCatching { JSONObject(screen.json) }.getOrNull()
            if (root != null) {
                val composition = CompositionJsonMapper.fromJson(root.optString("composition").ifEmpty { null })
                wallpapers.bind(entry?.key ?: wallpapers.refreshKey(), WallpaperScreen(root.optInt("style"), composition))
            }
        }
        library.setActive(screen.id)
        if (entry != null && !alreadyOn(screen)) {
            if (wallpapers.currentKey.value != entry.key) delay(WALLPAPER_DELAY_MS)
            wallpapers.setWallpaper(entry, dark)
        }
    }

    /** The screen's own wallpaper is the one that is on already (a picture the app cannot name again must not be set twice). */
    private fun alreadyOn(screen: SavedScreen): Boolean {
        val live = wallpapers.refreshKey()
        val own = screen.wallKey
        if (own != live) return false
        return !own.startsWith("screen:") || own == "screen:${screen.id}"
    }

    fun onUse(id: Long, dark: Boolean) {
        val screen = library.screen(id) ?: return
        if (id == library.state.value.activeId) return
        // the card shows "In use" at once; the clock, layout and wallpaper are applied in the background
        library.setActive(id)
        viewModelScope.launch { activate(screen, dark) }
    }

    /** Opens the editor on a screen: it becomes the live one first, then the Home page takes the request. */
    fun onCustomise(id: Long, dark: Boolean, opened: () -> Unit) {
        val screen = library.screen(id) ?: return
        viewModelScope.launch {
            if (id != library.state.value.activeId) activate(screen, dark)
            pendingEdit.request()
            opened()
        }
    }

    /** A new screen starts as a copy of the one in view (clock and wallpaper) and goes straight to the editor. */
    fun onAdd(from: Long, dark: Boolean, opened: () -> Unit) {
        viewModelScope.launch {
            val copy = library.add(from) ?: return@launch
            added.value = copy.id
            // the new card animates in before the editor takes over
            delay(ADD_ANIMATION_MS)
            added.value = -1L
            onCustomise(copy.id, dark, opened)
        }
    }

    fun onDelete(id: Long, dark: Boolean) {
        faceCache.remove(id)
        viewModelScope.launch {
            val next = library.remove(id)
            if (next != null) activate(next, dark)
        }
    }

    suspend fun wallpaper(screen: SavedScreen, dark: Boolean, width: Int): Bitmap? = library.picture(screen, dark, width)
}
