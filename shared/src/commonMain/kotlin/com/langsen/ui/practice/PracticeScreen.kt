package com.langsen.ui.practice

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.langsen.domain.model.SrsRating
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.model.WordExplanation
import com.langsen.domain.model.CefrLevel
import com.langsen.data.ai.TextToSpeechService
import com.langsen.platform.copyToClipboard
import com.langsen.presentation.practice.FeedbackState
import com.langsen.presentation.practice.PracticeUiState
import com.langsen.presentation.practice.PracticeViewModel
import com.langsen.ui.translation.SpeakAnswerButton
import org.koin.compose.koinInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    deckId: Long,
    onBack: () -> Unit,
    viewModel: PracticeViewModel = koinInject(),
    speech: TextToSpeechService = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var speechError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deckId) {
        speechError = null
        viewModel.startSession(deckId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Practice") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                modifier = Modifier.height(56.dp)
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                is PracticeUiState.LoadingCard -> {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
                is PracticeUiState.NoCards -> {
                    Text(
                        "This deck has no cards. Add some first.",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                }
                is PracticeUiState.QuestionLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("Generating question…")
                        }
                    }
                }
                is PracticeUiState.QuestionReady -> {
                    val speakText: (String, PracticeAudioKind?) -> Unit = { text, audioKind ->
                        coroutineScope.launch {
                            speechError = null
                            try {
                                val cachedAudio = audioKind?.let {
                                    viewModel.getTtsAudio(s.practiceRecordId, it)
                                }
                                val audio = speech.speak(text, s.targetLanguage, cachedAudio)
                                if (audioKind != null) {
                                    viewModel.saveTtsAudio(s.practiceRecordId, audioKind, audio)
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                speechError = error.message ?: "Speech or audio saving failed"
                            }
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                            if (s.cefrLevel.isNotBlank()) {
                                Text(
                                    text = "${s.targetLanguage} • CEFR ${CefrLevel.normalize(s.cefrLevel)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        WordClickableTextCard(
                            label = "Question",
                            text = s.questionResult.question,
                            style = MaterialTheme.typography.bodyLarge,
                            speech = speech,
                            onSpeakText = { text -> speakText(text, PracticeAudioKind.QUESTION) },
                            onWordClick = { word ->
                                viewModel.onWordClicked(word, s.questionResult.question)
                            }
                        )

                        OutlinedButton(
                            onClick = { viewModel.onToggleSuggestedAnswer() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (s.suggestedAnswerVisible) "Hide suggested answer"
                                else "Show suggested answer"
                            )
                        }

                        if (s.suggestedAnswerVisible) {
                            WordClickableTextCard(
                                label = "Suggested answer",
                                text = s.questionResult.suggestedAnswer,
                                style = MaterialTheme.typography.bodyMedium,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                speech = speech,
                                onSpeakText = { text ->
                                    speakText(text, PracticeAudioKind.SUGGESTED_ANSWER)
                                },
                                onWordClick = { word ->
                                    viewModel.onWordClicked(word, s.questionResult.suggestedAnswer)
                                }
                            )
                        }

                        s.wordExplanation?.let { explanation ->
                            WordExplanationCard(
                                explanation = explanation,
                                isLoadingMorphologicalVariations = s.isLoadingMorphologicalVariations,
                                hasRequestedMorphologicalVariations = s.hasRequestedMorphologicalVariations,
                                morphologicalVariationsError = s.morphologicalVariationsError,
                                onRequestMorphologicalVariations = viewModel::onRequestMorphologicalVariations,
                                onDismiss = viewModel::onDismissWordExplanation
                            )
                        }

                        if (s.wordExplanationError != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                            ) {
                                Text(
                                    text = s.wordExplanationError,
                                    modifier = Modifier.padding(16.dp),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }

                        if (s.isExplainingWord) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp))
                                Text("Looking up word details…", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        HorizontalDivider()

                        OutlinedTextField(
                            value = s.userInput,
                            onValueChange = viewModel::onUserInputChanged,
                            label = { Text("Your answer") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            enabled = s.feedbackState !is FeedbackState.Loading && !s.isTranscribing
                        )

                        if (!s.isTranscribing) {
                            SpeakAnswerButton(
                                speechToTextEngine = s.speechToTextEngine,
                                speechLanguage = s.targetLanguage,
                                onRecordingReady = { bytes -> viewModel.onSpeakAnswerReady(bytes) },
                                onTinyAsrProgress = viewModel::onTinyAsrTranscriptChanged,
                                onTinyAsrFinished = viewModel::onTinyAsrTranscriptChanged,
                                onTinyAsrError = viewModel::onSpeakAnswerError,
                                onPermissionDenied = { msg -> viewModel.onSpeakAnswerError(msg) }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp))
                                Text("Transcribing…", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        s.speechError?.let {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        speechError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = { viewModel.onSubmitResponse() },
                            enabled = s.userInput.isNotBlank() && s.feedbackState !is FeedbackState.Loading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (s.feedbackState is FeedbackState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Submit my answer")
                            }
                        }

                        val feedbackReady = s.feedbackState as? FeedbackState.Ready
                        if (feedbackReady != null) {
                            WordClickableTextCard(
                                label = "Tutor feedback",
                                text = feedbackReady.feedback,
                                style = MaterialTheme.typography.bodyMedium,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                speech = speech,
                                onSpeakText = { text -> speakText(text, null) },
                                onWordClick = { word ->
                                    viewModel.onWordClicked(word, feedbackReady.feedback)
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.onRating(SrsRating.Hard) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) { Text("Hard") }
                                OutlinedButton(
                                    onClick = { viewModel.onRating(SrsRating.Good) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Good") }
                                Button(
                                    onClick = { viewModel.onRating(SrsRating.Easy) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary
                                    )
                                ) { Text("Easy") }
                            }
                        }
                    }
                }
                is PracticeUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(s.message, style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = s.retryAction) { Text("Retry") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordClickableTextCard(
    label: String,
    text: String,
    style: TextStyle,
    speech: TextToSpeechService,
    onSpeakText: (String) -> Unit,
    onWordClick: (String) -> Unit,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { menuExpanded = true },
                onLongClick = { menuExpanded = true }
            ),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            ClickableWordText(text = text, style = style, onWordClick = onWordClick)
        }
    }

    DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false }
    ) {
        DropdownMenuItem(
            text = { Text("Copy") },
            onClick = {
                copyToClipboard(text)
                menuExpanded = false
            }
        )
        if (speech.isAvailable()) {
            DropdownMenuItem(
                text = { Text("Speak") },
                onClick = {
                    onSpeakText(text)
                    menuExpanded = false
                }
            )
            DropdownMenuItem(
                text = { Text("Stop speaking") },
                onClick = {
                    speech.stop()
                    menuExpanded = false
                }
            )
        }
    }
}

@Composable
private fun ClickableWordText(
    text: String,
    style: TextStyle,
    onWordClick: (String) -> Unit
) {
    val annotated = buildAnnotatedString {
        val words = text.split(Regex("\\s+"))
        val punctuation = Regex("[.,!?;:()\"'\n]")

        words.forEachIndexed { index, rawWord ->
            val normalized = rawWord.trim()
            if (normalized.isEmpty()) return@forEachIndexed

            val cleaned = normalized.replace(Regex("[.,!?;:()\"']+$"), "")
                .replace(Regex("^[.,!?;:()\"']+"), "")

            if (cleaned.isNotBlank()) {
                val start = length
                append(rawWord)
                val end = length
                addStringAnnotation(
                    tag = "WORD",
                    annotation = cleaned,
                    start = start,
                    end = end
                )
                addStyle(
                    style = SpanStyle(textDecoration = TextDecoration.Underline),
                    start = start,
                    end = end
                )
            } else {
                append(rawWord)
            }

            if (index != words.lastIndex) {
                append(" ")
            }
        }
    }

    ClickableText(
        text = annotated,
        style = style,
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "WORD", start = offset, end = offset)
                .firstOrNull()
                ?.let { annot -> onWordClick(annot.item) }
        }
    )
}

@Composable
private fun WordExplanationCard(
    explanation: WordExplanation,
    isLoadingMorphologicalVariations: Boolean,
    hasRequestedMorphologicalVariations: Boolean,
    morphologicalVariationsError: String?,
    onRequestMorphologicalVariations: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        SelectionContainer {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Word detail", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                Text(
                    text = explanation.word,
                    style = MaterialTheme.typography.titleMedium
                )
                Text("Meaning: ${explanation.meaning}")
                Text("Grammar: ${explanation.grammarExplanation}")
                if (explanation.mentalShortcuts.isNotBlank()) {
                    Text("Mental shortcuts: ${explanation.mentalShortcuts}")
                }
                if (explanation.memoryTricks.isNotBlank()) {
                    Text("Memory tricks: ${explanation.memoryTricks}")
                }
                if (explanation.commonPitfalls.isNotBlank()) {
                    Text("Common pitfalls: ${explanation.commonPitfalls}")
                }
                Text("Origin: ${explanation.origin}")

                if (explanation.morphologicalVariations.isEmpty() && !isLoadingMorphologicalVariations) {
                    OutlinedButton(
                        onClick = onRequestMorphologicalVariations,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when {
                                morphologicalVariationsError != null -> "Retry morphological examples"
                                hasRequestedMorphologicalVariations -> "Try again"
                                else -> "Load morphological examples"
                            }
                        )
                    }
                }

                when {
                    isLoadingMorphologicalVariations -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp))
                            Text("Loading morphological examples…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    morphologicalVariationsError != null -> {
                        Text(
                            morphologicalVariationsError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    explanation.morphologicalVariations.isNotEmpty() -> {
                        Text("Morphological examples", style = MaterialTheme.typography.titleSmall)
                        explanation.morphologicalVariations.forEach { sentence -> Text(sentence) }
                    }
                    hasRequestedMorphologicalVariations -> {
                        Text(
                            "No natural morphological examples found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
