package com.thunder.lockstyles.data.source.depth

import android.graphics.RectF

/**
 * Where the smart overlap keeps the clock in front of the subject, per clock size, as fractions of the screen.
 *
 * The preview decides (it knows the clock that is really drawn); the real lockscreen draws the subject from a file,
 * so [DepthStore] clears the subject inside these areas in that file. The wallpaper under it is the same picture, so
 * nothing shows but the clock staying in front. The preview itself keeps the uncleared subject, so the decision does
 * not flip back and forth.
 */
object ClockClear {
    const val LARGE = "large"
    const val SMALL = "small"

    @Volatile
    var sink: DepthStore? = null

    fun report(mode: String, area: RectF?) {
        sink?.setClockClear(mode, area)
    }
}
