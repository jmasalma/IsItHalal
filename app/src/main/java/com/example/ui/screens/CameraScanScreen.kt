package com.example.ui.screens

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.viewmodel.ScannerViewModel
import com.example.ui.viewmodel.SessionPhoto
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun CameraScanScreen(
  sessionPhotos: List<SessionPhoto>,
  isAnalyzing: Boolean,
  errorMessage: String? = null,
  onClearError: () -> Unit = {},
  onBack: () -> Unit,
  onCapturedFile: (File) -> Unit,
  onRemovePhoto: (String) -> Unit,
  onAnalyzePhotos: () -> Unit,
  onPickGalleryImages: (List<android.net.Uri>) -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }

  var torchEnabled by remember { mutableStateOf(false) }
  var hasFlashUnit by remember { mutableStateOf(false) }
  var cameraError by remember { mutableStateOf<String?>(null) }
  var isCapturing by remember { mutableStateOf(false) }
  var focusPoint by remember { mutableStateOf<Offset?>(null) }

  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
  var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

  val galleryPickerLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.PickMultipleVisualMedia(
        maxItems = ScannerViewModel.MAX_PHOTOS_PER_SCAN
      )
    ) { uris ->
      if (uris.isNotEmpty()) onPickGalleryImages(uris)
    }

  LaunchedEffect(errorMessage) {
    errorMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      onClearError()
    }
  }

  LaunchedEffect(focusPoint) {
    if (focusPoint != null) {
      delay(900)
      focusPoint = null
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      boundCamera?.cameraControl?.enableTorch(false)
    }
  }

  val canAddMore = sessionPhotos.size < ScannerViewModel.MAX_PHOTOS_PER_SCAN

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    AndroidView(
      factory = { ctx ->
        PreviewView(ctx).apply {
          layoutParams =
            ViewGroup.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
          scaleType = PreviewView.ScaleType.FILL_CENTER
          previewViewRef = this

          val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
          cameraProviderFuture.addListener(
            {
              try {
                val cameraProvider = cameraProviderFuture.get()
                val preview =
                  Preview.Builder().build().also { it.surfaceProvider = this.surfaceProvider }
                val capture =
                  ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()
                imageCapture = capture

                cameraProvider.unbindAll()
                val camera =
                  cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture,
                  )
                boundCamera = camera
                hasFlashUnit = camera.cameraInfo.hasFlashUnit()
              } catch (e: Exception) {
                cameraError =
                  "Camera preview unavailable on this device. Use Gallery or Manual Search instead."
              }
            },
            ContextCompat.getMainExecutor(ctx),
          )
        }
      },
      modifier =
        Modifier.fillMaxSize().pointerInput(Unit) {
          detectTapGestures { offset ->
            val previewView = previewViewRef ?: return@detectTapGestures
            val camera = boundCamera ?: return@detectTapGestures
            focusPoint = offset
            val meteringPoint = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
            val action =
              FocusMeteringAction.Builder(meteringPoint, FocusMeteringAction.FLAG_AF)
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build()
            camera.cameraControl.startFocusAndMetering(action)
          }
        },
    )

    // Viewfinder framing guide
    Canvas(modifier = Modifier.fillMaxSize()) {
      val boxW = size.width * 0.84f
      val boxH = size.height * 0.38f
      val left = (size.width - boxW) / 2f
      val top = (size.height - boxH) / 2f - 48f

      drawRoundRect(
        color = Color.White.copy(alpha = 0.72f),
        topLeft = Offset(left, top),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 4f),
      )
    }

    // Tap-to-focus indicator ring
    val density = LocalDensity.current
    AnimatedVisibility(
      visible = focusPoint != null,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      focusPoint?.let { pt ->
        val halfPx = with(density) { 32.dp.toPx() }
        Box(
          modifier =
            Modifier.offset {
                IntOffset((pt.x - halfPx).roundToInt(), (pt.y - halfPx).roundToInt())
              }
              .size(64.dp)
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
              color = Color(0xFF63DFB4),
              style = Stroke(width = 3.dp.toPx()),
            )
          }
        }
      }
    }

    // Top Controls (Back + Counter Pill + Torch)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .align(Alignment.TopCenter),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        colors =
          IconButtonDefaults.iconButtonColors(
            containerColor = Color.Black.copy(alpha = 0.52f),
            contentColor = Color.White,
          ),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("camera_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
        )
      }

      Surface(
        color = Color.Black.copy(alpha = 0.6f),
        shape = CircleShape,
      ) {
        Text(
          text =
            if (sessionPhotos.isEmpty()) "Tap to focus • Up to ${ScannerViewModel.MAX_PHOTOS_PER_SCAN} photos"
            else "${sessionPhotos.size}/${ScannerViewModel.MAX_PHOTOS_PER_SCAN} photos ready",
          style = MaterialTheme.typography.labelMedium,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }

      IconButton(
        onClick = {
          val next = !torchEnabled
          torchEnabled = next
          boundCamera?.cameraControl?.enableTorch(next)
        },
        enabled = hasFlashUnit,
        colors =
          IconButtonDefaults.iconButtonColors(
            containerColor = Color.Black.copy(alpha = 0.52f),
            contentColor = if (torchEnabled) Color(0xFFFCD34D) else Color.White,
            disabledContainerColor = Color.Black.copy(alpha = 0.25f),
            disabledContentColor = Color.White.copy(alpha = 0.4f),
          ),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("torch_toggle_button"),
      ) {
        Icon(
          imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
          contentDescription = if (torchEnabled) "Turn flashlight off" else "Turn flashlight on",
        )
      }
    }

    if (cameraError != null) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.align(Alignment.Center).padding(24.dp),
      ) {
        Text(
          text = cameraError!!,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(16.dp),
        )
      }
    }

    // Bottom Tray + Shutter + Analyze Button
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.BottomCenter)
          .background(Color.Black.copy(alpha = 0.72f))
          .navigationBarsPadding()
          .padding(top = 12.dp, bottom = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Multi-Photo Thumbnail Strip
      AnimatedVisibility(visible = sessionPhotos.isNotEmpty()) {
        LazyRow(
          modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("camera_thumbnail_tray"),
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          itemsIndexed(sessionPhotos, key = { _, photo -> photo.id }) { index, photo ->
            val thumbBitmap = remember(photo.id) { photo.bitmap.asImageBitmap() }
            Box(modifier = Modifier.size(68.dp)) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxSize().padding(top = 6.dp, end = 6.dp),
              ) {
                Image(
                  bitmap = thumbBitmap,
                  contentDescription = "Captured photo ${index + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }

              // Photo index pill
              Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 4.dp),
              ) {
                Text(
                  text = "${index + 1}",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
              }

              // Delete (X) button
              Surface(
                onClick = { onRemovePhoto(photo.id) },
                shape = CircleShape,
                color = Color(0xFFB91C1C),
                contentColor = Color.White,
                modifier =
                  Modifier.size(22.dp)
                    .align(Alignment.TopEnd)
                    .testTag("remove_photo_${index}"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove photo ${index + 1}",
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
          }
        }
      }

      Text(
        text =
          if (!canAddMore) "Maximum 5 photos reached — tap Analyze or remove one"
          else "Snap ingredients & barcode sides, then tap Analyze",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.88f),
        modifier = Modifier.padding(horizontal = 16.dp),
      )

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Left: Gallery Multi-Select
        IconButton(
          onClick = {
            galleryPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          enabled = canAddMore && !isAnalyzing,
          colors =
            IconButtonDefaults.iconButtonColors(
              containerColor = Color.White.copy(alpha = 0.18f),
              contentColor = Color.White,
            ),
          modifier =
            Modifier.size(52.dp)
              .minimumInteractiveComponentSize()
              .testTag("camera_gallery_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PhotoLibrary,
            contentDescription = "Pick photos from Gallery",
          )
        }

        // Center: Capture Shutter Button
        Surface(
          onClick = {
            val capture = imageCapture ?: return@Surface
            if (isCapturing || isAnalyzing || !canAddMore) return@Surface
            isCapturing = true
            val photoFile = File.createTempFile("scan_", ".jpg", context.cacheDir)
            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
            capture.takePicture(
              outputOptions,
              ContextCompat.getMainExecutor(context),
              object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                  isCapturing = false
                  onCapturedFile(photoFile)
                }

                override fun onError(exception: ImageCaptureException) {
                  isCapturing = false
                  photoFile.delete()
                  cameraError = "Capture failed: ${exception.localizedMessage ?: "Try again"}"
                }
              },
            )
          },
          shape = CircleShape,
          color = if (canAddMore) Color.White else Color.White.copy(alpha = 0.35f),
          modifier = Modifier.size(72.dp).testTag("camera_capture_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (isCapturing) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = "Capture label photo",
                tint = Color(0xFF0D6E52),
                modifier = Modifier.size(32.dp),
              )
            }
          }
        }

        // Right: Analyze Photos (N) Button
        Button(
          onClick = onAnalyzePhotos,
          enabled = sessionPhotos.isNotEmpty() && !isAnalyzing && !isCapturing,
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = Color(0xFF0D6E52),
              contentColor = Color.White,
              disabledContainerColor = Color.White.copy(alpha = 0.14f),
              disabledContentColor = Color.White.copy(alpha = 0.45f),
            ),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 52.dp)
              .minimumInteractiveComponentSize()
              .testTag("analyze_photos_button"),
        ) {
          if (isAnalyzing) {
            CircularProgressIndicator(
              color = Color.White,
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Analyze Photos (${sessionPhotos.size})",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              maxLines = 2,
            )
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier.align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 64.dp, start = 16.dp, end = 16.dp),
    )

    if (isAnalyzing) {
      Surface(
        color = Color.Black.copy(alpha = 0.52f),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Card(shape = MaterialTheme.shapes.large) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              CircularProgressIndicator()
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = "Analyzing ${sessionPhotos.size} photo(s)...",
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
