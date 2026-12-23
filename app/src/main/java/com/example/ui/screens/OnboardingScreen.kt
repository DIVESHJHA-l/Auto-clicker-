package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AmbientBackground
import com.example.ui.components.AppLogoMark
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit
) {
    val ext = AppTheme.colors
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    AmbientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLogoMark(size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Auto Clicker Pro",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) { page ->
                when (page) {
                    0 -> OnboardingHeroPage()
                    1 -> OnboardingModesPage()
                    else -> OnboardingPrivacyPage()
                }
            }

            // Page indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 18.dp)
            ) {
                repeat(3) { idx ->
                    val selected = pagerState.currentPage == idx
                    val width by animateDpAsState(if (selected) 26.dp else 8.dp, label = "dot_w")
                    val color by animateColorAsState(
                        if (selected) ext.neonCyan else ext.glassBorder,
                        label = "dot_c"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            GradientButton(
                text = if (pagerState.currentPage < 2) "Continue" else "Get Started",
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "onboarding_primary_button",
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onComplete()
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun OnboardingHeroPage() {
    val ext = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(
                    1.2.dp,
                    Brush.linearGradient(listOf(ext.neonCyan.copy(alpha = 0.6f), ext.neonViolet.copy(alpha = 0.6f))),
                    RoundedCornerShape(26.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_onboarding_hero_1797577580889),
                contentDescription = "Floating glowing target rings connected by light trails",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC05070E))
                        )
                    )
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Automate Every Tap with Millisecond Precision",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Place draggable crosshair targets anywhere on your screen. Run single loops, multi-point sequences, smooth auto-swipes, or custom recorded gestures with instant pause and stop.",
            style = MaterialTheme.typography.bodyLarge,
            color = ext.subtleText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun OnboardingModesPage() {
    val ext = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            FeatureHighlightRow(
                icon = Icons.Rounded.GpsFixed,
                tint = ext.neonCyan,
                title = "Single & Multi-Target Queues",
                subtitle = "Numbered markers with independent intervals, custom order, and random jitter."
            )
            FeatureHighlightRow(
                icon = Icons.Rounded.Gesture,
                tint = ext.neonViolet,
                title = "Auto Swipe & Gesture Recorder",
                subtitle = "Draw directional scroll paths or record taps and swipes over any visible screen."
            )
            FeatureHighlightRow(
                icon = Icons.Rounded.Layers,
                tint = ext.statusEnabled,
                title = "Movable Floating Control Panel",
                subtitle = "Compact, collapsible dock stays reachable over other apps without blocking touches."
            )
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = "Built for Speed & Control",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Save unlimited profiles, customize opacity and size, set countdown or auto-stop timers, and back up everything locally to JSON.",
            style = MaterialTheme.typography.bodyLarge,
            color = ext.subtleText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OnboardingPrivacyPage() {
    val ext = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlassCard(accentBorder = true, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ext.statusEnabled.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.statusEnabled, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Transparent Permissions", style = MaterialTheme.typography.titleLarge)
                    Text("Private & strictly on-device", style = MaterialTheme.typography.bodySmall, color = ext.statusEnabled)
                }
            }
            Spacer(Modifier.height(16.dp))
            PrivacyBullet(
                icon = Icons.Rounded.TouchApp,
                text = "Accessibility Service is used solely to dispatch taps and swipes you start."
            )
            Spacer(Modifier.height(10.dp))
            PrivacyBullet(
                icon = Icons.Rounded.Lock,
                text = "Screen reading is turned off. We never inspect passwords, text, or personal content."
            )
            Spacer(Modifier.height(10.dp))
            PrivacyBullet(
                icon = Icons.Rounded.Layers,
                text = "Display Over Other Apps shows the floating panel and targets only when you turn it on."
            )
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = "You Stay in Full Control",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Next, we will help you enable the required Android permissions directly in System Settings. You can pause or stop automation at any moment.",
            style = MaterialTheme.typography.bodyLarge,
            color = ext.subtleText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    val ext = AppTheme.colors
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
            }
        }
    }
}

@Composable
private fun PrivacyBullet(icon: ImageVector, text: String) {
    val ext = AppTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = ext.neonCyan, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
