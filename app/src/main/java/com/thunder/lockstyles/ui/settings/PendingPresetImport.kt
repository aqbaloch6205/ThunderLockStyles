package com.thunder.lockstyles.ui.settings

import com.thunder.lockstyles.domain.model.PresetFileEntry

data class PendingPresetImport(
    val uri: String,
    val entries: List<PresetFileEntry>
)
