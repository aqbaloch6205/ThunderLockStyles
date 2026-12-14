package com.thunder.lockstyles.data.repository

import android.os.Build
import com.thunder.lockstyles.data.source.HomeLauncherSource
import com.thunder.lockstyles.data.source.HookReportSource
import com.thunder.lockstyles.data.source.ReportContract
import com.thunder.lockstyles.data.source.ReportFileSource
import com.thunder.lockstyles.data.source.RootShell
import com.thunder.lockstyles.domain.model.FrameworkInfo
import com.thunder.lockstyles.domain.model.HomeLauncher
import com.thunder.lockstyles.domain.model.HookReport
import com.thunder.lockstyles.domain.model.ReportLog
import com.thunder.lockstyles.domain.repository.StatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class StatusRepositoryImpl(
    private val reports: HookReportSource,
    private val files: ReportFileSource,
    private val launchers: HomeLauncherSource
) : StatusRepository {

    // No Xposed here: the engine is part of the Thunder ROM, so the "framework" is the ROM itself and SystemUI is
    // always its scope. Whether the engine really runs is decided by the hook report SystemUI sends back.
    override val framework: Flow<FrameworkInfo?> = flowOf(
        FrameworkInfo(
            name = "Thunder",
            version = Build.DISPLAY.orEmpty(),
            apiVersion = Build.VERSION.SDK_INT,
            scope = listOf(ReportContract.SYSTEMUI_PACKAGE)
        )
    )

    override val hookReport: Flow<HookReport?> = reports.report

    override fun requestHookReport() {
        reports.request()
    }

    override fun installedAt(): Long = reports.installedAt()

    override fun homeLauncher(): HomeLauncher? = launchers.current()

    override suspend fun restartSystemUi(): Boolean {
        return RootShell.run("killall ${ReportContract.SYSTEMUI_PACKAGE}")
    }

    override suspend fun restartLauncher(packageName: String): Boolean =
        PACKAGE_NAME.matches(packageName) && RootShell.run("am force-stop $packageName")

    override suspend fun checkRoot(): Boolean = RootShell.run("id")

    override suspend fun systemLogs(): Map<ReportLog, String> = files.systemLogs()

    override suspend fun depthFiles(): Map<String, ByteArray> = files.depthFiles()

    override suspend fun saveReport(target: String, files: Map<String, ByteArray>): Boolean = this.files.write(target, files)
}

private val PACKAGE_NAME = Regex("[A-Za-z0-9_.]+")
