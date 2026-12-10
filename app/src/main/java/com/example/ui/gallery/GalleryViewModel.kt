package com.example.ui.gallery

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CameraPrefs
import com.example.data.local.CameraPrefsStore
import com.example.data.local.PrintEntity
import com.example.data.repository.PrintRepository
import com.example.ui.components.ActionPopupState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GalleryUiState(
    val prints: List<PrintEntity> = emptyList(),
    val totalActiveCount: Int = 0,
    val deletedPrints: List<PrintEntity> = emptyList(),
    val isViewingRecycleBin: Boolean = false,
    val recycleBinEnabled: Boolean = true,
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
        viewModelScope.launch {
            printRepository.purgeExpiredRecycleBin()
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
                printRepository.purgeExpiredRecycleBin()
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

    fun deletePrint(print: PrintEntity, onDeleted: () -> Unit = {}) {
        val useRecycleBin = uiState.value.recycleBinEnabled
        viewModelScope.launch {
            if (useRecycleBin) {
                printRepository.moveToRecycleBin(print)
                showMessage("Moved to Recycle Bin (10 days)")
            } else {
                printRepository.deletePermanently(print)
                showMessage("Photo deleted")
            }
            onDeleted()
        }
    }

    fun restorePrint(print: PrintEntity) {
        viewModelScope.launch {
            printRepository.restoreFromRecycleBin(print)
            showMessage("Restored print to Darkroom")
        }
    }

    fun deletePrintPermanently(print: PrintEntity) {
        viewModelScope.launch {
            printRepository.deletePermanently(print)
            showMessage("Print permanently deleted")
        }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch {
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
