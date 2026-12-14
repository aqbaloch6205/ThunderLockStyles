package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.PresetFilePreview
import com.thunder.lockstyles.domain.repository.PresetTransferRepository

class ReadPresetFileUseCase(private val transfer: PresetTransferRepository) {
    suspend operator fun invoke(source: String): PresetFilePreview = transfer.readPresets(source)
}
