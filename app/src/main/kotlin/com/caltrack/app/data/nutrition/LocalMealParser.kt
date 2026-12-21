package com.caltrack.app.data.nutrition

import com.caltrack.app.data.local.FoodCacheEntity
import java.util.Locale

data class ParsedWeightedClause(
  val originalClause: String,
  val normalizedFoodName: String,
  val weightGrams: Double,
  val explicitPrepState: String?,
)

data class CacheResolutionItem(
  val food: FoodCacheEntity,
  val weightGrams: Double,
)

data class CacheSplitResult(
  val cacheHits: List<CacheResolutionItem>,
  val uncachedClauses: List<String>,
) {
  val isFullCacheHit: Boolean
    get() = cacheHits.isNotEmpty() && uncachedClauses.isEmpty()

  val uncachedPromptText: String?
    get() = uncachedClauses.takeIf { it.isNotEmpty() }?.joinToString(", ")
}

object LocalMealParser {

  private val SPLIT_REGEX = Regex("(?:,|\\n|\\+|;|\\s+and\\s+)", RegexOption.IGNORE_CASE)

  // Matches e.g. "200g chicken breast", "150.5 gm white rice", "0.25 kg raw chicken", "250ml milk"
  private val LEADING_WEIGHT_REGEX =
    Regex("^(\\d+(?:\\.\\d+)?)\\s*(kg|kgs|g|gm|gms|gram|grams|ml|mls)\\b\\s*(?:of\\s+)?(.+)$", RegexOption.IGNORE_CASE)

  // Matches e.g. "chicken breast 200g", "white rice - 150 gm", "milk: 250ml"
  private val TRAILING_WEIGHT_REGEX =
    Regex("^(.+?)\\s*[-:@]?\\s*(\\d+(?:\\.\\d+)?)\\s*(kg|kgs|g|gm|gms|gram|grams|ml|mls)$", RegexOption.IGNORE_CASE)

  private val PREP_TOKENS =
    mapOf(
      "raw" to "raw",
      "uncooked" to "raw",
      "dry" to "dry",
      "cooked" to "cooked",
      "boiled" to "boiled",
      "grilled" to "grilled",
      "roasted" to "roasted",
      "fried" to "fried",
      "steamed" to "steamed",
      "baked" to "baked",
      "packaged" to "packaged",
    )

  fun splitClauses(rawInput: String): List<String> {
    return rawInput
      .split(SPLIT_REGEX)
      .map { it.trim() }
      .filter { it.isNotBlank() }
  }

  fun parseClause(clause: String): ParsedWeightedClause? {
    val trimmed = clause.trim()
    if (trimmed.isBlank()) return null

    var amountStr: String? = null
    var unitStr: String? = null
    var foodPart: String? = null

    val leading = LEADING_WEIGHT_REGEX.matchEntire(trimmed)
    if (leading != null) {
      amountStr = leading.groupValues[1]
      unitStr = leading.groupValues[2]
      foodPart = leading.groupValues[3]
    } else {
      val trailing = TRAILING_WEIGHT_REGEX.matchEntire(trimmed)
      if (trailing != null) {
        foodPart = trailing.groupValues[1]
        amountStr = trailing.groupValues[2]
        unitStr = trailing.groupValues[3]
      }
    }

    val amount = amountStr?.toDoubleOrNull() ?: return null
    if (amount <= 0.0) return null

    val weightGrams =
      when (unitStr?.lowercase(Locale.US)) {
        "kg", "kgs" -> amount * 1000.0
        "g", "gm", "gms", "gram", "grams", "ml", "mls" -> amount
        else -> return null
      }

    val tokens = NutritionMath.normalizeFoodName(foodPart.orEmpty()).split(" ").filter { it.isNotBlank() }
    if (tokens.isEmpty()) return null

    var explicitPrep: String? = null
    val remainingTokens = mutableListOf<String>()
    for (token in tokens) {
      val prep = PREP_TOKENS[token]
      if (prep != null && explicitPrep == null) {
        explicitPrep = prep
      } else {
        remainingTokens.add(token)
      }
    }

    val normalizedName = remainingTokens.joinToString(" ").trim()
    if (normalizedName.isBlank()) return null

    return ParsedWeightedClause(
      originalClause = trimmed,
      normalizedFoodName = normalizedName,
      weightGrams = weightGrams,
      explicitPrepState = explicitPrep,
    )
  }

  fun resolveAgainstCache(rawInput: String, cache: List<FoodCacheEntity>): CacheSplitResult {
    val clauses = splitClauses(rawInput)
    if (clauses.isEmpty()) {
      return CacheSplitResult(emptyList(), emptyList())
    }

    val byCanonicalKey = cache.associateBy { it.canonicalKey }
    val byNormalizedName = cache.groupBy { NutritionMath.normalizeFoodName(it.displayName) }

    val hits = mutableListOf<CacheResolutionItem>()
    val misses = mutableListOf<String>()

    for (clause in clauses) {
      val parsed = parseClause(clause)
      if (parsed == null) {
        misses.add(clause)
        continue
      }

      val matched = findBestCacheMatch(parsed, byCanonicalKey, byNormalizedName)
      if (matched != null) {
        hits.add(CacheResolutionItem(food = matched, weightGrams = parsed.weightGrams))
      } else {
        misses.add(clause)
      }
    }

    return CacheSplitResult(cacheHits = hits, uncachedClauses = misses)
  }

  private fun findBestCacheMatch(
    parsed: ParsedWeightedClause,
    byCanonicalKey: Map<String, FoodCacheEntity>,
    byNormalizedName: Map<String, List<FoodCacheEntity>>,
  ): FoodCacheEntity? {
    val name = parsed.normalizedFoodName

    // 1. If user explicitly gave a prep state (e.g. raw, boiled, dry), only match that exact prep state.
    if (parsed.explicitPrepState != null) {
      val exactKey = NutritionMath.buildCanonicalKey(name, parsed.explicitPrepState)
      return byCanonicalKey[exactKey]
    }

    // 2. Default assumption is cooked/ready-to-eat.
    val cookedKey = NutritionMath.buildCanonicalKey(name, "cooked")
    byCanonicalKey[cookedKey]?.let { return it }

    // 3. Safe fallback for inherently dry/packaged items (e.g. oats|dry, whey|dry, amul milk|packaged)
    //    Never auto-match raw meat/grains when user omitted prep state.
    val candidates = byNormalizedName[name].orEmpty()
    val safeDefault =
      candidates.firstOrNull { it.prepState in setOf("cooked", "packaged", "dry") }
        ?: candidates.singleOrNull { it.prepState != "raw" }

    return safeDefault
  }
}
