package com.thunder.lockstyles.data.repository

import com.thunder.lockstyles.data.source.FontStore
import com.thunder.lockstyles.domain.model.UserFont
import com.thunder.lockstyles.domain.repository.FontRepository
import kotlinx.coroutines.flow.Flow

class FontRepositoryImpl(private val store: FontStore) : FontRepository {

    override val fonts: Flow<List<UserFont>> = store.fonts

    override suspend fun import(uri: String): UserFont? = store.import(uri)
}
