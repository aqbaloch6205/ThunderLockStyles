package com.thunder.lockstyles.domain.model

/** Progress of the subject model download, as shown in the Depth tab, the Settings page and the notification. */
data class ModelDownload(
    val phase: Phase = Phase.IDLE,
    val downloaded: Long = 0L,
    val total: Long = 0L
) {
    enum class Phase { IDLE, DOWNLOADING, VERIFYING, PAUSED, FAILED, READY }

    val fraction: Float
        get() = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).toInt()

    val ready: Boolean
        get() = phase == Phase.READY

    val active: Boolean
        get() = phase == Phase.DOWNLOADING || phase == Phase.VERIFYING
}
