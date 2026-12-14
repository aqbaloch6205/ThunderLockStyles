package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.PresetImportResult
import com.thunder.lockstyles.domain.repository.PresetTransferRepository

class ImportPresetsUseCase(private val transfer: PresetTransferRepository) {
    suspend operator fun invoke(source: String, styles: Set<Int>): PresetImportResult =
        if (styles.isEmpty()) PresetImportResult() else transfer.importPresets(source, styles)
}
