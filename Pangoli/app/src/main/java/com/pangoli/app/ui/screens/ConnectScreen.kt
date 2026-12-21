package com.pangoli.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pangoli.app.data.AiProviderPreset
import com.pangoli.app.data.AiProviders
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.engine.PangoliAiClient
import com.pangoli.app.remote.PangoliModelHub
import com.pangoli.app.ui.theme.LocalPangoliColors
import com.pangoli.app.ui.theme.rememberResponsiveMetrics
import kotlinx.coroutines.launch

@Composable
fun ConnectScreen(prefs: PangoliPrefs) {
    val colors = LocalPangoliColors.current
    val metrics = rememberResponsiveMetrics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showProviderPage by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf(AiProviders.byId(prefs.selectedProviderId)) }
    var baseUrl by remember { mutableStateOf(prefs.baseUrl) }
    var modelName by remember { mutableStateOf(prefs.modelName) }
    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var showKey by remember { mutableStateOf(false) }

    var testing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    if (showProviderPage) {
        ProviderConfigPage(
            selectedProvider = selectedProvider,
            baseUrl = baseUrl,
            modelName = modelName,
            apiKey = apiKey,
            showKey = showKey,
            testing = testing,
            statusMessage = statusMessage,
            statusIsError = statusIsError,
            onSelectProvider = { preset ->
                selectedProvider = preset
                baseUrl = preset.defaultBaseUrl
                modelName = preset.defaultModel
                statusMessage = null
            },
            onBaseUrlChange = { baseUrl = it },
            onModelChange = { modelName = it },
            onApiKeyChange = { apiKey = it },
            onToggleShowKey = { showKey = !showKey },
            onSave = {
                prefs.selectedProviderId = selectedProvider.id
                prefs.baseUrl = baseUrl
                prefs.modelName = modelName
                prefs.apiKey = apiKey
                statusIsError = false
                statusMessage = "Saved ${selectedProvider.name} ($modelName)."
            },
            onTest = {
                if (apiKey.isBlank() && selectedProvider.id != "ollama") {
                    statusIsError = true
                    statusMessage = "Enter an API key before testing."
                    return@ProviderConfigPage
                }
                prefs.selectedProviderId = selectedProvider.id
                prefs.baseUrl = baseUrl
                prefs.modelName = modelName
                prefs.apiKey = apiKey
                testing = true
                statusMessage = null
                scope.launch {
                    val result = PangoliAiClient.testConnection(
                        providerId = selectedProvider.id,
                        baseUrl = baseUrl,
                        apiKey = apiKey,
                        model = modelName
                    )
                    testing = false
                    statusIsError = !result.first
                    statusMessage = result.second
                }
            },
            onBack = { showProviderPage = false }
        )
        return
    }

    val isConnected = prefs.apiKey.isNotBlank() || selectedProvider.id == "ollama"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.3.dp, colors.reflectionBorder, RoundedCornerShape(18.dp))
                .clickable { showProviderPage = true }
                .padding(horizontal = metrics.cardPadding, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = "AI Provider & Base URL",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = selectedProvider.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isConnected) colors.success.copy(alpha = 0.12f) else colors.accentSoft)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isConnected) "Configure" else "Connect key",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isConnected) colors.success else colors.onAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = "Connect",
            style = MaterialTheme.typography.headlineMedium,
            fontSize = metrics.headlineSize,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Link your preferred AI model so Pangoli can understand multi-step commands and search apps for you.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = metrics.bodySize,
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                .padding(metrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DetailRow(label = "Provider", value = selectedProvider.name)
            DetailRow(label = "Base URL", value = prefs.baseUrl)
            DetailRow(label = "Model", value = prefs.modelName)
            DetailRow(
                label = "API Key",
                value = if (prefs.apiKey.isNotBlank()) "••••${prefs.apiKey.takeLast(4)}" else "Not set"
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = { showProviderPage = true },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.buttonHeight)
        ) {
            Text(
                text = if (isConnected) "Switch provider or model" else "Choose AI provider",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { PangoliModelHub.open(context) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Select Your Favorite Model →",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
        }

        Spacer(modifier = Modifier.height(110.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderConfigPage(
    selectedProvider: AiProviderPreset,
    baseUrl: String,
    modelName: String,
    apiKey: String,
    showKey: Boolean,
    testing: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    onSelectProvider: (AiProviderPreset) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onToggleShowKey: () -> Unit,
    onSave: () -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalPangoliColors.current
    val metrics = rememberResponsiveMetrics()
    val context = LocalContext.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.inkPrimary,
        unfocusedTextColor = colors.inkPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.inkSecondary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "AI Providers",
                style = MaterialTheme.typography.headlineMedium,
                fontSize = metrics.headlineSize,
                color = colors.inkPrimary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProviders.presets.forEach { preset ->
                val active = preset.id == selectedProvider.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) colors.accentSoft else colors.surface)
                        .border(
                            width = 1.dp,
                            color = if (active) colors.accent else colors.border,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectProvider(preset) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (active) colors.accent else colors.inkPrimary
                        )
                        Text(
                            text = preset.defaultModel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    if (active) {
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Best verified free models menu for the selected provider
        Text(
            text = "Free & verified models for ${selectedProvider.name}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.inkSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            selectedProvider.recommendedModels.forEach { candidate ->
                val isModelSelected = candidate == modelName
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isModelSelected) colors.accent else colors.surface)
                        .border(
                            width = 1.dp,
                            color = if (isModelSelected) colors.accent else colors.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onModelChange(candidate) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = candidate,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isModelSelected) colors.onAccent else colors.inkPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = baseUrl,
            onValueChange = onBaseUrlChange,
            label = { Text("Base URL") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = modelName,
            onValueChange = onModelChange,
            label = { Text("Selected Model") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = { Text("API Key (${selectedProvider.authHint})") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                Text(
                    text = if (showKey) "Hide" else "Show",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    modifier = Modifier
                        .clickable { onToggleShowKey() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            },
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (statusIsError) colors.accentSoft
                        else colors.success.copy(alpha = 0.12f)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (statusIsError) colors.accent else colors.success
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onTest,
                enabled = !testing,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(metrics.buttonHeight)
            ) {
                if (testing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.accent
                    )
                } else {
                    Text("Test", color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            Button(
                onClick = onSave,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(metrics.buttonHeight)
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { PangoliModelHub.open(context) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Select Your Favorite Model →",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
        }

        Spacer(modifier = Modifier.height(110.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = LocalPangoliColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.inkPrimary,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
