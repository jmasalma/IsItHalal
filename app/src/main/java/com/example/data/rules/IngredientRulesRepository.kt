package com.example.data.rules

import android.content.Context
import com.example.data.model.HalalStatus
import com.example.data.model.IngredientRule
import org.json.JSONArray

class IngredientRulesRepository(private val context: Context? = null) {

  @Volatile private var cachedRules: List<IngredientRule>? = null

  fun getRules(): List<IngredientRule> {
    cachedRules?.let {
      return it
    }
    val ctx =
      requireNotNull(context) { "Context is required to load bundled assets/halal_rules.json" }
    val jsonText = ctx.assets.open(RULES_ASSET_FILE).bufferedReader().use { it.readText() }
    val parsed = parseRulesJson(jsonText)
    cachedRules = parsed
    return parsed
  }

  fun searchRules(query: String, statusFilter: HalalStatus? = null): List<IngredientRule> {
    val all = getRules()
    val filteredByStatus =
      if (statusFilter == null) all else all.filter { it.status == statusFilter }

    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return filteredByStatus

    val compactQuery = trimmed.replace(" ", "").replace("-", "")

    return filteredByStatus.filter { rule ->
      val nameMatch = rule.primaryName.lowercase().contains(trimmed)
      val eMatch =
        rule.eNumber?.lowercase()?.let { eNum ->
          eNum.contains(trimmed) ||
            eNum.replace(" ", "").replace("-", "").contains(compactQuery) ||
            (compactQuery.all { it.isDigit() } && eNum.contains(compactQuery))
        } == true
      val aliasMatch =
        rule.aliases.any { alias ->
          alias.lowercase().contains(trimmed) ||
            alias.lowercase().replace(" ", "").replace("-", "").contains(compactQuery)
        }
      val categoryMatch = rule.category.lowercase().contains(trimmed)
      nameMatch || eMatch || aliasMatch || categoryMatch
    }
  }

  companion object {
    const val RULES_ASSET_FILE = "halal_rules.json"

    fun parseRulesJson(jsonText: String): List<IngredientRule> {
      val array = JSONArray(jsonText)
      val list = ArrayList<IngredientRule>(array.length())
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val aliasesJson = obj.getJSONArray("aliases")
        val aliases = ArrayList<String>(aliasesJson.length())
        for (j in 0 until aliasesJson.length()) {
          aliases.add(aliasesJson.getString(j))
        }
        val eNumber =
          if (obj.isNull("eNumber")) null
          else obj.optString("eNumber").takeIf { it.isNotBlank() }
        val status = HalalStatus.valueOf(obj.getString("status"))
        list.add(
          IngredientRule(
            id = obj.getString("id"),
            primaryName = obj.getString("primaryName"),
            eNumber = eNumber,
            aliases = aliases,
            status = status,
            category = obj.optString("category", "General"),
            shortReason = obj.getString("shortReason"),
            whatToCheck = obj.getString("whatToCheck"),
          )
        )
      }
      return list
    }
  }
}
