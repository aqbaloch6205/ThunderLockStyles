package com.thunder.lockstyles.data.repository

import android.graphics.Bitmap
import com.thunder.lockstyles.core.Work
import com.thunder.lockstyles.data.source.ScreenBridge
import com.thunder.lockstyles.data.source.ScreenSnapshots
import com.thunder.lockstyles.domain.model.SavedScreen
import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.domain.repository.SavedScreenRepository
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The saved lock screens, in one place for the Screens page and the editor ("Save as new screen").
 *
 * Every change goes through one lock, so the page and the editor never write over each other. Reading and writing the
 * list, composing a clock and decoding pictures all run on [Work] threads, never on the UI thread.
 * The screen in use mirrors the live clock and wallpaper; every screen also keeps its own wallpaper picture
 * ([ScreenSnapshots]), so it never depends on a wallpaper key that can go stale.
 */
class ScreenLibrary(
    private val repository: SavedScreenRepository,
    private val bridge: ScreenBridge,
    private val wallpapers: WallpaperLibraryRepository,
    private val snapshots: ScreenSnapshots
) {
    data class State(val screens: List<SavedScreen> = emptyList(), val activeId: Long = -1L, val loaded: Boolean = false)

    private val mutable = MutableStateFlow(State())
    val state: StateFlow<State> = mutable

    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob())
    @Volatile
    private var entryCache: List<WallpaperEntry>? = null

    suspend fun ensureLoaded() = lock.withLock { loadLocked() }

    private suspend fun loadLocked() {
        if (mutable.value.loaded) return
        val (list, active) = withContext(Work.interactive) { repository.load() to repository.activeId() }
        mutable.value = State(list, active, true)
    }

    private suspend fun commitLocked(list: List<SavedScreen>, active: Long) {
        mutable.value = State(list, active, true)
        withContext(Work.interactive) { repository.save(list, active) }
    }

    private fun newId(list: List<SavedScreen>): Long = (list.maxOfOrNull { it.id } ?: 0L) + 1L

    /** With no screens yet, the live clock and wallpaper become the first one. Nothing is saved over a screen by itself. */
    suspend fun ensureFirst() {
        lock.withLock { loadLocked() }
        if (mutable.value.screens.isNotEmpty()) return
        saveActive()
    }

    /** "Save screen": the live clock and wallpaper are written into the screen in use (a new one when there is none). */
    suspend fun saveActive(): Long? {
        val json = withContext(Work.compute) { bridge.export() } ?: return null
        wallpapers.syncWithStyles()
        val key = wallpapers.refreshKey()
        val picture = livePicture()
        return lock.withLock {
            loadLocked()
            val current = mutable.value
            val list = current.screens.toMutableList()
            val index = list.indexOfFirst { it.id == current.activeId }
            val id: Long
            if (index >= 0) {
                id = list[index].id
                list[index] = list[index].copy(json = json, wallKey = key)
            } else {
                id = newId(list)
                list.add(0, SavedScreen(id, json, key))
            }
            picture?.let { snapshots.write(id, it) }
            commitLocked(list, id)
            id
        }
    }

    /** Keeps the live clock and wallpaper as a new screen that becomes the screen in use; the one that was in use stays as it was. */
    suspend fun saveAsNew(): Long? {
        val json = withContext(Work.compute) { bridge.export() } ?: return null
        wallpapers.syncWithStyles()
        val key = wallpapers.refreshKey()
        val picture = livePicture()
        return lock.withLock {
            loadLocked()
            val current = mutable.value
            val list = current.screens.toMutableList()
            val id = newId(list)
            val at = list.indexOfFirst { it.id == current.activeId }.let { if (it < 0) list.size else it + 1 }
            list.add(at, SavedScreen(id, json, key))
            picture?.let { snapshots.write(id, it) }
            commitLocked(list, id)
            id
        }
    }

    /** A new screen that starts as a copy of [from], on its own wallpaper. */
    suspend fun add(from: Long): SavedScreen? = lock.withLock {
        loadLocked()
        val list = mutable.value.screens.toMutableList()
        val index = list.indexOfFirst { it.id == from }.let { if (it < 0) list.lastIndex else it }
        val source = list.getOrNull(index) ?: return@withLock null
        val copy = source.copy(id = newId(list))
        snapshots.copy(source.id, copy.id)
        list.add(index + 1, copy)
        commitLocked(list, mutable.value.activeId)
        copy
    }

    /** Removes a screen; returns the screen that takes its place when it was the one in use. */
    suspend fun remove(id: Long): SavedScreen? = lock.withLock {
        loadLocked()
        val current = mutable.value
        if (current.screens.size <= 1) return@withLock null
        val list = current.screens.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return@withLock null
        list.removeAt(index)
        snapshots.delete(id)
        val next = if (id == current.activeId) list[index.coerceAtMost(list.lastIndex)] else null
        commitLocked(list, next?.id ?: current.activeId)
        next
    }

    /** The card shows "In use" at once; the choice is written in the background. */
    fun setActive(id: Long) {
        mutable.update { it.copy(activeId = id) }
        scope.launch(Work.background) {
            lock.withLock {
                val s = mutable.value
                withContext(Work.interactive) { repository.save(s.screens, s.activeId) }
            }
        }
    }

    fun screen(id: Long): SavedScreen? = mutable.value.screens.firstOrNull { it.id == id }

    /** Where a screen's wallpaper comes from: the library picture, else the screen's own snapshot. */
    suspend fun entryOf(screen: SavedScreen): WallpaperEntry? {
        if (!screen.wallKey.startsWith("screen:") && !screen.wallKey.startsWith("id:")) {
            lookup(screen.wallKey)?.let { return it }
        }
        if (!snapshots.exists(screen.id)) return null
        return WallpaperEntry("screen:${screen.id}", "Screens", screen.id.toString(), snapshots.file(screen.id).path, null)
    }

    suspend fun picture(screen: SavedScreen, dark: Boolean, width: Int): Bitmap? =
        entryOf(screen)?.let { wallpapers.thumbnail(it, dark, width) }

    /** Decodes the small pictures of every screen (light and dark) so the cards and a theme change are instant. */
    suspend fun warm(width: Int) {
        val screens = mutable.value.screens
        Work.forEachLimited(screens, limit = 2) { screen ->
            val entry = entryOf(screen) ?: return@forEachLimited
            wallpapers.thumbnail(entry, true, width)
            wallpapers.thumbnail(entry, false, width)
        }
    }

    private suspend fun lookup(key: String): WallpaperEntry? {
        entryCache?.firstOrNull { it.key == key }?.let { return it }
        // a photo may have been added since the list was read
        val fresh = withContext(Work.interactive) { wallpapers.entries() }
        entryCache = fresh
        return fresh.firstOrNull { it.key == key }
    }

    private suspend fun snapshotLive(id: Long) {
        livePicture()?.let { snapshots.write(id, it) }
    }

    /** The wallpaper that is on now, scaled down to a card sized picture. */
    private suspend fun livePicture(): Bitmap? {
        val key = wallpapers.currentKey.value
        val entry = if (key.startsWith("id:") || key.startsWith("screen:")) null else lookup(key)
        val dark = wallpapers.appliedDark() ?: false
        val picture = if (entry != null) wallpapers.thumbnail(entry, dark, SNAPSHOT_PIXELS) else wallpapers.currentPicture()
        return picture?.let { scaled(it) }
    }

    private fun scaled(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= SNAPSHOT_LONGEST) return bitmap
        val f = SNAPSHOT_LONGEST.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt().coerceAtLeast(1), (bitmap.height * f).toInt().coerceAtLeast(1), true)
    }

    private companion object {
        const val SNAPSHOT_PIXELS = 720
        const val SNAPSHOT_LONGEST = 2560
    }
}
