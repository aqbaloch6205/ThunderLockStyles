package com.thunder.lockstyles.domain.model

data class WallpaperEntry(
    val key: String,
    val category: String,
    val name: String,
    val lightPath: String?,
    val darkPath: String?
) {
    val title: String
        get() = name.replace('_', ' ').replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
    val categoryTitle: String
        get() = category.replace('_', ' ')
    val isPhoto: Boolean
        get() = key.startsWith("gallery:")

    fun path(dark: Boolean): String? = if (dark) darkPath ?: lightPath else lightPath ?: darkPath
}

data class WallpaperScreen(val style: Int, val composition: Composition)
