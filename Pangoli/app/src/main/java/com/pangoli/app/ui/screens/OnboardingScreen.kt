package com.pangoli.app.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pangoli.app.service.PangoliAccessibilityService
import com.pangoli.app.ui.components.PangoliIcons
import com.pangoli.app.ui.theme.LocalPangoliColors

data class PermissionItem(
    val title: String,
    val detail: String,
    val isGranted: Boolean,
    val actionLabel: String,
    val onRequest: () -> Unit
)

@Composable
fun OnboardingScreen(
    assistantAllowed: Boolean,
    onAssistantAllowed: () -> Unit,
    onComplete: () -> Unit
) {
    val colors = LocalPangoliColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onAssistantAllowed()
        refreshTick++
    }

    // Re-evaluate permissions whenever refreshTick changes
    val overlayGranted = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val micGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val notifGranted = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }
    val accessibilityGranted = remember(refreshTick) {
        isAccessibilityServiceEnabled(context)
    }

    val items = listOf(
        PermissionItem(
            title = "Display over other apps",
            detail = "Shows the top Dynamic Island voice bar while you use any app.",
            isGranted = overlayGranted,
            actionLabel = "Allow",
            onRequest = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
            }
        ),
        PermissionItem(
            title = "Notifications",
            detail = "Keeps the hands-free voice listener active in the background.",
            isGranted = notifGranted,
            actionLabel = "Allow",
            onRequest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        ),
        PermissionItem(
            title = "Microphone access",
            detail = "Listens to your spoken commands inside the Dynamic Island.",
            isGranted = micGranted,
            actionLabel = "Allow",
            onRequest = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
        ),
        PermissionItem(
            title = "Hands-free screen control",
            detail = "Lets Pangoli tap, search, scroll, and open apps for you.",
            isGranted = accessibilityGranted,
            actionLabel = "Enable",
            onRequest = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        ),
        PermissionItem(
            title = "Personal assistant allowance",
            detail = "Registers Pangoli as your phone assistant for quick launch.",
            isGranted = assistantAllowed,
            actionLabel = "Allow",
            onRequest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = context.getSystemService(RoleManager::class.java)
                    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                        assistantRoleLauncher.launch(
                            roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                        )
                        return@PermissionItem
                    }
                }
                onAssistantAllowed()
                context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
            }
        )
    )

    val grantedCount = items.count { it.isGranted }
    val coreReady = overlayGranted && micGranted && notifGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = PangoliIcons.PangoliScaleMark,
                contentDescription = "Pangoli emblem",
                tint = androidx.compose.ui.graphics.Color.Unspecified,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "Pangoli",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Before we start, allow Pangoli to listen, overlay the Dynamic Island, and control apps hands-free.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "$grantedCount of ${items.size} permissions ready",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (grantedCount == items.size) colors.success else colors.accent
        )

        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.forEach { item ->
                PermissionRow(item = item)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onComplete,
            enabled = coreReady,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                disabledContainerColor = colors.surface,
                disabledContentColor = colors.inkSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = if (coreReady) "Enter Pangoli" else "Grant permissions above",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PermissionRow(item: PermissionItem) {
    val colors = LocalPangoliColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable(enabled = !item.isGranted) { item.onRequest() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (item.isGranted) colors.success.copy(alpha = 0.12f) else colors.accentSoft)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (item.isGranted) "Allowed" else item.actionLabel,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (item.isGranted) colors.success else colors.onAccent
            )
        }
    }
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expected = "${context.packageName}/${PangoliAccessibilityService::class.java.name}"
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
}
