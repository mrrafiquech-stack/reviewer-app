package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.BackgroundRemoverEngine
import com.example.data.ImageStorageHelper
import com.example.data.RawMaskResult
import com.example.model.BackgroundOption
import com.example.model.EditorUiState
import com.example.model.SamplePhoto
import com.example.model.SegmentationMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = BackgroundRemoverEngine()

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var cachedMask: RawMaskResult? = null
    private var processJob: Job? = null
    private var refineJob: Job? = null

    fun loadPhotoFromUri(uri: Uri) {
        val app = getApplication<Application>()
        processJob?.cancel()
        refineJob?.cancel()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    errorMessage = null,
                    savedMessage = null,
                    cutoutBitmap = null,
                    usedEngine = null
                )
            }
            val bitmap = ImageStorageHelper.decodeUriBitmap(app, uri)
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = app.getString(R.string.error_load_photo)
                    )
                }
                return@launch
            }
            cachedMask = null
            _uiState.update {
                it.copy(
                    sourceBitmap = bitmap,
                    sourceName = "photo",
                    cutoutBitmap = null,
                    usedEngine = null,
                    isProcessing = false,
                    showComparison = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }
        }
    }

    fun loadSamplePhoto(sample: SamplePhoto) {
        val app = getApplication<Application>()
        processJob?.cancel()
        refineJob?.cancel()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    errorMessage = null,
                    savedMessage = null,
                    cutoutBitmap = null,
                    usedEngine = null
                )
            }
            val bitmap = ImageStorageHelper.decodeDrawableBitmap(app, sample.drawableRes)
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = app.getString(R.string.error_load_photo)
                    )
                }
                return@launch
            }
            cachedMask = null
            _uiState.update {
                it.copy(
                    sourceBitmap = bitmap,
                    sourceName = sample.id,
                    selectedMode = sample.recommendedMode,
                    cutoutBitmap = null,
                    usedEngine = null,
                    isProcessing = false,
                    showComparison = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }
        }
    }

    fun removeBackground(overrideMode: SegmentationMode? = null) {
        val state = _uiState.value
        val source = state.sourceBitmap ?: return
        val mode = overrideMode ?: state.selectedMode

        processJob?.cancel()
        refineJob?.cancel()
        processJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedMode = mode,
                    isProcessing = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }
            try {
                val mask = engine.computeMask(
                    bitmap = source,
                    mode = mode,
                    sensitivity = _uiState.value.colorSensitivity
                )
                cachedMask = mask
                val cutout = engine.applyMaskToBitmap(
                    source = source,
                    maskResult = mask,
                    edgeFeather = _uiState.value.edgeFeather
                )
                _uiState.update {
                    it.copy(
                        cutoutBitmap = cutout,
                        usedEngine = mask.engine,
                        isProcessing = false,
                        showComparison = true,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = e.localizedMessage ?: "Failed to remove background."
                    )
                }
            }
        }
    }

    fun selectMode(mode: SegmentationMode) {
        val alreadyCut = _uiState.value.hasCutout
        _uiState.update { it.copy(selectedMode = mode) }
        if (alreadyCut) {
            removeBackground(overrideMode = mode)
        }
    }

    fun selectBackground(option: BackgroundOption) {
        _uiState.update {
            it.copy(
                selectedBackground = option,
                savedMessage = null
            )
        }
    }

    fun applyCustomColor(color: Color) {
        _uiState.update {
            it.copy(
                customColor = color,
                selectedBackground = BackgroundOption.CustomColor(color),
                showColorPicker = false,
                savedMessage = null
            )
        }
    }

    fun setColorPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(showColorPicker = visible) }
    }

    fun updateEdgeFeather(feather: Float) {
        val clamped = feather.coerceIn(0f, 1f)
        _uiState.update { it.copy(edgeFeather = clamped) }
        val source = _uiState.value.sourceBitmap ?: return
        val mask = cachedMask ?: return

        refineJob?.cancel()
        refineJob = viewModelScope.launch {
            delay(45L)
            try {
                val refined = engine.applyMaskToBitmap(source, mask, clamped)
                _uiState.update { it.copy(cutoutBitmap = refined) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep previous cutout if refinement fails
            }
        }
    }

    fun updateColorSensitivity(sensitivity: Float) {
        val clamped = sensitivity.coerceIn(0.1f, 1f)
        _uiState.update { it.copy(colorSensitivity = clamped) }
        val source = _uiState.value.sourceBitmap ?: return
        if (!_uiState.value.hasCutout) return

        refineJob?.cancel()
        refineJob = viewModelScope.launch {
            delay(140L)
            try {
                val mask = engine.computeMask(
                    bitmap = source,
                    mode = SegmentationMode.SMART_EDGE,
                    sensitivity = clamped
                )
                cachedMask = mask
                val cutout = engine.applyMaskToBitmap(
                    source = source,
                    maskResult = mask,
                    edgeFeather = _uiState.value.edgeFeather
                )
                _uiState.update {
                    it.copy(
                        selectedMode = SegmentationMode.SMART_EDGE,
                        cutoutBitmap = cutout,
                        usedEngine = mask.engine
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep previous cutout
            }
        }
    }

    fun toggleComparison() {
        _uiState.update { it.copy(showComparison = !it.showComparison) }
    }

    fun saveHdImage() {
        val app = getApplication<Application>()
        val state = _uiState.value
        val cutout = state.cutoutBitmap ?: return
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, savedMessage = null) }
            val bgArgb = when (val bg = state.selectedBackground) {
                is BackgroundOption.Transparent -> null
                is BackgroundOption.White -> android.graphics.Color.WHITE
                is BackgroundOption.CustomColor -> bg.color.toArgb()
            }
            val finalBitmap = engine.compositeWithBackground(cutout, bgArgb)
            val savedUri = ImageStorageHelper.saveHdPngToGallery(
                context = app,
                bitmap = finalBitmap,
                baseName = state.sourceName
            )
            if (savedUri != null) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        lastSavedUri = savedUri,
                        savedDimensions = finalBitmap.width to finalBitmap.height,
                        savedMessage = app.getString(
                            R.string.saved_success_fmt,
                            finalBitmap.width,
                            finalBitmap.height
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = app.getString(R.string.error_save_photo)
                    )
                }
            }
        }
    }

    fun shareHdImage(onUriReady: (Uri) -> Unit) {
        val app = getApplication<Application>()
        val state = _uiState.value
        val cutout = state.cutoutBitmap ?: return
        if (state.isSharing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSharing = true, errorMessage = null) }
            val bgArgb = when (val bg = state.selectedBackground) {
                is BackgroundOption.Transparent -> null
                is BackgroundOption.White -> android.graphics.Color.WHITE
                is BackgroundOption.CustomColor -> bg.color.toArgb()
            }
            val finalBitmap = engine.compositeWithBackground(cutout, bgArgb)
            val shareUri = ImageStorageHelper.createShareablePngUri(
                context = app,
                bitmap = finalBitmap,
                baseName = state.sourceName
            )
            _uiState.update { it.copy(isSharing = false) }
            if (shareUri != null) {
                onUriReady(shareUri)
            } else {
                _uiState.update { it.copy(errorMessage = app.getString(R.string.error_save_photo)) }
            }
        }
    }

    fun resetStudio() {
        processJob?.cancel()
        refineJob?.cancel()
        cachedMask = null
        _uiState.value = EditorUiState()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearSavedMessage() {
        _uiState.update { it.copy(savedMessage = null) }
    }
}
