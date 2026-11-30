package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AnalysisResult
import com.example.data.model.HalalStatus
import com.example.data.model.OverallVerdict
import com.example.ui.components.BarcodeOriginCard
import com.example.ui.components.IngredientRuleCard
import com.example.ui.components.PackageOriginCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.ScannerViewModel
import com.example.ui.viewmodel.SessionPhoto
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResultsScreen(
  result: AnalysisResult?,
  sessionPhotos: List<SessionPhoto>,
  onBack: () -> Unit,
  onAddMorePhotosWithCamera: () -> Unit,
  onOpenCropForPhoto: (Int) -> Unit,
  onReanalyzeEditedText: (String) -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onAddMorePhotosWithCamera()
      } else {
        scope.launch {
          snackbarHostState.showSnackbar("Camera permission declined. Use Gallery or edit text below.")
        }
      }
    }

  val canAddMorePhotos = sessionPhotos.size < ScannerViewModel.MAX_PHOTOS_PER_SCAN

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        title = { Text("Scan Verdict") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("results_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (canAddMorePhotos) {
            FilledTonalButton(
              onClick = {
                val hasCamera =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (hasCamera) {
                  onAddMorePhotosWithCamera()
                } else {
                  cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
              },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.padding(end = 8.dp).testTag("add_photo_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AddAPhoto,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("+ Add Photo")
            }
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (result == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text("No scan result selected.")
      }
      return@Scaffold
    }

    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // 1. Overall Conclusion Banner
        item {
          VerdictBannerCard(result = result)
        }

        // 2. Barcode & Package Origin Card(s)
        if (result.barcodes.isNotEmpty()) {
          itemsIndexed(result.barcodes, key = { _, b -> b.rawCode }) { index, barcode ->
            BarcodeOriginCard(
              barcode = barcode,
              packageOriginClues = if (index == 0) result.packageOriginClues else emptyList(),
            )
          }
        } else if (result.packageOriginClues.isNotEmpty()) {
          item {
            PackageOriginCard(clues = result.packageOriginClues)
          }
        }

        // 3. Flagged Ingredients Breakdown (deduplicated across all photos)
        if (result.flaggedIngredients.isNotEmpty()) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Flagged Ingredients (${result.flaggedIngredients.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
          }

          items(result.flaggedIngredients, key = { it.rule.id }) { matched ->
            IngredientRuleCard(
              rule = matched.rule,
              matchedTerms = matched.matchedTerms,
              initiallyExpanded = true,
            )
          }
        }

        // 4. Extracted Text Inspection, Edit & Crop/Re-scan Card
        item {
          ExtractedTextCard(
            result = result,
            photoCount = sessionPhotos.size,
            canAddMorePhotos = canAddMorePhotos,
            onAddPhoto = {
              val hasCamera =
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                  PackageManager.PERMISSION_GRANTED
              if (hasCamera) {
                onAddMorePhotosWithCamera()
              } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
              }
            },
            onOpenCropForPhoto = onOpenCropForPhoto,
            onReanalyzeEditedText = onReanalyzeEditedText,
          )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerdictBannerCard(result: AnalysisResult) {
  val semantic = LocalSemanticColors.current
  val haramCount = result.flaggedIngredients.count { it.rule.status == HalalStatus.HARAM }
  val mushboohCount = result.flaggedIngredients.count { it.rule.status == HalalStatus.MUSHBOOH }

  val (title, subtitle, icon, accent, container, onContainer) =
    when (result.verdict) {
      OverallVerdict.HARAM_DETECTED ->
        BannerStyle(
          title = "HARAM INGREDIENTS DETECTED",
          subtitle =
            "$haramCount Haram" +
              (if (mushboohCount > 0) " and $mushboohCount Mushbooh" else "") +
              " ingredient(s) matched. Avoid this item unless clearly certified otherwise.",
          icon = Icons.Rounded.Block,
          accent = semantic.haramAccent,
          container = semantic.haramContainer,
          onContainer = semantic.onHaramContainer,
        )
      OverallVerdict.MUSHBOOH_FOUND ->
        BannerStyle(
          title = "DOUBTFUL (MUSHBOOH) INGREDIENTS FOUND",
          subtitle =
            "$mushboohCount doubtful ingredient(s) depend on animal vs. plant source or processing method. Check tips below.",
          icon = Icons.Rounded.WarningAmber,
          accent = semantic.mushboohAccent,
          container = semantic.mushboohContainer,
          onContainer = semantic.onMushboohContainer,
        )
      OverallVerdict.NO_FLAGGED_FOUND ->
        BannerStyle(
          title = "NO FLAGGED INGREDIENTS FOUND",
          subtitle =
            "Zero Haram or Mushbooh terms matched in our offline ruleset. Please double-check the extracted text below for OCR typos.",
          icon = Icons.Rounded.CheckCircle,
          accent = semantic.halalAccent,
          container = semantic.halalContainer,
          onContainer = semantic.onHalalContainer,
        )
      OverallVerdict.EMPTY_INPUT ->
        BannerStyle(
          title =
            if (result.barcodes.isNotEmpty()) "BARCODE SCANNED (NO INGREDIENTS TEXT)"
            else "NO INGREDIENTS TEXT DETECTED",
          subtitle =
            if (result.barcodes.isNotEmpty())
              "See the Barcode & Origin Check card below. Tap '+ Add Photo' to snap the ingredients label too."
            else
              "OCR could not read text from the image(s). Try cropping closer to the ingredients box or adding a clearer angle.",
          icon = Icons.Rounded.TextFields,
          accent = MaterialTheme.colorScheme.primary,
          container = MaterialTheme.colorScheme.primaryContainer,
          onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }

  Surface(
    color = container,
    contentColor = onContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("verdict_banner"),
  ) {
    Row(
      modifier = Modifier.padding(18.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = accent,
        modifier = Modifier.size(32.dp),
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column {
        Text(
          text = result.sourceLabel.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = accent,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = onContainer,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = onContainer.copy(alpha = 0.92f),
        )
        if (result.detectedHalalMarkers.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            result.detectedHalalMarkers.forEach { marker ->
              Surface(
                color = semantic.halalContainer,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, semantic.halalAccent.copy(alpha = 0.4f)),
                modifier = Modifier.testTag("halal_marker_chip"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = semantic.halalAccent,
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Label Marking: $marker",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.onHalalContainer,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

private data class BannerStyle(
  val title: String,
  val subtitle: String,
  val icon: androidx.compose.ui.graphics.vector.ImageVector,
  val accent: androidx.compose.ui.graphics.Color,
  val container: androidx.compose.ui.graphics.Color,
  val onContainer: androidx.compose.ui.graphics.Color,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtractedTextCard(
  result: AnalysisResult,
  photoCount: Int,
  canAddMorePhotos: Boolean,
  onAddPhoto: () -> Unit,
  onOpenCropForPhoto: (Int) -> Unit,
  onReanalyzeEditedText: (String) -> Unit,
) {
  var expanded by rememberSaveable(result.id) {
    mutableStateOf(
      result.verdict == OverallVerdict.NO_FLAGGED_FOUND ||
        result.verdict == OverallVerdict.EMPTY_INPUT
    )
  }
  var isEditing by rememberSaveable(result.id) { mutableStateOf(false) }
  var editableText by rememberSaveable(result.id) { mutableStateOf(result.rawText) }
  var showPhotoPickerMenu by remember { mutableStateOf(false) }

  OutlinedCard(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("extracted_text_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.TextFields,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Extracted Text & OCR Check",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        IconButton(onClick = { expanded = !expanded }) {
          Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Hide extracted text" else "Show extracted text",
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (photoCount > 0) {
          Box {
            FilledTonalButton(
              onClick = {
                if (photoCount == 1) onOpenCropForPhoto(0)
                else showPhotoPickerMenu = true
              },
              modifier = Modifier.testTag("crop_rescan_button"),
            ) {
              Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (photoCount == 1) "Crop & Re-scan" else "Crop Photo")
            }

            DropdownMenu(
              expanded = showPhotoPickerMenu,
              onDismissRequest = { showPhotoPickerMenu = false },
            ) {
              for (idx in 0 until photoCount) {
                DropdownMenuItem(
                  text = { Text("Crop Photo ${idx + 1}") },
                  onClick = {
                    showPhotoPickerMenu = false
                    onOpenCropForPhoto(idx)
                  },
                )
              }
            }
          }
        }

        if (canAddMorePhotos) {
          OutlinedButton(
            onClick = onAddPhoto,
            modifier = Modifier.testTag("extracted_add_photo_button"),
          ) {
            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("+ Add Photo")
          }
        }

        if (result.rawText.isNotBlank()) {
          OutlinedButton(
            onClick = {
              expanded = true
              isEditing = !isEditing
            },
            modifier = Modifier.testTag("edit_ocr_button"),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isEditing) "Cancel Edit" else "Edit Text")
          }
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(modifier = Modifier.padding(top = 12.dp)) {
          if (isEditing) {
            OutlinedTextField(
              value = editableText,
              onValueChange = { editableText = it },
              modifier = Modifier.fillMaxWidth().testTag("edit_ocr_input"),
              label = { Text("Fix OCR typos & re-analyze") },
              minLines = 4,
              maxLines = 10,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
              onClick = {
                isEditing = false
                onReanalyzeEditedText(editableText)
              },
              modifier = Modifier.fillMaxWidth().testTag("reanalyze_edited_button"),
            ) {
              Text("Re-analyze Text")
            }
          } else {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = result.rawText.ifBlank { "(No text extracted from image)" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp),
              )
            }
            if (result.normalizedText.isNotBlank()) {
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "Normalized for matching:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = result.normalizedText,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
