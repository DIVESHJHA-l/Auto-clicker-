package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.AmbientBackground
import com.example.ui.components.AppLogoMark
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    readyToProceed: Boolean,
    onFinished: () -> Unit
) {
    val ext = AppTheme.colors
    var appeared by remember { mutableStateOf(false) }
    var minDelayElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appeared = true
        delay(850L)
        minDelayElapsed = true
    }

    LaunchedEffect(readyToProceed, minDelayElapsed) {
        if (readyToProceed && minDelayElapsed) {
            onFinished()
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.78f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(420),
        label = "splash_alpha"
    )
    val infinite = rememberInfiniteTransition(label = "splash_ring")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing)),
        label = "ring_rot"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "ring_pulse"
    )

    AmbientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(148.dp)
                    .scale(scale),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().scale(pulse)) {
                    rotate(rotation) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    ext.neonCyan.copy(alpha = 0f),
                                    ext.neonCyan,
                                    ext.neonViolet,
                                    ext.neonCyan.copy(alpha = 0f)
                                )
                            ),
                            radius = size.minDimension * 0.48f,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = ext.neonCyan.copy(alpha = 0.16f),
                        radius = size.minDimension * 0.42f,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                AppLogoMark(size = 86.dp)
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "AUTO CLICKER PRO",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.6.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = ext.neonCyan
            )
        }
    }
}
