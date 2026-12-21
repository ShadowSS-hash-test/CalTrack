package com.caltrack.app.data.nutrition

import java.util.Locale
import kotlin.math.roundToInt

object NutritionMath {

  fun calculateCalories(weightGrams: Double, kcalPer100g: Double): Int {
    if (weightGrams <= 0.0 || kcalPer100g <= 0.0) return 0
    return (weightGrams * kcalPer100g / 100.0).roundToInt()
  }

  fun calculateProtein(weightGrams: Double, proteinPer100g: Double): Double {
    if (weightGrams <= 0.0 || proteinPer100g <= 0.0) return 0.0
    return roundOneDecimal(weightGrams * proteinPer100g / 100.0)
  }

  fun roundOneDecimal(value: Double): Double {
    return (value * 10.0).roundToInt() / 10.0
  }

  fun normalizeFoodName(raw: String): String {
    return raw
      .lowercase(Locale.US)
      .replace(Regex("[^a-z0-9\\s]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  fun normalizePrepState(raw: String): String {
    return when (raw.lowercase(Locale.US).trim()) {
      "uncooked", "raw" -> "raw"
      "dry", "dried", "powder" -> "dry"
      "cooked", "prepared", "ready", "ready-to-eat", "" -> "cooked"
      else -> raw.lowercase(Locale.US).trim()
    }
  }

  fun buildCanonicalKey(foodName: String, prepState: String): String {
    val cleanName = normalizeFoodName(foodName)
    val cleanPrep = normalizePrepState(prepState)
    return "$cleanName|$cleanPrep"
  }

  fun formatWeight(weightGrams: Double): String {
    val rounded = weightGrams.roundToInt()
    return if (kotlin.math.abs(weightGrams - rounded) < 0.05) {
      "${rounded}g"
    } else {
      String.format(Locale.US, "%.1fg", weightGrams)
    }
  }

  fun formatProtein(proteinGrams: Double): String {
    val rounded = roundOneDecimal(proteinGrams)
    return if (rounded % 1.0 == 0.0) {
      "${rounded.toInt()}g"
    } else {
      String.format(Locale.US, "%.1fg", rounded)
    }
  }
}
