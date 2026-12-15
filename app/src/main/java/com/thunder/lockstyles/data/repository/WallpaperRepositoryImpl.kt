package com.thunder.lockstyles.data.repository

import android.graphics.Bitmap
import com.thunder.lockstyles.data.source.FrameZoom
import com.thunder.lockstyles.data.source.PrefKeys
import com.thunder.lockstyles.data.source.WallpaperContract
import com.thunder.lockstyles.data.source.WallpaperSource
import com.thunder.lockstyles.data.source.RemoteLinkSource
import com.thunder.lockstyles.domain.repository.WallpaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WallpaperRepositoryImpl(
    private val source: WallpaperSource,
    private val remote: RemoteLinkSource
) : WallpaperRepository {

    init {
        remote.addBindListener { pushView() }
    }

    private fun pushView() {
        val view = source.visibleView
        remote.edit { if (view != null) it.putString(PrefKeys.WALLPAPER_VIEW, view) else it.remove(PrefKeys.WALLPAPER_VIEW) }
    }

    private fun pushLiveBackdrop(bitmap: Bitmap) {
        if (!source.lastLive) {
            remote.deleteFile(WallpaperContract.LIVE_BACKDROP_FILE)
            remote.edit { it.remove(PrefKeys.LIVE_BACKDROP) }
            return
        }
        val written = remote.writeFile(WallpaperContract.LIVE_BACKDROP_FILE) {
            bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, LIVE_QUALITY, it)
        }
        if (written) remote.edit { it.putLong(PrefKeys.LIVE_BACKDROP, System.currentTimeMillis()) }
    }

    private suspend fun publish(bitmap: Bitmap) {
        withContext(Dispatchers.IO) {
            pushView()
            pushLiveBackdrop(bitmap)
        }
    }

    private val frames = MutableSharedFlow<Bitmap>(extraBufferCapacity = 1)

    private val rootState = MutableSharedFlow<Bitmap>(replay = 1, extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)

    override val roots: Flow<Bitmap> = rootState

    override val wallpaper: Flow<Bitmap?> = channelFlow {
        var frame: Bitmap? = source.lastFrame()?.let { FrameZoom.zoomed(it, source.frameScale) }
        var root: Bitmap? = source.cached()
        send(frame ?: root)
        launch {
            frames.collect {
                frame = it
                send(it)
            }
        }
        source.refresh()?.let {
            publish(it)
            root = it
            rootState.tryEmit(it)
            send(frame ?: it)
        }
        source.changes().collect {
            frame = null
            source.clearFrame()
            source.refresh()?.let { bitmap ->
                publish(bitmap)
                root = bitmap
                rootState.tryEmit(bitmap)
            }
            send(root)
        }
    }

    override suspend fun onLockscreenFrame(scale: Float): Bitmap? {
        val bitmap = source.readFrame() ?: return null
        source.frameScale = scale
        frames.tryEmit(withContext(Dispatchers.Default) { FrameZoom.zoomed(bitmap, scale) })
        return bitmap
    }

    override suspend fun lastFrame(): Bitmap? = source.lastFrame()

    override val isLive: Flow<Boolean> = flow {
        emit(source.isLive())
        source.changes().collect { emit(source.isLive()) }
    }.distinctUntilChanged()
}

private const val LIVE_QUALITY = 90
