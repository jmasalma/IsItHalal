package com.example.data.model

data class IngredientRule(
  val id: String,
  val primaryName: String,
  val eNumber: String?,
  val aliases: List<String>,
  val status: HalalStatus,
  val category: String,
  val shortReason: String,
  val whatToCheck: String,
)

data class MatchedIngredient(
  val rule: IngredientRule,
  val matchedTerms: List<String>,
)
