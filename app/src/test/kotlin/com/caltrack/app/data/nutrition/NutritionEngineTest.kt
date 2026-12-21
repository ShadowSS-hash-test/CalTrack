package com.caltrack.app.data.nutrition

import com.caltrack.app.data.local.FoodCacheEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionEngineTest {

  @Test
  fun deterministicMathComputesCaloriesAndProteinAccurately() {
    assertEquals(330, NutritionMath.calculateCalories(200.0, 165.0))
    assertEquals(62.0, NutritionMath.calculateProtein(200.0, 31.0), 0.001)
    assertEquals(195, NutritionMath.calculateCalories(150.0, 130.0))
    assertEquals(4.1, NutritionMath.calculateProtein(150.0, 2.7), 0.001)
    assertEquals(0, NutritionMath.calculateCalories(0.0, 165.0))
    assertEquals(0.0, NutritionMath.calculateProtein(-10.0, 31.0), 0.001)
  }

  @Test
  fun localParserHandlesLeadingTrailingUnitsAndPrepModifiers() {
    val leading = LocalMealParser.parseClause("200g chicken breast")
    assertNotNull(leading)
    assertEquals("chicken breast", leading!!.normalizedFoodName)
    assertEquals(200.0, leading.weightGrams, 0.001)
    assertNull(leading.explicitPrepState)

    val trailing = LocalMealParser.parseClause("white rice - 150 gm")
    assertNotNull(trailing)
    assertEquals("white rice", trailing!!.normalizedFoodName)
    assertEquals(150.0, trailing.weightGrams, 0.001)

    val kgRaw = LocalMealParser.parseClause("0.25kg raw chicken breast")
    assertNotNull(kgRaw)
    assertEquals("chicken breast", kgRaw!!.normalizedFoodName)
    assertEquals(250.0, kgRaw.weightGrams, 0.001)
    assertEquals("raw", kgRaw.explicitPrepState)

    val household = LocalMealParser.parseClause("1 bowl dal")
    assertNull(household)
  }

  @Test
  fun localParserResolvesFullAndPartialCacheWithoutConfusingRawAndCooked() {
    val cache =
      listOf(
        FoodCacheEntity(
          canonicalKey = "chicken breast|cooked",
          displayName = "Chicken Breast",
          prepState = "cooked",
          kcalPer100g = 165.0,
          proteinPer100g = 31.0,
          defaultAssumption = "cooked boneless skinless",
        ),
        FoodCacheEntity(
          canonicalKey = "chicken breast|raw",
          displayName = "Chicken Breast",
          prepState = "raw",
          kcalPer100g = 120.0,
          proteinPer100g = 22.5,
          defaultAssumption = "raw boneless skinless",
        ),
        FoodCacheEntity(
          canonicalKey = "oats|dry",
          displayName = "Oats",
          prepState = "dry",
          kcalPer100g = 389.0,
          proteinPer100g = 16.9,
          defaultAssumption = "weighed dry",
        ),
      )

    // Full cache hit defaults chicken breast to cooked, and oats to dry
    val fullHit = LocalMealParser.resolveAgainstCache("200g chicken breast, 50g oats", cache)
    assertTrue(fullHit.isFullCacheHit)
    assertEquals(2, fullHit.cacheHits.size)
    assertEquals("chicken breast|cooked", fullHit.cacheHits[0].food.canonicalKey)
    assertEquals("oats|dry", fullHit.cacheHits[1].food.canonicalKey)

    // Explicit raw hits raw entry
    val rawHit = LocalMealParser.resolveAgainstCache("200g raw chicken breast", cache)
    assertTrue(rawHit.isFullCacheHit)
    assertEquals("chicken breast|raw", rawHit.cacheHits[0].food.canonicalKey)

    // Partial hit sends only uncached Indian household item to Gemini
    val partial = LocalMealParser.resolveAgainstCache("200g chicken breast, 1 bowl toor dal", cache)
    assertFalse(partial.isFullCacheHit)
    assertEquals(1, partial.cacheHits.size)
    assertEquals("1 bowl toor dal", partial.uncachedPromptText)
  }

  @Test
  fun localParserNeverUsesRawEntryWhenUserOmitsPrepState() {
    val cacheOnlyRaw =
      listOf(
        FoodCacheEntity(
          canonicalKey = "chicken breast|raw",
          displayName = "Chicken Breast",
          prepState = "raw",
          kcalPer100g = 120.0,
          proteinPer100g = 22.5,
          defaultAssumption = "raw",
        )
      )

    val result = LocalMealParser.resolveAgainstCache("200g chicken breast", cacheOnlyRaw)
    assertFalse(result.isFullCacheHit)
    assertEquals(0, result.cacheHits.size)
    assertEquals("200g chicken breast", result.uncachedPromptText)
  }

  @Test
  fun geminiResponseParserExtractsValidStructuredPayload() {
    val body =
      """
      {
        "candidates": [
          {
            "content": {
              "parts": [
                {
                  "text": "{\"items\":[{\"name\":\"Chicken Breast\",\"canonical_key\":\"chicken breast|cooked\",\"weight_g\":200,\"kcal_per_100g\":165,\"protein_per_100g\":31.0,\"prep_state\":\"cooked\",\"assumption_note\":\"cooked boneless skinless\",\"confidence\":\"high\"}]}"
                }
              ]
            }
          }
        ]
      }
      """.trimIndent()

    val result = GeminiResponseParser.parseGenerateContentResponse(body)
    assertTrue(result is GeminiResult.Success)
    val items = (result as GeminiResult.Success).items
    assertEquals(1, items.size)
    assertEquals("Chicken Breast", items[0].name)
    assertEquals(200.0, items[0].weightGrams, 0.001)
    assertEquals(165.0, items[0].kcalPer100g, 0.001)
    assertEquals(31.0, items[0].proteinPer100g, 0.001)
  }

  @Test
  fun geminiResponseParserHandlesErrorBodies() {
    val errorJson = """{"error":{"code":429,"message":"Resource has been exhausted"}}"""
    assertEquals("Resource has been exhausted", GeminiResponseParser.extractErrorMessage(errorJson))

    val emptyCandidates = """{"candidates":[]}"""
    val result = GeminiResponseParser.parseGenerateContentResponse(emptyCandidates)
    assertTrue(result is GeminiResult.ParseError)
  }
}
