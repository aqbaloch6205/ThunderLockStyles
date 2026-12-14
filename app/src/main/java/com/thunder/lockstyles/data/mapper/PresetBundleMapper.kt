package com.thunder.lockstyles.data.mapper

import com.thunder.lockstyles.data.source.presets.PresetBundle
import com.thunder.lockstyles.data.source.presets.PresetContainer
import com.thunder.lockstyles.data.source.presets.PresetException
import com.thunder.lockstyles.data.source.presets.PresetPaths
import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.model.PresetFileError
import org.json.JSONException
import org.json.JSONObject

object PresetBundleMapper {

    fun fromFile(data: ByteArray): PresetBundle {
        val archive = PresetArchiveMapper.fromZip(PresetContainer.open(data))
        val entries = archive.filesIn(PresetPaths.PRESETS)
        val faces = entries.filterKeys { !it.endsWith(PresetPaths.LAYOUT) }.map { (name, bytes) ->
            val style = name.removeSuffix(PresetPaths.JSON).takeIf { it != name }?.toIntOrNull()
                ?.takeIf { FaceKind.of(it)?.isMine(it) == true } ?: throw damaged()
            style to (ClockFaceJsonMapper.fromJson(bytes.decodeToString()) ?: throw damaged())
        }.sortedBy { it.first }.toMap()
        val layouts = faces.keys.mapNotNull { style ->
            entries["$style${PresetPaths.LAYOUT}"]?.let { style to CompositionJsonMapper.fromJson(it.decodeToString()) }
        }.toMap()
        val images = archive.filesIn(PresetPaths.IMAGES).map { (name, bytes) ->
            (name.removeSuffix(PresetPaths.WEBP).takeIf { it != name } ?: throw damaged()) to bytes
        }.toMap()
        val fontFiles = archive.filesIn(PresetPaths.FONTS)
        val fontNames = fontFiles[PresetPaths.FONT_NAMES]?.let { bytes ->
            try {
                JSONObject(bytes.decodeToString()).let { json -> json.keys().asSequence().associateWith { json.getString(it) } }
            } catch (_: JSONException) {
                throw damaged()
            }
        }.orEmpty()
        val fonts = fontFiles.filterKeys { it != PresetPaths.FONT_NAMES }.map { (name, bytes) ->
            (name.removeSuffix(PresetPaths.TTF).takeIf { it != name } ?: throw damaged()) to bytes
        }.toMap()
        return PresetBundle(faces, layouts, images, fonts, fontNames).also { if (it.entries.isEmpty()) throw damaged() }
    }

    private fun damaged(): PresetException = PresetException(PresetFileError.DAMAGED)
}
