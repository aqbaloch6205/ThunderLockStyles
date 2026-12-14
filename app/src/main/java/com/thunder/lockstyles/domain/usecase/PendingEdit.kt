package com.thunder.lockstyles.domain.usecase

import java.util.concurrent.atomic.AtomicBoolean

/** Set by the Screens page when Customise is tapped; the Home page takes it and opens the editor. */
class PendingEdit {
    private val flag = AtomicBoolean(false)
    fun request() = flag.set(true)
    fun take(): Boolean = flag.getAndSet(false)
}
