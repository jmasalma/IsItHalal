package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.min

private enum class DragHandle {
  TOP_LEFT,
  TOP_RIGHT,
  BOTTOM_LEFT,
  BOTTOM_RIGHT,
  CENTER,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropImageScreen(
  bitmap: Bitmap?,
  isAnalyzing: Boolean,
  onBack: () -> Unit,
  onApplyCrop: (RectF) -> Unit,
) {
  BackHandler(onBack = onBack)

  var left by remember { mutableFloatStateOf(0.08f) }
  var top by remember { mutableFloatStateOf(0.22f) }
  var right by remember { mutableFloatStateOf(0.92f) }
  var bottom by remember { mutableFloatStateOf(0.78f) }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = { Text("Crop Ingredients Area") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("crop_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
          ),
      )
    },
  ) { innerPadding ->
    if (bitmap == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text("No image available to crop.")
      }
      return@Scaffold
    }

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(Color.Black),
    ) {
      Text(
        text = "Drag the corners around the ingredients text to remove clutter",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.85f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      )

      BoxWithConstraints(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { maxHeight.toPx() }

        // Compute rendered image rect for ContentScale.Fit
        val scale = min(boxW / bitmap.width.toFloat(), boxH / bitmap.height.toFloat())
        val imgW = bitmap.width * scale
        val imgH = bitmap.height * scale
        val imgLeft = (boxW - imgW) / 2f
        val imgTop = (boxH - imgH) / 2f

        var activeHandle by remember { mutableStateOf<DragHandle?>(null) }

        Image(
          bitmap = imageBitmap,
          contentDescription = "Captured food label to crop",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )

        Canvas(
          modifier =
            Modifier.fillMaxSize().pointerInput(imgW, imgH) {
              detectDragGestures(
                onDragStart = { start ->
                  val cL = imgLeft + left * imgW
                  val cT = imgTop + top * imgH
                  val cR = imgLeft + right * imgW
                  val cB = imgTop + bottom * imgH
                  val touchRadius = 64f
                  activeHandle =
                    when {
                      hypot(start.x - cL, start.y - cT) < touchRadius -> DragHandle.TOP_LEFT
                      hypot(start.x - cR, start.y - cT) < touchRadius -> DragHandle.TOP_RIGHT
                      hypot(start.x - cL, start.y - cB) < touchRadius -> DragHandle.BOTTOM_LEFT
                      hypot(start.x - cR, start.y - cB) < touchRadius -> DragHandle.BOTTOM_RIGHT
                      start.x in cL..cR && start.y in cT..cB -> DragHandle.CENTER
                      else -> null
                    }
                },
                onDragEnd = { activeHandle = null },
                onDragCancel = { activeHandle = null },
                onDrag = { change, dragAmount ->
                  change.consume()
                  val dx = dragAmount.x / imgW
                  val dy = dragAmount.y / imgH
                  val minSpan = 0.12f
                  when (activeHandle) {
                    DragHandle.TOP_LEFT -> {
                      left = (left + dx).coerceIn(0f, right - minSpan)
                      top = (top + dy).coerceIn(0f, bottom - minSpan)
                    }
                    DragHandle.TOP_RIGHT -> {
                      right = (right + dx).coerceIn(left + minSpan, 1f)
                      top = (top + dy).coerceIn(0f, bottom - minSpan)
                    }
                    DragHandle.BOTTOM_LEFT -> {
                      left = (left + dx).coerceIn(0f, right - minSpan)
                      bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
                    }
                    DragHandle.BOTTOM_RIGHT -> {
                      right = (right + dx).coerceIn(left + minSpan, 1f)
                      bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
                    }
                    DragHandle.CENTER -> {
                      val w = right - left
                      val h = bottom - top
                      val newLeft = (left + dx).coerceIn(0f, 1f - w)
                      val newTop = (top + dy).coerceIn(0f, 1f - h)
                      left = newLeft
                      right = newLeft + w
                      top = newTop
                      bottom = newTop + h
                    }
                    null -> Unit
                  }
                },
              )
            }
        ) {
          val cL = imgLeft + left * imgW
          val cT = imgTop + top * imgH
          val cR = imgLeft + right * imgW
          val cB = imgTop + bottom * imgH
          val cW = cR - cL
          val cH = cB - cT

          // Scrim outside crop window
          val scrim = Color.Black.copy(alpha = 0.55f)
          drawRect(scrim, Offset(imgLeft, imgTop), Size(imgW, cT - imgTop))
          drawRect(scrim, Offset(imgLeft, cB), Size(imgW, (imgTop + imgH) - cB))
          drawRect(scrim, Offset(imgLeft, cT), Size(cL - imgLeft, cH))
          drawRect(scrim, Offset(cR, cT), Size((imgLeft + imgW) - cR, cH))

          // Crop border
          drawRect(
            color = Color(0xFF63DFB4),
            topLeft = Offset(cL, cT),
            size = Size(cW, cH),
            style = Stroke(width = 3.dp.toPx()),
          )

          // Corner handles
          val handleR = 10.dp.toPx()
          listOf(
              Offset(cL, cT),
              Offset(cR, cT),
              Offset(cL, cB),
              Offset(cR, cB),
            )
            .forEach { pt ->
              drawCircle(color = Color(0xFF63DFB4), radius = handleR, center = pt)
              drawCircle(color = Color.White, radius = handleR * 0.45f, center = pt)
            }
        }
      }

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = {
            left = 0f
            top = 0f
            right = 1f
            bottom = 1f
          },
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 50.dp)
              .minimumInteractiveComponentSize()
              .testTag("reset_crop_button"),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Full Photo")
        }

        Button(
          onClick = { onApplyCrop(RectF(left, top, right, bottom)) },
          enabled = !isAnalyzing,
          modifier =
            Modifier.weight(1.4f)
              .heightIn(min = 50.dp)
              .minimumInteractiveComponentSize()
              .testTag("apply_crop_button"),
        ) {
          if (isAnalyzing) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.height(20.dp).width(20.dp),
            )
          } else {
            Icon(Icons.Rounded.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Re-scan Area")
          }
        }
      }
    }
  }
}
