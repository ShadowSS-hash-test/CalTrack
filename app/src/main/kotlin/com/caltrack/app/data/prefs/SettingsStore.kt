package com.caltrack.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.calTrackDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "caltrack_settings")

data class AppSettings(
  val apiKey: String = "",
  val modelId: String = SettingsStore.DEFAULT_MODEL_ID,
  val dailyApiCallsUsed: Int = 0,
  val dailyQuotaLimit: Int = SettingsStore.DAILY_QUOTA_LIMIT,
) {
  val hasApiKey: Boolean
    get() = apiKey.isNotBlank()
}

class SettingsStore(private val context: Context) {

  companion object {
    const val DEFAULT_MODEL_ID = "gemini-helium"
    const val DAILY_QUOTA_LIMIT = 20

    private val KEY_API_KEY_ENC = stringPreferencesKey("gemini_api_key_enc")
    private val KEY_MODEL_ID = stringPreferencesKey("gemini_model_id")
    private val KEY_DAILY_API_COUNT = intPreferencesKey("daily_api_count")
    private val KEY_DAILY_API_DATE = stringPreferencesKey("daily_api_date_iso")
    private val KEY_LAST_UPDATE_CHECK_DATE = stringPreferencesKey("last_update_check_date_iso")
  }

  val settingsFlow: Flow<AppSettings> =
    context.calTrackDataStore.data.map { prefs ->
      val todayIso = LocalDate.now().toString()
      val storedDate = prefs[KEY_DAILY_API_DATE]
      val usedToday = if (storedDate == todayIso) prefs[KEY_DAILY_API_COUNT] ?: 0 else 0
      AppSettings(
        apiKey = CryptoManager.decrypt(prefs[KEY_API_KEY_ENC].orEmpty()),
        modelId = prefs[KEY_MODEL_ID]?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL_ID,
        dailyApiCallsUsed = usedToday,
        dailyQuotaLimit = DAILY_QUOTA_LIMIT,
      )
    }

  suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

  suspend fun saveApiKey(apiKey: String) {
    val trimmed = apiKey.trim()
    context.calTrackDataStore.edit { prefs ->
      prefs[KEY_API_KEY_ENC] = CryptoManager.encrypt(trimmed)
    }
  }

  suspend fun saveModelId(modelId: String) {
    val cleaned = modelId.trim().ifBlank { DEFAULT_MODEL_ID }
    context.calTrackDataStore.edit { prefs ->
      prefs[KEY_MODEL_ID] = cleaned
    }
  }

  suspend fun incrementDailyApiCalls() {
    val todayIso = LocalDate.now().toString()
    context.calTrackDataStore.edit { prefs ->
      val current = if (prefs[KEY_DAILY_API_DATE] == todayIso) prefs[KEY_DAILY_API_COUNT] ?: 0 else 0
      prefs[KEY_DAILY_API_DATE] = todayIso
      prefs[KEY_DAILY_API_COUNT] = current + 1
    }
  }

  suspend fun resetDailyApiCalls() {
    val todayIso = LocalDate.now().toString()
    context.calTrackDataStore.edit { prefs ->
      prefs[KEY_DAILY_API_DATE] = todayIso
      prefs[KEY_DAILY_API_COUNT] = 0
    }
  }

  suspend fun shouldAutoCheckUpdatesToday(): Boolean {
    val todayIso = LocalDate.now().toString()
    val prefs = context.calTrackDataStore.data.first()
    return prefs[KEY_LAST_UPDATE_CHECK_DATE] != todayIso
  }

  suspend fun markUpdateCheckedToday() {
    val todayIso = LocalDate.now().toString()
    context.calTrackDataStore.edit { prefs ->
      prefs[KEY_LAST_UPDATE_CHECK_DATE] = todayIso
    }
  }
}
