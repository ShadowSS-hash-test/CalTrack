package com.caltrack.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caltrack.app.ui.theme.CoolSlate
import com.caltrack.app.ui.theme.ElectricMint
import com.caltrack.app.ui.theme.IceWhite
import com.caltrack.app.ui.theme.ObsidianCanvas
import com.caltrack.app.ui.theme.SolarEmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CalTrackBootSplash(
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val arcProgress = remember { Animatable(0f) }
  val textAlpha = remember { Animatable(0f) }
  var visible by remember { mutableStateOf(true) }

  LaunchedEffect(Unit) {
    launch {
      arcProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
      )
    }
    delay(160)
    textAlpha.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
    )
    delay(320)
    visible = false
    delay(260)
    onFinished()
  }

  AnimatedVisibility(
    visible = visible,
    exit = fadeOut(animationSpec = tween(durationMillis = 240)),
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(Color(0xFF14212B), ObsidianCanvas, Color(0xFF06080B)),
              radius = 900f,
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        CalTrackLogoMark(size = 104.dp, progress = arcProgress.value)

        Spacer(modifier = Modifier.height(22.dp))

        Row(modifier = Modifier.alpha(textAlpha.value), verticalAlignment = Alignment.Bottom) {
          Text(
            text = "Cal",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = IceWhite,
          )
          Text(
            text = "Track",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = ElectricMint,
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "CALORIES · PROTEIN",
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 2.6.sp,
          color = CoolSlate,
          modifier = Modifier.alpha(textAlpha.value * 0.85f),
        )
      }
    }
  }
}

@Composable
fun CalTrackLogoMark(
  size: Dp,
  progress: Float = 1f,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val center = Offset(w / 2f, h / 2f)

    // Soft ambient dual-tone glow behind rings
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              ElectricMint.copy(alpha = 0.20f * progress),
              SolarEmber.copy(alpha = 0.08f * progress),
              Color.Transparent,
            ),
          center = center,
          radius = w * 0.62f,
        ),
      radius = w * 0.62f,
      center = center,
    )

    // Outer Solar Ember C-Arc (Calories)
    val outerStroke = w * 0.095f
    val outerRadius = w * 0.36f
    drawArc(
      color = SolarEmber,
      startAngle = 45f,
      sweepAngle = 270f * progress,
      useCenter = false,
      topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
      size = Size(outerRadius * 2f, outerRadius * 2f),
      style = Stroke(width = outerStroke, cap = StrokeCap.Round),
    )

    // Inner Electric Mint Arc (Protein)
    val innerStroke = w * 0.075f
    val innerRadius = w * 0.225f
    drawArc(
      color = ElectricMint,
      startAngle = 45f,
      sweepAngle = 270f * progress,
      useCenter = false,
      topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
      size = Size(innerRadius * 2f, innerRadius * 2f),
      style = Stroke(width = innerStroke, cap = StrokeCap.Round),
    )

    // Center kinetic bolt / spark
    if (progress > 0.35f) {
      val coreAlpha = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)
      val scale = w / 108f
      val sparkPath =
        Path().apply {
          moveTo(56.2f * scale, 45.2f * scale)
          lineTo(50.0f * scale, 54.8f * scale)
          lineTo(54.4f * scale, 54.8f * scale)
          lineTo(52.0f * scale, 62.8f * scale)
          lineTo(58.8f * scale, 52.6f * scale)
          lineTo(54.2f * scale, 52.6f * scale)
          close()
        }
      drawPath(path = sparkPath, color = IceWhite.copy(alpha = coreAlpha))

      // Right-hand accent dot closing the C-ring visually
      drawCircle(
        color = ElectricMint.copy(alpha = coreAlpha),
        radius = w * 0.044f,
        center = Offset(center.x + outerRadius * 0.92f, center.y),
      )
    }
  }
}
