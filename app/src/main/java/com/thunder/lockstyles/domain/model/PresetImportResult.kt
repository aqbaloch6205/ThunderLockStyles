package com.thunder.lockstyles.domain.model

data class PresetImportResult(
    val imported: Int = 0,
    val error: PresetFileError? = null
)
