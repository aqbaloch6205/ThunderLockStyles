package com.thunder.lockstyles.domain.repository

import android.graphics.Bitmap
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthModelState
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.domain.model.ModelDownload
import kotlinx.coroutines.flow.Flow

interface DepthRepository {
    val settings: Flow<DepthSettings>
    val subject: Flow<Bitmap?>
    val modelState: Flow<DepthModelState>
    val status: Flow<DepthStatus>
    val download: Flow<ModelDownload>
    fun startModelDownload()
    fun pauseModelDownload()
    suspend fun retry()
    suspend fun setEnabled(enabled: Boolean)
    suspend fun setOpacity(opacity: Float)
    suspend fun setWidgetsFront(front: Boolean)
    suspend fun setCutout(cutout: CutoutSettings)
}
