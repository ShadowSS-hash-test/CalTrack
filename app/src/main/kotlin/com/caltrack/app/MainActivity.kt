package com.caltrack.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.caltrack.app.ui.components.CalTrackBootSplash
import com.caltrack.app.ui.main.CalTrackScreen
import com.caltrack.app.ui.main.CalTrackViewModel
import com.caltrack.app.ui.theme.CalTrackTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Always dark system bars so the app never flashes white on launch
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )

    val app = application as CalTrackApplication
    setContent {
      CalTrackTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          val viewModel: CalTrackViewModel =
            viewModel(factory = CalTrackViewModel.factory(app.repository))

          var showSplash by rememberSaveable { mutableStateOf(true) }

          Box(modifier = Modifier.fillMaxSize()) {
            CalTrackScreen(viewModel = viewModel)
            if (showSplash) {
              CalTrackBootSplash(onFinished = { showSplash = false })
            }
          }
        }
      }
    }
  }
}
