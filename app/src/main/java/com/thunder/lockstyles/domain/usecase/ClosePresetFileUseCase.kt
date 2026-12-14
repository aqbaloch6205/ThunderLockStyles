package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.PresetTransferRepository

class ClosePresetFileUseCase(private val transfer: PresetTransferRepository) {
    operator fun invoke() = transfer.closePreview()
}
