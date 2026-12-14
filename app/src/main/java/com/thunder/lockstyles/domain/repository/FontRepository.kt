package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.UserFont
import kotlinx.coroutines.flow.Flow

interface FontRepository {
    val fonts: Flow<List<UserFont>>
    suspend fun import(uri: String): UserFont?
}
