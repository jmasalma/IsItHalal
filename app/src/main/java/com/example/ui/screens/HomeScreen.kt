package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AnalysisResult
import com.example.data.model.OverallVerdict
import com.example.ui.components.IngredientRuleCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.ScannerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  uiState: ScannerUiState,
  onSearchQueryChange: (String) -> Unit,
  onNavigateToCamera: () -> Unit,
  onPickGalleryImages: (List<android.net.Uri>) -> Unit,
  onAnalyzePastedText: (String, String?) -> Unit,
  onLookupBarcode: (String) -> Unit,
  onOpenBrowseDatabase: () -> Unit,
  onOpenRecentScan: (AnalysisResult) -> Unit,
  onClearError: () -> Unit,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val snackbarHostState = remember { SnackbarHostState() }

  var showCameraDeniedNotice by rememberSaveable { mutableStateOf(false) }
  var showQuickPasteDialog by rememberSaveable { mutableStateOf(false) }
  var showBarcodeDialog by rememberSaveable { mutableStateOf(false) }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        showCameraDeniedNotice = false
        onNavigateToCamera()
      } else {
        showCameraDeniedNotice = true
      }
    }

  val galleryPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)) { uris ->
      if (uris.isNotEmpty()) {
        onPickGalleryImages(uris)
      }
    }

  LaunchedEffect(uiState.errorMessage) {
    uiState.errorMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      onClearError()
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Top Header + 100% Offline Privacy Badge
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f).padding(end = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.size(40.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = "IsItHalal Emblem",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "IsItHalal",
                  style = MaterialTheme.typography.headlineMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Offline Label & Origin Scanner",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shield,
                  contentDescription = "100% Offline",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "100% Offline",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }

        // Hero Banner Card
        item {
          Card(
            shape = MaterialTheme.shapes.large,
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 148.dp)) {
              Image(
                painter = painterResource(id = R.drawable.img_hero_banner_1796035910128),
                contentDescription = "Food ingredient label scanning illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
              )
              Box(
                modifier =
                  Modifier.matchParentSize()
                    .background(
                      Brush.horizontalGradient(
                        colors =
                          listOf(
                            Color(0xE8083F2E),
                            Color(0xB80B523D),
                            Color(0x280D6E52),
                          )
                      )
                    )
              )
              Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = "Verify Ingredients in Seconds",
                  style = MaterialTheme.typography.titleLarge,
                  color = Color.White,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text =
                    "Checks Haram & Mushbooh ingredients, E-numbers, and GS1 barcode country prefixes completely on-device.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.92f),
                  modifier = Modifier.fillMaxWidth(0.76f),
                )
              }
            }
          }
        }

        // Non-blocking Camera Permission Denied Notice
        item {
          AnimatedVisibility(visible = showCameraDeniedNotice) {
            OutlinedCard(
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
              colors =
                CardDefaults.outlinedCardColors(
                  containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                ),
              modifier = Modifier.fillMaxWidth().testTag("camera_denied_notice"),
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Camera Access Declined",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                  )
                  IconButton(
                    onClick = { showCameraDeniedNotice = false },
                    modifier = Modifier.size(32.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = "Dismiss camera notice",
                      tint = MaterialTheme.colorScheme.onTertiaryContainer,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text =
                    "No problem — you can still pick a photo from your gallery, paste an ingredients list, or search any E-number below.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }
        }

        // Primary Entry Point 1 & 2: Camera Scan + Pick from Gallery
        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
              onClick = {
                val hasCamera =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (hasCamera) {
                  showCameraDeniedNotice = false
                  onNavigateToCamera()
                } else {
                  cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
              },
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 64.dp)
                  .minimumInteractiveComponentSize()
                  .testTag("scan_camera_button"),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              shape = MaterialTheme.shapes.medium,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Scan Label with Camera",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Reads ingredients text & UPC/EAN barcode",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 56.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("pick_gallery_button"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                shape = MaterialTheme.shapes.medium,
              ) {
                Icon(
                  imageVector = Icons.Rounded.PhotoLibrary,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Pick Gallery (1–5)",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 2,
                  textAlign = TextAlign.Center,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              OutlinedButton(
                onClick = { showQuickPasteDialog = true },
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 56.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("quick_paste_button"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                shape = MaterialTheme.shapes.medium,
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentPaste,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Quick Paste",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 2,
                  textAlign = TextAlign.Center,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            // Secondary tool: Barcode origin lookup without image
            OutlinedButton(
              onClick = { showBarcodeDialog = true },
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .minimumInteractiveComponentSize()
                  .testTag("barcode_lookup_button"),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              shape = MaterialTheme.shapes.medium,
            ) {
              Icon(
                imageVector = Icons.Rounded.QrCodeScanner,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Check Barcode Country Prefix (UPC / EAN-13)",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
              )
            }
          }
        }

        // Primary Entry Point 3: Instant Manual Ingredient / E-Number Search
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Instant Ingredient & E-Number Search",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              TextButton(
                onClick = onOpenBrowseDatabase,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("browse_database_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Browse All (${uiState.totalRulesCount})",
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }

            OutlinedTextField(
              value = uiState.searchQuery,
              onValueChange = onSearchQueryChange,
              modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
              placeholder = {
                Text("Search e.g. gelatin, E471, L-cysteine, carmine...")
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = "Search",
                )
              },
              trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchQueryChange("") }) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = "Clear search",
                    )
                  }
                }
              },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            )

            // Quick search chips
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf("E471", "Gelatin", "E120", "L-Cysteine", "Rennet", "Shellac").forEach { chip ->
                SuggestionChip(
                  onClick = { onSearchQueryChange(chip) },
                  label = { Text(chip, style = MaterialTheme.typography.labelMedium) },
                  modifier = Modifier.testTag("quick_chip_${chip.lowercase()}"),
                )
              }
            }
          }
        }

        // Live instant search results when user types in Home search bar
        if (uiState.searchQuery.isNotBlank()) {
          if (uiState.searchResults.isEmpty()) {
            item {
              Surface(
                color = LocalSemanticColors.current.halalContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("search_no_flagged_card"),
              ) {
                Row(
                  modifier = Modifier.padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = LocalSemanticColors.current.halalAccent,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column {
                    Text(
                      text = "Not in Flagged Database",
                      style = MaterialTheme.typography.titleMedium,
                      color = LocalSemanticColors.current.onHalalContainer,
                    )
                    Text(
                      text =
                        "\"${uiState.searchQuery.trim()}\" has no Haram or Mushbooh flag in our offline ruleset. Always check full sub-ingredients if unsure.",
                      style = MaterialTheme.typography.bodySmall,
                      color = LocalSemanticColors.current.onHalalContainer,
                    )
                  }
                }
              }
            }
          } else {
            items(uiState.searchResults.take(8), key = { it.id }) { rule ->
              IngredientRuleCard(rule = rule, initiallyExpanded = uiState.searchResults.size <= 2)
            }
          }
        } else if (uiState.recentScans.isNotEmpty()) {
          // Recent Session Scans
          item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Recent Session Checks",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
          }

          items(uiState.recentScans.take(5), key = { it.id }) { scan ->
            RecentScanRow(scan = scan, onClick = { onOpenRecentScan(scan) })
          }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }

      // Offline analyzing overlay
      if (uiState.isAnalyzing) {
        Surface(
          color = Color.Black.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxSize(),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Card(shape = MaterialTheme.shapes.large) {
              Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                  text = "Analyzing on-device...",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Running offline OCR & barcode scan",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showQuickPasteDialog) {
    QuickPasteIngredientsDialog(
      onDismiss = { showQuickPasteDialog = false },
      onAnalyze = { pastedText, optionalBarcode ->
        showQuickPasteDialog = false
        onAnalyzePastedText(pastedText, optionalBarcode)
      },
    )
  }

  if (showBarcodeDialog) {
    ManualBarcodeDialog(
      onDismiss = { showBarcodeDialog = false },
      onLookup = { code ->
        showBarcodeDialog = false
        onLookupBarcode(code)
      },
    )
  }
}

@Composable
private fun RecentScanRow(scan: AnalysisResult, onClick: () -> Unit) {
  val semantic = LocalSemanticColors.current
  val (label, badgeColor, containerColor) =
    when (scan.verdict) {
      OverallVerdict.HARAM_DETECTED ->
        Triple("HARAM", semantic.haramAccent, semantic.haramContainer)
      OverallVerdict.MUSHBOOH_FOUND ->
        Triple("MUSHBOOH", semantic.mushboohAccent, semantic.mushboohContainer)
      OverallVerdict.NO_FLAGGED_FOUND ->
        Triple("CLEAR", semantic.halalAccent, semantic.halalContainer)
      OverallVerdict.EMPTY_INPUT ->
        Triple("BARCODE", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    }

  OutlinedCard(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = scan.sourceLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        val preview =
          when {
            scan.flaggedIngredients.isNotEmpty() ->
              scan.flaggedIngredients.joinToString(", ") { it.rule.primaryName }
            scan.barcodes.isNotEmpty() ->
              scan.barcodes.joinToString(", ") { "${it.rawCode} • ${it.regionName}" }
            else -> scan.rawText.take(60).ifBlank { "No text captured" }
          }
        Text(
          text = preview,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = badgeColor,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@Composable
private fun QuickPasteIngredientsDialog(
  onDismiss: () -> Unit,
  onAnalyze: (String, String?) -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  var pastedText by rememberSaveable { mutableStateOf("") }
  var barcodeText by rememberSaveable { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Quick Paste Ingredients") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Paste an ingredients list copied from any grocery website or nutrition label.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = {
              clipboard.getText()?.text?.let { clip -> pastedText = clip }
            },
            modifier = Modifier.testTag("paste_clipboard_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentPaste,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Paste Clipboard")
          }
        }
        OutlinedTextField(
          value = pastedText,
          onValueChange = { pastedText = it },
          modifier = Modifier.fillMaxWidth().height(140.dp).testTag("quick_paste_input"),
          placeholder = {
            Text("e.g. Enriched flour, sugar, mono- and diglycerides, natural flavors, E120...")
          },
          maxLines = 8,
        )
        OutlinedTextField(
          value = barcodeText,
          onValueChange = { barcodeText = it.filter { ch -> ch.isDigit() }.take(13) },
          modifier = Modifier.fillMaxWidth().testTag("quick_paste_barcode_input"),
          label = { Text("Optional Barcode (UPC / EAN-13)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onAnalyze(pastedText, barcodeText.ifBlank { null }) },
        enabled = pastedText.isNotBlank(),
        modifier = Modifier.testTag("analyze_pasted_button"),
      ) {
        Text("Analyze")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun ManualBarcodeDialog(
  onDismiss: () -> Unit,
  onLookup: (String) -> Unit,
) {
  var code by rememberSaveable { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Barcode Origin Lookup") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Enter an 8-, 12- (UPC-A), or 13-digit (EAN-13) barcode to check its GS1 country prefix offline.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = code,
          onValueChange = { code = it.filter { ch -> ch.isDigit() }.take(13) },
          modifier = Modifier.fillMaxWidth().testTag("manual_barcode_input"),
          placeholder = { Text("e.g. 037000123456 or 7290000123456") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onLookup(code) },
        enabled = code.length in setOf(8, 12, 13),
        modifier = Modifier.testTag("lookup_barcode_confirm_button"),
      ) {
        Text("Check Origin")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
