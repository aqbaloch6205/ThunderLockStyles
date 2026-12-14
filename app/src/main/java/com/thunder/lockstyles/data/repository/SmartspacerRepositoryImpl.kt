package com.thunder.lockstyles.data.repository

import android.content.Context
import com.thunder.lockstyles.domain.repository.SmartspacerRepository

class SmartspacerRepositoryImpl(private val context: Context) : SmartspacerRepository {

    override fun isInstalled(): Boolean =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    private companion object {
        const val PACKAGE = "com.kieronquinn.app.smartspacer"
    }
}
