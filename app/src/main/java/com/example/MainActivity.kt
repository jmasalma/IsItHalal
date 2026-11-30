package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CameraScanScreen
import com.example.ui.screens.CropImageScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.SearchDatabaseScreen
import com.example.ui.theme.IsItHalalTheme
import com.example.ui.viewmodel.ScannerViewModel

object Routes {
  const val HOME = "home"
  const val CAMERA = "camera"
  const val RESULTS = "results"
  const val CROP = "crop"
  const val DATABASE = "database"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      IsItHalalTheme {
        IsItHalalApp()
      }
    }
  }
}

@Composable
fun IsItHalalApp(viewModel: ScannerViewModel = viewModel()) {
  val navController = rememberNavController()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  NavHost(
    navController = navController,
    startDestination = Routes.HOME,
  ) {
    composable(Routes.HOME) {
      HomeScreen(
        uiState = uiState,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onNavigateToCamera = {
          viewModel.clearSessionPhotos()
          navController.navigate(Routes.CAMERA)
        },
        onPickGalleryImages = { uris ->
          viewModel.analyzeGalleryUris(context, uris, appendToSession = false) {
            navController.navigate(Routes.RESULTS)
          }
        },
        onAnalyzePastedText = { text, barcode ->
          viewModel.analyzePastedText(text, optionalBarcode = barcode) {
            navController.navigate(Routes.RESULTS)
          }
        },
        onLookupBarcode = { code ->
          viewModel.lookupManualBarcode(code) {
            navController.navigate(Routes.RESULTS)
          }
        },
        onOpenBrowseDatabase = {
          navController.navigate(Routes.DATABASE)
        },
        onOpenRecentScan = { result ->
          viewModel.openRecentScan(result)
          navController.navigate(Routes.RESULTS)
        },
        onClearError = viewModel::clearError,
      )
    }

    composable(Routes.CAMERA) {
      CameraScanScreen(
        sessionPhotos = uiState.sessionPhotos,
        isAnalyzing = uiState.isAnalyzing,
        errorMessage = uiState.errorMessage,
        onClearError = viewModel::clearError,
        onBack = { navController.popBackStack() },
        onCapturedFile = { file ->
          viewModel.addCameraPhotoToSession(file)
        },
        onRemovePhoto = viewModel::removeSessionPhoto,
        onAnalyzePhotos = {
          viewModel.analyzeSessionPhotos {
            navController.navigate(Routes.RESULTS) {
              popUpTo(Routes.CAMERA) { inclusive = true }
            }
          }
        },
        onPickGalleryImages = { uris ->
          viewModel.analyzeGalleryUris(context, uris, appendToSession = true) {
            navController.navigate(Routes.RESULTS) {
              popUpTo(Routes.CAMERA) { inclusive = true }
            }
          }
        },
      )
    }

    composable(Routes.RESULTS) {
      ResultsScreen(
        result = uiState.latestResult,
        sessionPhotos = uiState.sessionPhotos,
        onBack = {
          navController.popBackStack(Routes.HOME, inclusive = false)
        },
        onAddMorePhotosWithCamera = {
          navController.navigate(Routes.CAMERA)
        },
        onOpenCropForPhoto = { index ->
          viewModel.selectCropTarget(index)
          navController.navigate(Routes.CROP)
        },
        onReanalyzeEditedText = viewModel::reanalyzeEditedText,
      )
    }

    composable(Routes.CROP) {
      CropImageScreen(
        bitmap = uiState.activeBitmap,
        isAnalyzing = uiState.isAnalyzing,
        onBack = { navController.popBackStack() },
        onApplyCrop = { rect ->
          viewModel.cropAndReanalyze(rect) {
            navController.popBackStack()
          }
        },
      )
    }

    composable(Routes.DATABASE) {
      SearchDatabaseScreen(
        uiState = uiState,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onFilterChange = viewModel::updateSearchFilter,
        onBack = { navController.popBackStack() },
      )
    }
  }
}
