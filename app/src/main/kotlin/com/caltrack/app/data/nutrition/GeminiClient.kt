package com.caltrack.app.data.nutrition

import android.content.res.AssetManager
import android.util.Log
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
data class GeminiNutritionItem(
  val name: String,
  @SerialName("canonical_key") val canonicalKey: String,
  @SerialName("weight_g") val weightGrams: Double,
  @SerialName("kcal_per_100g") val kcalPer100g: Double,
  @SerialName("protein_per_100g") val proteinPer100g: Double,
  @SerialName("prep_state") val prepState: String = "cooked",
  @SerialName("assumption_note") val assumptionNote: String = "cooked",
  val confidence: String = "medium",
)

@Serializable
data class GeminiNutritionPayload(
  val items: List<GeminiNutritionItem> = emptyList(),
)

sealed interface GeminiResult {
  data class Success(val items: List<GeminiNutritionItem>) : GeminiResult

  data class QuotaExceeded(val message: String) : GeminiResult

  data class InvalidApiKey(val message: String) : GeminiResult

  data class ModelNotFound(val message: String) : GeminiResult

  data class NetworkError(val message: String) : GeminiResult

  data class ParseError(val message: String) : GeminiResult

  data class ApiError(val code: Int, val message: String) : GeminiResult
}

object GeminiResponseParser {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  fun parseGenerateContentResponse(responseBody: String): GeminiResult {
    return try {
      val root = json.parseToJsonElement(responseBody).jsonObject
      val candidates = root["candidates"]?.jsonArray
      if (candidates.isNullOrEmpty()) {
        val blockReason =
          root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.content
        return GeminiResult.ParseError(
          if (blockReason != null) "Response blocked ($blockReason)." else "No response returned by Gemini."
        )
      }

      val parts = candidates[0].jsonObject["content"]?.jsonObject?.get("parts")?.jsonArray
      val rawText =
        parts
          ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
          ?.joinToString("")
          ?.trim()
          .orEmpty()

      if (rawText.isBlank()) {
        return GeminiResult.ParseError("Gemini returned an empty response.")
      }

      val cleanedJson = stripMarkdownFences(rawText)
      val payload = json.decodeFromString(GeminiNutritionPayload.serializer(), cleanedJson)
      val validItems =
        payload.items.filter { it.name.isNotBlank() && it.weightGrams > 0.0 && it.kcalPer100g >= 0.0 }

      if (validItems.isEmpty()) {
        GeminiResult.ParseError("Could not identify any food items from your input.")
      } else {
        GeminiResult.Success(validItems)
      }
    } catch (e: Exception) {
      GeminiResult.ParseError("Failed to parse nutrition JSON: ${e.message ?: "invalid format"}")
    }
  }

  fun extractErrorMessage(responseBody: String): String {
    return runCatching {
        val root = json.parseToJsonElement(responseBody).jsonObject
        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
      }
      .getOrNull()
      ?.takeIf { it.isNotBlank() }
      ?: responseBody.take(180)
  }

  private fun stripMarkdownFences(text: String): String {
    val trimmed = text.trim()
    if (!trimmed.startsWith("```")) return trimmed
    return trimmed
      .removePrefix("```json")
      .removePrefix("```JSON")
      .removePrefix("```")
      .removeSuffix("```")
      .trim()
  }
}

class GeminiClient(
  private val assets: AssetManager,
  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(90, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build(),
) {
  companion object {
    private const val TAG = "CalTrackGemini"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val PROMPT_ASSET = "nutrition_prompt.txt"
    private const val SCHEMA_ASSET = "nutrition_schema.json"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }

  private val json = Json { ignoreUnknownKeys = true }

  private val systemPrompt: String by lazy {
    assets.open(PROMPT_ASSET).bufferedReader().use { it.readText().trim() }
  }

  private val responseSchemaElement: JsonElement by lazy {
    val raw = assets.open(SCHEMA_ASSET).bufferedReader().use { it.readText() }
    json.parseToJsonElement(raw)
  }

  suspend fun estimateMeal(
    mealText: String,
    apiKey: String,
    modelId: String,
  ): GeminiResult =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank()) {
        return@withContext GeminiResult.InvalidApiKey("Add your Gemini API key in Settings first.")
      }

      val sanitizedModel =
        modelId.replace(Regex("[\\r\\n\\s]+"), "").removePrefix("models/")
      val sanitizedKey = apiKey.replace(Regex("[\\r\\n]+"), "").trim()
      val url = "$BASE_URL/$sanitizedModel:generateContent"

      val requestPayload = buildJsonObject {
        put(
          "system_instruction",
          buildJsonObject {
            put(
              "parts",
              buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(systemPrompt)) }) },
            )
          },
        )
        put(
          "contents",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", JsonPrimitive("user"))
                put(
                  "parts",
                  buildJsonArray {
                    add(
                      buildJsonObject {
                        put("text", JsonPrimitive("Meal log: ${mealText.trim()}"))
                      }
                    )
                  },
                )
              }
            )
          },
        )
        put(
          "generationConfig",
          buildJsonObject {
            put("temperature", JsonPrimitive(0.1))
            put("responseMimeType", JsonPrimitive("application/json"))
            put("responseSchema", responseSchemaElement)
          },
        )
      }

      val request =
        Request.Builder()
          .url(url)
          .addHeader("x-goog-api-key", sanitizedKey)
          .addHeader("Content-Type", "application/json")
          .post(requestPayload.toString().toRequestBody(JSON_MEDIA_TYPE))
          .build()

      try {
        httpClient.newCall(request).execute().use { response ->
          val body = response.body?.string().orEmpty()
          when {
            response.isSuccessful -> GeminiResponseParser.parseGenerateContentResponse(body)
            response.code == 429 ->
              GeminiResult.QuotaExceeded(
                "Daily API quota reached (HTTP 429). Retry later or enter macros manually."
              )
            response.code == 401 || response.code == 403 ->
              GeminiResult.InvalidApiKey(
                "Invalid or unauthorized API key (HTTP ${response.code}). Check Settings."
              )
            response.code == 404 ->
              GeminiResult.ModelNotFound(
                "Model \"$sanitizedModel\" not found (HTTP 404). Update Model ID in Settings."
              )
            else -> {
              val detail = GeminiResponseParser.extractErrorMessage(body)
              GeminiResult.ApiError(response.code, "API error ${response.code}: $detail")
            }
          }
        }
      } catch (e: SocketTimeoutException) {
        Log.e(TAG, "Gemini request timed out", e)
        GeminiResult.NetworkError("Request timed out waiting for Gemini. Tap Retry.")
      } catch (e: UnknownHostException) {
        Log.e(TAG, "DNS lookup failed for Gemini", e)
        GeminiResult.NetworkError("Couldn't reach Gemini (DNS error). Check Wi-Fi/VPN and tap Retry.")
      } catch (e: SSLException) {
        Log.e(TAG, "TLS/SSL error calling Gemini", e)
        GeminiResult.NetworkError("Secure connection error (${e.message ?: "TLS failed"}). Tap Retry.")
      } catch (e: ConnectException) {
        Log.e(TAG, "Connection refused/failed for Gemini", e)
        GeminiResult.NetworkError("Could not connect to Gemini (${e.message ?: "connection failed"}). Tap Retry.")
      } catch (e: IOException) {
        Log.e(TAG, "I/O error calling Gemini", e)
        val detail = e.message?.take(120) ?: e.javaClass.simpleName
        GeminiResult.NetworkError("Connection dropped ($detail). Tap Retry.")
      } catch (e: Exception) {
        Log.e(TAG, "Unexpected error calling Gemini", e)
        GeminiResult.NetworkError("Request failed: ${e.message ?: e.javaClass.simpleName}")
      }
    }
}
