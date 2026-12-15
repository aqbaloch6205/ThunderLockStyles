package com.thunder.lockstyles.data.repository

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import com.thunder.lockstyles.core.SmartLoader
import com.thunder.lockstyles.core.Work
import com.thunder.lockstyles.data.mapper.CompositionJsonMapper
import com.thunder.lockstyles.data.source.StylesBridge
import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.domain.model.WallpaperScreen
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Wallpapers of the Thunder ROM (/product/media/ThunderWallpapers/<Category>/<n>/Thunder_<n>_Light|Dark.webp)
 * and the lock screen ("screen") that belongs to each one. A screen is bound to the wallpaper that was current
 * when it was made or edited, and comes back whenever that wallpaper is applied again.
 */
class WallpaperLibraryRepositoryImpl(private val context: Context) : WallpaperLibraryRepository {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val manager get() = WallpaperManager.getInstance(context)
    // each picture is decoded once, however many cards / prefetches ask for it at the same time
    private data class ThumbKey(val path: String, val width: Int)

    private val thumbs = SmartLoader<ThumbKey, Bitmap>(THUMB_CACHE, { it.byteCount }) { key -> decodeThumb(key) }

    // decoded full size pictures of the wallpapers used lately (light and dark), so applying one again needs no decode
    private val full = SmartLoader<String, Bitmap>(FULL_CACHE, { it.byteCount }) { path -> BitmapFactory.decodeFile(path) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var applyJob: Job? = null
    @Volatile
    private var setDone: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    private val previewFlow = MutableStateFlow<Bitmap?>(null)
    private val thumbDir = File(context.cacheDir, THUMB_DIR).apply { mkdirs() }

    override val preview: StateFlow<Bitmap?> = previewFlow

    private val stagedFlow = MutableStateFlow<WallpaperEntry?>(null)
    @Volatile
    private var stagedDark = false
    override val staged: StateFlow<WallpaperEntry?> = stagedFlow

    override suspend fun stage(entry: WallpaperEntry, dark: Boolean): Boolean = withContext(Work.interactive) {
        val path = entry.path(dark) ?: return@withContext false
        val bitmap = fullBitmap(path) ?: return@withContext false
        stagedDark = dark
        stagedFlow.value = entry
        previewFlow.value = bitmap
        true
    }

    override suspend fun commitStaged(): WallpaperEntry? {
        val entry = stagedFlow.value ?: return null
        val dark = stagedDark
        // picking the wallpaper that is already on changes nothing
        if (!setWallpaper(entry, dark)) discardStaged()
        return entry
    }

    override fun discardStaged() {
        if (stagedFlow.value == null) return
        stagedFlow.value = null
        if (applyJob?.isActive != true) previewFlow.value = null
    }

    private val key = MutableStateFlow(resolveKey())
    private val linked = MutableStateFlow(linkedKeysNow())

    override val currentKey: StateFlow<String> = key
    override val linkedKeys: StateFlow<Set<String>> = linked

    override suspend fun entries(): List<WallpaperEntry> = withContext(Dispatchers.IO) {
        // same folders and order as Thunder Styles (WallRepo): the ROM, then the dev folders
        val found = LinkedHashMap<String, WallpaperEntry>()
        for (root in ROOTS) {
            val categories = File(root).listFiles { f -> f.isDirectory && !f.name.equals("Preview", ignoreCase = true) } ?: continue
            for (category in categories) {
                val designs = category.listFiles { f -> f.isDirectory } ?: continue
                for (dir in designs) {
                    val files = dir.listFiles() ?: continue
                    val light = files.firstOrNull { it.isPicture() && it.nameWithoutExtension.endsWith("_Light", ignoreCase = true) }
                    val dark = files.firstOrNull { it.isPicture() && it.nameWithoutExtension.endsWith("_Dark", ignoreCase = true) }
                    if (light == null && dark == null) continue
                    val key = "rom:${category.name}/${dir.name}"
                    if (!found.containsKey(key)) found[key] = WallpaperEntry(key, category.name, dir.name, light?.path, dark?.path)
                }
            }
        }
        val rank = ORDER.keys.toList()
        val library = found.values.sortedWith(
            compareBy<WallpaperEntry>(
                { rank.indexOf(it.category).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                { it.category },
                { ORDER[it.category]?.indexOf(it.name)?.let { i -> if (i < 0) Int.MAX_VALUE else i } ?: Int.MAX_VALUE },
                { it.name }
            )
        )
        photos() + library
    }

    private fun File.isPicture(): Boolean = isFile && extension.lowercase() in IMAGE_EXT

    private fun photos(): List<WallpaperEntry> =
        File(context.filesDir, GALLERY_DIR).listFiles { f -> f.isPicture() }
            ?.sortedByDescending { it.lastModified() }
            ?.map { WallpaperEntry("gallery:${it.name}", GALLERY_CATEGORY, it.nameWithoutExtension, it.path, null) }
            .orEmpty()

    /** Copies the picked photo into the app (EXIF rotation applied, huge photos scaled to 4096 px), like Styles does. */
    override suspend fun addPhoto(uri: Uri): WallpaperEntry? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_PHOTO) {
                    val scale = MAX_PHOTO.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
            }
            val dir = File(context.filesDir, GALLERY_DIR).apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            bitmap.recycle()
            trimPhotos()
            WallpaperEntry("gallery:${file.name}", GALLERY_CATEGORY, file.nameWithoutExtension, file.path, null)
        }.getOrNull()
    }

    /** Only the latest photos are kept; the screens that were made on the removed ones go with them. */
    private fun trimPhotos() {
        val all = File(context.filesDir, GALLERY_DIR).listFiles { f -> f.isPicture() }?.sortedByDescending { it.lastModified() } ?: return
        all.drop(MAX_PHOTOS).forEach { file ->
            file.delete()
            thumbs.remove { it.path == file.path }
            prefs.edit { remove(LINK + "gallery:${file.name}") }
        }
        linked.value = linkedKeysNow()
    }

    @Volatile
    private var suppressedUntil = 0L

    override fun suppressBinding() {
        suppressedUntil = System.currentTimeMillis() + SUPPRESS_MS
    }

    override fun bindingSuppressed(): Boolean = System.currentTimeMillis() < suppressedUntil

    override suspend fun thumbnail(entry: WallpaperEntry, dark: Boolean, width: Int): Bitmap? {
        val path = entry.path(dark) ?: return null
        return thumbs.get(ThumbKey(path, width))
    }

    /** Runs on a [Work] thread. Small copies of the pictures that were shown are kept on disk, so the next start needs no big decode. */
    private fun decodeThumb(key: ThumbKey): Bitmap? {
        val path = key.path
        val width = key.width
        val file = File(thumbDir, "${("$path@$width" + File(path).lastModified()).hashCode().toUInt()}.jpg")
        if (file.isFile) BitmapFactory.decodeFile(file.path)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width) sample *= 2
        val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        bitmap?.let { runCatching { file.outputStream().use { out -> it.compress(Bitmap.CompressFormat.JPEG, 90, out) } } }
        return bitmap
    }

    private suspend fun fullBitmap(path: String): Bitmap? = full.get(path)

    /** Light and dark are decoded at the same time, on the background threads. */
    override fun prefetch(entry: WallpaperEntry) {
        listOfNotNull(entry.lightPath, entry.darkPath).distinct().forEach { full.warm(it) }
    }

    /** What the lock screen shows right now, as a picture: the one being set, else the app's copy of the live wallpaper. */
    override suspend fun currentPicture(): Bitmap? = withContext(Work.interactive) {
        if (applyJob?.isActive == true) previewFlow.value?.let { return@withContext it }
        runCatching {
            File(context.cacheDir, LIVE_CACHE).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }
                ?: manager.drawable?.toBitmap()
        }.getOrNull()
    }

    override suspend fun saveCurrent(): WallpaperEntry? = withContext(Dispatchers.IO) {
        runCatching {
            // the app reads the wallpaper through root and keeps a copy in its cache; WallpaperManager.drawable needs storage
            // permission this app does not hold (it returns null or the default picture), so it is only the fallback
            val cached = File(context.cacheDir, LIVE_CACHE).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }
            val bitmap = cached ?: manager.drawable?.toBitmap() ?: return@runCatching null
            val dir = File(context.filesDir, GALLERY_DIR).apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            trimPhotos()
            val entry = WallpaperEntry("gallery:${file.name}", GALLERY_CATEGORY, file.nameWithoutExtension, file.path, null)
            // it is the current wallpaper from now on (same system wallpaper, so nothing is re-set)
            synchronized(this@WallpaperLibraryRepositoryImpl) {
                prefs.edit { putString(CURRENT_KEY, entry.key) }
                key.value = entry.key
            }
            entry
        }.getOrNull()
    }

    override fun appliedDark(): Boolean? = if (prefs.contains(APPLIED_DARK)) prefs.getBoolean(APPLIED_DARK, false) else null

    override suspend fun setWallpaper(entry: WallpaperEntry, dark: Boolean): Boolean {
        val path = entry.path(dark) ?: return false
        stagedFlow.value = null
        // the same picture is already on (or being set): setting it again only makes the system rebuild its theme colours,
        // restart SystemUI's wallpaper, rebind the launcher and relaunch the apps, which is the lag
        val systemId = wallpaperId() // a call into the system: never made while holding the lock
        val unchanged = synchronized(this) {
            prefs.getString(CURRENT_KEY, null) == entry.key &&
                prefs.contains(APPLIED_DARK) && prefs.getBoolean(APPLIED_DARK, false) == dark &&
                (applyJob?.isActive == true || prefs.getInt(LAST_ID, Int.MIN_VALUE) == systemId)
        }
        if (unchanged) {
            if (applyJob?.isActive != true) previewFlow.value = null
            return true
        }
        // the choice shows at once; the slow part (decode and set) runs in the background, the newest choice wins
        synchronized(this) {
            prefs.edit {
                putString(CURRENT_KEY, entry.key)
                putBoolean(APPLIED_DARK, dark)
            }
            key.value = entry.key
        }
        // one system set at a time: a set that is already running is let finish (two at once make the system
        // wallpaper migrate twice and can leave the stock picture), only a set that has not started yet is dropped
        val previous = applyJob
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        setDone = done
        applyJob = scope.launch {
            try {
                previous?.cancelAndJoin()
                val bitmap = fullBitmap(path) ?: return@launch
                ensureActive()
                previewFlow.value = bitmap
                ensureActive()
                val id = withContext(NonCancellable) {
                    // Thunder Styles sets the wallpaper (and keeps the light / dark following); only without it is it set here
                    StylesBridge.apply(context, entry, dark) ?: runCatching { setLocal(entry, path) }.getOrElse {
                        delay(RETRY_MS)
                        setLocal(entry, path)
                    }
                }
                synchronized(this@WallpaperLibraryRepositoryImpl) {
                    prefs.edit { putInt(LAST_ID, if (id > 0) id else wallpaperId()) }
                }
                done.complete(Unit)
                prefetch(entry)
                delay(PREVIEW_HOLD_MS) // the real wallpaper is picked up by then
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                done.complete(Unit)
                if (applyJob === kotlin.coroutines.coroutineContext[Job]) previewFlow.value = null
            }
        }
        return true
    }

    private fun setLocal(entry: WallpaperEntry, path: String): Int {
        registerAuto(entry)
        return setSystemFile(path)
    }

    /** Same as Thunder Styles: the picture's own file goes to the system (home and lock), no re-encoding of a decoded copy. */
    private fun setSystemFile(path: String): Int =
        java.io.FileInputStream(path).use { manager.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) }

    /** Waits until the system wallpaper that was last asked for is really set (not for the short hold that follows). */
    override suspend fun awaitApplied() {
        setDone?.await()
    }

    /**
     * Thunder Styles may have set the wallpaper itself (its own pages, its Auto light / dark). It says which design is on, so
     * the key here is the design (with its light and dark picture) and not an unnamed "id:N" picture.
     */
    override suspend fun syncWithStyles() {
        if (applyJob?.isActive == true) return
        val state = withContext(Work.interactive) { StylesBridge.state(context) } ?: return
        val design = state.design ?: return
        val systemId = withContext(Work.interactive) { wallpaperId() }
        if (state.id != systemId) return
        val newKey = "rom:$design"
        synchronized(this) {
            if (prefs.getString(CURRENT_KEY, null) == newKey && prefs.getInt(LAST_ID, Int.MIN_VALUE) == systemId &&
                prefs.getBoolean(APPLIED_DARK, false) == state.dark
            ) return
            prefs.edit {
                putString(CURRENT_KEY, newKey)
                putInt(LAST_ID, systemId)
                putBoolean(APPLIED_DARK, state.dark)
            }
            key.value = newKey
        }
    }

    /** A design that has a light and a dark picture follows the theme from now on; a photo or a one-picture wallpaper does not. */
    private fun registerAuto(entry: WallpaperEntry) {
        prefs.edit {
            if (entry.lightPath != null && entry.darkPath != null) putString(AUTO_KEY, entry.key) else remove(AUTO_KEY)
        }
    }

    /**
     * The system theme changed (called from the Application, whether or not a screen of the app is open, like Styles'
     * "Auto light / dark"): the design that was applied last gets its picture for the new theme.
     */
    override suspend fun onNight(dark: Boolean) {
        // with Thunder Styles installed it owns "Auto light / dark"; two apps doing it would undo each other
        if (StylesBridge.available(context)) return
        val applying = applyJob?.isActive == true
        val owned = applying || prefs.getInt(LAST_ID, Int.MIN_VALUE) == wallpaperId()
        // a wallpaper that was set outside this app since (Thunder Styles, the system picker) is left alone
        if (!owned) {
            prefs.edit { remove(AUTO_KEY) }
            return
        }
        val autoKey = prefs.getString(AUTO_KEY, null) ?: return
        val entry = entries().firstOrNull { it.key == autoKey } ?: return
        if (entry.lightPath == null || entry.darkPath == null) return
        setWallpaper(entry, dark)
    }

    @Synchronized
    override fun refreshKey(): String = resolveKey().also { key.value = it }

    override fun screenOf(key: String): WallpaperScreen? {
        val json = prefs.getString(LINK + key, null) ?: return null
        return runCatching {
            val obj = JSONObject(json)
            WallpaperScreen(obj.getInt("style"), CompositionJsonMapper.fromJson(obj.getString("composition")))
        }.getOrNull()
    }

    override fun bind(key: String, screen: WallpaperScreen) {
        val json = JSONObject()
            .put("style", screen.style)
            .put("composition", CompositionJsonMapper.toJson(screen.composition))
            .toString()
        if (prefs.getString(LINK + key, null) == json) return
        prefs.edit { putString(LINK + key, json) }
        linked.value = linkedKeysNow()
    }

    private fun linkedKeysNow(): Set<String> =
        prefs.all.keys.filter { it.startsWith(LINK) }.mapTo(HashSet()) { it.removePrefix(LINK) }

    private fun wallpaperId(): Int {
        val lock = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_LOCK) }.getOrDefault(-1)
        return if (lock > 0) lock else runCatching { manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
    }

    @Synchronized
    private fun resolveKey(): String {
        val stored = prefs.getString(CURRENT_KEY, null)
        // a wallpaper is being set right now: its key is the current one even though the system has not caught up
        if (stored != null && applyJob?.isActive == true) return stored
        val id = wallpaperId()
        if (stored != null && prefs.getInt(LAST_ID, Int.MIN_VALUE) == id) return stored
        val fresh = "id:$id"
        prefs.edit {
            prefs.all.keys.filter { it.startsWith(LINK + "id:") }.forEach { remove(it) }
            putString(CURRENT_KEY, fresh)
            putInt(LAST_ID, id)
        }
        return fresh
    }

    private companion object {
        const val GALLERY_DIR = "gallery"
        const val LIVE_CACHE = "lock_wallpaper_v3.webp"
        const val GALLERY_CATEGORY = "Gallery"
        const val MAX_PHOTO = 4096
        const val MAX_PHOTOS = 40
        const val SUPPRESS_MS = 3000L
        val ROOTS = listOf(
            "/product/media/ThunderWallpapers",
            "/storage/emulated/0/Android/media/com.thunder.lockstyles/ThunderWallpapers",
            "/storage/emulated/0/Android/media/com.thunder.styles/ThunderWallpapers"
        )
        val ORDER: Map<String, List<String>> = linkedMapOf(
            "Signature" to listOf("Orbit", "Prism", "Capsule"),
            "Aviation" to listOf("JF17", "JF17_Formation"),
            "Abstract" to listOf("Flow", "Dunes", "Contour"),
            "Trend_2027" to listOf("LiquidGlass", "Expressive", "DotMatrix", "Aura"),
            "Gaming" to listOf("HUD", "DropZone", "Airdrop"),
            "Dialogues" to listOf("Lag", "Ekgame", "Ping", "Noob", "Chappal", "Battery")
        )
        const val PREFS = "wallpaper_screens"
        const val CURRENT_KEY = "current_key"
        const val APPLIED_DARK = "applied_dark"
        const val THUMB_DIR = "wallthumbs"
        const val FULL_CACHE = 72 * 1024 * 1024
        const val PREVIEW_HOLD_MS = 1200L
        const val RETRY_MS = 400L
        const val LAST_ID = "last_id"
        const val AUTO_KEY = "auto_key"
        const val LINK = "link_"
        const val THUMB_CACHE = 48 * 1024 * 1024
        val IMAGE_EXT = setOf("webp", "jpg", "jpeg", "png")
    }
}
