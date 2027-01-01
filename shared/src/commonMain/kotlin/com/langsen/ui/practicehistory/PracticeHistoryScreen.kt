package com.langsen.ui.practicehistory

import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.langsen.data.ai.TextToSpeechService
import com.langsen.domain.model.PracticeAudioKind
import com.langsen.domain.model.PracticeRecord
import com.langsen.domain.model.WordExplanation
import com.langsen.presentation.practicehistory.PracticeHistoryViewModel
import kotlinx.datetime.Instant
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PracticeHistoryScreen(
    deckId: Long,
    onBack: () -> Unit,
    viewModel: PracticeHistoryViewModel = koinInject(),
    speech: TextToSpeechService = koinInject()
) {
    val state by viewModel.state.collectAsState()
    var recordToDelete by remember { mutableStateOf<PracticeRecord?>(null) }

    LaunchedEffect(deckId) {
        viewModel.load(deckId)
    }
    LaunchedEffect(state.playingRecordId, state.playingAudioKind) {
        val recordId = state.playingRecordId ?: return@LaunchedEffect
        val kind = state.playingAudioKind ?: return@LaunchedEffect
        while (speech.isRecordingPlaying()) delay(200)
        viewModel.onPlaybackFinished(recordId, kind)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopPlayback() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Practice history") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                modifier = Modifier.height(56.dp)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                state.records.isEmpty() -> Text("No practiced questions have been saved yet.")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.records, key = { it.id }) { record ->
                        val wordExplanationError = state.wordExplanationError
                        val wordExplanation = state.wordExplanation
                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Question", style = MaterialTheme.typography.labelMedium)
                                    IconButton(onClick = { recordToDelete = record }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete practice record"
                                        )
                                    }
                                }
                                WordClickableText(
                                    text = record.question,
                                    style = MaterialTheme.typography.bodyLarge,
                                    onWordClick = { word ->
                                        viewModel.onWordClicked(record.id, word, record.question)
                                    }
                                )
                                AudioReplayControl(
                                    recordId = record.id,
                                    kind = PracticeAudioKind.QUESTION,
                                    hasAudio = record.hasQuestionAudio,
                                    isPlaying = state.playingRecordId == record.id &&
                                        state.playingAudioKind == PracticeAudioKind.QUESTION,
                                    onPlay = viewModel::toggleRecording,
                                    onStop = viewModel::stopPlayback
                                )
                                HorizontalDivider()
                                Text("Suggested answer", style = MaterialTheme.typography.labelMedium)
                                WordClickableText(
                                    text = record.suggestedAnswer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    onWordClick = { word ->
                                        viewModel.onWordClicked(record.id, word, record.suggestedAnswer)
                                    }
                                )
                                AudioReplayControl(
                                    recordId = record.id,
                                    kind = PracticeAudioKind.SUGGESTED_ANSWER,
                                    hasAudio = record.hasSuggestedAnswerAudio,
                                    isPlaying = state.playingRecordId == record.id &&
                                        state.playingAudioKind == PracticeAudioKind.SUGGESTED_ANSWER,
                                    onPlay = viewModel::toggleRecording,
                                    onStop = viewModel::stopPlayback
                                )
                                Text(
                                    Instant.fromEpochMilliseconds(record.createdAt).toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (state.wordExplanationRecordId == record.id) {
                                    when {
                                        state.isExplainingWord -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CircularProgressIndicator(Modifier.padding(4.dp))
                                                Text(
                                                    "Looking up word details…",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                        wordExplanationError != null -> {
                                            WordExplanationError(
                                                word = state.selectedWord.orEmpty(),
                                                message = wordExplanationError,
                                                onDismiss = viewModel::onDismissWordExplanation
                                            )
                                        }
                                        wordExplanation != null -> {
                                            WordExplanationDetails(
                                                explanation = wordExplanation,
                                                isLoadingMorphologicalVariations = state.isLoadingMorphologicalVariations,
                                                hasRequestedMorphologicalVariations = state.hasRequestedMorphologicalVariations,
                                                morphologicalVariationsError = state.morphologicalVariationsError,
                                                onRequestMorphologicalVariations = viewModel::onRequestMorphologicalVariations,
                                                onDismiss = viewModel::onDismissWordExplanation
                                            )
                                        }
                                    }
                                }

                            }
                        }
                    }
                }
            }

            recordToDelete?.let { record ->
                AlertDialog(
                    onDismissRequest = { recordToDelete = null },
                    title = { Text("Delete practice record?") },
                    text = { Text("This practice record and its saved audio will be permanently deleted.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.onDeleteRecord(record.id)
                                recordToDelete = null
                            }
                        ) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { recordToDelete = null }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@Composable
private fun WordClickableText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    onWordClick: (String) -> Unit
) {
    val annotatedText = buildAnnotatedString {
        Regex("[\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+").findAll(text).forEach { match ->
            val token = match.value
            if (token.any(Char::isLetter)) {
                pushStringAnnotation(tag = "WORD", annotation = token)
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                    append(token)
                }
                pop()
            } else {
                append(token)
            }
        }
    }

    ClickableText(
        text = annotatedText,
        style = style,
        onClick = { offset ->
            annotatedText.getStringAnnotations(tag = "WORD", start = offset, end = offset)
                .firstOrNull()
                ?.let { onWordClick(it.item) }
        }
    )
}

@Composable
private fun WordExplanationError(
    word: String,
    message: String,
    onDismiss: () -> Unit
) {
    Card {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(word, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onDismiss) { Text("Close") }
            }
            Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun WordExplanationDetails(
    explanation: WordExplanation,
    isLoadingMorphologicalVariations: Boolean,
    hasRequestedMorphologicalVariations: Boolean,
    morphologicalVariationsError: String?,
    onRequestMorphologicalVariations: () -> Unit,
    onDismiss: () -> Unit
) {
    Card {
        SelectionContainer {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Word detail", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                Text(explanation.word, style = MaterialTheme.typography.titleMedium)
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
                            CircularProgressIndicator(Modifier.padding(4.dp))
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

@Composable
private fun AudioReplayControl(
    recordId: Long,
    kind: PracticeAudioKind,
    hasAudio: Boolean,
    isPlaying: Boolean,
    onPlay: (Long, PracticeAudioKind) -> Unit,
    onStop: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        when {
            isPlaying -> OutlinedButton(onClick = onStop) { Text("Stop") }
            hasAudio -> Button(onClick = { onPlay(recordId, kind) }) {
                Text(if (kind == PracticeAudioKind.QUESTION) "Replay question audio" else "Replay answer audio")
            }
            else -> Text(
                if (kind == PracticeAudioKind.QUESTION) "Question audio not saved" else "Answer audio not saved",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
