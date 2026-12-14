package com.thunder.lockstyles.data.repository

import com.thunder.lockstyles.data.source.ImageStore
import com.thunder.lockstyles.domain.model.FaceImage
import com.thunder.lockstyles.domain.repository.ImageRepository

class ImageRepositoryImpl(private val store: ImageStore) : ImageRepository {
    override suspend fun import(uri: String): FaceImage? = store.import(uri)

    override suspend fun delete(ids: List<String>) = store.delete(ids)
}
