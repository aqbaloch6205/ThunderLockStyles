package com.thunder.lockstyles.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.thunder.lockstyles.engine.ThunderFonts

/**
 * Roboto Flex from the ROM font folder ([ThunderFonts.DIR]) as a Compose family, replacing XMorphClock's
 * `R.font.morph_roboto_flex` resource. Falls back to the system font when the ROM folder has no such file.
 */
fun flexFamily(weight: Int, settings: FontVariation.Settings): FontFamily {
    val file = ThunderFonts.flex() ?: return FontFamily.Default
    return try {
        FontFamily(Font(file, FontWeight(weight), variationSettings = settings))
    } catch (_: Throwable) {
        FontFamily.Default
    }
}
