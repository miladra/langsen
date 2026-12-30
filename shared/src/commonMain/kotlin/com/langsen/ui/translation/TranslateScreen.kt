package com.langsen.ui.translation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.ClickableText
import com.langsen.data.ai.TextToSpeechService
import com.langsen.domain.model.Deck
import com.langsen.presentation.translation.TranslationViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateScreen(
    onSettingsClick: () -> Unit,
    onCameraClick: () -> Unit = {},
    onGalleryImageReady: (ByteArray) -> Unit = {},
    viewModel: TranslationViewModel = koinInject(),
    speech: TextToSpeechService = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var isSpeakingTranslation by remember { mutableStateOf(false) }
    var speechLanguageMenuExpanded by remember { mutableStateOf(false) }
    val inputTextWithPreview = when {
        state.voiceTranscriptionPreview.isBlank() -> state.inputText
        state.inputText.isBlank() -> state.voiceTranscriptionPreview
        else -> "${state.inputText.trimEnd()}\n${state.voiceTranscriptionPreview}"
    }

    LaunchedEffect(Unit) { viewModel.refreshSpeechSettings() }

    LaunchedEffect(state.saveSuccessMessage) {
        state.saveSuccessMessage?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.onSaveMessageShown()
        }
    }

    if (state.showWordSheet && state.selectedWord != null) {
        WordBottomSheet(
            word = state.selectedWord!!,
            translation = state.wordTranslation,
            isLoading = state.isTranslatingWord,
            error = state.wordError,
            decks = state.decks,
            isSpeakingAnswer = state.isSpeakingAnswer,
            speakAnswerTranscript = state.speakAnswerTranscript,
            speakAnswerError = state.speakAnswerError,
            speechToTextEngine = state.speechToTextEngine,
            speechLanguage = state.speechLanguage,
            onDismiss = viewModel::onDismissWordSheet,
            onSaveCard = viewModel::onSaveCard,
            onSpeakAnswerReady = viewModel::onSpeakAnswerReady,
            onTinyAsrAnswerProgress = viewModel::onTinyAsrAnswerProgress,
            onTinyAsrAnswerReady = viewModel::onTinyAsrAnswerTranscribed,
            onTinyAsrError = viewModel::onTinyAsrAnswerError,
            onSpeakPermissionDenied = { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Translate",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .height(56.dp)
                    .padding(horizontal = 8.dp)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 0.dp,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                IconButton(
                                    onClick = { speechLanguageMenuExpanded = true }
                                ) {
                                    Icon(
                                        Icons.Default.Language,
                                        contentDescription = "Speech language: ${state.speechLanguage}"
                                    )
                                }
                                DropdownMenu(
                                    expanded = speechLanguageMenuExpanded,
                                    onDismissRequest = { speechLanguageMenuExpanded = false }
                                ) {
                                    listOf("German", "English", "Farsi").forEach { language ->
                                        DropdownMenuItem(
                                            text = { Text(language) },
                                            trailingIcon = {
                                                if (state.speechLanguage == language) {
                                                    Icon(Icons.Default.Check, contentDescription = null)
                                                }
                                            },
                                            onClick = {
                                                viewModel.onSpeechLanguageChanged(language)
                                                speechLanguageMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (inputTextWithPreview.isNotBlank()) {
                                    IconButton(
                                        onClick = viewModel::onImproveText,
                                        enabled = !state.isImprovingText &&
                                            !state.isTranslating &&
                                            state.voiceTranscriptionPreview.isBlank()
                                    ) {
                                        if (state.isImprovingText) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.AutoFixHigh,
                                                contentDescription = "Fix grammar and make text sound natural"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = viewModel::onClearInput,
                                        enabled = !state.isImprovingText
                                    ) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear text")
                                    }
                                }
                                if (state.history.isNotEmpty()) {
                                    IconButton(onClick = viewModel::onToggleHistory) {
                                        Icon(Icons.Default.History, contentDescription = "History")
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = inputTextWithPreview,
                            onValueChange = viewModel::onInputChanged,
                            label = { Text("Text to translate") },
                            placeholder = { Text("Enter a word, phrase, or sentence") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp),
                            readOnly = state.voiceTranscriptionPreview.isNotBlank() || state.isImprovingText,
                            maxLines = 10,
                            shape = RoundedCornerShape(18.dp)
                        )

                        state.textImprovementError?.let { message ->
                            Text(
                                text = message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ImageInputButtons(
                                onCameraClick = onCameraClick,
                                onGalleryImagePicked = onGalleryImageReady,
                                onVoiceRecordingReady = viewModel::onVoiceRecordingReady,
                                speechToTextEngine = state.speechToTextEngine,
                                speechLanguage = state.speechLanguage,
                                onTinyAsrProgress = viewModel::onTinyAsrTranscriptionProgress,
                                onTinyAsrFinished = viewModel::onTinyAsrTranscriptionFinished,
                                onTinyAsrError = viewModel::onTinyAsrTranscriptionError,
                                onPermissionDenied = { message ->
                                    scope.launch { snackbarHostState.showSnackbar(message) }
                                },
                                modifier = Modifier.width(144.dp)
                            )

                            Button(
                                onClick = viewModel::onTranslate,
                                enabled = !state.isTranslating &&
                                    !state.isImprovingText &&
                                    state.voiceTranscriptionPreview.isBlank() &&
                                    state.inputText.isNotBlank(),
                                modifier = Modifier.weight(1f).height(52.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (state.isTranslating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text("Translating…", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    } else {
                                        Icon(
                                            Icons.Default.Translate,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text("Translate")
                                    }
                                }
                            }
                        }
                    }
                }

                state.error?.let { errorMsg ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMsg,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::onRetry) {
                                Text("Retry")
                            }
                        }
                    }
                }

                if (state.translatedText.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            isSpeakingTranslation = true
                                            try {
                                                speech.speak(state.translatedText, state.translationLanguage)
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (error: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    error.message ?: "Could not play translated text."
                                                )
                                            } finally {
                                                isSpeakingTranslation = false
                                            }
                                        }
                                    },
                                    enabled = !isSpeakingTranslation
                                ) {
                                    if (isSpeakingTranslation) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.VolumeUp,
                                            contentDescription = "Listen to translation"
                                        )
                                    }
                                }
                            }
                            TranslatedTextView(
                                text = state.translatedText,
                                onWordTapped = viewModel::onWordTapped
                            )
                        }
                    }
                }

                if (state.history.isNotEmpty() && state.showHistorySheet) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Translation history",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(onClick = viewModel::onClearHistory) {
                                    Text("Clear all")
                                }
                            }

                            state.history.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.onHistoryItemClicked(item) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = item.sourceText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = item.translatedText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.onRemoveHistoryItem(item) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove translation from history")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.isTranslating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun TranslatedTextView(text: String, onWordTapped: (String) -> Unit) {
    val tokens = remember(text) { tokenize(text) }
    val annotated = buildAnnotatedString {
        tokens.forEach { token ->
            if (token.isWord) {
                pushStringAnnotation(tag = "WORD", annotation = token.text)
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                    append(token.text)
                }
                pop()
            } else {
                append(token.text)
            }
        }
    }
    ClickableText(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier.fillMaxWidth(),
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "WORD", start = offset, end = offset)
                .firstOrNull()?.let { onWordTapped(it.item) }
        }
    )
}

private data class Token(val text: String, val isWord: Boolean)

private fun tokenize(text: String): List<Token> {
    val result = mutableListOf<Token>()
    val regex = Regex("[\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+")
    regex.findAll(text).forEach { match ->
        val t = match.value
        result.add(Token(text = t, isWord = t.any { it.isLetter() }))
    }
    return result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WordBottomSheet(
    word: String,
    translation: String?,
    isLoading: Boolean,
    error: String?,
    decks: List<Deck>,
    isSpeakingAnswer: Boolean,
    speakAnswerTranscript: String?,
    speakAnswerError: String?,
    speechToTextEngine: com.langsen.domain.model.SpeechToTextEngine,
    speechLanguage: String,
    onDismiss: () -> Unit,
    onSaveCard: (Long) -> Unit,
    onSpeakAnswerReady: (ByteArray) -> Unit,
    onTinyAsrAnswerProgress: (String) -> Unit,
    onTinyAsrAnswerReady: (String) -> Unit,
    onTinyAsrError: (String) -> Unit,
    onSpeakPermissionDenied: (String) -> Unit
) {
    var showDeckPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(word, style = MaterialTheme.typography.headlineSmall)
            when {
                isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                error != null -> Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                translation != null -> {
                    Text(translation, style = MaterialTheme.typography.bodyLarge)
                    Button(
                        onClick = { showDeckPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save as card")
                    }
                    HorizontalDivider()
                    SpeakAnswerSection(
                        isSpeakingAnswer = isSpeakingAnswer,
                        speakAnswerTranscript = speakAnswerTranscript,
                        speakAnswerError = speakAnswerError,
                        speechToTextEngine = speechToTextEngine,
                        speechLanguage = speechLanguage,
                        onSpeakAnswerReady = onSpeakAnswerReady,
                        onTinyAsrAnswerProgress = onTinyAsrAnswerProgress,
                        onTinyAsrAnswerReady = onTinyAsrAnswerReady,
                        onTinyAsrError = onTinyAsrError,
                        onPermissionDenied = onSpeakPermissionDenied
                    )
                }
            }
        }
    }

    if (showDeckPicker) {
        DeckPickerDialog(
            decks = decks,
            onDeckSelected = { deckId ->
                showDeckPicker = false
                onSaveCard(deckId)
            },
            onDismiss = { showDeckPicker = false }
        )
    }
}

@Composable
private fun SpeakAnswerSection(
    isSpeakingAnswer: Boolean,
    speakAnswerTranscript: String?,
    speakAnswerError: String?,
    speechToTextEngine: com.langsen.domain.model.SpeechToTextEngine,
    speechLanguage: String,
    onSpeakAnswerReady: (ByteArray) -> Unit,
    onTinyAsrAnswerProgress: (String) -> Unit,
    onTinyAsrAnswerReady: (String) -> Unit,
    onTinyAsrError: (String) -> Unit,
    onPermissionDenied: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isSpeakingAnswer) {
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Transcribing…")
                }
            }
        } else {
            SpeakAnswerButton(
                speechToTextEngine = speechToTextEngine,
                speechLanguage = speechLanguage,
                onRecordingReady = onSpeakAnswerReady,
                onTinyAsrProgress = onTinyAsrAnswerProgress,
                onTinyAsrFinished = onTinyAsrAnswerReady,
                onTinyAsrError = onTinyAsrError,
                onPermissionDenied = onPermissionDenied
            )
        }

        speakAnswerError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        if (speakAnswerTranscript != null) {
            OutlinedTextField(
                value = speakAnswerTranscript,
                onValueChange = {},
                readOnly = true,
                label = { Text("Your answer") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DeckPickerDialog(
    decks: List<Deck>,
    onDeckSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to deck") },
        text = {
            if (decks.isEmpty()) {
                Text("No decks found. Create a deck first.")
            } else {
                Column {
                    decks.forEach { deck ->
                        TextButton(
                            onClick = { onDeckSelected(deck.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(deck.name, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
