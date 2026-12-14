package com.drdisagree.xmorphclock.data.repository

import android.content.Context
import com.drdisagree.xmorphclock.domain.repository.SmartspacerRepository

class SmartspacerRepositoryImpl(private val context: Context) : SmartspacerRepository {

    override fun isInstalled(): Boolean =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    private companion object {
        const val PACKAGE = "com.kieronquinn.app.smartspacer"
    }
}
