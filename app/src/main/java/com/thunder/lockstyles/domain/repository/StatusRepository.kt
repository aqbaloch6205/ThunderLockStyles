package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.FrameworkInfo
import com.thunder.lockstyles.domain.model.HomeLauncher
import com.thunder.lockstyles.domain.model.HookReport
import com.thunder.lockstyles.domain.model.ReportLog
import kotlinx.coroutines.flow.Flow

interface StatusRepository {
    val framework: Flow<FrameworkInfo?>
    val hookReport: Flow<HookReport?>
    fun requestHookReport()
    fun installedAt(): Long
    fun homeLauncher(): HomeLauncher?
    suspend fun restartSystemUi(): Boolean
    suspend fun restartLauncher(packageName: String): Boolean
    suspend fun checkRoot(): Boolean
    suspend fun systemLogs(): Map<ReportLog, String>
    suspend fun depthFiles(): Map<String, ByteArray>
    suspend fun saveReport(target: String, files: Map<String, ByteArray>): Boolean
}
