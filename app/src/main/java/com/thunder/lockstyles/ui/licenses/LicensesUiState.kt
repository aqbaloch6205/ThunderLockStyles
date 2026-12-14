package com.thunder.lockstyles.ui.licenses

import com.thunder.lockstyles.domain.model.License

data class LicensesUiState(
    val licenses: List<License> = emptyList()
)
