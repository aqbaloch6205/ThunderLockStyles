package com.thunder.lockstyles.data.source

import com.thunder.lockstyles.data.mapper.ClockFaceJsonMapper
import com.thunder.lockstyles.data.mapper.CompositionJsonMapper
import com.thunder.lockstyles.domain.editor.FaceComposer
import com.thunder.lockstyles.domain.model.ComposedFaces
import com.thunder.lockstyles.domain.model.Composition
import com.thunder.lockstyles.domain.repository.FaceRepository
import com.thunder.lockstyles.domain.repository.SettingsRepository
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import com.thunder.lockstyles.domain.usecase.ApplyCompositionUseCase
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/**
 * The editor side of Thunder Styles' "Lock screen" page. Styles keeps the list of lock screens; this app is only the
 * clock editor. Styles hands a screen over with [apply] (it becomes the editor's working clock), opens the editor with
 * `com.thunder.lockstyles.action.EDIT`, and takes the result back with [export].
 *
 * Screen JSON (the same shape Styles writes for a plain preset):
 * `face` composed clock (ClockFace json string), `clock` the clock part, `composition` the layout (Composition json
 * string, "" for a plain preset), `widgets` {style: ClockFace json string}, `style` clock style index.
 */
class ScreenBridge(
    private val settings: SettingsRepository,
    private val faces: FaceRepository,
    private val applyComposition: ApplyCompositionUseCase,
    private val wallpapers: WallpaperLibraryRepository? = null
) {

    suspend fun export(): String? {
        val current = settings.settings.first()
        val style = current.faceStyle
        val clock = faces.face(style)?.face ?: return null
        val widgets = current.composition.widgetStyles.mapNotNull { id -> faces.face(id)?.let { id to it.face } }.toMap()
        val composition = current.composition.retain(widgets.keys)
        val composed = FaceComposer.compose(ComposedFaces(clock, widgets, composition))
        return JSONObject()
            .put("face", ClockFaceJsonMapper.toJson(composed))
            .put("clock", ClockFaceJsonMapper.toJson(clock))
            .put("composition", CompositionJsonMapper.toJson(composition))
            .put("widgets", JSONObject().also { out -> widgets.forEach { (id, face) -> out.put(id.toString(), ClockFaceJsonMapper.toJson(face)) } })
            .put("style", style)
            .toString()
    }

    suspend fun apply(screen: String?) {
        wallpapers?.suppressBinding()
        val root = try {
            JSONObject(screen ?: return)
        } catch (_: Exception) {
            return
        }
        val style = root.optInt("style", settings.settings.first().faceStyle)
        val clock = (root.optString("clock").ifEmpty { root.optString("face") }).takeIf { it.isNotEmpty() }
            ?.let(ClockFaceJsonMapper::fromJson)
        // The editor keeps one working copy per style, so the screen being edited is written over it.
        if (clock != null) runCatching { faces.saveFace(style, clock) }
        root.optJSONObject("widgets")?.let { widgets ->
            widgets.keys().forEach { key ->
                val id = key.toIntOrNull() ?: return@forEach
                ClockFaceJsonMapper.fromJson(widgets.optString(key))?.let { runCatching { faces.saveFace(id, it) } }
            }
        }
        val layout = root.optString("composition")
        val composition = if (layout.isEmpty()) Composition() else CompositionJsonMapper.fromJson(layout)
        applyComposition(clockStyle = style, composition = composition)
    }
}
