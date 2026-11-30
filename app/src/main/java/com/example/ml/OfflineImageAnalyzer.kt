package com.example.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.BarcodeOriginResult
import com.example.data.rules.Gs1PrefixLookup
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class OfflineScanOutput(
  val rawText: String,
  val barcodes: List<BarcodeOriginResult>,
)

class OfflineImageAnalyzer {

  private val textRecognizer by lazy {
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
  }

  private val barcodeScanner by lazy {
    val options =
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
          Barcode.FORMAT_UPC_A,
          Barcode.FORMAT_UPC_E,
          Barcode.FORMAT_EAN_13,
          Barcode.FORMAT_EAN_8,
        )
        .build()
    BarcodeScanning.getClient(options)
  }

  suspend fun analyzeBitmap(bitmap: Bitmap): OfflineScanOutput = coroutineScope {
    val safeBitmap =
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
        bitmap.config == Bitmap.Config.HARDWARE
      ) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
      } else {
        bitmap
      }
    val inputImage = InputImage.fromBitmap(safeBitmap, 0)
    val textDeferred = async { runOcr(inputImage) }
    val barcodeDeferred = async { runBarcodeScan(inputImage) }
    val result =
      OfflineScanOutput(
        rawText = textDeferred.await(),
        barcodes = barcodeDeferred.await(),
      )
    if (safeBitmap != bitmap) {
      safeBitmap.recycle()
    }
    result
  }

  private suspend fun runOcr(inputImage: InputImage): String {
    val visionText = textRecognizer.process(inputImage).awaitResult()
    return visionText.text
  }

  private suspend fun runBarcodeScan(inputImage: InputImage): List<BarcodeOriginResult> {
    val rawBarcodes = barcodeScanner.process(inputImage).awaitResult()
    val results = linkedMapOf<String, BarcodeOriginResult>()
    for (barcode in rawBarcodes) {
      val rawValue = barcode.rawValue ?: continue
      val formatLabel =
        when (barcode.format) {
          Barcode.FORMAT_UPC_A -> "UPC-A"
          Barcode.FORMAT_UPC_E -> "UPC-E"
          Barcode.FORMAT_EAN_13 -> "EAN-13"
          Barcode.FORMAT_EAN_8 -> "EAN-8"
          else -> null
        }
      val origin = Gs1PrefixLookup.lookup(rawValue, formatLabel)
      if (origin != null) {
        results[origin.rawCode] = origin
      }
    }
    return results.values.toList()
  }

  fun cropNormalized(source: Bitmap, normRect: RectF): Bitmap {
    val left = (normRect.left.coerceIn(0f, 0.95f) * source.width).roundToInt()
    val top = (normRect.top.coerceIn(0f, 0.95f) * source.height).roundToInt()
    val right = (normRect.right.coerceIn(0.05f, 1f) * source.width).roundToInt()
    val bottom = (normRect.bottom.coerceIn(0.05f, 1f) * source.height).roundToInt()

    val cropW = (right - left).coerceAtLeast(32).coerceAtMost(source.width - left)
    val cropH = (bottom - top).coerceAtLeast(32).coerceAtMost(source.height - top)
    return Bitmap.createBitmap(source, left, top, cropW, cropH)
  }

  suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxDimension: Int = 2048): Bitmap? =
    withContext(Dispatchers.IO) {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }
      if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return@withContext null

      val sampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, maxDimension)
      val decodeOptions =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@withContext null

      val rotationDegrees =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
              readExifRotationDegrees(ExifInterface(stream))
            } ?: 0
          }
          .getOrDefault(0)

      rotateBitmapIfNeeded(decoded, rotationDegrees)
    }

  suspend fun loadBitmapFromFile(file: File, maxDimension: Int = 2048): Bitmap? =
    withContext(Dispatchers.IO) {
      if (!file.exists()) return@withContext null
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
      if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return@withContext null

      val sampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, maxDimension)
      val decodeOptions =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return@withContext null

      val rotationDegrees =
        runCatching { readExifRotationDegrees(ExifInterface(file.absolutePath)) }.getOrDefault(0)
      rotateBitmapIfNeeded(decoded, rotationDegrees)
    }

  private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    var sampleSize = 1
    val largest = max(width, height)
    while (largest / sampleSize > maxDimension) {
      sampleSize *= 2
    }
    return sampleSize
  }

  private fun readExifRotationDegrees(exif: ExifInterface): Int {
    return when (
      exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90
      ExifInterface.ORIENTATION_ROTATE_180 -> 180
      ExifInterface.ORIENTATION_ROTATE_270 -> 270
      else -> 0
    }
  }

  private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated != bitmap) bitmap.recycle()
    return rotated
  }

  fun close() {
    textRecognizer.close()
    barcodeScanner.close()
  }

  private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
      addOnSuccessListener { result ->
        if (continuation.isActive) continuation.resume(result)
      }
      addOnFailureListener { exception ->
        if (continuation.isActive) continuation.resumeWithException(exception)
      }
      addOnCanceledListener {
        if (continuation.isActive) continuation.cancel()
      }
    }
}
