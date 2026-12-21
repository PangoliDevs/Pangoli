package com.pangoli.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.data.ThemeAccents
import com.pangoli.app.data.VoicePresets
import com.pangoli.app.engine.CommandAutoCorrect
import com.pangoli.app.remote.PangoliRemote
import com.pangoli.app.remote.QrHelper
import com.pangoli.app.remote.QrScannerActivity
import com.pangoli.app.service.DynamicIslandService
import com.pangoli.app.ui.components.PangoliAdBanner
import com.pangoli.app.ui.theme.LocalPangoliColors
import com.pangoli.app.ui.theme.rememberResponsiveMetrics
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: PangoliPrefs,
    darkMode: Boolean,
    themeMode: String,
    accentColorId: String,
    onSelectThemeMode: (String) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onReopenOnboarding: () -> Unit
) {
    val colors = LocalPangoliColors.current
    val metrics = rememberResponsiveMetrics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var voiceFeedback by remember { mutableStateOf(prefs.voiceFeedbackEnabled) }
    var conversationalMode by remember { mutableStateOf(prefs.conversationalMode) }
    var voiceEngine by remember { mutableStateOf(prefs.voiceEngine) }
    var osVoiceName by remember { mutableStateOf(prefs.openSourceVoiceName) }
    var elevenKey by remember { mutableStateOf(prefs.elevenLabsApiKey) }
    var elevenVoiceId by remember { mutableStateOf(prefs.elevenLabsVoiceId) }

    var autoExecute by remember { mutableStateOf(prefs.autoExecuteEnabled) }
    var showCursor by remember { mutableStateOf(prefs.showCursorEnabled) }
    var compactIsland by remember { mutableStateOf(prefs.islandCompactMode) }

    var remoteServerOn by remember { mutableStateOf(prefs.remoteServerEnabled) }
    val phoneIp = remember { PangoliRemote.getLocalIpAddress() }
    val phonePin = remember { prefs.remotePin }
    var pcHost by remember { mutableStateOf(prefs.linkedPcHost) }
    var pcPin by remember { mutableStateOf(prefs.linkedPcPin) }
    var pcCommand by remember { mutableStateOf("") }
    var remoteStatus by remember { mutableStateOf<String?>(null) }

    val qrBitmap = remember(remoteServerOn, phoneIp, phonePin) {
        if (remoteServerOn) {
            QrHelper.generateQrBitmap(QrHelper.buildUri(phoneIp, PangoliRemote.PHONE_PORT, phonePin))
        } else null
    }

    val qrScannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val raw = result.data?.getStringExtra(QrScannerActivity.EXTRA_QR_RAW).orEmpty()
            val payload = QrHelper.parseUri(raw)
            if (payload != null) {
                pcHost = payload.ip
                pcPin = payload.pin
                prefs.linkedPcHost = payload.ip
                prefs.linkedPcPin = payload.pin
                remoteStatus = "Linked immediately to PC ${payload.ip}"
            }
        }
    }

    val pcVoiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            val corrected = CommandAutoCorrect.normalize(spoken)
            if (corrected.isNotBlank()) {
                pcCommand = corrected
                if (pcHost.isNotBlank() && pcPin.isNotBlank()) {
                    remoteStatus = "Sending: \"$corrected\""
                    scope.launch {
                        val res = PangoliRemote.sendToPc(pcHost, pcPin, corrected)
                        remoteStatus = res.second
                        if (res.first) pcCommand = ""
                    }
                } else {
                    remoteStatus = "Heard: \"$corrected\" — connect PC IP & PIN first"
                }
            }
        }
    }

    var resetMessage by remember { mutableStateOf<String?>(null) }
    var memoryCount by remember { mutableStateOf(prefs.getMemoryItems().size) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.inkPrimary,
        unfocusedTextColor = colors.inkPrimary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontSize = metrics.headlineSize,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Colors with Black, Voices (Open Source / ElevenLabs), Cursor & QR Link.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = metrics.bodySize,
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(22.dp))

        SectionLabel("Appearance & Theme")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("dark" to "Dark", "nightsky" to "Night Sky", "light" to "Light").forEach { (id, label) ->
                val selected = themeMode == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.accent else colors.surface)
                        .border(1.dp, if (selected) colors.accent else colors.border, RoundedCornerShape(12.dp))
                        .clickable { onSelectThemeMode(id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.onAccent else colors.inkPrimary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        SettingToggleRow(
            title = "Dark mode",
            subtitle = if (darkMode) "Dark obsidian surface active" else "Light white surface active",
            checked = darkMode,
            onCheckedChange = onToggleDarkMode
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.2.dp, colors.reflectionBorder, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text(
                text = "Accent color with Black",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeAccents.options.forEach { opt ->
                    val selected = opt.id == accentColorId
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color(opt.hex).copy(alpha = 0.22f) else colors.canvas)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(opt.hex) else colors.border,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable { onSelectAccentColor(opt.id) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(opt.hex))
                                .border(1.dp, Color(0xFF0B0B0B), CircleShape)
                        )
                        Text(
                            text = opt.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        SectionLabel("Voice & Conversation")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingToggleRow(
                title = "Conversational mode (Never silent)",
                subtitle = "Talks with you and keeps listening after tasks",
                checked = conversationalMode,
                onCheckedChange = {
                    conversationalMode = it
                    prefs.conversationalMode = it
                }
            )
            SettingToggleRow(
                title = "Voice replies",
                subtitle = "Speak responses out loud",
                checked = voiceFeedback,
                onCheckedChange = {
                    voiceFeedback = it
                    prefs.voiceFeedbackEnabled = it
                }
            )

            // Engine choice: Open Source vs ElevenLabs
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("opensource" to "Open Source", "elevenlabs" to "ElevenLabs").forEach { (id, label) ->
                    val active = voiceEngine == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) colors.accent else colors.surface)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(14.dp))
                            .clickable {
                                voiceEngine = id
                                prefs.voiceEngine = id
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) colors.onAccent else colors.inkPrimary
                        )
                    }
                }
            }

            if (voiceEngine == "opensource") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoicePresets.openSourceVoices.forEach { (id, label) ->
                        val active = osVoiceName == id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) colors.accent else colors.surface)
                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    osVoiceName = id
                                    prefs.openSourceVoiceName = id
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (active) colors.onAccent else colors.inkPrimary
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = elevenKey,
                    onValueChange = {
                        elevenKey = it
                        prefs.elevenLabsApiKey = it
                    },
                    label = { Text("ElevenLabs API Key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoicePresets.elevenLabsVoices.forEach { v ->
                        val active = elevenVoiceId == v.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) colors.accent else colors.surface)
                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    elevenVoiceId = v.id
                                    prefs.elevenLabsVoiceId = v.id
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${v.name} (${v.style})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (active) colors.onAccent else colors.inkPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        SectionLabel("QR Mobile ↔ PC Remote Control")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingToggleRow(
                title = "Allow PC control",
                subtitle = if (remoteServerOn) "Phone IP: $phoneIp:${PangoliRemote.PHONE_PORT}  •  PIN: $phonePin"
                else "Let Pangoli PC send commands to this phone",
                checked = remoteServerOn,
                onCheckedChange = { enabled ->
                    remoteServerOn = enabled
                    prefs.remoteServerEnabled = enabled
                    if (enabled) PangoliRemote.startServer(context) else PangoliRemote.stopServer()
                }
            )

            if (qrBitmap != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(1.2.dp, colors.reflectionBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Phone Pairing QR",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Phone Pairing QR Code",
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    qrScannerLauncher.launch(Intent(context, QrScannerActivity::class.java))
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Open Live QR Scanner", color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
            }

            OutlinedTextField(
                value = pcHost,
                onValueChange = {
                    pcHost = it
                    prefs.linkedPcHost = it
                },
                label = { Text("PC IP Address") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pcPin,
                onValueChange = {
                    pcPin = it
                    prefs.linkedPcPin = it
                },
                label = { Text("PC 6-digit PIN") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pcCommand,
                onValueChange = { pcCommand = it },
                label = { Text("Command to run on PC") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command for your PC")
                        }
                        runCatching { pcVoiceLauncher.launch(intent) }
                            .onFailure { remoteStatus = "Voice input unavailable on this device" }
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Speak to PC", color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        val cmd = pcCommand.trim()
                        if (pcHost.isBlank() || pcPin.isBlank() || cmd.isBlank()) {
                            remoteStatus = "Enter PC IP, PIN, and a command"
                            return@Button
                        }
                        scope.launch {
                            val res = PangoliRemote.sendToPc(pcHost, pcPin, cmd)
                            remoteStatus = res.second
                            if (res.first) pcCommand = ""
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Send to PC", fontWeight = FontWeight.SemiBold)
                }
            }
            if (remoteStatus != null) {
                Text(
                    text = remoteStatus!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        SectionLabel("Automation & Cursor")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingToggleRow(
                title = "Floating action cursor",
                subtitle = "Shows Pangoli gliding and clicking every target",
                checked = showCursor,
                onCheckedChange = {
                    showCursor = it
                    prefs.showCursorEnabled = it
                }
            )
            SettingToggleRow(
                title = "Autonomous multi-step",
                subtitle = "Chain taps, searches, and typing automatically",
                checked = autoExecute,
                onCheckedChange = {
                    autoExecute = it
                    prefs.autoExecuteEnabled = it
                }
            )
            SettingToggleRow(
                title = "Compact Dynamic Island",
                subtitle = "Use a narrower top-corner voice pill",
                checked = compactIsland,
                onCheckedChange = {
                    compactIsland = it
                    prefs.islandCompactMode = it
                }
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        SectionLabel("Permissions & Data")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingActionRow(
                title = "Accessibility control",
                subtitle = "Manage Pangoli screen tap & scroll access",
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )
            SettingActionRow(
                title = "Display over apps",
                subtitle = "Manage Dynamic Island & cursor overlay",
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            )
            SettingActionRow(
                title = "Review permission setup",
                subtitle = "Open the initial permission checklist",
                onClick = onReopenOnboarding
            )
            SettingActionRow(
                title = "Clear saved API key",
                subtitle = resetMessage ?: "Remove stored provider key and custom URL",
                onClick = {
                    prefs.clearApiConfig()
                    resetMessage = "API configuration cleared"
                }
            )
            SettingActionRow(
                title = "Local Memory ($memoryCount saved)",
                subtitle = "Tap to clear remembered notes and facts",
                onClick = {
                    prefs.clearMemory()
                    memoryCount = 0
                }
            )
            SettingActionRow(
                title = "Privacy, Cookies & MIT License",
                subtitle = "AdMob cookies apply to ads; HTTPS enforced; rate-limited PIN pairing",
                onClick = {}
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        PangoliAdBanner()
        Spacer(modifier = Modifier.height(100.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalPangoliColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = colors.inkSecondary
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalPangoliColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.inkSecondary,
                uncheckedTrackColor = colors.canvas,
                uncheckedBorderColor = colors.border
            )
        )
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalPangoliColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
    }
}
