package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnalysisResult
import com.example.data.model.BarcodeOriginResult
import com.example.data.model.HalalStatus
import com.example.data.model.IngredientRule
import com.example.data.model.OverallVerdict
import com.example.data.rules.Gs1PrefixLookup
import com.example.data.rules.IngredientRulesRepository
import com.example.domain.engine.IngredientAnalyzer
import com.example.ml.OfflineImageAnalyzer
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SessionPhoto(
  val id: String = UUID.randomUUID().toString(),
  val bitmap: Bitmap,
  val cachedOcrText: String? = null,
  val cachedBarcodes: List<BarcodeOriginResult>? = null,
)

data class ScannerUiState(
  val isAnalyzing: Boolean = false,
  val searchQuery: String = "",
  val searchFilter: HalalStatus? = null,
  val searchResults: List<IngredientRule> = emptyList(),
  val totalRulesCount: Int = 0,
  val sessionPhotos: List<SessionPhoto> = emptyList(),
  val cropTargetIndex: Int = 0,
  val latestResult: AnalysisResult? = null,
  val recentScans: List<AnalysisResult> = emptyList(),
  val errorMessage: String? = null,
) {
  val activeBitmap: Bitmap?
    get() = sessionPhotos.getOrNull(cropTargetIndex)?.bitmap ?: sessionPhotos.firstOrNull()?.bitmap
}

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = IngredientRulesRepository(application.applicationContext)
  private val imageAnalyzer = OfflineImageAnalyzer()
  private var analyzer: IngredientAnalyzer? = null

  private val _uiState = MutableStateFlow(ScannerUiState())
  val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      val rules = withContext(Dispatchers.IO) { repository.getRules() }
      analyzer = IngredientAnalyzer(rules)
      _uiState.update {
        it.copy(
          totalRulesCount = rules.size,
          searchResults = rules,
        )
      }
    }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { state ->
      val results = repository.searchRules(query, state.searchFilter)
      state.copy(searchQuery = query, searchResults = results)
    }
  }

  fun updateSearchFilter(status: HalalStatus?) {
    _uiState.update { state ->
      val results = repository.searchRules(state.searchQuery, status)
      state.copy(searchFilter = status, searchResults = results)
    }
  }

  fun clearSessionPhotos() {
    _uiState.update { it.copy(sessionPhotos = emptyList(), cropTargetIndex = 0) }
  }

  fun addCameraPhotoToSession(file: File) {
    viewModelScope.launch {
      try {
        val bitmap = imageAnalyzer.loadBitmapFromFile(file)
        withContext(Dispatchers.IO) { file.delete() }
        if (bitmap == null) {
          _uiState.update { it.copy(errorMessage = "Could not read captured photo.") }
          return@launch
        }
        _uiState.update { state ->
          if (state.sessionPhotos.size >= MAX_PHOTOS_PER_SCAN) {
            state.copy(errorMessage = "Maximum of $MAX_PHOTOS_PER_SCAN photos per scan reached.")
          } else {
            state.copy(sessionPhotos = state.sessionPhotos + SessionPhoto(bitmap = bitmap))
          }
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(errorMessage = "Failed to load photo: ${e.localizedMessage ?: "Unknown error"}")
        }
      }
    }
  }

  fun removeSessionPhoto(photoId: String) {
    _uiState.update { state ->
      val updated = state.sessionPhotos.filterNot { it.id == photoId }
      state.copy(
        sessionPhotos = updated,
        cropTargetIndex = state.cropTargetIndex.coerceIn(0, (updated.size - 1).coerceAtLeast(0)),
      )
    }
  }

  fun analyzeGalleryUris(
    context: Context,
    uris: List<Uri>,
    appendToSession: Boolean = false,
    onComplete: () -> Unit,
  ) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
      try {
        val existing = if (appendToSession) _uiState.value.sessionPhotos else emptyList()
        val remainingSlots = (MAX_PHOTOS_PER_SCAN - existing.size).coerceAtLeast(0)
        val urisToLoad = uris.take(remainingSlots)
        val loadedPhotos = mutableListOf<SessionPhoto>()
        for (uri in urisToLoad) {
          val bitmap = imageAnalyzer.loadBitmapFromUri(context, uri)
          if (bitmap != null) {
            loadedPhotos.add(SessionPhoto(bitmap = bitmap))
          }
        }
        val combined = existing + loadedPhotos
        if (combined.isEmpty()) {
          _uiState.update {
            it.copy(isAnalyzing = false, errorMessage = "Could not load selected image(s).")
          }
          return@launch
        }
        _uiState.update { it.copy(sessionPhotos = combined, cropTargetIndex = 0) }
        val sourceLabel =
          if (combined.size > 1) "Gallery (${combined.size} Photos)" else "Gallery Photo"
        runSequentialScanAndAnalyze(combined, sourceLabel)
        onComplete()
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isAnalyzing = false,
            errorMessage = "Unable to scan images offline: ${e.localizedMessage ?: "Unknown error"}",
          )
        }
      }
    }
  }

  fun analyzeSessionPhotos(onComplete: () -> Unit) {
    val photos = _uiState.value.sessionPhotos
    if (photos.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
      try {
        val sourceLabel =
          if (photos.size > 1) "Camera (${photos.size} Photos)" else "Camera Scan"
        runSequentialScanAndAnalyze(photos, sourceLabel)
        onComplete()
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isAnalyzing = false,
            errorMessage = "Scan failed: ${e.localizedMessage ?: "Unknown error"}",
          )
        }
      }
    }
  }

  fun selectCropTarget(index: Int) {
    _uiState.update { state ->
      state.copy(
        cropTargetIndex = index.coerceIn(0, (state.sessionPhotos.size - 1).coerceAtLeast(0))
      )
    }
  }

  fun cropAndReanalyze(normRect: RectF, onComplete: () -> Unit) {
    val state = _uiState.value
    val targetIdx = state.cropTargetIndex.coerceIn(0, (state.sessionPhotos.size - 1).coerceAtLeast(0))
    val targetPhoto = state.sessionPhotos.getOrNull(targetIdx) ?: return

    viewModelScope.launch {
      _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
      try {
        val cropped =
          withContext(Dispatchers.Default) {
            imageAnalyzer.cropNormalized(targetPhoto.bitmap, normRect)
          }
        val scanOutput = imageAnalyzer.analyzeBitmap(cropped)
        if (cropped != targetPhoto.bitmap) {
          cropped.recycle()
        }

        val updatedPhotos =
          state.sessionPhotos.mapIndexed { idx, photo ->
            if (idx == targetIdx) {
              photo.copy(
                cachedOcrText = scanOutput.rawText,
                cachedBarcodes = scanOutput.barcodes,
              )
            } else {
              photo
            }
          }

        _uiState.update { it.copy(sessionPhotos = updatedPhotos) }
        val sourceLabel =
          if (updatedPhotos.size > 1) "Cropped Photo ${targetIdx + 1} (${updatedPhotos.size} Photos)"
          else "Cropped Re-scan"
        runSequentialScanAndAnalyze(updatedPhotos, sourceLabel)
        onComplete()
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isAnalyzing = false,
            errorMessage = "Crop re-scan failed: ${e.localizedMessage ?: "Unknown error"}",
          )
        }
      }
    }
  }

  fun analyzePastedText(
    text: String,
    optionalBarcode: String? = null,
    sourceLabel: String = "Pasted Ingredients",
    onComplete: () -> Unit,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isAnalyzing = true, errorMessage = null, sessionPhotos = emptyList()) }
      val barcodes =
        optionalBarcode
          ?.takeIf { it.isNotBlank() }
          ?.let { listOfNotNull(Gs1PrefixLookup.lookup(it)) }
          ?: emptyList()
      val engine = getOrCreateAnalyzer()
      val result =
        withContext(Dispatchers.Default) {
          engine.analyze(rawText = text, barcodes = barcodes, sourceLabel = sourceLabel)
        }
      recordResult(result)
      onComplete()
    }
  }

  fun reanalyzeEditedText(editedText: String) {
    val currentBarcodes = _uiState.value.latestResult?.barcodes ?: emptyList()
    viewModelScope.launch {
      val engine = getOrCreateAnalyzer()
      val result =
        withContext(Dispatchers.Default) {
          engine.analyze(
            rawText = editedText,
            barcodes = currentBarcodes,
            sourceLabel = "Edited OCR Text",
          )
        }
      recordResult(result)
    }
  }

  fun lookupManualBarcode(barcode: String, onComplete: () -> Unit) {
    val origin = Gs1PrefixLookup.lookup(barcode)
    if (origin == null) {
      _uiState.update {
        it.copy(
          errorMessage =
            "Enter a valid 8-, 12- (UPC-A), or 13-digit (EAN-13) numeric barcode."
        )
      }
      return
    }
    val result =
      AnalysisResult(
        id = UUID.randomUUID().toString(),
        rawText = "",
        normalizedText = "",
        verdict = OverallVerdict.EMPTY_INPUT,
        flaggedIngredients = emptyList(),
        barcodes = listOf(origin),
        sourceLabel = "Barcode Lookup",
      )
    _uiState.update { it.copy(sessionPhotos = emptyList()) }
    recordResult(result)
    onComplete()
  }

  fun openRecentScan(result: AnalysisResult) {
    _uiState.update { it.copy(latestResult = result, sessionPhotos = emptyList()) }
  }

  fun clearError() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  private suspend fun runSequentialScanAndAnalyze(
    photos: List<SessionPhoto>,
    sourceLabel: String,
  ) {
    val updatedPhotos = ArrayList<SessionPhoto>(photos.size)
    val sections = ArrayList<Pair<String, String>>(photos.size)
    val allBarcodes = mutableListOf<BarcodeOriginResult>()

    for ((index, photo) in photos.withIndex()) {
      val (rawText, barcodes) =
        if (photo.cachedOcrText != null && photo.cachedBarcodes != null) {
          photo.cachedOcrText to photo.cachedBarcodes
        } else {
          val scanOutput = imageAnalyzer.analyzeBitmap(photo.bitmap)
          scanOutput.rawText to scanOutput.barcodes
        }

      updatedPhotos.add(
        photo.copy(cachedOcrText = rawText, cachedBarcodes = barcodes)
      )
      sections.add("Photo ${index + 1}" to rawText)
      allBarcodes.addAll(barcodes)
    }

    val engine = getOrCreateAnalyzer()
    val result =
      withContext(Dispatchers.Default) {
        engine.analyzeTextBlocks(
          sections = sections,
          barcodes = allBarcodes,
          sourceLabel = sourceLabel,
        )
      }
    _uiState.update { it.copy(sessionPhotos = updatedPhotos) }
    recordResult(result)
  }

  private suspend fun getOrCreateAnalyzer(): IngredientAnalyzer {
    analyzer?.let {
      return it
    }
    val rules = withContext(Dispatchers.IO) { repository.getRules() }
    return IngredientAnalyzer(rules).also { analyzer = it }
  }

  private fun recordResult(result: AnalysisResult) {
    _uiState.update { state ->
      val updatedHistory =
        (listOf(result) + state.recentScans.filterNot { it.id == result.id }).take(10)
      state.copy(
        isAnalyzing = false,
        latestResult = result,
        recentScans = updatedHistory,
      )
    }
  }

  override fun onCleared() {
    super.onCleared()
    imageAnalyzer.close()
  }

  companion object {
    const val MAX_PHOTOS_PER_SCAN = 5
  }
}
