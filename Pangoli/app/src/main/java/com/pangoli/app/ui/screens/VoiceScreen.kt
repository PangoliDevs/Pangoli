package com.pangoli.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.pangoli.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.service.DynamicIslandService
import com.pangoli.app.service.PangoliStateBus
import com.pangoli.app.ui.components.PangoliAdBanner
import com.pangoli.app.ui.components.PangoliIcons
import com.pangoli.app.ui.theme.LocalPangoliColors
import com.pangoli.app.ui.theme.rememberResponsiveMetrics
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VoiceScreen(prefs: PangoliPrefs) {
    val colors = LocalPangoliColors.current
    val metrics = rememberResponsiveMetrics()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val islandActive by PangoliStateBus.isIslandActive.collectAsState()
    val statusText by PangoliStateBus.statusText.collectAsState()
    val transcript by PangoliStateBus.lastTranscript.collectAsState()

    val accessibilityOn = remember(refreshTick) { isAccessibilityServiceEnabled(context) }
    val overlayOn = remember(refreshTick) { Settings.canDrawOverlays(context) }
    var typedCommand by remember { mutableStateOf("") }

    val orbAnim = rememberInfiniteTransition(label = "gptOrb")
    val phase by orbAnim.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (islandActive) 2400 else 5200, easing = LinearEasing)
        ),
        label = "phase"
    )
    val breathe by orbAnim.animateFloat(
        initialValue = 0.97f,
        targetValue = if (islandActive) 1.07f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (islandActive) 750 else 2100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.pangoli_logo),
                    contentDescription = "Pangoli",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
                Text(
                    text = "Voice",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = metrics.headlineSize,
                    color = colors.inkPrimary
                )
            }
            Text(
                text = if (islandActive) "Island live" else "Standby",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (islandActive) colors.accent else colors.inkSecondary
            )
        }

        if (!accessibilityOn || !overlayOn) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentSoft)
                    .clickable {
                        val intent = if (!overlayOn) {
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                        } else {
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        }
                        context.startActivity(intent)
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (!overlayOn) "Overlay permission needed for Dynamic Island"
                    else "Enable Accessibility for full tap & search control",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Fix",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        // GPT-style Swirling Multi-Lobe 3D Living Orb
        Box(
            modifier = Modifier
                .size(metrics.wakeCircleSize + 24.dp)
                .clickable {
                    if (islandActive) DynamicIslandService.stop(context)
                    else DynamicIslandService.start(context)
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(metrics.wakeCircleSize + 24.dp)
                    .scale(breathe)
            ) {
                val r = (size.minDimension / 2f) * 0.88f
                val cx = center.x
                val cy = center.y

                // Outer reactive pulse halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (islandActive) 0.42f else 0.20f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = r * 1.24f
                    ),
                    radius = r * 1.22f
                )

                // Deep 3D obsidian base sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = 0.85f),
                            colors.accent.copy(alpha = 0.45f),
                            Color(0xFF0D0D0D)
                        ),
                        center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                        radius = r * 1.35f
                    ),
                    radius = r
                )

                // Swirling lobe 1 (warm white core)
                val l1 = Offset(
                    cx + r * 0.28f * cos(phase.toDouble()).toFloat(),
                    cy + r * 0.26f * sin(phase.toDouble()).toFloat()
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.90f),
                            colors.accent.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        center = l1,
                        radius = r * 0.85f
                    ),
                    radius = r,
                    blendMode = BlendMode.Screen
                )

                // Swirling lobe 2 (counter-orbiting accent plasma)
                val l2 = Offset(
                    cx + r * 0.34f * cos((-phase * 1.4).toDouble()).toFloat(),
                    cy + r * 0.30f * sin((-phase * 1.4 + 1.1).toDouble()).toFloat()
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = 0.92f),
                            colors.accent.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = l2,
                        radius = r * 0.82f
                    ),
                    radius = r,
                    blendMode = BlendMode.Screen
                )

                // Swirling lobe 3 (internal shadow depth for 3D curvature)
                val l3 = Offset(
                    cx - r * 0.28f * cos((phase * 0.8).toDouble()).toFloat(),
                    cy + r * 0.32f * sin((phase * 0.8).toDouble()).toFloat()
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xAA000000),
                            Color.Transparent
                        ),
                        center = l3,
                        radius = r * 0.72f
                    ),
                    radius = r
                )

                // Specular glass Fresnel rim
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.85f),
                            colors.accent.copy(alpha = 0.65f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.85f)
                        ),
                        center = center
                    ),
                    radius = r - 1.5f,
                    style = Stroke(width = 3.2f)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = PangoliIcons.Voice,
                    contentDescription = "Wake Me",
                    tint = Color(0xFF0B0B0B),
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = if (islandActive) "Stop" else "Wake Me",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0B0B0B)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )

        if (transcript.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.2.dp, colors.reflectionBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "\"$transcript\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = typedCommand,
            onValueChange = { typedCommand = it },
            label = { Text("Or type a command") },
            placeholder = { Text("Open Instagram and search bmw") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.border,
                focusedTextColor = colors.inkPrimary,
                unfocusedTextColor = colors.inkPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                val cmd = typedCommand.trim()
                if (cmd.isNotEmpty()) {
                    DynamicIslandService.runCommand(context, cmd)
                    typedCommand = ""
                }
            },
            enabled = typedCommand.isNotBlank(),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                disabledContainerColor = colors.surface,
                disabledContentColor = colors.inkSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.buttonHeight)
        ) {
            Text("Run command", fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(18.dp))
        PangoliAdBanner()
        Spacer(modifier = Modifier.height(100.dp))
    }
}
