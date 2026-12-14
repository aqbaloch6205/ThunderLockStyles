package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.FaceImage

interface ImageRepository {
    suspend fun import(uri: String): FaceImage?
    suspend fun delete(ids: List<String>)
}
