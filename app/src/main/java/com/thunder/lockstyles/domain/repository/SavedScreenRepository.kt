package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.SavedScreen

interface SavedScreenRepository {
    fun load(): List<SavedScreen>
    fun activeId(): Long
    fun save(screens: List<SavedScreen>, activeId: Long)
}
