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
import com.example.data.model.FilmPack
import com.example.data.model.FlashMode
import com.example.data.repository.FilmPackRepository
import com.example.data.repository.FilmPreviewCache
import com.example.data.repository.PrintRepository
import com.example.graphics.FilmShaderRenderer
import com.example.graphics.PolaroidFrameCompositor
import com.example.ui.components.ActionPopupState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    val oldPackName: String,
    val newPackName: String,
    val newPackCategory: String,
    val targetShots: Int,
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
    val aspectFormat: AspectFormat = AspectFormat.SQUARE_1_1,
    val showFormatBadge: Boolean = false,
    val allFilmPacks: List<FilmPack> = listOf(FilmPack.FallbackPlaceholder),
    val filmPacks: List<FilmPack> = listOf(FilmPack.FallbackPlaceholder),
    val hiddenFilmPackIds: Set<String> = emptySet(),
    val packPreviewModels: Map<String, String> = emptyMap(),
    val selectedFilmPack: FilmPack = FilmPack.FallbackPlaceholder,
    val latestPrint: PrintEntity? = null,
    val totalPrintsCount: Int = 0,
    val isCapturing: Boolean = false,
    val shutterFlashVisible: Boolean = false,
    val photoBoothSequence: PhotoBoothSequenceState? = null,
    val ejectedPrint: EjectedPrintState? = null,
    val filmSwapAnimation: FilmSwapAnimationState? = null,
    val ledFlickerTriggerId: Long = 0L,
    val isSoundMuted: Boolean = false,
    val actionPopupsEnabled: Boolean = true,
    val recycleBinEnabled: Boolean = true,
    val showSettingsDialog: Boolean = false,
    val showFilmPackSheet: Boolean = false,
    val showReloadDialog: Boolean = false,
    val actionPopup: ActionPopupState? = null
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
    private var developmentJob: Job? = null
    private var formatBadgeJob: Job? = null
    private var flashBadgeJob: Job? = null
    private var captureJob: Job? = null

    init {
        viewModelScope.launch {
            // Auto-purge Recycle Bin items older than 10 days on startup
            printRepository.purgeExpiredRecycleBin()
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
                        allFilmPacks = packs,
                        filmPacks = visiblePacks,
                        hiddenFilmPackIds = prefs.hiddenFilmPackIds,
                        selectedFilmPack = resolvedPack,
                        latestPrint = prints.firstOrNull(),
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

    fun setZoomRatio(zoom: Float) {
        _uiState.update { it.copy(zoomRatio = zoom.coerceIn(1f, 8f)) }
    }

    fun toggleLensFacing() {
        if (_uiState.value.isCapturing) return
        _uiState.update { state ->
            val nextLens = if (state.lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            state.copy(lensFacing = nextLens, zoomRatio = 1f)
        }
    }

    fun onLensResolved(actualLensFacing: Int) {
        _uiState.update { state ->
            if (state.lensFacing == actualLensFacing) state
            else state.copy(lensFacing = actualLensFacing)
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

    fun selectFilmPack(pack: FilmPack) {
        val currentPack = _uiState.value.selectedFilmPack
        val isDifferentPack = currentPack.id != pack.id
        if (!isDifferentPack) return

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
                    oldPackName = currentPack.name,
                    newPackName = pack.name,
                    newPackCategory = pack.category,
                    targetShots = resetShots,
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
        selectFilmPack(state.filmPacks[nextIndex])
    }

    fun addAndLoadCustomPack(customPack: FilmPack) {
        val previousPackName = _uiState.value.selectedFilmPack.name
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
                    oldPackName = previousPackName,
                    newPackName = customPack.name,
                    newPackCategory = customPack.category,
                    targetShots = resetShots,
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
                        oldPackName = activePack.name,
                        newPackName = activePack.name,
                        newPackCategory = activePack.category,
                        targetShots = targetShots,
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
        captureAction: suspend (AspectFormat, FlashMode) -> Bitmap
    ) {
        val snapshot = _uiState.value
        if (snapshot.isCapturing || captureJob?.isActive == true) return

        if (snapshot.remainingShots <= 0) {
            _uiState.update { it.copy(showReloadDialog = true) }
            return
        }

        val activePack = snapshot.selectedFilmPack
        if (activePack.isPhotoBooth) {
            captureJob = capturePhotoBoothStrip(
                activePack = activePack,
                lensFacing = snapshot.lensFacing,
                flashMode = snapshot.flashMode,
                onCountdownTick = onCountdownTick,
                onShutterFired = onShutterFired,
                onEjectionStarted = onEjectionStarted,
                captureAction = captureAction
            )
        } else {
            captureJob = captureSinglePrint(
                activePack = activePack,
                activeFormat = snapshot.aspectFormat,
                lensFacing = snapshot.lensFacing,
                flashMode = snapshot.flashMode,
                onShutterFired = onShutterFired,
                onEjectionStarted = onEjectionStarted,
                captureAction = captureAction
            )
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
                val graded = FilmShaderRenderer.renderSquareBitmap(croppedRaw, activePack)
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

                graded.recycle()
                polaroidComposite.recycle()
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
                        // User already went back to camera while processing finished; mark ready in gallery
                        printRepository.markDeveloped(savedPrint.id)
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
     * Runs a clean 4-shot countdown loop (3-2-1 per shot with a brief breather between shots),
     * stops automatically after 4 shots, immediately starts the ejection & 10-second developing
     * animation, and grades + composites all 4 frames into a single vertical 1x4 Photo Booth strip
     * asynchronously in the background.
     */
    private fun capturePhotoBoothStrip(
        activePack: FilmPack,
        lensFacing: Int,
        flashMode: FlashMode,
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

        // Automatically finish after 4 shots and immediately eject while GPU grades & composites in background
        val captureTime = System.currentTimeMillis()
        _uiState.update { it.copy(photoBoothSequence = null) }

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
                    gradedFrames += FilmShaderRenderer.renderSquareBitmap(rawFrame, activePack)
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

    fun deleteEjectedPrint() {
        val state = _uiState.value
        val current = state.ejectedPrint ?: return
        val useRecycleBin = state.recycleBinEnabled
        val showPopups = state.actionPopupsEnabled
        developmentJob?.cancel()
        _uiState.update {
            it.copy(
                ejectedPrint = null,
                actionPopup = if (showPopups) {
                    ActionPopupState.Message(
                        if (useRecycleBin) "Moved to Recycle Bin (10 days)"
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
