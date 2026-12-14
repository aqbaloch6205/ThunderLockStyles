package com.thunder.lockstyles.data.source.presets

import com.thunder.lockstyles.domain.model.PresetFileError

class PresetException(val error: PresetFileError) : Exception(error.name)
