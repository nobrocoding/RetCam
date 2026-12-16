package com.example.ui.camera

import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CameraPrefs
import com.example.data.local.CameraPrefsStore
import com.example.data.local.PrintEntity
import com.example.data.model.AspectFormat
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.CompositionOverlay
import com.example.data.model.FilmPack
import com.example.data.model.FlashMode
import com.example.data.model.HistogramData
import com.example.data.model.HistogramMode
import com.example.data.model.LevelOrientation
import com.example.data.model.ProAutomationState
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProControlTab
import com.example.data.model.ProCoreControl
import com.example.data.model.ProFocusMode
import com.example.data.model.ProSettings
import com.example.data.model.ThemeMode
import com.example.data.model.WbPreset
import com.example.data.repository.FilmPackRepository
import com.example.data.repository.FilmPreviewCache
import com.example.data.repository.PrintRepository
import com.example.graphics.FilmShaderRenderer
import com.example.graphics.PolaroidFrameCompositor
import com.example.ui.components.ActionPopupState
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EjectedPrintState(
    val print: PrintEntity,
    val sessionKey: Long = print.createdAt,
    val developmentProgress: Float = 0f,
    val shakePulseCount: Int = 0,
    val isProcessingGpu: Boolean = false,
    val pendingBitmap: Bitmap? = null
)

/** Active countdown HUD state while capturing a 4-shot Photo Booth strip sequence. */
data class PhotoBoothSequenceState(
    val currentShotIndex: Int, // 1..4
    val totalShots: Int = 4,
    val countdownSeconds: Int, // 3, 2, 1, or 0 while snapping / pausing between shots
    val isInterShotPause: Boolean = false
)

/** State driving the tactile film-pack cartridge swap / reload animation. */
data class FilmSwapAnimationState(
    val eventId: Long = System.nanoTime(),
    val oldPackId: String = "",
    val oldPackName: String,
    val oldCartridgeColorHex: String = "#2A2A2D",
    val oldCartridgeAccentHex: String = "#E87A3E",
    val newPackId: String = "",
    val newPackName: String,
    val newPackCategory: String,
    val newCartridgeColorHex: String = "#2A2A2D",
    val newCartridgeAccentHex: String = "#E87A3E",
    val targetShots: Int,
    val swapDirection: Int = 1,
    val isReloadSamePack: Boolean = false
)

data class CameraUiState(
    val remainingShots: Int = CameraPrefs.MAX_SHOTS_PER_PACK,
    val maxShots: Int = CameraPrefs.MAX_SHOTS_PER_PACK,
    val flashMode: FlashMode = FlashMode.AUTO,
    val showFlashBadge: Boolean = false,
    val frontScreenFlashActive: Boolean = false,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 8f,
    val aspectFormat: AspectFormat = AspectFormat.SQUARE_1_1,
    val showFormatBadge: Boolean = false,
    val allFilmPacks: List<FilmPack> = listOf(FilmPack.FallbackPlaceholder),
    val filmPacks: List<FilmPack> = listOf(FilmPack.FallbackPlaceholder),
    val hiddenFilmPackIds: Set<String> = emptySet(),
    val packPreviewModels: Map<String, String> = emptyMap(),
    val selectedFilmPack: FilmPack = FilmPack.FallbackPlaceholder,
    val latestPrint: PrintEntity? = null,
    val recentPrints: List<PrintEntity> = emptyList(),
    val totalPrintsCount: Int = 0,
    val isCapturing: Boolean = false,
    val shutterFlashVisible: Boolean = false,
    val photoBoothSequence: PhotoBoothSequenceState? = null,
    val photoBoothAutoMode: Boolean = false,
    val manualPhotoBoothShotsTaken: Int = 0,
    val ejectedPrint: EjectedPrintState? = null,
    val filmSwapAnimation: FilmSwapAnimationState? = null,
    val ledFlickerTriggerId: Long = 0L,
    val isSoundMuted: Boolean = false,
    val actionPopupsEnabled: Boolean = true,
    val recycleBinEnabled: Boolean = true,
    val recycleBinRetentionDays: Int = CameraPrefs.DEFAULT_RECYCLE_BIN_RETENTION_DAYS,
    val showGrid: Boolean = false,
    val showSpiritLevel: Boolean = false,
    val inverseLightLiquidGlass: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showSettingsDialog: Boolean = false,
    val showFilmPackSheet: Boolean = false,
    val showReloadDialog: Boolean = false,
    val actionPopup: ActionPopupState? = null,
    // Pro Mode state
    val proModeEnabled: Boolean = false,
    val proSettings: ProSettings = ProSettings.Default,
    val proCapabilities: CameraHardwareCapabilities = CameraHardwareCapabilities(),
    val selectedCoreControl: ProCoreControl = ProCoreControl.ISO,
    val selectedProTab: ProControlTab = ProControlTab.ASSIST,
    val isProPanelExpanded: Boolean = true,
    val showProToolsSheet: Boolean = false,
    val isMfDragging: Boolean = false,
    val histogramData: HistogramData = HistogramData(),
    val levelOrientation: LevelOrientation = LevelOrientation(),
    val hasPresetC1: Boolean = false,
    val hasPresetC2: Boolean = false,
    val proAutomationState: ProAutomationState? = null
)

class CameraViewModel(
    private val filmPackRepository: FilmPackRepository,
    private val filmPreviewCache: FilmPreviewCache,
    private val printRepository: PrintRepository,
    private val cameraPrefsStore: CameraPrefsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val loadedPacksFlow = MutableStateFlow<List<FilmPack>>(listOf(FilmPack.FallbackPlaceholder))
    private val proSettingsAdapter = Moshi.Builder().build().adapter(ProSettings::class.java)
    private var cachedPresetC1Json: String? = null
    private var cachedPresetC2Json: String? = null
    private var developmentJob: Job? = null
    private var formatBadgeJob: Job? = null
    private var flashBadgeJob: Job? = null
    private var captureJob: Job? = null
    private val manualPhotoBoothFrames = mutableListOf<Bitmap>()
    private var pendingPhotoBoothAutoMode: Boolean? = null

    init {
        viewModelScope.launch {
            // Auto-purge Recycle Bin items older than the user's configured retention period on startup
            val retentionDays = cameraPrefsStore.prefsFlow.first().recycleBinRetentionDays
            printRepository.purgeExpiredRecycleBin(retentionDays)
        }

        viewModelScope.launch {
            val packs = filmPackRepository.loadFilmPacks()
            loadedPacksFlow.value = packs
            // Warm local offline preview cache on first launch (assets/previews -> filesDir/previews)
            filmPreviewCache.prefetchAll(packs)
        }

        viewModelScope.launch {
            filmPreviewCache.previewModels.collect { previewMap ->
                _uiState.update { it.copy(packPreviewModels = previewMap) }
            }
        }

        viewModelScope.launch {
            combine(
                cameraPrefsStore.prefsFlow,
                loadedPacksFlow,
                printRepository.allPrints
            ) { prefs, packs, prints ->
                Triple(prefs, packs, prints)
            }.collect { (prefs, packs, prints) ->
                val visiblePacks = packs.filterNot { it.id in prefs.hiddenFilmPackIds }
                    .ifEmpty { packs.take(1) }

                val resolvedPack = visiblePacks.firstOrNull { it.id == prefs.selectedFilmPackId }
                    ?: visiblePacks.firstOrNull()
                    ?: FilmPack.FallbackPlaceholder

                val safeViewfinderFormat = if (prefs.aspectFormat == AspectFormat.PHOTO_BOOTH_STRIP) {
                    AspectFormat.SQUARE_1_1
                } else {
                    prefs.aspectFormat
                }

                val packMaxShots = resolvedPack.defaultShotCount

                cachedPresetC1Json = prefs.proPresetC1Json
                cachedPresetC2Json = prefs.proPresetC2Json

                _uiState.update { state ->
                    val syncedEjected = state.ejectedPrint?.let { current ->
                        if (current.print.id > 0L) {
                            val updatedEntity = prints.firstOrNull { it.id == current.print.id }
                            if (updatedEntity != null) current.copy(print = updatedEntity) else current
                        } else {
                            current
                        }
                    }
                    state.copy(
                        remainingShots = prefs.remainingShots.coerceIn(0, packMaxShots),
                        maxShots = packMaxShots,
                        flashMode = prefs.flashMode,
                        aspectFormat = safeViewfinderFormat,
                        isSoundMuted = prefs.soundMuted,
                        actionPopupsEnabled = prefs.actionPopupsEnabled,
                        recycleBinEnabled = prefs.recycleBinEnabled,
                        recycleBinRetentionDays = prefs.recycleBinRetentionDays,
                        showGrid = prefs.showGrid,
                        showSpiritLevel = prefs.showSpiritLevel,
                        inverseLightLiquidGlass = prefs.inverseLightLiquidGlass,
                        themeMode = prefs.themeMode,
                        proModeEnabled = prefs.proModeEnabled,
                        proSettings = state.proSettings.copy(
                            compositionOverlay = if (prefs.showGrid) {
                                CompositionOverlay.RULE_OF_THIRDS
                            } else {
                                CompositionOverlay.NONE
                            },
                            showSpiritLevel = prefs.showSpiritLevel
                        ),
                        hasPresetC1 = !prefs.proPresetC1Json.isNullOrBlank(),
                        hasPresetC2 = !prefs.proPresetC2Json.isNullOrBlank(),
                        photoBoothAutoMode = run {
                            val pending = pendingPhotoBoothAutoMode
                            if (pending != null && pending == prefs.photoBoothAutoMode) {
                                pendingPhotoBoothAutoMode = null
                            }
                            pending ?: prefs.photoBoothAutoMode
                        },
                        allFilmPacks = packs,
                        filmPacks = visiblePacks,
                        hiddenFilmPackIds = prefs.hiddenFilmPackIds,
                        selectedFilmPack = resolvedPack,
                        latestPrint = prints.firstOrNull(),
                        recentPrints = prints.take(2),
                        totalPrintsCount = prints.size,
                        ejectedPrint = syncedEjected
                    )
                }
            }
        }
    }

    fun toggleFlashMode() {
        val next = _uiState.value.flashMode.next()
        _uiState.update { it.copy(flashMode = next, showFlashBadge = true) }
        viewModelScope.launch {
            cameraPrefsStore.setFlashMode(next)
        }
        flashBadgeJob?.cancel()
        flashBadgeJob = viewModelScope.launch {
            delay(1_200L)
            _uiState.update { it.copy(showFlashBadge = false) }
        }
    }

    fun cycleAspectFormat() {
        // Aspect ratio is strictly locked while Photo Booth (4-Shot Strip) mode is active
        if (_uiState.value.selectedFilmPack.isPhotoBooth) return

        val nextFormat = _uiState.value.aspectFormat.next()
        _uiState.update { it.copy(aspectFormat = nextFormat, showFormatBadge = true) }
        viewModelScope.launch {
            cameraPrefsStore.setAspectFormat(nextFormat)
        }
        formatBadgeJob?.cancel()
        formatBadgeJob = viewModelScope.launch {
            delay(1_400L)
            _uiState.update { it.copy(showFormatBadge = false) }
        }
    }

    fun onZoomRangeChanged(minZoom: Float, maxZoom: Float) {
        val safeMin = minZoom.takeIf { it.isFinite() && it > 0f }?.coerceAtMost(1f) ?: 1f
        val safeMax = maxZoom.takeIf { it.isFinite() && it >= safeMin }?.coerceAtMost(8f) ?: 8f
        _uiState.update { state ->
            state.copy(
                minZoomRatio = safeMin,
                maxZoomRatio = safeMax,
                zoomRatio = state.zoomRatio.coerceIn(safeMin, safeMax)
            )
        }
    }

    fun setZoomRatio(zoom: Float) {
        _uiState.update { state ->
            state.copy(zoomRatio = zoom.coerceIn(state.minZoomRatio, state.maxZoomRatio))
        }
    }

    fun toggleLensFacing() {
        if (_uiState.value.isCapturing) return
        _uiState.update { state ->
            val nextLens = if (state.lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            state.copy(
                lensFacing = nextLens,
                zoomRatio = 1f,
                proSettings = state.proSettings.copy(selectedPhysicalLensId = null)
            )
        }
    }

    fun onLensResolved(actualLensFacing: Int) {
        _uiState.update { state ->
            if (state.lensFacing == actualLensFacing) state
            else state.copy(lensFacing = actualLensFacing)
        }
    }

    // ---- Pro Mode Controls ----

    fun toggleProMode() {
        val next = !_uiState.value.proModeEnabled
        if (!next) {
            stopProAutomation()
        }
        _uiState.update {
            it.copy(
                proModeEnabled = next,
                isProPanelExpanded = if (next) true else it.isProPanelExpanded,
                showProToolsSheet = if (!next) false else it.showProToolsSheet,
                isMfDragging = false
            )
        }
        viewModelScope.launch {
            cameraPrefsStore.setProModeEnabled(next)
        }
    }

    fun selectCoreControl(control: ProCoreControl) {
        _uiState.update { it.copy(selectedCoreControl = control) }
    }

    /**
     * Toggles Auto mode independently for one of the 5 core Pro controls (ISO, SHUTTER, EV, MF, WB)
     * so users can manually dial in a single parameter while leaving the rest on Auto.
     */
    fun toggleCoreControlAuto(control: ProCoreControl) {
        _uiState.update { state ->
            val current = state.proSettings
            val updated = when (control) {
                ProCoreControl.ISO -> current.copy(isoAuto = !current.isoAuto)
                ProCoreControl.SHUTTER -> current.copy(shutterAuto = !current.shutterAuto)
                ProCoreControl.EV -> if (current.evAuto) {
                    current.copy(evAuto = false)
                } else {
                    current.copy(evAuto = true, evCompensationStops = 0f)
                }
                ProCoreControl.MF -> if (current.focusMode == ProFocusMode.MF) {
                    current.copy(focusMode = ProFocusMode.AF_S)
                } else {
                    current.copy(focusMode = ProFocusMode.MF)
                }
                ProCoreControl.WB -> if (current.wbAuto) {
                    current.copy(wbAuto = false, wbPreset = WbPreset.CUSTOM)
                } else {
                    current.copy(wbAuto = true, wbPreset = WbPreset.AUTO)
                }
            }
            state.copy(proSettings = updated.clampedTo(state.proCapabilities))
        }
    }

    fun cycleCaptureFormat() {
        _uiState.update { state ->
            val next = if (state.proSettings.captureFormat == ProCaptureFormat.JPEG) {
                ProCaptureFormat.RAW_DNG
            } else {
                ProCaptureFormat.JPEG
            }
            state.copy(proSettings = state.proSettings.copy(captureFormat = next))
        }
    }

    fun cycleFocusMode() {
        _uiState.update { state ->
            val next = if (state.proSettings.focusMode == ProFocusMode.MF) {
                ProFocusMode.AF_S
            } else {
                ProFocusMode.MF
            }
            state.copy(
                proSettings = state.proSettings.copy(focusMode = next)
                    .clampedTo(state.proCapabilities)
            )
        }
    }

    fun openProToolsSheet() {
        _uiState.update { it.copy(showProToolsSheet = true) }
    }

    fun dismissProToolsSheet() {
        _uiState.update { it.copy(showProToolsSheet = false) }
    }

    fun selectProTab(tab: ProControlTab) {
        _uiState.update { it.copy(selectedProTab = tab, isProPanelExpanded = true) }
    }

    fun toggleProPanelExpanded() {
        _uiState.update { it.copy(isProPanelExpanded = !it.isProPanelExpanded) }
    }

    fun setMfDragging(dragging: Boolean) {
        _uiState.update { it.copy(isMfDragging = dragging) }
    }

    fun updateProSettings(transform: (ProSettings) -> ProSettings) {
        var gridChangedTo: Boolean? = null
        var spiritLevelChangedTo: Boolean? = null
        _uiState.update { state ->
            val updated = transform(state.proSettings).clampedTo(state.proCapabilities)
            val newShowGrid = updated.compositionOverlay == CompositionOverlay.RULE_OF_THIRDS
            if (newShowGrid != state.showGrid) {
                gridChangedTo = newShowGrid
            }
            if (updated.showSpiritLevel != state.showSpiritLevel) {
                spiritLevelChangedTo = updated.showSpiritLevel
            }
            state.copy(
                proSettings = updated,
                showGrid = newShowGrid,
                showSpiritLevel = updated.showSpiritLevel
            )
        }
        gridChangedTo?.let { enabled ->
            viewModelScope.launch { cameraPrefsStore.setShowGrid(enabled) }
        }
        spiritLevelChangedTo?.let { enabled ->
            viewModelScope.launch { cameraPrefsStore.setShowSpiritLevel(enabled) }
        }
    }

    fun onCapabilitiesReady(capabilities: CameraHardwareCapabilities) {
        _uiState.update { state ->
            state.copy(
                proCapabilities = capabilities,
                proSettings = state.proSettings.clampedTo(capabilities)
            )
        }
    }

    fun onHistogramUpdate(data: HistogramData) {
        _uiState.update { it.copy(histogramData = data) }
    }

    fun cycleHistogramMode() {
        _uiState.update { state ->
            val next = when (state.proSettings.histogramMode) {
                HistogramMode.RGB -> HistogramMode.LUMA
                HistogramMode.LUMA -> HistogramMode.RGB
                HistogramMode.OFF -> HistogramMode.RGB
            }
            state.copy(proSettings = state.proSettings.copy(histogramMode = next))
        }
    }

    fun onLevelOrientationChanged(orientation: LevelOrientation) {
        _uiState.update { it.copy(levelOrientation = orientation) }
    }

    fun setCustomLut(name: String, path: String) {
        _uiState.update { state ->
            state.copy(
                proSettings = state.proSettings.copy(
                    customLutName = name,
                    customLutPath = path
                )
            )
        }
        showStatusMessage("Loaded LUT: $name")
    }

    fun clearCustomLut() {
        _uiState.update { state ->
            state.copy(
                proSettings = state.proSettings.copy(
                    customLutName = null,
                    customLutPath = null
                )
            )
        }
        showStatusMessage("Removed custom LUT")
    }

    fun saveProPreset(slot: Int) {
        val snapshot = _uiState.value.proSettings
        val json = runCatching { proSettingsAdapter.toJson(snapshot) }.getOrNull() ?: return
        if (slot == 1) cachedPresetC1Json = json else cachedPresetC2Json = json
        _uiState.update {
            if (slot == 1) it.copy(hasPresetC1 = true) else it.copy(hasPresetC2 = true)
        }
        viewModelScope.launch {
            cameraPrefsStore.saveProPreset(slot, json)
        }
        showStatusMessage("Saved Pro Preset C$slot")
    }

    fun loadProPreset(slot: Int) {
        val rawJson = if (slot == 1) cachedPresetC1Json else cachedPresetC2Json
        if (rawJson.isNullOrBlank()) {
            showStatusMessage("Preset C$slot is empty")
            return
        }
        // Gracefully map any legacy enum names saved by older app versions
        val sanitizedJson = rawJson
            .replace("\"HEIF\"", "\"JPEG\"")
            .replace("\"RAW_PLUS_JPEG\"", "\"RAW_DNG\"")
            .replace("\"GOLDEN_RATIO\"", "\"RULE_OF_THIRDS\"")
            .replace("\"CENTER_CROSSHAIR\"", "\"RULE_OF_THIRDS\"")
        val parsed = runCatching { proSettingsAdapter.fromJson(sanitizedJson) }.getOrNull()
        if (parsed != null) {
            _uiState.update { state ->
                state.copy(proSettings = parsed.clampedTo(state.proCapabilities))
            }
            showStatusMessage("Loaded Pro Preset C$slot")
        } else {
            showStatusMessage("Unable to read Preset C$slot", isError = true)
        }
    }

    fun resetProSettings() {
        stopProAutomation()
        _uiState.update { state ->
            val resetBase = ProSettings.Default.copy(
                compositionOverlay = if (state.showGrid) {
                    CompositionOverlay.RULE_OF_THIRDS
                } else {
                    CompositionOverlay.NONE
                },
                showSpiritLevel = state.showSpiritLevel
            )
            state.copy(proSettings = resetBase.clampedTo(state.proCapabilities))
        }
        showStatusMessage("Pro Mode reset to defaults")
    }

    fun stopProAutomation() {
        if (_uiState.value.proAutomationState != null) {
            captureJob?.cancel()
            captureJob = null
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    proAutomationState = null,
                    shutterFlashVisible = false,
                    frontScreenFlashActive = false
                )
            }
        }
    }

    fun openFilmPackSheet() {
        if (_uiState.value.isCapturing) return
        _uiState.update { it.copy(showFilmPackSheet = true) }
    }

    fun dismissFilmPackSheet() {
        _uiState.update { it.copy(showFilmPackSheet = false) }
    }

    fun openSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun dismissSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun setSoundMuted(muted: Boolean) {
        _uiState.update { it.copy(isSoundMuted = muted) }
        viewModelScope.launch {
            cameraPrefsStore.setSoundMuted(muted)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            cameraPrefsStore.setThemeMode(mode)
        }
    }

    fun setActionPopupsEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                actionPopupsEnabled = enabled,
                actionPopup = if (!enabled) null else state.actionPopup
            )
        }
        viewModelScope.launch {
            cameraPrefsStore.setActionPopupsEnabled(enabled)
        }
    }

    fun setRecycleBinEnabled(enabled: Boolean) {
        _uiState.update { it.copy(recycleBinEnabled = enabled) }
        viewModelScope.launch {
            cameraPrefsStore.setRecycleBinEnabled(enabled)
        }
    }

    fun setRecycleBinRetentionDays(days: Int) {
        val safeDays = if (days in CameraPrefs.VALID_RETENTION_DAYS) {
            days
        } else {
            CameraPrefs.DEFAULT_RECYCLE_BIN_RETENTION_DAYS
        }
        _uiState.update { it.copy(recycleBinRetentionDays = safeDays) }
        viewModelScope.launch {
            cameraPrefsStore.setRecycleBinRetentionDays(safeDays)
            printRepository.purgeExpiredRecycleBin(safeDays)
        }
    }

    fun setShowGrid(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                showGrid = enabled,
                proSettings = state.proSettings.copy(
                    compositionOverlay = if (enabled) {
                        CompositionOverlay.RULE_OF_THIRDS
                    } else {
                        CompositionOverlay.NONE
                    }
                )
            )
        }
        viewModelScope.launch {
            cameraPrefsStore.setShowGrid(enabled)
        }
    }

    fun setShowSpiritLevel(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                showSpiritLevel = enabled,
                proSettings = state.proSettings.copy(showSpiritLevel = enabled)
            )
        }
        viewModelScope.launch {
            cameraPrefsStore.setShowSpiritLevel(enabled)
        }
    }

    fun setInverseLightLiquidGlass(enabled: Boolean) {
        _uiState.update { it.copy(inverseLightLiquidGlass = enabled) }
        viewModelScope.launch {
            cameraPrefsStore.setInverseLightLiquidGlass(enabled)
        }
    }

    fun setFilmPackVisible(packId: String, visible: Boolean) {
        val state = _uiState.value
        val allPacks = state.allFilmPacks
        val updatedHidden = if (visible) {
            state.hiddenFilmPackIds - packId
        } else {
            val candidate = state.hiddenFilmPackIds + packId
            // Always keep at least 1 film pack enabled in the scroller
            if (allPacks.none { it.id !in candidate }) return
            candidate
        }

        val updatedVisible = allPacks.filterNot { it.id in updatedHidden }
        val activeHidden = state.selectedFilmPack.id in updatedHidden
        val fallbackActive = if (activeHidden) updatedVisible.firstOrNull() else null

        _uiState.update { current ->
            current.copy(
                hiddenFilmPackIds = updatedHidden,
                filmPacks = updatedVisible.ifEmpty { current.filmPacks },
                selectedFilmPack = fallbackActive ?: current.selectedFilmPack,
                maxShots = fallbackActive?.defaultShotCount ?: current.maxShots,
                remainingShots = fallbackActive?.defaultShotCount ?: current.remainingShots
            )
        }

        viewModelScope.launch {
            cameraPrefsStore.setHiddenFilmPackIds(updatedHidden)
            if (fallbackActive != null) {
                cameraPrefsStore.loadFilmPack(fallbackActive.id, fallbackActive.defaultShotCount)
            }
        }
    }

    fun showAllFilmPacks() {
        _uiState.update { state ->
            state.copy(
                hiddenFilmPackIds = emptySet(),
                filmPacks = state.allFilmPacks
            )
        }
        viewModelScope.launch {
            cameraPrefsStore.setHiddenFilmPackIds(emptySet())
        }
    }

    fun onFilmSwapAnimationComplete(eventId: Long) {
        _uiState.update { state ->
            if (state.filmSwapAnimation?.eventId == eventId) {
                state.copy(filmSwapAnimation = null)
            } else {
                state
            }
        }
    }

    fun setPhotoBoothAutoMode(auto: Boolean) {
        if (_uiState.value.isCapturing || captureJob?.isActive == true) return
        if (auto && manualPhotoBoothFrames.isNotEmpty()) {
            clearManualPhotoBoothShots()
        }
        pendingPhotoBoothAutoMode = auto
        _uiState.update { it.copy(photoBoothAutoMode = auto) }
        viewModelScope.launch {
            cameraPrefsStore.setPhotoBoothAutoMode(auto)
        }
    }

    fun clearManualPhotoBoothShots() {
        manualPhotoBoothFrames.forEach { if (!it.isRecycled) it.recycle() }
        manualPhotoBoothFrames.clear()
        _uiState.update { it.copy(manualPhotoBoothShotsTaken = 0) }
    }

    fun selectFilmPack(pack: FilmPack, swapDirection: Int? = null) {
        val currentState = _uiState.value
        val currentPack = currentState.selectedFilmPack
        val isDifferentPack = currentPack.id != pack.id
        if (!isDifferentPack) return

        if (manualPhotoBoothFrames.isNotEmpty()) {
            clearManualPhotoBoothShots()
        }

        val resolvedDirection = when {
            swapDirection != null -> if (swapDirection < 0) -1 else 1
            else -> {
                val oldIdx = currentState.filmPacks.indexOfFirst { it.id == currentPack.id }
                val newIdx = currentState.filmPacks.indexOfFirst { it.id == pack.id }
                if (oldIdx >= 0 && newIdx >= 0 && newIdx < oldIdx) -1 else 1
            }
        }

        val resetShots = pack.defaultShotCount
        val swapEventId = System.nanoTime()
        _uiState.update {
            it.copy(
                selectedFilmPack = pack,
                remainingShots = resetShots,
                maxShots = resetShots,
                ledFlickerTriggerId = swapEventId,
                filmSwapAnimation = FilmSwapAnimationState(
                    eventId = swapEventId,
                    oldPackId = currentPack.id,
                    oldPackName = currentPack.name,
                    oldCartridgeColorHex = currentPack.cartridgeColorHex,
                    oldCartridgeAccentHex = currentPack.cartridgeAccentHex,
                    newPackId = pack.id,
                    newPackName = pack.name,
                    newPackCategory = pack.category,
                    newCartridgeColorHex = pack.cartridgeColorHex,
                    newCartridgeAccentHex = pack.cartridgeAccentHex,
                    targetShots = resetShots,
                    swapDirection = resolvedDirection,
                    isReloadSamePack = false
                )
            )
        }
        viewModelScope.launch {
            // Loading a different film pack resets the cartridge to 8 shots (or 4 for photo_booth_strip)
            // and atomically persists both the active pack and remaining shots in DataStore.
            cameraPrefsStore.loadFilmPack(packId = pack.id, initialShots = resetShots)
        }
    }

    /**
     * Cycles to the next (+1) or previous (-1) film pack when the user swipes horizontally
     * across the viewfinder or film-label area.
     */
    fun cycleFilmPack(delta: Int) {
        val state = _uiState.value
        if (state.isCapturing || state.filmPacks.size <= 1) return
        val currentIndex = state.filmPacks.indexOfFirst { it.id == state.selectedFilmPack.id }
            .takeIf { it >= 0 } ?: 0
        val nextIndex = (currentIndex + delta).mod(state.filmPacks.size)
        val direction = if (delta < 0) -1 else 1
        selectFilmPack(state.filmPacks[nextIndex], swapDirection = direction)
    }

    fun addAndLoadCustomPack(customPack: FilmPack) {
        val previousPack = _uiState.value.selectedFilmPack
        val existing = loadedPacksFlow.value.filterNot { it.id == customPack.id }
        loadedPacksFlow.value = existing + customPack
        val resetShots = customPack.defaultShotCount
        val swapEventId = System.nanoTime()
        _uiState.update {
            it.copy(
                selectedFilmPack = customPack,
                remainingShots = resetShots,
                maxShots = resetShots,
                ledFlickerTriggerId = swapEventId,
                filmSwapAnimation = FilmSwapAnimationState(
                    eventId = swapEventId,
                    oldPackId = previousPack.id,
                    oldPackName = previousPack.name,
                    oldCartridgeColorHex = previousPack.cartridgeColorHex,
                    oldCartridgeAccentHex = previousPack.cartridgeAccentHex,
                    newPackId = customPack.id,
                    newPackName = customPack.name,
                    newPackCategory = customPack.category,
                    newCartridgeColorHex = customPack.cartridgeColorHex,
                    newCartridgeAccentHex = customPack.cartridgeAccentHex,
                    targetShots = resetShots,
                    swapDirection = 1,
                    isReloadSamePack = false
                )
            )
        }
        viewModelScope.launch {
            cameraPrefsStore.loadFilmPack(packId = customPack.id, initialShots = resetShots)
            filmPreviewCache.cachePreviewForPack(customPack)
        }
    }

    fun openReloadDialog() {
        _uiState.update { it.copy(showReloadDialog = true) }
    }

    fun dismissReloadDialog() {
        _uiState.update { it.copy(showReloadDialog = false) }
    }

    fun reloadFilmPack() {
        if (manualPhotoBoothFrames.isNotEmpty()) {
            clearManualPhotoBoothShots()
        }
        val activePack = _uiState.value.selectedFilmPack
        val targetShots = activePack.defaultShotCount
        val swapEventId = System.nanoTime()
        viewModelScope.launch {
            cameraPrefsStore.reloadPack(targetShots)
            _uiState.update {
                it.copy(
                    remainingShots = targetShots,
                    maxShots = targetShots,
                    showReloadDialog = false,
                    actionPopup = null,
                    ledFlickerTriggerId = swapEventId,
                    filmSwapAnimation = FilmSwapAnimationState(
                        eventId = swapEventId,
                        oldPackId = activePack.id,
                        oldPackName = activePack.name,
                        oldCartridgeColorHex = activePack.cartridgeColorHex,
                        oldCartridgeAccentHex = activePack.cartridgeAccentHex,
                        newPackId = activePack.id,
                        newPackName = activePack.name,
                        newPackCategory = activePack.category,
                        newCartridgeColorHex = activePack.cartridgeColorHex,
                        newCartridgeAccentHex = activePack.cartridgeAccentHex,
                        targetShots = targetShots,
                        swapDirection = 1,
                        isReloadSamePack = true
                    )
                )
            }
        }
    }

    fun showOpenInGalleryPopup(mediaUri: Uri) {
        if (!_uiState.value.actionPopupsEnabled) return
        _uiState.update {
            it.copy(actionPopup = ActionPopupState.OpenInGallery(mediaUri = mediaUri))
        }
    }

    fun showStatusMessage(message: String, isError: Boolean = false) {
        if (!isError && !_uiState.value.actionPopupsEnabled) return
        _uiState.update {
            it.copy(actionPopup = ActionPopupState.Message(text = message, isError = isError))
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(actionPopup = null) }
    }

    fun onShutterClicked(
        onCountdownTick: () -> Unit = {},
        onShutterFired: () -> Unit = {},
        onEjectionStarted: () -> Unit = {},
        onExportProFormat: suspend (Bitmap, ProCaptureFormat, String) -> String? = { _, _, _ -> null },
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ) {
        val snapshot = _uiState.value
        if (snapshot.proAutomationState != null) {
            stopProAutomation()
            showStatusMessage("Interval shooting stopped")
            return
        }
        if (snapshot.isCapturing || captureJob?.isActive == true) return

        if (snapshot.remainingShots <= 0) {
            _uiState.update { it.copy(showReloadDialog = true) }
            return
        }

        val activePack = snapshot.selectedFilmPack
        val proEnabled = snapshot.proModeEnabled
        val proSettings = snapshot.proSettings.clampedTo(snapshot.proCapabilities)

        when {
            activePack.isPhotoBooth && !snapshot.photoBoothAutoMode -> {
                captureJob = captureManualPhotoBoothShot(
                    activePack = activePack,
                    lensFacing = snapshot.lensFacing,
                    flashMode = snapshot.flashMode,
                    proModeEnabled = proEnabled,
                    proSettings = proSettings,
                    onShutterFired = onShutterFired,
                    onEjectionStarted = onEjectionStarted,
                    captureAction = captureAction
                )
            }
            activePack.isPhotoBooth -> {
                captureJob = capturePhotoBoothStrip(
                    activePack = activePack,
                    lensFacing = snapshot.lensFacing,
                    flashMode = snapshot.flashMode,
                    proModeEnabled = proEnabled,
                    proSettings = proSettings,
                    onCountdownTick = onCountdownTick,
                    onShutterFired = onShutterFired,
                    onEjectionStarted = onEjectionStarted,
                    captureAction = captureAction
                )
            }
            proEnabled && proSettings.intervalometerEnabled -> {
                captureJob = captureIntervalometerSeries(
                    activePack = activePack,
                    activeFormat = snapshot.aspectFormat,
                    lensFacing = snapshot.lensFacing,
                    flashMode = snapshot.flashMode,
                    proSettings = proSettings,
                    onShutterFired = onShutterFired,
                    onExportProFormat = onExportProFormat,
                    captureAction = captureAction
                )
            }
            else -> {
                captureJob = captureSinglePrint(
                    activePack = activePack,
                    activeFormat = snapshot.aspectFormat,
                    lensFacing = snapshot.lensFacing,
                    flashMode = snapshot.flashMode,
                    proModeEnabled = proEnabled,
                    proSettings = proSettings,
                    onShutterFired = onShutterFired,
                    onEjectionStarted = onEjectionStarted,
                    onExportProFormat = onExportProFormat,
                    captureAction = captureAction
                )
            }
        }
    }

    /**
     * Captures a frame with optional front-camera full-screen white max-brightness screen flash
     * whenever the front camera is active and flash is enabled (ON or AUTO).
     */
    private suspend fun captureWithFlashSupport(
        aspectFormat: AspectFormat,
        lensFacing: Int,
        flashMode: FlashMode,
        onShutterFired: () -> Unit,
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ): Bitmap {
        val useFrontScreenFlash =
            lensFacing == CameraSelector.LENS_FACING_FRONT && flashMode != FlashMode.OFF

        if (useFrontScreenFlash) {
            _uiState.update { it.copy(frontScreenFlashActive = true) }
            try {
                // Allow pure-white max-brightness screen to illuminate subject & AE to settle
                delay(220L)
                onShutterFired()
                val captured = captureAction(aspectFormat, flashMode)
                delay(70L)
                return captured
            } finally {
                _uiState.update { it.copy(frontScreenFlashActive = false) }
            }
        } else {
            _uiState.update { it.copy(shutterFlashVisible = true) }
            onShutterFired()
            val blinkJob = viewModelScope.launch {
                delay(110L)
                _uiState.update { it.copy(shutterFlashVisible = false) }
            }
            return try {
                captureAction(aspectFormat, flashMode)
            } finally {
                blinkJob.cancel()
                _uiState.update { it.copy(shutterFlashVisible = false) }
            }
        }
    }

    /**
     * Instant-shutter capture:
     * 1. Immediately triggers flash + mechanical shutter sound + captures raw frame.
     * 2. Immediately starts ejection animation & 10-second developing sequence with no loading spinner.
     * 3. Runs GPU shader/LUT grading, Polaroid frame compositing, and Room persistence asynchronously
     *    in the background on Dispatchers.Default/IO while the print develops, then reveals the final print.
     */
    private fun captureSinglePrint(
        activePack: FilmPack,
        activeFormat: AspectFormat,
        lensFacing: Int,
        flashMode: FlashMode,
        proModeEnabled: Boolean,
        proSettings: ProSettings,
        onShutterFired: () -> Unit,
        onEjectionStarted: () -> Unit,
        onExportProFormat: suspend (Bitmap, ProCaptureFormat, String) -> String?,
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ): Job = viewModelScope.launch {
        _uiState.update {
            it.copy(
                isCapturing = true,
                actionPopup = null
            )
        }

        val rawCaptureResult = runCatching {
            captureWithFlashSupport(
                aspectFormat = activeFormat,
                lensFacing = lensFacing,
                flashMode = flashMode,
                onShutterFired = onShutterFired,
                captureAction = captureAction
            )
        }

        val croppedRaw = rawCaptureResult.getOrElse { error ->
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    shutterFlashVisible = false,
                    frontScreenFlashActive = false,
                    actionPopup = ActionPopupState.Message(
                        text = error.localizedMessage ?: "Capture failed. Try again.",
                        isError = true
                    )
                )
            }
            return@launch
        }

        val captureTime = System.currentTimeMillis()
        val placeholderPrint = PrintEntity(
            id = 0L,
            imagePath = "",
            compositePath = "",
            filmPackId = activePack.id,
            filmPackName = activePack.name,
            aspectFormat = activeFormat.name,
            createdAt = captureTime,
            isDeveloped = false
        )

        // Immediately play motorized ejection sound & launch 10-second developing animation
        onEjectionStarted()
        presentEjectedPrint(
            print = placeholderPrint,
            sessionKey = captureTime,
            isProcessingGpu = true,
            pendingBitmap = croppedRaw
        )

        // Decrement shot counter & process GPU shader + Polaroid composite asynchronously in background
        viewModelScope.launch {
            cameraPrefsStore.decrementShot()
        }

        viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                val graded = FilmShaderRenderer.renderSquareBitmap(
                    source = croppedRaw,
                    pack = activePack,
                    proModeEnabled = proModeEnabled,
                    proSettings = proSettings
                )
                val polaroidComposite = PolaroidFrameCompositor.composite(
                    gradedPhoto = graded,
                    aspectFormat = activeFormat,
                    filmPackName = activePack.name,
                    createdAt = captureTime
                )

                val savedPrint = printRepository.saveNewPrint(
                    gradedBitmap = graded,
                    polaroidCompositeBitmap = polaroidComposite,
                    filmPackId = activePack.id,
                    filmPackName = activePack.name,
                    aspectFormat = activeFormat
                )

                // Optional Pro RAW export saved cleanly to MediaStore (ungraded sensor frame)
                val proNote = if (proModeEnabled && proSettings.captureFormat == ProCaptureFormat.RAW_DNG) {
                    runCatching {
                        onExportProFormat(croppedRaw, proSettings.captureFormat, "RetCam_RAW_$captureTime")
                    }.getOrNull()
                } else {
                    null
                }

                graded.recycle()
                polaroidComposite.recycle()
                savedPrint to proNote
            }.onSuccess { (savedPrint, proNote) ->
                withContext(Dispatchers.Main) {
                    var stillOnEjectionScreen = false
                    _uiState.update { state ->
                        val current = state.ejectedPrint
                        if (current != null && current.sessionKey == captureTime) {
                            stillOnEjectionScreen = true
                            state.copy(
                                ejectedPrint = current.copy(
                                    print = savedPrint,
                                    isProcessingGpu = false,
                                    pendingBitmap = null
                                )
                            )
                        } else {
                            state
                        }
                    }
                    if (!stillOnEjectionScreen) {
                        // User already went back to camera while processing finished; mark ready in gallery
                        printRepository.markDeveloped(savedPrint.id)
                    }
                    if (!proNote.isNullOrBlank()) {
                        showStatusMessage(proNote)
                    }
                }
            }.onFailure { error ->
                withContext(Dispatchers.Main) {
                    _uiState.update { state ->
                        val clearedEjected = if (state.ejectedPrint?.sessionKey == captureTime) null else state.ejectedPrint
                        state.copy(
                            ejectedPrint = clearedEjected,
                            actionPopup = ActionPopupState.Message(
                                text = error.localizedMessage ?: "Failed to develop print.",
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * Pro Mode Intervalometer: captures a configurable time-lapse burst of shots every N seconds
     * with live HUD countdown and one-tap Stop support.
     */
    private fun captureIntervalometerSeries(
        activePack: FilmPack,
        activeFormat: AspectFormat,
        lensFacing: Int,
        flashMode: FlashMode,
        proSettings: ProSettings,
        onShutterFired: () -> Unit,
        onExportProFormat: suspend (Bitmap, ProCaptureFormat, String) -> String?,
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ): Job = viewModelScope.launch {
        val total = proSettings.intervalShotCount.coerceIn(2, 50)
        val intervalSec = proSettings.intervalSeconds.coerceIn(1, 60)
        var capturedCount = 0

        _uiState.update { it.copy(isCapturing = true, actionPopup = null) }

        try {
            for (shot in 1..total) {
                _uiState.update {
                    it.copy(
                        proAutomationState = ProAutomationState(
                            modeLabel = "INT",
                            currentShot = shot,
                            totalShots = total,
                            nextShotCountdownSec = 0
                        )
                    )
                }

                val rawFrame = captureWithFlashSupport(
                    aspectFormat = activeFormat,
                    lensFacing = lensFacing,
                    flashMode = flashMode,
                    onShutterFired = onShutterFired,
                    captureAction = captureAction
                )
                val ts = System.currentTimeMillis()
                withContext(Dispatchers.Default) {
                    val graded = FilmShaderRenderer.renderSquareBitmap(
                        source = rawFrame,
                        pack = activePack,
                        proModeEnabled = true,
                        proSettings = proSettings
                    )
                    val composite = PolaroidFrameCompositor.composite(
                        gradedPhoto = graded,
                        aspectFormat = activeFormat,
                        filmPackName = activePack.name,
                        createdAt = ts
                    )
                    val saved = printRepository.saveNewPrint(
                        gradedBitmap = graded,
                        polaroidCompositeBitmap = composite,
                        filmPackId = activePack.id,
                        filmPackName = activePack.name,
                        aspectFormat = activeFormat
                    )
                    printRepository.markDeveloped(saved.id)
                    if (proSettings.captureFormat == ProCaptureFormat.RAW_DNG) {
                        runCatching {
                            onExportProFormat(rawFrame, proSettings.captureFormat, "RetCam_INT_${shot}_$ts")
                        }
                    }
                    graded.recycle()
                    composite.recycle()
                    if (!rawFrame.isRecycled) rawFrame.recycle()
                }
                capturedCount += 1

                if (shot < total) {
                    for (rem in intervalSec downTo 1) {
                        _uiState.update {
                            it.copy(
                                proAutomationState = ProAutomationState(
                                    modeLabel = "INT",
                                    currentShot = shot,
                                    totalShots = total,
                                    nextShotCountdownSec = rem
                                )
                            )
                        }
                        delay(1_000L)
                    }
                }
            }
            cameraPrefsStore.decrementShot()
            showStatusMessage("Intervalometer saved $capturedCount shots to Darkroom")
        } catch (ce: CancellationException) {
            if (capturedCount > 0) {
                showStatusMessage("Intervalometer stopped ($capturedCount saved)")
            }
            throw ce
        } catch (err: Throwable) {
            showStatusMessage(err.localizedMessage ?: "Intervalometer failed", isError = true)
        } finally {
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    proAutomationState = null,
                    shutterFlashVisible = false,
                    frontScreenFlashActive = false
                )
            }
        }
    }

    /**
     * Manual Photo Booth mode: snaps one frame per shutter tap whenever the user is ready.
     * After capturing shots 1..3, returns cleanly to the live viewfinder with progress HUD;
     * once shot 4 is captured, immediately compiles and ejects the 1x4 Photo Booth strip.
     */
    private fun captureManualPhotoBoothShot(
        activePack: FilmPack,
        lensFacing: Int,
        flashMode: FlashMode,
        proModeEnabled: Boolean,
        proSettings: ProSettings,
        onShutterFired: () -> Unit,
        onEjectionStarted: () -> Unit,
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ): Job = viewModelScope.launch {
        _uiState.update {
            it.copy(
                isCapturing = true,
                actionPopup = null
            )
        }

        val frameResult = runCatching {
            captureWithFlashSupport(
                aspectFormat = AspectFormat.WIDE_4_3,
                lensFacing = lensFacing,
                flashMode = flashMode,
                onShutterFired = onShutterFired,
                captureAction = captureAction
            )
        }

        val rawFrame = frameResult.getOrElse { error ->
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    shutterFlashVisible = false,
                    frontScreenFlashActive = false,
                    actionPopup = ActionPopupState.Message(
                        text = error.localizedMessage ?: "Capture failed. Try again.",
                        isError = true
                    )
                )
            }
            return@launch
        }

        manualPhotoBoothFrames += rawFrame
        val capturedCount = manualPhotoBoothFrames.size

        if (capturedCount < 4) {
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    manualPhotoBoothShotsTaken = capturedCount
                )
            }
        } else {
            val completedFrames = manualPhotoBoothFrames.toList()
            manualPhotoBoothFrames.clear()
            _uiState.update { it.copy(manualPhotoBoothShotsTaken = 0) }
            compileAndEjectPhotoBoothStrip(
                rawFrames = completedFrames,
                activePack = activePack,
                proModeEnabled = proModeEnabled,
                proSettings = proSettings,
                onEjectionStarted = onEjectionStarted
            )
        }
    }

    /**
     * Auto Photo Booth mode: runs a clean 4-shot countdown loop (3-2-1 per shot with a brief breather
     * between shots), stops automatically after 4 shots, then compiles and ejects the 1x4 strip.
     */
    private fun capturePhotoBoothStrip(
        activePack: FilmPack,
        lensFacing: Int,
        flashMode: FlashMode,
        proModeEnabled: Boolean,
        proSettings: ProSettings,
        onCountdownTick: () -> Unit,
        onShutterFired: () -> Unit,
        onEjectionStarted: () -> Unit,
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ): Job = viewModelScope.launch {
        _uiState.update {
            it.copy(
                isCapturing = true,
                actionPopup = null
            )
        }

        val rawFrames = mutableListOf<Bitmap>()
        val sequenceResult = runCatching {
            val totalShots = 4
            for (shotIndex in 1..totalShots) {
                // Clean 3 -> 2 -> 1 countdown for this shot
                for (sec in 3 downTo 1) {
                    _uiState.update {
                        it.copy(
                            photoBoothSequence = PhotoBoothSequenceState(
                                currentShotIndex = shotIndex,
                                totalShots = totalShots,
                                countdownSeconds = sec,
                                isInterShotPause = false
                            )
                        )
                    }
                    onCountdownTick()
                    delay(800L)
                }

                // Snap raw frame (respecting flash & front-camera screen flash) without GPU blocking
                _uiState.update {
                    it.copy(
                        photoBoothSequence = PhotoBoothSequenceState(
                            currentShotIndex = shotIndex,
                            totalShots = totalShots,
                            countdownSeconds = 0,
                            isInterShotPause = false
                        )
                    )
                }

                val rawFrame = captureWithFlashSupport(
                    aspectFormat = AspectFormat.WIDE_4_3,
                    lensFacing = lensFacing,
                    flashMode = flashMode,
                    onShutterFired = onShutterFired,
                    captureAction = captureAction
                )
                rawFrames += rawFrame

                // Brief pose breather between shots 1..3; stop automatically after shot 4
                if (shotIndex < totalShots) {
                    _uiState.update {
                        it.copy(
                            photoBoothSequence = PhotoBoothSequenceState(
                                currentShotIndex = shotIndex,
                                totalShots = totalShots,
                                countdownSeconds = 0,
                                isInterShotPause = true
                            )
                        )
                    }
                    delay(550L)
                }
            }
        }

        if (sequenceResult.isFailure) {
            rawFrames.forEach { if (!it.isRecycled) it.recycle() }
            val error = sequenceResult.exceptionOrNull()
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    shutterFlashVisible = false,
                    frontScreenFlashActive = false,
                    photoBoothSequence = null,
                    actionPopup = ActionPopupState.Message(
                        text = error?.localizedMessage ?: "Photo Booth sequence failed.",
                        isError = true
                    )
                )
            }
            return@launch
        }

        _uiState.update { it.copy(photoBoothSequence = null) }
        compileAndEjectPhotoBoothStrip(
            rawFrames = rawFrames,
            activePack = activePack,
            proModeEnabled = proModeEnabled,
            proSettings = proSettings,
            onEjectionStarted = onEjectionStarted
        )
    }

    /**
     * Immediately triggers motorized ejection & developing animation while grading and compositing
     * all 4 captured frames into a single vertical 1x4 Photo Booth strip in the background.
     */
    private fun compileAndEjectPhotoBoothStrip(
        rawFrames: List<Bitmap>,
        activePack: FilmPack,
        proModeEnabled: Boolean,
        proSettings: ProSettings,
        onEjectionStarted: () -> Unit
    ) {
        val captureTime = System.currentTimeMillis()
        val placeholderStrip = PrintEntity(
            id = 0L,
            imagePath = "",
            compositePath = "",
            filmPackId = activePack.id,
            filmPackName = activePack.name,
            aspectFormat = AspectFormat.PHOTO_BOOTH_STRIP.name,
            createdAt = captureTime,
            isDeveloped = false
        )

        onEjectionStarted()
        presentEjectedPrint(
            print = placeholderStrip,
            sessionKey = captureTime,
            isProcessingGpu = true,
            pendingBitmap = rawFrames.firstOrNull()
        )

        viewModelScope.launch {
            cameraPrefsStore.decrementShot()
        }

        viewModelScope.launch(Dispatchers.Default) {
            val gradedFrames = mutableListOf<Bitmap>()
            runCatching {
                for (rawFrame in rawFrames) {
                    gradedFrames += FilmShaderRenderer.renderSquareBitmap(
                        source = rawFrame,
                        pack = activePack,
                        proModeEnabled = proModeEnabled,
                        proSettings = proSettings
                    )
                }
                val stripResult = PolaroidFrameCompositor.compositePhotoBoothStrip(
                    frames = gradedFrames,
                    filmPackName = activePack.name,
                    createdAt = captureTime
                )
                val savedPrint = printRepository.saveNewPrint(
                    gradedBitmap = stripResult.innerStripBitmap,
                    polaroidCompositeBitmap = stripResult.fullCompositeBitmap,
                    filmPackId = activePack.id,
                    filmPackName = activePack.name,
                    aspectFormat = AspectFormat.PHOTO_BOOTH_STRIP
                )

                stripResult.innerStripBitmap.recycle()
                stripResult.fullCompositeBitmap.recycle()
                gradedFrames.forEach { it.recycle() }
                gradedFrames.clear()
                savedPrint
            }.onSuccess { savedPrint ->
                withContext(Dispatchers.Main) {
                    var stillOnEjectionScreen = false
                    _uiState.update { state ->
                        val current = state.ejectedPrint
                        if (current != null && current.sessionKey == captureTime) {
                            stillOnEjectionScreen = true
                            state.copy(
                                ejectedPrint = current.copy(
                                    print = savedPrint,
                                    isProcessingGpu = false,
                                    pendingBitmap = null
                                )
                            )
                        } else {
                            state
                        }
                    }
                    if (!stillOnEjectionScreen) {
                        printRepository.markDeveloped(savedPrint.id)
                    }
                }
            }.onFailure { error ->
                gradedFrames.forEach { if (!it.isRecycled) it.recycle() }
                withContext(Dispatchers.Main) {
                    _uiState.update { state ->
                        val clearedEjected = if (state.ejectedPrint?.sessionKey == captureTime) null else state.ejectedPrint
                        state.copy(
                            ejectedPrint = clearedEjected,
                            actionPopup = ActionPopupState.Message(
                                text = error.localizedMessage ?: "Photo Booth strip processing failed.",
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        manualPhotoBoothFrames.forEach { if (!it.isRecycled) it.recycle() }
        manualPhotoBoothFrames.clear()
    }

    private fun presentEjectedPrint(
        print: PrintEntity,
        sessionKey: Long = print.createdAt,
        isProcessingGpu: Boolean = false,
        pendingBitmap: Bitmap? = null
    ) {
        _uiState.update {
            it.copy(
                isCapturing = false,
                ejectedPrint = EjectedPrintState(
                    print = print,
                    sessionKey = sessionKey,
                    developmentProgress = 0f,
                    shakePulseCount = 0,
                    isProcessingGpu = isProcessingGpu,
                    pendingBitmap = pendingBitmap
                )
            )
        }
        startNaturalDevelopment(sessionKey)
    }

    private fun startNaturalDevelopment(sessionKey: Long) {
        developmentJob?.cancel()
        developmentJob = viewModelScope.launch {
            val tickMs = 50L
            // Full 10-second Polaroid developing animation while background GPU shader finishes
            val baseStep = tickMs.toFloat() / 10_000f

            while (true) {
                delay(tickMs)
                var completedPrintId: Long? = null
                _uiState.update { state ->
                    val current = state.ejectedPrint ?: return@update state
                    if (current.sessionKey != sessionKey) return@update state
                    val maxAllowed = if (current.isProcessingGpu) 0.88f else 1f
                    val nextProgress = (current.developmentProgress + baseStep).coerceAtMost(maxAllowed)
                    if (!current.isProcessingGpu && nextProgress >= 1f && current.print.id > 0L) {
                        completedPrintId = current.print.id
                    }
                    state.copy(ejectedPrint = current.copy(developmentProgress = nextProgress))
                }
                if (completedPrintId != null) {
                    printRepository.markDeveloped(completedPrintId!!)
                    break
                }
                if (_uiState.value.ejectedPrint?.sessionKey != sessionKey) break
            }
        }
    }

    fun onPhoneShaken(intensity: Float) {
        val current = _uiState.value.ejectedPrint ?: return
        if (current.developmentProgress >= 1f && !current.isProcessingGpu) return

        val maxAllowed = if (current.isProcessingGpu) 0.88f else 1f
        val boost = (0.12f * intensity).coerceIn(0.08f, 0.22f)
        val nextProgress = (current.developmentProgress + boost).coerceAtMost(maxAllowed)

        _uiState.update { state ->
            val ejected = state.ejectedPrint ?: return@update state
            state.copy(
                ejectedPrint = ejected.copy(
                    developmentProgress = nextProgress,
                    shakePulseCount = ejected.shakePulseCount + 1
                )
            )
        }

        if (!current.isProcessingGpu && nextProgress >= 1f && current.print.id > 0L) {
            developmentJob?.cancel()
            viewModelScope.launch {
                printRepository.markDeveloped(current.print.id)
            }
        }
    }

    fun markPrintExported(printId: Long) {
        if (printId <= 0L) return
        _uiState.update { state ->
            val current = state.ejectedPrint
            if (current != null && current.print.id == printId) {
                state.copy(
                    ejectedPrint = current.copy(
                        print = current.print.copy(isExported = true)
                    )
                )
            } else {
                state
            }
        }
        viewModelScope.launch {
            printRepository.markExported(printId)
        }
    }

    fun deleteEjectedPrint() {
        val state = _uiState.value
        val current = state.ejectedPrint ?: return
        val useRecycleBin = state.recycleBinEnabled
        val retentionDays = state.recycleBinRetentionDays
        val showPopups = state.actionPopupsEnabled
        developmentJob?.cancel()
        _uiState.update {
            it.copy(
                ejectedPrint = null,
                actionPopup = if (showPopups) {
                    ActionPopupState.Message(
                        if (useRecycleBin) "Moved to Recycle Bin ($retentionDays days)"
                        else "Photo deleted"
                    )
                } else {
                    null
                }
            )
        }
        if (current.print.id > 0L) {
            viewModelScope.launch {
                if (useRecycleBin) {
                    printRepository.moveToRecycleBin(current.print)
                } else {
                    printRepository.deletePermanently(current.print)
                }
            }
        }
    }

    fun dismissEjectedPrint() {
        val current = _uiState.value.ejectedPrint
        developmentJob?.cancel()
        if (current != null && current.print.id > 0L && !current.print.isDeveloped) {
            viewModelScope.launch {
                printRepository.markDeveloped(current.print.id)
            }
        }
        _uiState.update { it.copy(ejectedPrint = null) }
    }

    class Factory(
        private val filmPackRepository: FilmPackRepository,
        private val filmPreviewCache: FilmPreviewCache,
        private val printRepository: PrintRepository,
        private val cameraPrefsStore: CameraPrefsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CameraViewModel(
                filmPackRepository = filmPackRepository,
                filmPreviewCache = filmPreviewCache,
                printRepository = printRepository,
                cameraPrefsStore = cameraPrefsStore
            ) as T
        }
    }
}
