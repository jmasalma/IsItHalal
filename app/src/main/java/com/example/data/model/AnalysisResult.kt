package com.example.data.model

data class BarcodeOriginResult(
  val rawCode: String,
  val normalizedEan13: String,
  val formatLabel: String,
  val prefix3: String,
  val regionName: String,
  val note: String =
    "GS1 barcode prefix indicates where the company registered the barcode, not necessarily where the product was manufactured.",
)

data class PackageOriginClue(
  val countryOrRegion: String,
  val matchedSnippet: String,
)

data class AnalysisResult(
  val id: String,
  val rawText: String,
  val normalizedText: String,
  val verdict: OverallVerdict,
  val flaggedIngredients: List<MatchedIngredient>,
  val barcodes: List<BarcodeOriginResult>,
  val packageOriginClues: List<PackageOriginClue> = emptyList(),
  val detectedHalalMarkers: List<String> = emptyList(),
  val sourceLabel: String,
  val timestampMs: Long = System.currentTimeMillis(),
)
