package com.example

import com.example.data.model.HalalStatus
import com.example.data.model.IngredientRule
import com.example.data.model.OverallVerdict
import com.example.data.rules.Gs1PrefixLookup
import com.example.domain.engine.IngredientAnalyzer
import com.example.domain.engine.OcrTextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientAnalyzerTest {

  private val sampleRules =
    listOf(
      IngredientRule(
        id = "carmine_e120",
        primaryName = "Carmine / Cochineal",
        eNumber = "E120",
        aliases = listOf("e120", "carmine", "cochineal"),
        status = HalalStatus.HARAM,
        category = "Food Colorings",
        shortReason = "Extracted from cochineal insects.",
        whatToCheck = "Avoid.",
      ),
      IngredientRule(
        id = "mono_diglycerides_e471",
        primaryName = "Mono- and Diglycerides",
        eNumber = "E471",
        aliases = listOf("e471", "mono- and diglycerides", "mono & diglycerides", "mono-diglycerides"),
        status = HalalStatus.MUSHBOOH,
        category = "Emulsifiers",
        shortReason = "May be animal or plant fat.",
        whatToCheck = "Check Vegan or OU Pareve.",
      ),
      IngredientRule(
        id = "gelatin_e441",
        primaryName = "Gelatin",
        eNumber = "E441",
        aliases = listOf("e441", "gelatin"),
        status = HalalStatus.MUSHBOOH,
        category = "Gelling Agents",
        shortReason = "Unspecified animal source.",
        whatToCheck = "Confirm Halal beef or fish.",
      ),
      IngredientRule(
        id = "lecithin_e322",
        primaryName = "Lecithin",
        eNumber = "E322",
        aliases = listOf("e322", "lecithin"),
        status = HalalStatus.MUSHBOOH,
        category = "Emulsifiers",
        shortReason = "Usually soy, occasionally egg/animal.",
        whatToCheck = "Check for Soy Lecithin.",
      ),
      IngredientRule(
        id = "vanilla_extract",
        primaryName = "Vanilla Extract",
        eNumber = null,
        aliases = listOf("vanilla extract"),
        status = HalalStatus.HARAM,
        category = "Flavorings",
        shortReason = "Alcohol carrier.",
        whatToCheck = "Use alcohol-free.",
      ),
      IngredientRule(
        id = "pork_swine",
        primaryName = "Pork",
        eNumber = null,
        aliases = listOf("pork", "ham", "bacon"),
        status = HalalStatus.HARAM,
        category = "Meat",
        shortReason = "Swine meat.",
        whatToCheck = "Avoid.",
      ),
      IngredientRule(
        id = "enzymes_unspecified",
        primaryName = "Enzymes / Lipase / Pepsin",
        eNumber = null,
        aliases = listOf("enzyme", "enzymes"),
        status = HalalStatus.MUSHBOOH,
        category = "Enzymes & Dairy",
        shortReason = "Unspecified enzymes may be animal-derived.",
        whatToCheck = "Check for Microbial Enzymes or Halal seal.",
      ),
    )

  private val analyzer = IngredientAnalyzer(sampleRules)

  @Test
  fun `normalizer fixes OCR E-number misreads and whitespace`() {
    val raw = "Ingredients:\n  Sugar, el20, e 471,\nMono & Diglycerides, e9O4"
    val normalized = OcrTextNormalizer.normalize(raw)
    assertTrue(normalized.contains("e120"))
    assertTrue(normalized.contains("e471"))
    assertTrue(normalized.contains("mono and diglycerides"))
    assertTrue(normalized.contains("e904"))
  }

  @Test
  fun `word boundary prevents false positives on graham and chamomile`() {
    val result = analyzer.analyze("Ingredients: Whole wheat graham flour, chamomile, soy lecithin, alcohol-free vanilla extract")
    assertEquals(OverallVerdict.NO_FLAGGED_FOUND, result.verdict)
    assertTrue(result.flaggedIngredients.isEmpty())
  }

  @Test
  fun `multi-photo text blocks deduplicate overlapping ingredients and merge barcodes`() {
    val photo1Text = "Ingredients: Enriched flour, Mono & Diglycerides, Gelatin, el20"
    val photo2Text = "Contains: Gelatin, E 471, Carmine, Natural Sugar"

    val barcode1 = Gs1PrefixLookup.lookup("037000123456", "UPC-A")!!
    val barcode2Duplicate = Gs1PrefixLookup.lookup("037000123456", "UPC-A")!!
    val barcode3Israel = Gs1PrefixLookup.lookup("7290000123456", "EAN-13")!!

    val result =
      analyzer.analyzeTextBlocks(
        sections = listOf("Photo 1" to photo1Text, "Photo 2" to photo2Text),
        barcodes = listOf(barcode1, barcode2Duplicate, barcode3Israel),
        sourceLabel = "Camera (2 Photos)",
      )

    assertEquals(OverallVerdict.HARAM_DETECTED, result.verdict)
    // Should be 3 unique rules: carmine_e120, gelatin_e441, mono_diglycerides_e471
    assertEquals(3, result.flaggedIngredients.size)
    assertEquals(listOf("carmine_e120", "gelatin_e441", "mono_diglycerides_e471"), result.flaggedIngredients.map { it.rule.id })

    // Matched terms from both photos merged cleanly for Carmine & E471
    val carmineMatch = result.flaggedIngredients.first { it.rule.id == "carmine_e120" }
    assertTrue(carmineMatch.matchedTerms.containsAll(listOf("e120", "carmine")))

    val e471Match = result.flaggedIngredients.first { it.rule.id == "mono_diglycerides_e471" }
    assertTrue(e471Match.matchedTerms.containsAll(listOf("mono & diglycerides", "e471")))

    // Barcodes deduplicated by rawCode (2 unique barcodes instead of 3)
    assertEquals(2, result.barcodes.size)
    assertEquals("0037000123456", result.barcodes[0].normalizedEan13)
    assertTrue(result.barcodes[1].regionName.contains("Israel"))

    // Raw text includes section headers for both photos
    assertTrue(result.rawText.contains("--- Photo 1 ---"))
    assertTrue(result.rawText.contains("--- Photo 2 ---"))
  }

  @Test
  fun `bilingual Saputo Halloumi label with Enzyme microbienne, IFANCC Halal, and Montreal QC resolves cleanly`() {
    val labelText =
      """
      Ingrédients : Lait pasteurisé, Sel, Culture bactérienne, Chlorure de calcium, Enzyme microbienne, Sorbate de potassium.
      Ingredients: Pasteurized milk, Salt, Bacterial culture, Calcium chloride, Microbial enzyme, Potassium sorbate.
      SAPUTO INC.
      MONTRÉAL, QC H3B 4W5
      SAPUTO.CA
      GARDER AU RÉFRIGÉRATEUR / KEEP REFRIGERATED
      IFANCC HALAL
      """.trimIndent()

    val barcode = Gs1PrefixLookup.lookup("063549110289", "UPC-A")!!
    val result =
      analyzer.analyzeTextBlocks(
        sections = listOf("Photo 1" to labelText),
        barcodes = listOf(barcode),
        sourceLabel = "Camera (1 Photo)",
      )

    assertEquals(OverallVerdict.NO_FLAGGED_FOUND, result.verdict)
    assertTrue(result.flaggedIngredients.isEmpty())
    assertTrue(result.detectedHalalMarkers.contains("IFANCC (Canada)"))
    assertTrue(result.detectedHalalMarkers.contains("Halal Label"))
    assertEquals(1, result.packageOriginClues.size)
    assertTrue(result.packageOriginClues[0].countryOrRegion.contains("Canada"))
    assertTrue(result.packageOriginClues[0].countryOrRegion.contains("Montreal, QC"))
    assertTrue(result.barcodes[0].regionName.contains("Canada"))
    assertTrue(result.barcodes[0].regionName.contains("United States"))
  }

  @Test
  fun `unspecified animal enzyme is still flagged Mushbooh while prose 'kept on' does not false-positive as Ontario`() {
    val result = analyzer.analyze("Ingredients: Milk, Salt, Enzyme. Keep refrigerated on shelf.")
    assertEquals(OverallVerdict.MUSHBOOH_FOUND, result.verdict)
    assertEquals(1, result.flaggedIngredients.size)
    assertEquals("enzymes_unspecified", result.flaggedIngredients[0].rule.id)
    assertFalse(result.packageOriginClues.any { it.countryOrRegion.contains("Canada") })
  }

  @Test
  fun `gs1 lookup converts 12-digit UPC-A to 13-digit EAN-13`() {
    val usResult = Gs1PrefixLookup.lookup("049000028904", "UPC-A")
    assertNotNull(usResult)
    assertEquals("0049000028904", usResult!!.normalizedEan13)
    assertEquals("004", usResult.prefix3)
    assertTrue(usResult.regionName.contains("United States"))
    assertTrue(usResult.regionName.contains("Canada"))

    val saudiResult = Gs1PrefixLookup.lookup("6281007001234", "EAN-13")
    assertNotNull(saudiResult)
    assertTrue(saudiResult!!.regionName.contains("Saudi Arabia"))
  }
}
