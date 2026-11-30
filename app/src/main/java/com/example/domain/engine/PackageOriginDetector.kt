package com.example.domain.engine

import com.example.data.model.PackageOriginClue

object PackageOriginDetector {

  private val madeInRegex =
    Regex(
      """\b(?:product of|made in|manufactured in|fabrique au|fabrique en|produit du|produit de)\s+([a-z][a-z\s.\-]{2,28})""",
      RegexOption.IGNORE_CASE,
    )

  // Canadian address patterns: e.g., "MONTRÉAL, QC H3B 4W5" or "TORONTO ON M5V 2T6" (requires comma or postal code to avoid prose like "on")
  private val canadianAddressWithCommaRegex =
    Regex(
      """\b([a-z\-]{3,20}),\s+(qc|on|bc|ab|mb|sk|ns|nb|nl|pe)\b(?:\s+[a-z]\d[a-z]\s?\d[a-z]\d)?""",
      RegexOption.IGNORE_CASE,
    )
  private val canadianAddressWithPostalRegex =
    Regex(
      """\b([a-z\-]{3,20})\s+(qc|on|bc|ab|mb|sk|ns|nb|nl|pe)\s+[a-z]\d[a-z]\s?\d[a-z]\d\b""",
      RegexOption.IGNORE_CASE,
    )
  private val canadianPostalRegex =
    Regex("""\b[abceghj-nprstvxy]\d[abceghj-nprstv-z]\s?\d[abceghj-nprstv-z]\d\b""", RegexOption.IGNORE_CASE)
  private val canadianDomainRegex = Regex("""\b[a-z0-9\-]+\.ca\b""", RegexOption.IGNORE_CASE)

  // US address pattern: City, ST 12345
  private val usAddressRegex =
    Regex(
      """\b([a-z\-]{3,20}),\s+(al|ak|az|ar|ca|co|ct|de|fl|ga|hi|id|il|in|ia|ks|ky|la|me|md|ma|mi|mn|ms|mo|mt|ne|nv|nh|nj|nm|ny|nc|nd|oh|ok|or|pa|ri|sc|sd|tn|tx|ut|vt|va|wa|wv|wi|wy)\s+\d{5}(?:-\d{4})?\b""",
      RegexOption.IGNORE_CASE,
    )

  fun detect(rawAndNormalizedSections: List<String>): List<PackageOriginClue> {
    val combined = rawAndNormalizedSections.joinToString("\n")
    if (combined.isBlank()) return emptyList()

    val normalized = OcrTextNormalizer.normalize(combined)
    val clues = linkedMapOf<String, PackageOriginClue>()

    madeInRegex.findAll(normalized).forEach { match ->
      val countryPhrase =
        match.groupValues[1].trim().split(Regex("""[,.;\n]""")).first().trim()
      if (countryPhrase.length in 3..24) {
        val displayCountry =
          countryPhrase.split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercaseChar() }
          }
        clues.putIfAbsent(
          "made_$countryPhrase",
          PackageOriginClue(
            countryOrRegion = displayCountry,
            matchedSnippet = match.value.trim(),
          ),
        )
      }
    }

    val caAddress =
      canadianAddressWithCommaRegex.find(normalized)
        ?: canadianAddressWithPostalRegex.find(normalized)
    if (caAddress != null) {
      val city = caAddress.groupValues[1].replaceFirstChar { it.uppercaseChar() }
      val prov = caAddress.groupValues[2].uppercase()
      clues.putIfAbsent(
        "canada",
        PackageOriginClue(
          countryOrRegion = "Canada ($city, $prov)",
          matchedSnippet = caAddress.value.uppercase(),
        ),
      )
    } else if (canadianPostalRegex.containsMatchIn(normalized) || canadianDomainRegex.containsMatchIn(normalized)) {
      val snippet =
        canadianPostalRegex.find(normalized)?.value?.uppercase()
          ?: canadianDomainRegex.find(normalized)?.value
          ?: "Canadian label"
      clues.putIfAbsent(
        "canada",
        PackageOriginClue(
          countryOrRegion = "Canada",
          matchedSnippet = snippet,
        ),
      )
    }

    val usAddress = usAddressRegex.find(normalized)
    if (usAddress != null) {
      val city = usAddress.groupValues[1].replaceFirstChar { it.uppercaseChar() }
      val state = usAddress.groupValues[2].uppercase()
      clues.putIfAbsent(
        "usa",
        PackageOriginClue(
          countryOrRegion = "United States ($city, $state)",
          matchedSnippet = usAddress.value.uppercase(),
        ),
      )
    }

    return clues.values.toList()
  }
}
