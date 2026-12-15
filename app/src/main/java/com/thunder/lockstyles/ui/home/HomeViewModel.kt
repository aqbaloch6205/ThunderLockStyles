package com.thunder.lockstyles.ui.home

import android.content.IntentSender
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.usecase.ObserveDepthModelDownloadUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthSettingsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthStatusUseCase
import com.thunder.lockstyles.domain.usecase.PauseDepthModelDownloadUseCase
import com.thunder.lockstyles.domain.usecase.RetryDepthUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthCutoutUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthEnabledUseCase
import com.thunder.lockstyles.domain.usecase.SetDepthOpacityUseCase
import com.thunder.lockstyles.domain.usecase.StartDepthModelDownloadUseCase
import androidx.lifecycle.viewModelScope
import com.thunder.lockstyles.domain.editor.CustomFaces
import com.thunder.lockstyles.domain.editor.ElementFactory
import com.thunder.lockstyles.domain.editor.ItemGroups
import com.thunder.lockstyles.domain.editor.ItemPlacer
import com.thunder.lockstyles.domain.model.AppWidgetOption
import com.thunder.lockstyles.domain.model.AppWidgetRef
import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.Composition
import com.thunder.lockstyles.domain.model.CompositionItem
import com.thunder.lockstyles.domain.model.ElementKind
import com.thunder.lockstyles.domain.model.FaceGrid
import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.model.FacePlacement
import com.thunder.lockstyles.domain.model.FacePreset
import com.thunder.lockstyles.domain.model.ItemBounds
import com.thunder.lockstyles.domain.model.ItemState
import com.thunder.lockstyles.domain.model.StackNode
import com.thunder.lockstyles.domain.model.StyleStatus
import com.thunder.lockstyles.domain.usecase.ApplyClockPresetUseCase
import com.thunder.lockstyles.domain.usecase.ApplyWallpaperUseCase
import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import com.thunder.lockstyles.domain.usecase.ComposePresetPreviewsUseCase
import com.thunder.lockstyles.domain.usecase.CreateFaceUseCase
import com.thunder.lockstyles.domain.usecase.DeletePresetUseCase
import com.thunder.lockstyles.domain.usecase.DuplicatePresetUseCase
import com.thunder.lockstyles.domain.usecase.ImportImageUseCase
import com.thunder.lockstyles.domain.usecase.LoadAppWidgetPreviewUseCase
import com.thunder.lockstyles.domain.usecase.IsSmartspacerInstalledUseCase
import com.thunder.lockstyles.domain.usecase.LoadAppWidgetsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveAppliedFaceUseCase
import com.thunder.lockstyles.domain.usecase.ObserveFacesUseCase
import com.thunder.lockstyles.domain.usecase.ObserveLiveWallpaperUseCase
import com.thunder.lockstyles.domain.usecase.ObserveModuleStatusUseCase
import com.thunder.lockstyles.domain.usecase.ObserveSettingsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveStyleStatusUseCase
import com.thunder.lockstyles.domain.usecase.SaveStylePresetUseCase
import com.thunder.lockstyles.domain.usecase.SetUpAppWidgetUseCase
import com.thunder.lockstyles.domain.usecase.UpdateCompositionUseCase
import com.thunder.lockstyles.domain.usecase.UpdateStylePresetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class HomeViewModel(
    observeFaces: ObserveFacesUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    observeModuleStatus: ObserveModuleStatusUseCase,
    observeLiveWallpaper: ObserveLiveWallpaperUseCase,
    observeAppliedFace: ObserveAppliedFaceUseCase,
    composePresetPreviews: ComposePresetPreviewsUseCase,
    private val updateComposition: UpdateCompositionUseCase,
    private val createFace: CreateFaceUseCase,
    private val deletePreset: DeletePresetUseCase,
    private val duplicatePreset: DuplicatePresetUseCase,
    private val importImage: ImportImageUseCase,
    private val applyClockPreset: ApplyClockPresetUseCase,
    private val saveStylePreset: SaveStylePresetUseCase,
    private val updateStylePreset: UpdateStylePresetUseCase,
    observeStyleStatus: ObserveStyleStatusUseCase,
    private val loadAppWidgets: LoadAppWidgetsUseCase,
    private val setUpAppWidget: SetUpAppWidgetUseCase,
    private val loadAppWidgetPreview: LoadAppWidgetPreviewUseCase,
    private val isSmartspacerInstalled: IsSmartspacerInstalledUseCase,
    private val wallpaperLibrary: WallpaperLibraryRepository,
    private val applyWallpaper: ApplyWallpaperUseCase,
    private val pendingEdit: com.thunder.lockstyles.domain.usecase.PendingEdit,
    private val screenLibrary: com.thunder.lockstyles.data.repository.ScreenLibrary,
    observeDepthSettings: ObserveDepthSettingsUseCase,
    observeDepthStatus: ObserveDepthStatusUseCase,
    observeDepthModelDownload: ObserveDepthModelDownloadUseCase,
    private val setDepthEnabled: SetDepthEnabledUseCase,
    private val setDepthOpacity: SetDepthOpacityUseCase,
    private val setDepthCutout: SetDepthCutoutUseCase,
    private val retryDepth: RetryDepthUseCase,
    private val startDepthModelDownload: StartDepthModelDownloadUseCase,
    private val pauseDepthModelDownload: PauseDepthModelDownloadUseCase
) : ViewModel() {

    val depthUi: StateFlow<DepthUi> = combine(observeDepthSettings(), observeDepthStatus(), observeDepthModelDownload(), ::DepthUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), DepthUi())

    fun onDepthEnabledChange(enabled: Boolean) {
        viewModelScope.launch { setDepthEnabled(enabled) }
    }

    fun onDepthOpacityChange(opacity: Float) {
        viewModelScope.launch { setDepthOpacity(opacity) }
    }

    fun onDepthCutoutChange(cutout: CutoutSettings) {
        viewModelScope.launch { setDepthCutout(cutout) }
    }

    fun onDepthRetry() {
        viewModelScope.launch { retryDepth() }
    }

    fun onDepthModelDownload() = startDepthModelDownload()

    fun onDepthModelPause() = pauseDepthModelDownload()

    private val appWidgetList = MutableStateFlow<List<AppWidgetOption>?>(null)
    private val appWidgetSetupRequests = MutableSharedFlow<IntentSender>(extraBufferCapacity = 1)
    private val appWidgetSkips = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val smartspacerMissingEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var pendingAppWidget: PendingAppWidget? = null

    val appWidgets: StateFlow<List<AppWidgetOption>?> = appWidgetList
    val appWidgetSetups: SharedFlow<IntentSender> = appWidgetSetupRequests.asSharedFlow()
    val appWidgetSetupSkipped: SharedFlow<Unit> = appWidgetSkips.asSharedFlow()
    val smartspacerMissing: SharedFlow<Unit> = smartspacerMissingEvents.asSharedFlow()

    private val previewMode = MutableStateFlow(PreviewMode.LARGE)
    private val editing = MutableStateFlow<Int?>(null)
    private val tab = MutableStateFlow(FaceTab.CLOCK)
    private val item = MutableStateFlow<Int?>(null)
    private val focus = MutableStateFlow<String?>(null)
    private val editRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val editEvents: SharedFlow<Unit> = editRequests.asSharedFlow()
    private var measuredState: ItemState? = null
    private var measuredBounds: Map<Int, ItemBounds> = emptyMap()
    private var screenBottom: Float = DEFAULT_BOTTOM

    private val wallpaperEntries = MutableStateFlow<List<WallpaperEntry>>(emptyList())

    val wallpaperUi: StateFlow<WallpaperUi> = combine(
        wallpaperEntries,
        wallpaperLibrary.currentKey,
        wallpaperLibrary.linkedKeys,
        wallpaperLibrary.staged
    ) { entries, key, linked, staged -> WallpaperUi(entries, staged?.key ?: key, linked, staged != null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WallpaperUi())

    init {
        viewModelScope.launch { wallpaperEntries.value = wallpaperLibrary.entries() }
    }

    val styleStatus: StateFlow<StyleStatus> = observeStyleStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), StyleStatus())

    val liveWallpaper: StateFlow<Boolean> = observeLiveWallpaper()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

    private val catalog = combine(
        observeFaces(FaceKind.CLOCK),
        observeFaces(FaceKind.WEATHER),
        observeFaces(FaceKind.WIDGET)
    ) { clocks, weathers, widgets ->
        mapOf(FaceKind.CLOCK to clocks, FaceKind.WEATHER to weathers, FaceKind.WIDGET to widgets)
    }

    private val local = combine(previewMode, editing, tab, item, focus) { mode, style, selected, id, layer ->
        HomeLocalState(mode, style, selected, id, layer)
    }

    private val settingsState = observeSettings().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val effective: StateFlow<Composition?> = settingsState.map { it?.composition }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val previews: StateFlow<Map<Int, ClockFace>> = catalog
        .map { composePresetPreviews(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val uiState: StateFlow<HomeUiState> = combine(
        combine(catalog, previews) { faces, composed -> faces to composed },
        settingsState.filterNotNull(),
        observeModuleStatus(),
        observeAppliedFace(draft = effective),
        local
    ) { (faces, composed), settings, status, preview, current ->
        HomeUiState(
            tab = current.tab,
            faces = faces,
            presetPreviews = composed,
            clockStyle = settings.faceStyle,
            composition = settings.composition,
            preview = preview,
            clockEnabled = settings.clockEnabled,
            dynamicClock = settings.dynamicClock,
            moduleStatus = status,
            previewMode = current.mode,
            editingStyle = current.editing,
            selectedItem = current.item,
            focusedLayer = current.focus
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), HomeUiState())

    fun takePendingEdit(): Boolean = pendingEdit.take()

    private val savingScreen = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = savingScreen

    /**
     * "Save screen": the wallpaper that was only previewed is set, then the clock, layout and wallpaper are written into the
     * screen in use ([asNew]: into a new screen instead). Nothing is saved by itself. A progress holds the page until it is done.
     */
    fun saveScreen(asNew: Boolean, done: (Boolean) -> Unit) {
        if (savingScreen.value) return
        savingScreen.value = true
        viewModelScope.launch {
            val started = android.os.SystemClock.uptimeMillis()
            val ok = runCatching {
                applyWallpaper.commit()
                wallpaperLibrary.awaitApplied()
                if (asNew) screenLibrary.saveAsNew() != null else screenLibrary.saveActive() != null
            }.getOrDefault(false)
            kotlinx.coroutines.delay((MIN_SAVE_MS - (android.os.SystemClock.uptimeMillis() - started)).coerceAtLeast(0L))
            savingScreen.value = false
            done(ok)
        }
    }

    fun onTabChange(selected: FaceTab) {
        if (selected == FaceTab.WALLPAPERS) {
            wallpaperLibrary.refreshKey()
            viewModelScope.launch { wallpaperLibrary.syncWithStyles() }
        }
        tab.value = selected
    }

    /** Only previews the wallpaper (like the OEM wallpaper pickers); it is set when Apply is tapped. */
    fun onWallpaperSelected(entry: WallpaperEntry, dark: Boolean) {
        viewModelScope.launch(Dispatchers.Default) {
            // tapping the wallpaper that is already on brings back the real one
            if (entry.key == wallpaperLibrary.currentKey.value) wallpaperLibrary.discardStaged() else wallpaperLibrary.stage(entry, dark)
        }
    }

    fun onWallpaperApply() {
        viewModelScope.launch(Dispatchers.Default) { applyWallpaper.commit() }
    }

    fun onWallpaperCancel() = wallpaperLibrary.discardStaged()

    /** A wallpaper that has a light and a dark picture follows the system theme. */
    fun onSystemTheme(dark: Boolean) {
        viewModelScope.launch(Dispatchers.Default) {
            // a wallpaper that is only being previewed follows the theme too
            wallpaperLibrary.staged.value?.let { entry ->
                if (entry.lightPath != null && entry.darkPath != null) wallpaperLibrary.stage(entry, dark)
                return@launch
            }
            wallpaperLibrary.onNight(dark)
        }
    }

    fun onWallpaperPhoto(uri: android.net.Uri, dark: Boolean) {
        viewModelScope.launch {
            val entry = wallpaperLibrary.addPhoto(uri) ?: return@launch
            wallpaperEntries.value = wallpaperLibrary.entries()
            wallpaperLibrary.stage(entry, dark)
        }
    }

    suspend fun wallpaperThumbnail(entry: WallpaperEntry, dark: Boolean, width: Int): Bitmap? =
        wallpaperLibrary.thumbnail(entry, dark, width)

    fun onItemSelected(id: Int?) {
        item.value = id
        focus.value = null
        val state = uiState.value
        val selected = id?.let { state.composition.item(it) } ?: return
        tab.value = if (selected.clock) FaceTab.CLOCK else FaceTab.WIDGETS
    }

    fun onLayerFocused(id: Int, layer: String?) {
        item.value = id
        focus.value = layer
    }

    fun onItemsMeasured(state: ItemState, bounds: Map<Int, ItemBounds>, maxY: Float) {
        measuredState = state
        measuredBounds = bounds
        if (maxY > 0f) screenBottom = maxY
    }

    fun onFaceSelected(style: Int) {
        val state = uiState.value
        val selected = FaceKind.of(style) ?: return
        viewModelScope.launch {
            if (selected == FaceKind.CLOCK) {
                applyClockPreset(style)
                return@launch
            }
            val face = state.faceOf(style) ?: return@launch
            val large = spotFor(state, face, ItemState.LARGE)
            val small = spotFor(state, face, ItemState.SMALL)
            val id = state.composition.nextId
            updateComposition { it.add(style, large, small) }
            item.value = id
            focus.value = null
            withTimeoutOrNull(SETTLE_TIMEOUT) { settingsState.first { it?.composition?.item(id) != null } } ?: return@launch
            editRequests.tryEmit(Unit)
        }
    }

    fun onAddElement(kind: ElementKind, name: String, text: String) {
        val face = if (kind == ElementKind.TEXT) CustomFaces.text(name, text) else CustomFaces.element(name, ElementFactory.create(kind, text))
        face ?: return
        viewModelScope.launch { addCreated(createFace(FaceKind.WIDGET, face)) }
    }

    fun onAddImage(uri: String, name: String) {
        viewModelScope.launch {
            val image = importImage(uri) ?: return@launch
            addCreated(createFace(FaceKind.WIDGET, CustomFaces.image(name, image)))
        }
    }

    fun onLoadAppWidgets() {
        viewModelScope.launch { appWidgetList.value = loadAppWidgets() }
    }

    suspend fun appWidgetPreview(provider: String): Bitmap? = loadAppWidgetPreview(provider)

    fun onAddSmartspace(name: String) {
        if (isSmartspacerInstalled()) onAddElement(ElementKind.SMARTSPACE, name, "") else smartspacerMissingEvents.tryEmit(Unit)
    }

    fun onAddAppWidget(option: AppWidgetOption) {
        viewModelScope.launch {
            val pending = PendingAppWidget(AppWidgetRef.create(option.provider), option)
            if (option.configurable) {
                val sender = setUpAppWidget(pending.ref)
                if (sender != null) {
                    pendingAppWidget = pending
                    appWidgetSetupRequests.emit(sender)
                    return@launch
                }
                appWidgetSkips.emit(Unit)
            }
            addAppWidget(pending)
        }
    }

    fun onAppWidgetSetupResult(done: Boolean) {
        val pending = pendingAppWidget ?: return
        pendingAppWidget = null
        if (done) viewModelScope.launch { addAppWidget(pending) }
    }

    private suspend fun addAppWidget(pending: PendingAppWidget) {
        val option = pending.option
        val face = CustomFaces.element(option.label, ElementFactory.appWidget(pending.ref, option.aspect, option.size)) ?: return
        addCreated(createFace(FaceKind.WIDGET, face))
    }

    private suspend fun addCreated(style: Int) {
        withTimeoutOrNull(CREATE_TIMEOUT) { uiState.first { it.faceOf(style) != null } } ?: return
        onFaceSelected(style)
    }

    private fun spotFor(state: HomeUiState, face: ClockFace, itemState: ItemState): FacePlacement {
        val large = itemState == ItemState.LARGE
        val bounds = state.composition.items.associate { target ->
            target.id to if (measuredState == itemState) measuredBounds[target.id] else estimate(state, target, itemState)
        }
        val occupied = bounds.values.filterNotNull()
        val (width, height) = sizeOf(face, large)
        val clock = state.composition.clockItem?.let { bounds[it.id] }
        return ItemPlacer.place(occupied, width, height, (clock?.bottom ?: 0f) + ITEM_GAP, screenBottom)
    }

    private fun estimate(state: HomeUiState, target: CompositionItem, itemState: ItemState): ItemBounds? {
        val large = itemState == ItemState.LARGE
        val face = (if (target.clock) state.clockPreset?.face else state.faceOf(target.style)) ?: return null
        val placement = target.placement(itemState) ?: (if (large) face.large.placement else face.small.placement)
        val (width, height) = if (target.clock) (if (large) CLOCK_LARGE else CLOCK_SMALL) else sizeOf(face, large)
        return ItemBounds.of(placement, width, height)
    }

    private fun sizeOf(face: ClockFace, large: Boolean): Pair<Float, Float> {
        val root = (if (large) face.large else face.small) as? StackNode
        val width = root?.width ?: FaceGrid.width(face.span.coerceIn(1, FaceGrid.ROW_CELLS)) * (if (large) 1f else SMALL_SCALE)
        val height = root?.height ?: INLINE_HEIGHT * (if (large) 1f else SMALL_SCALE)
        return width to height
    }

    fun editTarget(): String? {
        val state = uiState.value
        state.focusedLayer?.let { return it }
        val selected = state.selectedItem?.let { state.composition.item(it) } ?: return null
        return ItemGroups.keyOfItem(selected.id, selected.clock)
    }

    fun onDuplicate(preset: FacePreset, name: String) {
        viewModelScope.launch { duplicatePreset(preset, name) }
    }

    fun saveAsPreset(name: String) {
        viewModelScope.launch { saveStylePreset(name) }
    }

    fun updatePreset(style: Int) {
        viewModelScope.launch { updateStylePreset(style) }
    }

    fun onDelete(preset: FacePreset) {
        viewModelScope.launch { deletePreset(preset) }
    }

    fun onPreviewModeChange(mode: PreviewMode) {
        if (mode == PreviewMode.SMALL && settingsState.value?.dynamicClock == false) return
        previewMode.value = mode
    }

    fun onEdit(style: Int) {
        editing.value = style
    }

    fun onEditDone() {
        editing.value = null
        // closing without Save screen drops a wallpaper that was only previewed
        wallpaperLibrary.discardStaged()
    }

    override fun onCleared() {
        // a wallpaper that was only previewed is not kept when the page is left
        wallpaperLibrary.discardStaged()
    }
}

private const val STOP_TIMEOUT = 5_000L
private const val ITEM_GAP = 0.03f
private const val DEFAULT_BOTTOM = 1.9f
private const val SMALL_SCALE = 0.62f
private const val INLINE_HEIGHT = 0.08f
private val CLOCK_LARGE = 0.9f to 0.45f
private val CLOCK_SMALL = 0.45f to 0.2f

private const val CREATE_TIMEOUT = 3_000L
private const val SETTLE_TIMEOUT = 1_500L

private const val MIN_SAVE_MS = 700L
