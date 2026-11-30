package com.example.domain.engine

import java.text.Normalizer
import java.util.Locale

object OcrTextNormalizer {

  // Matches e-numbers with optional space/hyphen and common OCR misreads (l/I -> 1, O/o -> 0)
  // Requires at least 2 actual digits so normal English words starting with 'e' are never altered.
  private val eNumberRegex = Regex("""\be[\s\-]*([0-9lIiOo|]{3,4})([a-f]?)\b""")
  private val multiSpaceRegex = Regex("""\s+""")
  private val diacriticsRegex = Regex("""\p{InCombiningDiacriticalMarks}+""")

  fun normalize(rawText: String): String {
    if (rawText.isBlank()) return ""

    // 1. Strip accents (e.g., consommé -> consomme, pâté -> pate) and lowercase
    val stripped =
      Normalizer.normalize(rawText, Normalizer.Form.NFD).replace(diacriticsRegex, "")

    var text = stripped.lowercase(Locale.US)

    // 2. Standardize common punctuation/connectors found on food packaging
    text =
      text
        .replace('\u2019', '\'')
        .replace('\u2018', '\'')
        .replace('\u201C', '"')
        .replace('\u201D', '"')
        .replace('\u2013', '-')
        .replace('\u2014', '-')
        .replace("&", " and ")
        .replace("+", " and ")
        .replace("mono-and", "mono- and")
        .replace("mono and", "mono and")

    // 3. Collapse newlines and repeated whitespace into single spaces
    text = text.replace(multiSpaceRegex, " ").trim()

    // 4. Normalize E-numbers (e.g. "el20" -> "e120", "e 471" -> "e471", "e47l" -> "e471")
    text =
      eNumberRegex.replace(text) { match ->
        val rawDigits = match.groupValues[1]
        val suffix = match.groupValues[2]
        val digitCount = rawDigits.count { it.isDigit() }
        if (digitCount >= 2) {
          val fixedDigits =
            rawDigits
              .replace('l', '1')
              .replace('i', '1')
              .replace('|', '1')
              .replace('o', '0')
          "e$fixedDigits$suffix"
        } else {
          match.value
        }
      }

    return text
  }
}
