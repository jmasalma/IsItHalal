package com.example.data.rules

import com.example.data.model.BarcodeOriginResult

object Gs1PrefixLookup {

  private data class PrefixRange(val start: Int, val end: Int, val region: String)

  private val ranges =
    listOf(
      PrefixRange(0, 19, "United States / Canada (GS1 North America)"),
      PrefixRange(20, 29, "In-Store / Restricted Circulation"),
      PrefixRange(30, 39, "United States / Canada (GS1 North America)"),
      PrefixRange(40, 49, "In-Store / Restricted Circulation"),
      PrefixRange(50, 59, "Coupons (USA / Canada)"),
      PrefixRange(60, 99, "United States & Canada (GS1 North America)"),
      PrefixRange(100, 139, "United States / Canada (GS1 North America)"),
      PrefixRange(200, 299, "In-Store / Variable Weight Items"),
      PrefixRange(300, 379, "France & Monaco"),
      PrefixRange(380, 380, "Bulgaria"),
      PrefixRange(383, 383, "Slovenia"),
      PrefixRange(385, 385, "Croatia"),
      PrefixRange(387, 387, "Bosnia and Herzegovina"),
      PrefixRange(389, 389, "Montenegro"),
      PrefixRange(400, 440, "Germany"),
      PrefixRange(450, 459, "Japan"),
      PrefixRange(460, 469, "Russia"),
      PrefixRange(470, 470, "Kyrgyzstan"),
      PrefixRange(471, 471, "Taiwan"),
      PrefixRange(474, 474, "Estonia"),
      PrefixRange(475, 475, "Latvia"),
      PrefixRange(476, 476, "Azerbaijan"),
      PrefixRange(477, 477, "Lithuania"),
      PrefixRange(478, 478, "Uzbekistan"),
      PrefixRange(479, 479, "Sri Lanka"),
      PrefixRange(480, 480, "Philippines"),
      PrefixRange(481, 481, "Belarus"),
      PrefixRange(482, 482, "Ukraine"),
      PrefixRange(483, 483, "Turkmenistan"),
      PrefixRange(484, 484, "Moldova"),
      PrefixRange(485, 485, "Armenia"),
      PrefixRange(486, 486, "Georgia"),
      PrefixRange(487, 487, "Kazakhstan"),
      PrefixRange(488, 488, "Tajikistan"),
      PrefixRange(489, 489, "Hong Kong"),
      PrefixRange(490, 499, "Japan"),
      PrefixRange(500, 509, "United Kingdom"),
      PrefixRange(520, 521, "Greece"),
      PrefixRange(528, 528, "Lebanon"),
      PrefixRange(529, 529, "Cyprus"),
      PrefixRange(530, 530, "Albania"),
      PrefixRange(531, 531, "North Macedonia"),
      PrefixRange(535, 535, "Malta"),
      PrefixRange(539, 539, "Ireland"),
      PrefixRange(540, 549, "Belgium & Luxembourg"),
      PrefixRange(560, 560, "Portugal"),
      PrefixRange(569, 569, "Iceland"),
      PrefixRange(570, 579, "Denmark, Faroe Islands & Greenland"),
      PrefixRange(590, 590, "Poland"),
      PrefixRange(594, 594, "Romania"),
      PrefixRange(599, 599, "Hungary"),
      PrefixRange(600, 601, "South Africa"),
      PrefixRange(603, 603, "Ghana"),
      PrefixRange(604, 604, "Senegal"),
      PrefixRange(608, 608, "Bahrain"),
      PrefixRange(609, 609, "Mauritius"),
      PrefixRange(611, 611, "Morocco"),
      PrefixRange(613, 613, "Algeria"),
      PrefixRange(615, 615, "Nigeria"),
      PrefixRange(616, 616, "Kenya"),
      PrefixRange(618, 618, "Côte d'Ivoire"),
      PrefixRange(619, 619, "Tunisia"),
      PrefixRange(620, 620, "Tanzania"),
      PrefixRange(621, 621, "Syria"),
      PrefixRange(622, 622, "Egypt"),
      PrefixRange(623, 623, "Brunei"),
      PrefixRange(624, 624, "Libya"),
      PrefixRange(625, 625, "Jordan"),
      PrefixRange(626, 626, "Iran"),
      PrefixRange(627, 627, "Kuwait"),
      PrefixRange(628, 628, "Saudi Arabia"),
      PrefixRange(629, 629, "United Arab Emirates"),
      PrefixRange(630, 630, "Qatar"),
      PrefixRange(640, 649, "Finland"),
      PrefixRange(690, 699, "China"),
      PrefixRange(700, 709, "Norway"),
      PrefixRange(729, 729, "Israel"),
      PrefixRange(730, 739, "Sweden"),
      PrefixRange(740, 740, "Guatemala"),
      PrefixRange(741, 741, "El Salvador"),
      PrefixRange(742, 742, "Honduras"),
      PrefixRange(743, 743, "Nicaragua"),
      PrefixRange(744, 744, "Costa Rica"),
      PrefixRange(745, 745, "Panama"),
      PrefixRange(746, 746, "Dominican Republic"),
      PrefixRange(750, 750, "Mexico"),
      PrefixRange(754, 755, "Canada (GS1 Canada)"),
      PrefixRange(759, 759, "Venezuela"),
      PrefixRange(760, 769, "Switzerland & Liechtenstein"),
      PrefixRange(770, 771, "Colombia"),
      PrefixRange(773, 773, "Uruguay"),
      PrefixRange(775, 775, "Peru"),
      PrefixRange(777, 777, "Bolivia"),
      PrefixRange(778, 779, "Argentina"),
      PrefixRange(780, 780, "Chile"),
      PrefixRange(784, 784, "Paraguay"),
      PrefixRange(786, 786, "Ecuador"),
      PrefixRange(789, 790, "Brazil"),
      PrefixRange(800, 839, "Italy, San Marino & Vatican City"),
      PrefixRange(840, 849, "Spain & Andorra"),
      PrefixRange(850, 850, "Cuba"),
      PrefixRange(858, 858, "Slovakia"),
      PrefixRange(859, 859, "Czechia"),
      PrefixRange(860, 860, "Serbia"),
      PrefixRange(865, 865, "Mongolia"),
      PrefixRange(867, 867, "North Korea"),
      PrefixRange(868, 869, "Türkiye"),
      PrefixRange(870, 879, "Netherlands"),
      PrefixRange(880, 880, "South Korea"),
      PrefixRange(883, 883, "Myanmar"),
      PrefixRange(884, 884, "Cambodia"),
      PrefixRange(885, 885, "Thailand"),
      PrefixRange(888, 888, "Singapore"),
      PrefixRange(890, 890, "India"),
      PrefixRange(893, 893, "Vietnam"),
      PrefixRange(896, 896, "Pakistan"),
      PrefixRange(899, 899, "Indonesia"),
      PrefixRange(900, 919, "Austria"),
      PrefixRange(930, 939, "Australia"),
      PrefixRange(940, 949, "New Zealand"),
      PrefixRange(955, 955, "Malaysia"),
      PrefixRange(958, 958, "Macau"),
      PrefixRange(977, 977, "Serial Publications (ISSN)"),
      PrefixRange(978, 979, "Books (ISBN)"),
      PrefixRange(980, 980, "Refund Receipts"),
      PrefixRange(981, 984, "Common Currency Coupons"),
      PrefixRange(990, 999, "Coupons"),
    )

  fun lookup(rawBarcode: String, detectedFormatLabel: String? = null): BarcodeOriginResult? {
    val digitsOnly = rawBarcode.filter { it.isDigit() }
    if (digitsOnly.isEmpty()) return null

    val (formatLabel, normalized13) =
      when (digitsOnly.length) {
        12 -> (detectedFormatLabel ?: "UPC-A") to "0$digitsOnly"
        13 -> (detectedFormatLabel ?: "EAN-13") to digitsOnly
        8 -> {
          val label = detectedFormatLabel ?: "EAN-8 / UPC-E"
          val padded = if (label.contains("UPC-E", ignoreCase = true)) "0$digitsOnly" else digitsOnly
          label to padded
        }
        else -> return null
      }

    if (normalized13.length < 3) return null
    val prefix3 = normalized13.substring(0, 3)
    val prefixNum = prefix3.toIntOrNull() ?: return null

    val matchedRegion =
      ranges.firstOrNull { prefixNum in it.start..it.end }?.region
        ?: "Unassigned / International GS1 Prefix"

    val note =
      if (prefixNum in 0..19 || prefixNum in 30..39 || prefixNum in 60..139) {
        "GS1 North America prefixes (000–139) are used by both U.S. and Canadian companies and indicate where the barcode was registered, not necessarily where the product was manufactured."
      } else {
        "GS1 barcode prefix indicates where the company registered the barcode, not necessarily where the product was manufactured."
      }

    return BarcodeOriginResult(
      rawCode = digitsOnly,
      normalizedEan13 = normalized13,
      formatLabel = formatLabel,
      prefix3 = prefix3,
      regionName = "$matchedRegion (Prefix $prefix3)",
      note = note,
    )
  }
}
