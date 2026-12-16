package com.example.ui.gallery

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CameraPrefs
import com.example.data.local.CameraPrefsStore
import com.example.data.local.GalleryThumbnailCache
import com.example.data.local.PrintEntity
import com.example.data.repository.PrintRepository
import com.example.ui.components.ActionPopupState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GalleryUiState(
    val prints: List<PrintEntity> = emptyList(),
    val totalActiveCount: Int = 0,
    val deletedPrints: List<PrintEntity> = emptyList(),
    val isViewingRecycleBin: Boolean = false,
    val recycleBinEnabled: Boolean = true,
    val recycleBinRetentionDays: Int = CameraPrefs.DEFAULT_RECYCLE_BIN_RETENTION_DAYS,
    val actionPopupsEnabled: Boolean = true,
    val availablePackFilters: List<String> = emptyList(),
    val selectedPackFilter: String? = null,
    val actionPopup: ActionPopupState? = null
)

class GalleryViewModel(
    private val printRepository: PrintRepository,
    private val cameraPrefsStore: CameraPrefsStore
) : ViewModel() {

    private val selectedFilter = MutableStateFlow<String?>(null)
    private val viewingRecycleBin = MutableStateFlow(false)
    private val actionPopup = MutableStateFlow<ActionPopupState?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val retentionDays = cameraPrefsStore.prefsFlow.first().recycleBinRetentionDays
                printRepository.purgeExpiredRecycleBin(retentionDays)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Never crash Gallery startup if purge fails
            }
        }
        // Warm RAM thumbnail cache on IO after startup settles so camera launch stays instant
        viewModelScope.launch(Dispatchers.IO) {
            try {
                delay(750L)
                combine(
                    printRepository.allPrints,
                    printRepository.deletedPrints
                ) { active, deleted ->
                    buildList(active.size + deleted.size) {
                        active.forEach { add(it.imagePath) }
                        deleted.forEach { add(it.imagePath) }
                    }
                }.collect { paths ->
                    try {
                        GalleryThumbnailCache.preloadPaths(paths)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        // Missing or oversized print must never crash GalleryViewModel
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Defensive catch for background collector
            }
        }
    }

    fun preloadThumbnails(prints: List<PrintEntity>) {
        if (prints.isEmpty()) return
        val paths = prints.map { it.imagePath }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                GalleryThumbnailCache.preloadPaths(paths)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Missing or oversized print must never crash GalleryViewModel
            }
        }
    }

    private data class GalleryInputs(
        val allPrints: List<PrintEntity>,
        val deletedPrints: List<PrintEntity>,
        val filter: String?,
        val inBin: Boolean,
        val popup: ActionPopupState?
    )

    val uiState: StateFlow<GalleryUiState> = combine(
        combine(
            printRepository.allPrints,
            printRepository.deletedPrints,
            selectedFilter,
            viewingRecycleBin,
            actionPopup
        ) { allPrints, deletedPrints, filter, inBin, popup ->
            GalleryInputs(allPrints, deletedPrints, filter, inBin, popup)
        },
        cameraPrefsStore.prefsFlow
    ) { inputs, prefs: CameraPrefs ->
        val packNames = inputs.allPrints.map { it.filmPackName }.distinct()
        val effectiveFilter = if (inputs.filter != null && inputs.filter in packNames) inputs.filter else null
        val filtered = if (effectiveFilter == null) {
            inputs.allPrints
        } else {
            inputs.allPrints.filter { it.filmPackName == effectiveFilter }
        }
        val effectiveInBin = inputs.inBin && prefs.recycleBinEnabled
        val effectivePopup = if (prefs.actionPopupsEnabled || (inputs.popup as? ActionPopupState.Message)?.isError == true) {
            inputs.popup
        } else {
            null
        }
        GalleryUiState(
            prints = filtered,
            totalActiveCount = inputs.allPrints.size,
            deletedPrints = inputs.deletedPrints,
            isViewingRecycleBin = effectiveInBin,
            recycleBinEnabled = prefs.recycleBinEnabled,
            recycleBinRetentionDays = prefs.recycleBinRetentionDays,
            actionPopupsEnabled = prefs.actionPopupsEnabled,
            availablePackFilters = packNames,
            selectedPackFilter = effectiveFilter,
            actionPopup = effectivePopup
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GalleryUiState()
    )

    fun selectPackFilter(packName: String?) {
        selectedFilter.value = packName
    }

    fun setViewingRecycleBin(showBin: Boolean) {
        if (showBin && !uiState.value.recycleBinEnabled) return
        viewingRecycleBin.value = showBin
        if (showBin) {
            viewModelScope.launch {
                val retentionDays = cameraPrefsStore.prefsFlow.first().recycleBinRetentionDays
                printRepository.purgeExpiredRecycleBin(retentionDays)
            }
        }
    }

    fun showOpenInGalleryPopup(mediaUri: Uri) {
        if (!uiState.value.actionPopupsEnabled) return
        actionPopup.value = ActionPopupState.OpenInGallery(mediaUri = mediaUri)
    }

    fun showMessage(text: String, isError: Boolean = false) {
        if (!isError && !uiState.value.actionPopupsEnabled) return
        actionPopup.value = ActionPopupState.Message(text = text, isError = isError)
    }

    fun clearActionPopup() {
        actionPopup.value = null
    }

    fun observePrint(printId: Long): Flow<PrintEntity?> = printRepository.observePrint(printId)

    fun saveNote(printId: Long, note: String) {
        viewModelScope.launch {
            printRepository.updateNote(printId, note)
        }
    }

    fun markPrintExported(printId: Long) {
        if (printId <= 0L) return
        viewModelScope.launch {
            printRepository.markExported(printId)
        }
    }

    fun deletePrint(print: PrintEntity, onDeleted: () -> Unit = {}) {
        val state = uiState.value
        val useRecycleBin = state.recycleBinEnabled
        val retentionDays = state.recycleBinRetentionDays
        viewModelScope.launch {
            if (useRecycleBin) {
                printRepository.moveToRecycleBin(print)
                showMessage("Moved to Recycle Bin ($retentionDays days)")
            } else {
                printRepository.deletePermanently(print)
                showMessage("Photo deleted")
            }
            onDeleted()
        }
    }

    fun deletePrintsBatch(prints: List<PrintEntity>, onCompleted: () -> Unit = {}) {
        if (prints.isEmpty()) return
        val state = uiState.value
        val useRecycleBin = state.recycleBinEnabled
        val retentionDays = state.recycleBinRetentionDays
        val count = prints.size
        val noun = if (count == 1) "print" else "prints"
        viewModelScope.launch {
            if (useRecycleBin) {
                printRepository.movePrintsToRecycleBin(prints)
                showMessage("Moved $count $noun to Recycle Bin ($retentionDays days)")
            } else {
                printRepository.deletePrintsPermanently(prints)
                showMessage("Permanently deleted $count $noun")
            }
            onCompleted()
        }
    }

    fun restorePrint(print: PrintEntity) {
        viewModelScope.launch {
            printRepository.restoreFromRecycleBin(print)
            showMessage("Restored print to Gallery")
        }
    }

    fun restorePrintsBatch(prints: List<PrintEntity>, onCompleted: () -> Unit = {}) {
        if (prints.isEmpty()) return
        val count = prints.size
        val noun = if (count == 1) "print" else "prints"
        viewModelScope.launch {
            printRepository.restorePrintsFromRecycleBin(prints)
            showMessage("Restored $count $noun to Gallery")
            onCompleted()
        }
    }

    fun deletePrintPermanently(print: PrintEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            GalleryThumbnailCache.evict(print.imagePath)
            printRepository.deletePermanently(print)
            showMessage("Print permanently deleted")
        }
    }

    fun deletePrintsPermanentlyBatch(prints: List<PrintEntity>, onCompleted: () -> Unit = {}) {
        if (prints.isEmpty()) return
        val count = prints.size
        val noun = if (count == 1) "print" else "prints"
        viewModelScope.launch(Dispatchers.IO) {
            prints.forEach { GalleryThumbnailCache.evict(it.imagePath) }
            printRepository.deletePrintsPermanently(prints)
            showMessage("Permanently deleted $count $noun")
            onCompleted()
        }
    }

    fun emptyRecycleBin() {
        val toEvict = uiState.value.deletedPrints.map { it.imagePath }
        viewModelScope.launch(Dispatchers.IO) {
            toEvict.forEach { GalleryThumbnailCache.evict(it) }
            printRepository.emptyRecycleBin()
            showMessage("Recycle Bin emptied")
        }
    }

    class Factory(
        private val printRepository: PrintRepository,
        private val cameraPrefsStore: CameraPrefsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GalleryViewModel(printRepository, cameraPrefsStore) as T
        }
    }
}
