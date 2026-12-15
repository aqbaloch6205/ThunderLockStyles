package com.thunder.lockstyles.di

import android.content.Context
import com.thunder.lockstyles.data.repository.AppWidgetRepositoryImpl
import com.thunder.lockstyles.data.repository.DepthProcessor
import com.thunder.lockstyles.data.repository.DepthRepositoryImpl
import com.thunder.lockstyles.data.repository.FaceDataRepositoryImpl
import com.thunder.lockstyles.data.repository.FaceRepositoryImpl
import com.thunder.lockstyles.data.repository.FontRepositoryImpl
import com.thunder.lockstyles.data.repository.ImageRepositoryImpl
import com.thunder.lockstyles.data.repository.LicenseRepositoryImpl
import com.thunder.lockstyles.data.repository.LyricsRepositoryImpl
import com.thunder.lockstyles.data.repository.PresetTransferRepositoryImpl
import com.thunder.lockstyles.data.repository.SettingsRepositoryImpl
import com.thunder.lockstyles.data.repository.SmartspacerRepositoryImpl
import com.thunder.lockstyles.data.repository.StatusRepositoryImpl
import com.thunder.lockstyles.data.repository.WallpaperRepositoryImpl
import com.thunder.lockstyles.data.source.AppWidgetPreviews
import com.thunder.lockstyles.data.source.AppWidgetProviders
import com.thunder.lockstyles.data.source.AppWidgetSetupSource
import com.thunder.lockstyles.data.source.BatterySource
import com.thunder.lockstyles.data.source.FaceOverrideSource
import com.thunder.lockstyles.data.source.FontStore
import com.thunder.lockstyles.data.source.HomeLauncherSource
import com.thunder.lockstyles.data.source.HookReportSource
import com.thunder.lockstyles.data.source.ImageStore
import com.thunder.lockstyles.data.source.LocalPrefsSource
import com.thunder.lockstyles.data.source.LyricsNetworkStore
import com.thunder.lockstyles.data.source.LyricsStateSource
import com.thunder.lockstyles.data.source.LyricsTuningStore
import com.thunder.lockstyles.data.source.MyFacesSource
import com.thunder.lockstyles.data.source.PermissionGranter
import com.thunder.lockstyles.data.source.ReportFileSource
import com.thunder.lockstyles.data.source.WallpaperSource
import com.thunder.lockstyles.data.repository.WallpaperLibraryRepositoryImpl
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import com.thunder.lockstyles.domain.usecase.ApplyWallpaperUseCase
import com.thunder.lockstyles.domain.usecase.BindScreenToWallpaperUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.thunder.lockstyles.data.source.RemoteLinkSource
import com.thunder.lockstyles.data.source.calendar.CalendarStore
import com.thunder.lockstyles.data.source.depth.DepthModel
import com.thunder.lockstyles.data.source.depth.DepthStore
import com.thunder.lockstyles.data.source.depth.SubjectSegmenter
import com.thunder.lockstyles.data.source.presets.PresetDocumentSource
import com.thunder.lockstyles.data.source.presets.PresetPreviewFonts
import com.thunder.lockstyles.data.source.presets.PresetPreviewImages
import com.thunder.lockstyles.data.source.steps.StepsStore
import com.thunder.lockstyles.data.source.weather.WeatherStore
import com.thunder.lockstyles.domain.repository.AppWidgetRepository
import com.thunder.lockstyles.domain.repository.DepthRepository
import com.thunder.lockstyles.domain.repository.FaceDataRepository
import com.thunder.lockstyles.domain.repository.FaceRepository
import com.thunder.lockstyles.domain.repository.FontRepository
import com.thunder.lockstyles.domain.repository.ImageRepository
import com.thunder.lockstyles.domain.repository.LicenseRepository
import com.thunder.lockstyles.domain.repository.LyricsRepository
import com.thunder.lockstyles.domain.repository.PresetTransferRepository
import com.thunder.lockstyles.domain.repository.SettingsRepository
import com.thunder.lockstyles.domain.repository.SmartspacerRepository
import com.thunder.lockstyles.domain.repository.StatusRepository
import com.thunder.lockstyles.domain.repository.WallpaperRepository
import com.thunder.lockstyles.domain.usecase.AllowLyricsNetworkUseCase
import com.thunder.lockstyles.domain.usecase.ApplyClockPresetUseCase
import com.thunder.lockstyles.domain.usecase.ApplyCompositionUseCase
import com.thunder.lockstyles.domain.usecase.CheckRootUseCase
import com.thunder.lockstyles.domain.usecase.ClosePresetFileUseCase
import com.thunder.lockstyles.domain.usecase.ComposePresetPreviewsUseCase
import com.thunder.lockstyles.domain.usecase.CreateFaceUseCase
import com.thunder.lockstyles.domain.usecase.DeleteFaceUseCase
import com.thunder.lockstyles.domain.usecase.DeletePresetUseCase
import com.thunder.lockstyles.domain.usecase.DuplicatePresetUseCase
import com.thunder.lockstyles.domain.usecase.ExportPresetsUseCase
import com.thunder.lockstyles.domain.usecase.GetCompositionDraftUseCase
import com.thunder.lockstyles.domain.usecase.GetDefaultFaceUseCase
import com.thunder.lockstyles.domain.usecase.GetFaceUseCase
import com.thunder.lockstyles.domain.usecase.GetHomeLauncherUseCase
import com.thunder.lockstyles.domain.usecase.GetInstallTimeUseCase
import com.thunder.lockstyles.domain.usecase.GetLicensesUseCase
import com.thunder.lockstyles.domain.usecase.GroupItemsUseCase
import com.thunder.lockstyles.domain.usecase.ImportFontUseCase
import com.thunder.lockstyles.domain.usecase.ImportImageUseCase
import com.thunder.lockstyles.domain.usecase.ImportPresetsUseCase
import com.thunder.lockstyles.domain.usecase.IsSmartspacerInstalledUseCase
import com.thunder.lockstyles.domain.usecase.LoadAppWidgetPreviewUseCase
import com.thunder.lockstyles.domain.usecase.LoadAppWidgetsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveAppliedFaceUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthModelDownloadUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthModelUseCase
import com.thunder.lockstyles.domain.usecase.PauseDepthModelDownloadUseCase
import com.thunder.lockstyles.domain.usecase.StartDepthModelDownloadUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthSettingsUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthCutoutUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthStatusUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthSubjectUseCase
import com.thunder.lockstyles.domain.usecase.ObserveFaceDataUseCase
import com.thunder.lockstyles.domain.usecase.ObserveFacesUseCase
import com.thunder.lockstyles.domain.usecase.ObserveFrameworkUseCase
import com.thunder.lockstyles.domain.usecase.ObserveHookReportUseCase
import com.thunder.lockstyles.domain.usecase.ObserveLiveWallpaperUseCase
import com.thunder.lockstyles.domain.usecase.ObserveLyricsNetworkUseCase
import com.thunder.lockstyles.domain.usecase.ObserveModuleStatusUseCase
import com.thunder.lockstyles.domain.usecase.ObserveNowPlayingLyricsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveOwnPresetsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveSampleFaceDataUseCase
import com.thunder.lockstyles.domain.usecase.ObserveSettingsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveStyleStatusUseCase
import com.thunder.lockstyles.domain.usecase.ObserveUserFontsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveWallpaperUseCase
import com.thunder.lockstyles.domain.usecase.ObserveWeatherUseCase
import com.thunder.lockstyles.domain.usecase.PinLyricsVersionUseCase
import com.thunder.lockstyles.domain.usecase.PruneOwnedFacesUseCase
import com.thunder.lockstyles.domain.usecase.ReadPresetFileUseCase
import com.thunder.lockstyles.domain.usecase.RefreshWeatherUseCase
import com.thunder.lockstyles.domain.usecase.RemoveFromGroupUseCase
import com.thunder.lockstyles.domain.usecase.RequestHookReportUseCase
import com.thunder.lockstyles.domain.usecase.RestartLauncherUseCase
import com.thunder.lockstyles.domain.usecase.RestartSystemUiUseCase
import com.thunder.lockstyles.domain.usecase.RetryDepthUseCase
import com.thunder.lockstyles.domain.usecase.SaveCompositionUseCase
import com.thunder.lockstyles.domain.usecase.SaveReportUseCase
import com.thunder.lockstyles.domain.usecase.SaveStylePresetUseCase
import com.thunder.lockstyles.domain.usecase.SaveWeatherSettingsUseCase
import com.thunder.lockstyles.domain.usecase.SearchCitiesUseCase
import com.thunder.lockstyles.domain.usecase.SearchLyricsVersionsUseCase
import com.thunder.lockstyles.domain.usecase.SetBurnInProtectionUseCase
import com.thunder.lockstyles.domain.usecase.SetClockEnabledUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthEnabledUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthOpacityUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthWidgetsFrontUseCase
import com.thunder.lockstyles.domain.usecase.SetDynamicClockUseCase
import com.thunder.lockstyles.domain.usecase.SetInstantRevealUseCase
import com.thunder.lockstyles.domain.usecase.SetLyricsOnlineUseCase
import com.thunder.lockstyles.domain.usecase.SetLyricsTuningUseCase
import com.thunder.lockstyles.domain.usecase.SetOnboardingDoneUseCase
import com.thunder.lockstyles.domain.usecase.SetThemeModeUseCase
import com.thunder.lockstyles.domain.usecase.SetUiStyleUseCase
import com.thunder.lockstyles.domain.usecase.SetUpAppWidgetUseCase
import com.thunder.lockstyles.domain.usecase.SetWeatherCityUseCase
import com.thunder.lockstyles.domain.usecase.SetWeatherLocationUseCase
import com.thunder.lockstyles.domain.usecase.SnapshotWidgetsUseCase
import com.thunder.lockstyles.domain.usecase.StopLyricsNetworkUseCase
import com.thunder.lockstyles.domain.usecase.SyncAppliedFaceUseCase
import com.thunder.lockstyles.domain.usecase.UngroupItemUseCase
import com.thunder.lockstyles.domain.usecase.UpdateCompositionUseCase
import com.thunder.lockstyles.domain.usecase.UpdateStylePresetUseCase
import com.thunder.lockstyles.engine.AppWidgetSnapshots
import com.thunder.lockstyles.engine.FaceFont
import com.thunder.lockstyles.engine.FaceImages

class AppContainer(context: Context) {

    init {
        FaceImages.init { appWidgetPreviews.load(it) ?: presetPreviews.load(it) ?: imageStore.load(it) }
        AppWidgetSnapshots.init { slot, provider, width, height -> appWidgetPreviews.sized(slot, provider, width, height) }
        FaceFont.setUserFonts { fontStore.open(it) ?: previewFonts.open(it) }
    }

    private val myFaces = MyFacesSource(context)
    private val faceRepository: FaceRepository = FaceRepositoryImpl(context, FaceOverrideSource(context), myFaces)
    private val settingsRepository: SettingsRepository =
        SettingsRepositoryImpl(LocalPrefsSource(context), RemoteLinkSource)
    private val lyricsRepository: LyricsRepository =
        LyricsRepositoryImpl(LyricsStateSource(context), LyricsTuningStore(context), LyricsNetworkStore(context), RemoteLinkSource)
    private val statusRepository: StatusRepository =
        StatusRepositoryImpl(HookReportSource(context), ReportFileSource(context), HomeLauncherSource(context))
    private val wallpaperSource = WallpaperSource(context)
    private val depthStore = DepthStore(context)
    private val imageStore = ImageStore(context)
    private val presetPreviews = PresetPreviewImages(FaceImages::remove)
    private val imageRepository: ImageRepository = ImageRepositoryImpl(imageStore)
    private val fontStore = FontStore(context)
    private val appWidgetProviders = AppWidgetProviders(context)
    private val appWidgetPreviews = AppWidgetPreviews(context, appWidgetProviders)
    private val appWidgetRepository: AppWidgetRepository = AppWidgetRepositoryImpl(appWidgetProviders, appWidgetPreviews, AppWidgetSetupSource(context))
    private val smartspacerRepository: SmartspacerRepository = SmartspacerRepositoryImpl(context)
    private val previewFonts = PresetPreviewFonts(context)
    private val fontRepository: FontRepository = FontRepositoryImpl(fontStore)
    val depthModel = DepthModel(context)
    private val subjectSegmenter = SubjectSegmenter(depthModel)
    private val depthEstimator = com.thunder.lockstyles.data.source.depth.DepthEstimator(depthModel)
    private val depthProcessor = DepthProcessor(depthStore, subjectSegmenter, depthEstimator)
    private val wallpaperRepository: WallpaperRepository =
        WallpaperRepositoryImpl(wallpaperSource, RemoteLinkSource)
    private val depthRepository: DepthRepository = DepthRepositoryImpl(depthStore, depthProcessor, subjectSegmenter, depthModel, wallpaperSource, wallpaperRepository.roots)
    private val presetTransferRepository: PresetTransferRepository =
        PresetTransferRepositoryImpl(PresetDocumentSource(context), myFaces, imageStore, presetPreviews, fontStore, previewFonts)
    private val licenseRepository: LicenseRepository = LicenseRepositoryImpl(context)
    private val faceDataRepository: FaceDataRepository = FaceDataRepositoryImpl(
        context, WeatherStore(context), StepsStore(context), BatterySource(context), PermissionGranter(context), CalendarStore(context)
    )

    val isOnboardingDone: Boolean
        get() = settingsRepository.isOnboardingDone

    val observeFaces = ObserveFacesUseCase(faceRepository)
    val observeOwnPresets = ObserveOwnPresetsUseCase(faceRepository)
    val observeSettings = ObserveSettingsUseCase(settingsRepository)
    val observeModuleStatus = ObserveModuleStatusUseCase(statusRepository)
    val observeFramework = ObserveFrameworkUseCase(statusRepository)
    val observeHookReport = ObserveHookReportUseCase(statusRepository)
    val getInstallTime = GetInstallTimeUseCase(statusRepository)
    val getHomeLauncher = GetHomeLauncherUseCase(statusRepository)
    val observeWallpaper = ObserveWallpaperUseCase(wallpaperRepository)
    val observeLiveWallpaper = ObserveLiveWallpaperUseCase(wallpaperRepository)
    val requestHookReport = RequestHookReportUseCase(statusRepository)
    val restartSystemUi = RestartSystemUiUseCase(statusRepository)
    val restartLauncher = RestartLauncherUseCase(statusRepository)
    val saveReport = SaveReportUseCase(statusRepository, depthRepository)
    private val applyComposition = ApplyCompositionUseCase(settingsRepository, faceRepository, faceDataRepository, appWidgetRepository)
    val updateComposition = UpdateCompositionUseCase(settingsRepository, applyComposition)
    val wallpaperLibrary: WallpaperLibraryRepository = WallpaperLibraryRepositoryImpl(context)
    val applyWallpaper = ApplyWallpaperUseCase(wallpaperLibrary, settingsRepository, applyComposition)
    private val bindScreenToWallpaper = BindScreenToWallpaperUseCase(settingsRepository, wallpaperLibrary)
    private val containerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        containerScope.launch { bindScreenToWallpaper() }
        // root work waits on the background threads, never on the ones the UI needs
        containerScope.launch(com.thunder.lockstyles.core.Work.background) {
            runCatching { com.thunder.lockstyles.data.source.ColorSourceLock.lockOnce(context) }
        }
    }
    val savedScreens: com.thunder.lockstyles.domain.repository.SavedScreenRepository = com.thunder.lockstyles.data.repository.SavedScreenRepositoryImpl(context)
    val pendingEdit = com.thunder.lockstyles.domain.usecase.PendingEdit()
    val screenBridge = com.thunder.lockstyles.data.source.ScreenBridge(settingsRepository, faceRepository, applyComposition, wallpaperLibrary)
    val screenLibrary = com.thunder.lockstyles.data.repository.ScreenLibrary(savedScreens, screenBridge, wallpaperLibrary, com.thunder.lockstyles.data.source.ScreenSnapshots(context))
    val syncAppliedFace = SyncAppliedFaceUseCase(applyComposition)
    val createFace = CreateFaceUseCase(faceRepository)
    val deleteFace = DeleteFaceUseCase(faceRepository, settingsRepository, updateComposition, imageRepository)
    val getCompositionDraft = GetCompositionDraftUseCase(settingsRepository, faceRepository)
    val saveComposition = SaveCompositionUseCase(faceRepository, applyComposition, deleteFace)
    val observeAppliedFace = ObserveAppliedFaceUseCase(settingsRepository, faceRepository)
    val composePresetPreviews = ComposePresetPreviewsUseCase()
    val observeFaceData = ObserveFaceDataUseCase(faceDataRepository)
    val observeSampleFaceData = ObserveSampleFaceDataUseCase(faceDataRepository)
    val observeWeather = ObserveWeatherUseCase(faceDataRepository)
    val saveWeatherSettings = SaveWeatherSettingsUseCase(faceDataRepository)
    val refreshWeather = RefreshWeatherUseCase(faceDataRepository)
    val setWeatherLocation = SetWeatherLocationUseCase(faceDataRepository)
    val searchCities = SearchCitiesUseCase(faceDataRepository)
    val setWeatherCity = SetWeatherCityUseCase(faceDataRepository)
    val importImage = ImportImageUseCase(imageRepository)
    val importFont = ImportFontUseCase(fontRepository)
    val observeUserFonts = ObserveUserFontsUseCase(fontRepository)
    val observeDepthSettings = ObserveDepthSettingsUseCase(depthRepository)
    val observeDepthModel = ObserveDepthModelUseCase(depthRepository)
    val observeDepthModelDownload = ObserveDepthModelDownloadUseCase(depthRepository)
    val startDepthModelDownload = StartDepthModelDownloadUseCase(depthRepository)
    val pauseDepthModelDownload = PauseDepthModelDownloadUseCase(depthRepository)
    val setDepthOpacity = SetDepthOpacityUseCase(depthRepository)
    val setDepthCutout = SetDepthCutoutUseCase(depthRepository)
    val setDepthWidgetsFront = SetDepthWidgetsFrontUseCase(depthRepository, settingsRepository, updateComposition)
    val observeDepthStatus = ObserveDepthStatusUseCase(depthRepository)
    val retryDepth = RetryDepthUseCase(depthRepository)
    val observeDepthSubject = ObserveDepthSubjectUseCase(depthRepository)
    val setDepthEnabled = SetDepthEnabledUseCase(depthRepository)
    val getDefaultFace = GetDefaultFaceUseCase(faceRepository)
    val getFace = GetFaceUseCase(faceRepository)
    val setClockEnabled = SetClockEnabledUseCase(settingsRepository)
    val setBurnInProtection = SetBurnInProtectionUseCase(settingsRepository)
    val setDynamicClock = SetDynamicClockUseCase(settingsRepository)
    val setInstantReveal = SetInstantRevealUseCase(settingsRepository)
    val setLyricsOnline = SetLyricsOnlineUseCase(settingsRepository)
    val observeNowPlayingLyrics = ObserveNowPlayingLyricsUseCase(lyricsRepository)
    val setLyricsTuning = SetLyricsTuningUseCase(lyricsRepository)
    val searchLyricsVersions = SearchLyricsVersionsUseCase(lyricsRepository)
    val pinLyricsVersion = PinLyricsVersionUseCase(lyricsRepository)
    val observeLyricsNetwork = ObserveLyricsNetworkUseCase(lyricsRepository)
    val allowLyricsNetwork = AllowLyricsNetworkUseCase(lyricsRepository)
    val stopLyricsNetwork = StopLyricsNetworkUseCase(lyricsRepository)
    val setThemeMode = SetThemeModeUseCase(settingsRepository)
    val setUiStyle = SetUiStyleUseCase(settingsRepository)
    val setOnboardingDone = SetOnboardingDoneUseCase(settingsRepository)
    val exportPresets = ExportPresetsUseCase(presetTransferRepository)
    val readPresetFile = ReadPresetFileUseCase(presetTransferRepository)
    val importPresets = ImportPresetsUseCase(presetTransferRepository)
    val closePresetFile = ClosePresetFileUseCase(presetTransferRepository)
    val applyClockPreset = ApplyClockPresetUseCase(faceRepository, updateComposition)
    private val snapshotWidgets = SnapshotWidgetsUseCase(faceRepository)
    private val pruneOwnedFaces = PruneOwnedFacesUseCase(settingsRepository, faceRepository, deleteFace)
    val saveStylePreset = SaveStylePresetUseCase(settingsRepository, faceRepository, updateComposition, snapshotWidgets, pruneOwnedFaces)
    val updateStylePreset = UpdateStylePresetUseCase(settingsRepository, faceRepository, updateComposition, snapshotWidgets, pruneOwnedFaces)
    val duplicatePreset = DuplicatePresetUseCase(faceRepository, snapshotWidgets)
    val deletePreset = DeletePresetUseCase(deleteFace, pruneOwnedFaces)
    val groupItems = GroupItemsUseCase(getCompositionDraft, faceRepository, updateComposition, pruneOwnedFaces)
    val ungroupItem = UngroupItemUseCase(getCompositionDraft, faceRepository, updateComposition, pruneOwnedFaces)
    val removeFromGroup = RemoveFromGroupUseCase(ungroupItem, groupItems)
    val observeStyleStatus = ObserveStyleStatusUseCase(settingsRepository, faceRepository)
    val checkRoot = CheckRootUseCase(statusRepository)
    val getLicenses = GetLicensesUseCase(licenseRepository)
    val loadAppWidgets = LoadAppWidgetsUseCase(appWidgetRepository)
    val setUpAppWidget = SetUpAppWidgetUseCase(appWidgetRepository)
    val loadAppWidgetPreview = LoadAppWidgetPreviewUseCase(appWidgetRepository)
    val isSmartspacerInstalled = IsSmartspacerInstalledUseCase(smartspacerRepository)

    /** The system light / dark theme changed (or the app started): the design on the wallpaper follows it, on a background thread. */
    fun onNight(night: Boolean) {
        containerScope.launch(com.thunder.lockstyles.core.Work.background) { runCatching { wallpaperLibrary.onNight(night) } }
    }

    suspend fun handleLockscreenFrame(key: String, scale: Float) {
        val frame = wallpaperRepository.onLockscreenFrame(scale) ?: return
        depthProcessor.process(frame, scale, key)
    }
}
