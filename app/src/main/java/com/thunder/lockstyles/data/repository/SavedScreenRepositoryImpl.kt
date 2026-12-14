package com.thunder.lockstyles.data.repository

import android.content.Context
import androidx.core.content.edit
import com.thunder.lockstyles.domain.model.SavedScreen
import com.thunder.lockstyles.domain.repository.SavedScreenRepository
import org.json.JSONArray
import org.json.JSONObject

class SavedScreenRepositoryImpl(context: Context) : SavedScreenRepository {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): List<SavedScreen> = runCatching {
        val array = JSONArray(prefs.getString(LIST, "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            SavedScreen(o.getLong("id"), o.getString("json"), o.optString("wall"))
        }
    }.getOrDefault(emptyList())

    override fun activeId(): Long = prefs.getLong(ACTIVE, -1L)

    override fun save(screens: List<SavedScreen>, activeId: Long) {
        val array = JSONArray()
        screens.forEach { array.put(JSONObject().put("id", it.id).put("json", it.json).put("wall", it.wallKey)) }
        prefs.edit {
            putString(LIST, array.toString())
            putLong(ACTIVE, activeId)
        }
    }

    private companion object {
        const val PREFS = "saved_screens"
        const val LIST = "list"
        const val ACTIVE = "active"
    }
}
