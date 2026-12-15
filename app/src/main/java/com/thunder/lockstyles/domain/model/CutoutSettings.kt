package com.thunder.lockstyles.domain.model

/**
 * How the raw subject mask from the model is turned into the cutout that goes in front of the clock.
 *
 * @property sensitivity 0..1, higher keeps more of the soft, uncertain parts (hair, fur, glass) in the subject.
 * @property edge -1..1, negative shrinks the cutout (hides background halo), positive grows it.
 * @property softness 0..1, 0 is a crisp cut, 1 is a wide natural blend (also feathers the edge slightly).
 */
data class CutoutSettings(
    val sensitivity: Float = DEFAULT_SENSITIVITY,
    val edge: Float = DEFAULT_EDGE,
    val softness: Float = DEFAULT_SOFTNESS
) {
    fun coerced() = CutoutSettings(sensitivity.coerceIn(0f, 1f), edge.coerceIn(-1f, 1f), softness.coerceIn(0f, 1f))

    companion object {
        const val DEFAULT_SENSITIVITY = 0.5f
        const val DEFAULT_EDGE = 0f
        const val DEFAULT_SOFTNESS = 0.5f
    }
}
