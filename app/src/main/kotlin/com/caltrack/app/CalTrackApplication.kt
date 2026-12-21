package com.caltrack.app

import android.app.Application
import com.caltrack.app.data.CalTrackRepository
import com.caltrack.app.data.local.CalTrackDatabase
import com.caltrack.app.data.nutrition.GeminiClient
import com.caltrack.app.data.prefs.SettingsStore

class CalTrackApplication : Application() {

  lateinit var repository: CalTrackRepository
    private set

  override fun onCreate() {
    super.onCreate()
    val database = CalTrackDatabase.getInstance(this)
    val settingsStore = SettingsStore(this)
    val geminiClient = GeminiClient(assets)
    repository = CalTrackRepository(database.dao(), settingsStore, geminiClient)
  }
}
