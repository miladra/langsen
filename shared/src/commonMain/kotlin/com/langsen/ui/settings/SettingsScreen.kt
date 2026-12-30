package com.langsen.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.langsen.domain.model.AIProvider
import com.langsen.domain.model.SpeechEngine
import com.langsen.domain.model.SpeechToTextEngine
import com.langsen.presentation.settings.SettingsViewModel
import com.langsen.platform.isTinyAsrAvailable
import org.koin.compose.koinInject

private fun AIProvider.displayName() = when (this) {
    AIProvider.OPENAI -> "OpenAI"
    AIProvider.GEMINI -> "Gemini"
    AIProvider.GROQ -> "Groq"
    AIProvider.OPENROUTER -> "OpenRouter"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val tinyAsrAvailable = isTinyAsrAvailable()
    var providerExpanded by remember { mutableStateOf(false) }
    var speechEngineExpanded by remember { mutableStateOf(false) }
    var speechToTextEngineExpanded by remember { mutableStateOf(false) }
    var apiKeyVisible by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedSuccessfully) {
        if (state.savedSuccessfully) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                modifier = Modifier.height(56.dp)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("AI Provider", style = MaterialTheme.typography.titleMedium)

            ExposedDropdownMenuBox(expanded = providerExpanded, onExpandedChange = { providerExpanded = it }) {
                OutlinedTextField(
                    value = state.provider.displayName(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Provider") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(expanded = providerExpanded, onDismissRequest = { providerExpanded = false }) {
                    AIProvider.entries.forEach { provider ->
                        DropdownMenuItem(
                            text = { Text(provider.displayName()) },
                            onClick = { viewModel.onProviderChanged(provider); providerExpanded = false }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.apiKey,
                onValueChange = viewModel::onApiKeyChanged,
                label = { Text("API Key") },
                visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                        Text(if (apiKeyVisible) "Hide" else "Show")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = state.model,
                onValueChange = viewModel::onModelChanged,
                label = { Text("Model (e.g. openrouter/free, gpt-4o, gemini-1.5-flash)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            ExposedDropdownMenuBox(
                expanded = speechEngineExpanded,
                onExpandedChange = { speechEngineExpanded = it }
            ) {
                OutlinedTextField(
                    value = when (state.speechEngine) {
                        SpeechEngine.DEVICE -> "Device speech"
                        SpeechEngine.GEMINI -> "Gemini TTS"
                    },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Text-to-speech engine") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = speechEngineExpanded)
                    },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = speechEngineExpanded,
                    onDismissRequest = { speechEngineExpanded = false }
                ) {
                    SpeechEngine.entries.forEach { engine ->
                        DropdownMenuItem(
                            text = {
                                Text(if (engine == SpeechEngine.DEVICE) "Device speech" else "Gemini TTS")
                            },
                            onClick = {
                                viewModel.onSpeechEngineChanged(engine)
                                speechEngineExpanded = false
                            }
                        )
                    }
                }
            }
            Text(
                "Gemini TTS uses the Gemini API key saved under the Gemini provider.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ExposedDropdownMenuBox(
                expanded = speechToTextEngineExpanded,
                onExpandedChange = { speechToTextEngineExpanded = it }
            ) {
                OutlinedTextField(
                    value = when (state.speechToTextEngine) {
                        SpeechToTextEngine.WHISPER -> "Whisper (online)"
                        SpeechToTextEngine.TINYASR -> "TinyASR (on-device, Android)"
                    },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Speech-to-text engine") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = speechToTextEngineExpanded)
                    },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = speechToTextEngineExpanded,
                    onDismissRequest = { speechToTextEngineExpanded = false }
                ) {
                    SpeechToTextEngine.entries.forEach { engine ->
                        DropdownMenuItem(
                            enabled = engine != SpeechToTextEngine.TINYASR || tinyAsrAvailable,
                            text = {
                                Text(
                                    when (engine) {
                                        SpeechToTextEngine.WHISPER -> "Whisper (online)"
                                        SpeechToTextEngine.TINYASR -> "TinyASR (on-device, Android)"
                                    }
                                )
                            },
                            onClick = {
                                viewModel.onSpeechToTextEngineChanged(engine)
                                speechToTextEngineExpanded = false
                            }
                        )
                    }
                }
            }
            Text(
                "Whisper uses your selected AI provider. TinyASR streams on-device and downloads a language model (about 30–40 MB) on first use. Translation uses the first language above; practice uses the deck language.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = { viewModel.onSave() },
                enabled = !state.isSaving && state.apiKey.isNotBlank() && state.model.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isSaving) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                        Text("Saving…")
                    }
                } else {
                    Text("Save")
                }
            }

            HorizontalDivider()

            Text("Translation Languages", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = state.firstLanguage,
                onValueChange = viewModel::onFirstLanguageChanged,
                label = { Text("First Language (e.g. English)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = state.secondLanguage,
                onValueChange = viewModel::onSecondLanguageChanged,
                label = { Text("Second Language (e.g. Persian)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            state.error?.let { errorMsg ->
                Text(
                    text = errorMsg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
