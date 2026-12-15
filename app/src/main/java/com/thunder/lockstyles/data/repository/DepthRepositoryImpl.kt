package com.thunder.lockstyles.data.repository

import android.graphics.Bitmap
import com.thunder.lockstyles.data.source.WallpaperSource
import com.thunder.lockstyles.data.source.depth.DepthModel
import com.thunder.lockstyles.data.source.depth.DepthStore
import com.thunder.lockstyles.data.source.depth.SubjectSegmenter
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthModelState
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.domain.model.ModelDownload
import com.thunder.lockstyles.domain.repository.DepthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class DepthRepositoryImpl(
    private val store: DepthStore,
    private val processor: DepthProcessor,
    private val segmenter: SubjectSegmenter,
    private val model: DepthModel,
    private val source: WallpaperSource
) : DepthRepository {

    override val settings: Flow<DepthSettings> = store.settings
    override val subject: Flow<Bitmap?> = store.subject
    override val modelState: Flow<DepthModelState> = segmenter.state
    override val download: Flow<ModelDownload> = model.state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        model.refresh()
        scope.launch {
            // The depth effect needs the model: it is off while the file is not on the device (never downloaded, or removed).
            model.state.collect { if (!it.ready && store.settings.value.enabled) store.setEnabled(false) }
        }
        scope.launch {
            store.loadPreview()
            if (store.settings.value.enabled && source.lastFrame() == null) source.requestFrame()
        }
    }

    override val status: Flow<DepthStatus> = store.status

    override fun startModelDownload() = model.start()

    override fun pauseModelDownload() = model.pause()

    override suspend fun retry() {
        if (!model.state.value.ready) return model.start()
        val frame = source.lastFrame() ?: return source.requestFrame()
        processor.process(frame, source.frameScale, force = true)
    }

    override suspend fun setEnabled(enabled: Boolean) {
        if (enabled && !model.state.value.ready) return // cannot be turned on before the model is downloaded
        store.setEnabled(enabled)
        if (!enabled) return
        val frame = source.lastFrame() ?: return source.requestFrame()
        processor.process(frame, source.frameScale, force = store.subject.value == null)
    }

    override suspend fun setOpacity(opacity: Float) = store.setOpacity(opacity)

    override suspend fun setWidgetsFront(front: Boolean) = store.setWidgetsFront(front)

    override suspend fun setCutout(cutout: CutoutSettings) {
        store.setCutout(cutout)
        if (!store.settings.value.enabled) return
        processor.reshape(source.lastFrame() ?: return, source.frameScale)
    }
}
