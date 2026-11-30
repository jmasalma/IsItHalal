package com.example.domain.engine

import com.example.data.model.AnalysisResult
import com.example.data.model.BarcodeOriginResult
import com.example.data.model.HalalStatus
import com.example.data.model.IngredientRule
import com.example.data.model.MatchedIngredient
import com.example.data.model.OverallVerdict
import java.util.UUID

class IngredientAnalyzer(private val rules: List<IngredientRule>) {

  private data class CompiledRule(
    val rule: IngredientRule,
    val aliasPatterns: List<Pair<String, Regex>>,
  )

  private val compiledRules: List<CompiledRule> by lazy {
    rules.map { rule ->
      val patterns =
        rule.aliases.map { alias ->
          val normalizedAlias = OcrTextNormalizer.normalize(alias)
          alias to buildAliasRegex(normalizedAlias)
        }
      CompiledRule(rule = rule, aliasPatterns = patterns)
    }
  }

  fun analyze(
    rawText: String,
    barcodes: List<BarcodeOriginResult> = emptyList(),
    sourceLabel: String = "Ingredient Scan",
  ): AnalysisResult {
    return analyzeTextBlocks(
      sections = listOf("Label" to rawText),
      barcodes = barcodes,
      sourceLabel = sourceLabel,
    )
  }

  fun analyzeTextBlocks(
    sections: List<Pair<String, String>>,
    barcodes: List<BarcodeOriginResult> = emptyList(),
    sourceLabel: String = "Multi-Photo Scan",
  ): AnalysisResult {
    val normalizedSections =
      sections.map { (label, text) ->
        label to OcrTextNormalizer.normalize(text)
      }

    val deduplicatedBarcodes =
      barcodes
        .distinctBy { it.rawCode }

    val hasAnyText = normalizedSections.any { it.second.isNotBlank() }

    val formattedRawText =
      if (sections.size <= 1) {
        sections.firstOrNull()?.second.orEmpty()
      } else {
        sections.joinToString("\n\n") { (header, text) ->
          "--- $header ---\n${text.trim().ifEmpty { "(No text detected)" }}"
        }
      }

    val formattedNormalizedText =
      if (normalizedSections.size <= 1) {
        normalizedSections.firstOrNull()?.second.orEmpty()
      } else {
        normalizedSections
          .filter { it.second.isNotBlank() }
          .joinToString("\n\n") { (header, norm) ->
            "--- $header ---\n$norm"
          }
      }

    if (!hasAnyText) {
      return AnalysisResult(
        id = UUID.randomUUID().toString(),
        rawText = formattedRawText,
        normalizedText = "",
        verdict = OverallVerdict.EMPTY_INPUT,
        flaggedIngredients = emptyList(),
        barcodes = deduplicatedBarcodes,
        sourceLabel = sourceLabel,
      )
    }

    // Map rule.id -> Pair<IngredientRule, LinkedHashSet<String>> for deduplication across photos
    val matchedByRuleId = linkedMapOf<String, Pair<IngredientRule, LinkedHashSet<String>>>()

    for ((_, normalizedText) in normalizedSections) {
      if (normalizedText.isBlank()) continue

      for (compiled in compiledRules) {
        for ((originalAlias, regex) in compiled.aliasPatterns) {
          val matches = regex.findAll(normalizedText).toList()
          if (matches.isEmpty()) continue

          val hasUnqualifiedMatch =
            matches.any { matchResult ->
              !isQualifiedSafe(
                ruleId = compiled.rule.id,
                normalizedText = normalizedText,
                matchStart = matchResult.range.first,
                matchEnd = matchResult.range.last + 1,
              )
            }

          if (hasUnqualifiedMatch) {
            val entry =
              matchedByRuleId.getOrPut(compiled.rule.id) {
                compiled.rule to linkedSetOf()
              }
            entry.second.add(originalAlias)
          }
        }
      }
    }

    val sorted =
      matchedByRuleId.values
        .map { (rule, terms) -> MatchedIngredient(rule = rule, matchedTerms = terms.toList()) }
        .sortedWith(
          compareBy<MatchedIngredient> { if (it.rule.status == HalalStatus.HARAM) 0 else 1 }
            .thenBy { it.rule.primaryName }
        )

    val verdict =
      when {
        sorted.any { it.rule.status == HalalStatus.HARAM } -> OverallVerdict.HARAM_DETECTED
        sorted.any { it.rule.status == HalalStatus.MUSHBOOH } -> OverallVerdict.MUSHBOOH_FOUND
        else -> OverallVerdict.NO_FLAGGED_FOUND
      }

    return AnalysisResult(
      id = UUID.randomUUID().toString(),
      rawText = formattedRawText,
      normalizedText = formattedNormalizedText,
      verdict = verdict,
      flaggedIngredients = sorted,
      barcodes = deduplicatedBarcodes,
      sourceLabel = sourceLabel,
    )
  }

  private fun buildAliasRegex(normalizedAlias: String): Regex {
    val tokens = normalizedAlias.split(Regex("""[\s\-]+""")).filter { it.isNotEmpty() }
    val patternBody =
      if (tokens.size > 1) {
        tokens.joinToString(separator = """[\s\-]+""") { Regex.escape(it) }
      } else {
        Regex.escape(normalizedAlias)
      }
    return Regex("""(?<![a-z0-9])$patternBody(?![a-z0-9])""")
  }

  private fun isQualifiedSafe(
    ruleId: String,
    normalizedText: String,
    matchStart: Int,
    matchEnd: Int,
  ): Boolean {
    val prefixWindow =
      normalizedText.substring((matchStart - 28).coerceAtLeast(0), matchStart).trim()
    val suffixWindow =
      normalizedText.substring(matchEnd, (matchEnd + 24).coerceAtMost(normalizedText.length)).trim()

    val hasHalalPrefix = prefixWindow.endsWith("halal") || prefixWindow.endsWith("zabiha")
    if (hasHalalPrefix && ruleId != "pork_swine" && ruleId != "lard" && ruleId != "porcine_gelatin") {
      return true
    }

    return when (ruleId) {
      "vanilla_extract" ->
        prefixWindow.endsWith("alcohol-free") ||
          prefixWindow.endsWith("alcohol free") ||
          prefixWindow.endsWith("non-alcoholic") ||
          suffixWindow.startsWith("(alcohol-free") ||
          suffixWindow.startsWith("(alcohol free")
      "lecithin_e322" ->
        prefixWindow.endsWith("soy") ||
          prefixWindow.endsWith("soya") ||
          prefixWindow.endsWith("sunflower") ||
          prefixWindow.endsWith("rapeseed") ||
          prefixWindow.endsWith("canola") ||
          prefixWindow.endsWith("vegetable") ||
          prefixWindow.endsWith("plant")
      "glycerin_e422" ->
        prefixWindow.endsWith("vegetable") ||
          prefixWindow.endsWith("plant") ||
          prefixWindow.endsWith("plant-based") ||
          prefixWindow.endsWith("vegan") ||
          prefixWindow.endsWith("palm") ||
          prefixWindow.endsWith("soy") ||
          prefixWindow.endsWith("coconut")
      "rennet" ->
        prefixWindow.endsWith("microbial") ||
          prefixWindow.endsWith("vegetable") ||
          prefixWindow.endsWith("vegetarian") ||
          prefixWindow.endsWith("fungal") ||
          prefixWindow.endsWith("plant")
      "enzymes_unspecified" ->
        prefixWindow.endsWith("microbial") ||
          prefixWindow.endsWith("vegetable") ||
          prefixWindow.endsWith("vegetarian") ||
          prefixWindow.endsWith("plant") ||
          prefixWindow.endsWith("bacterial") ||
          prefixWindow.endsWith("fungal")
      "pork_swine" -> {
        val matchedSlice = normalizedText.substring(matchStart, matchEnd)
        if (matchedSlice == "bacon") {
          prefixWindow.endsWith("turkey") ||
            prefixWindow.endsWith("beef") ||
            prefixWindow.endsWith("vegan") ||
            prefixWindow.endsWith("vegetarian") ||
            prefixWindow.endsWith("plant-based") ||
            prefixWindow.endsWith("soy") ||
            prefixWindow.endsWith("imitation")
        } else {
          false
        }
      }
      "gelatin_e441" ->
        prefixWindow.endsWith("fish") ||
          prefixWindow.endsWith("vegan") ||
          prefixWindow.endsWith("plant")
      "shortening_animal_fat" ->
        (prefixWindow.endsWith("vegetable") && !prefixWindow.endsWith("and animal")) ||
          prefixWindow.endsWith("palm") ||
          prefixWindow.endsWith("coconut")
      "non_certified_meat" ->
        prefixWindow.endsWith("vegan") ||
          prefixWindow.endsWith("plant-based") ||
          prefixWindow.endsWith("imitation") ||
          prefixWindow.endsWith("meatless") ||
          (prefixWindow.endsWith("artificial") && suffixWindow.startsWith("flavor"))
      else -> false
    }
  }
}
