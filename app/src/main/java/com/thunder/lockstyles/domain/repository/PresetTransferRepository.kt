package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.PresetFilePreview
import com.thunder.lockstyles.domain.model.PresetImportResult

interface PresetTransferRepository {
    suspend fun exportPresets(target: String, styles: List<Int>): Boolean
    suspend fun readPresets(source: String): PresetFilePreview
    suspend fun importPresets(source: String, styles: Set<Int>): PresetImportResult
    fun closePreview()
}
