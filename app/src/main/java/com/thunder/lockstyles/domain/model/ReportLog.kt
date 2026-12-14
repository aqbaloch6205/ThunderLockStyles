package com.thunder.lockstyles.domain.model

enum class ReportLog(val fileName: String) {
    SYSTEMUI("systemui.log"),
    CRASH("crash.log"),
    FRAMEWORK("engine.log")
}
