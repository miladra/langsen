package com.langsen.ui.cardeditor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.langsen.domain.usecase.GetCardsUseCase
import com.langsen.presentation.cardeditor.CardEditorViewModel
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditorScreen(
    deckId: Long,
    cardId: Long?,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val viewModel: CardEditorViewModel = koinInject()
    val getCards: GetCardsUseCase = koinInject()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(cardId) {
        if (cardId != null) {
            getCards(deckId).first { it.isNotEmpty() }.find { it.id == cardId }
                ?.let { viewModel.loadExistingCard(it) }
        }
    }

    LaunchedEffect(state.savedSuccessfully) {
        if (state.savedSuccessfully) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (cardId == null) "Add Card" else "Edit Card") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                modifier = Modifier.height(56.dp)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = state.front,
                onValueChange = viewModel::onFrontChanged,
                label = { Text("Front (word / idiom / sentence)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                enabled = !state.isSaving
            )
            OutlinedTextField(
                value = state.back,
                onValueChange = viewModel::onBackChanged,
                label = { Text("Back (translation / meaning)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                enabled = !state.isSaving
            )
            OutlinedTextField(
                value = state.grammarPattern,
                onValueChange = viewModel::onGrammarPatternChanged,
                label = { Text("Grammar pattern (optional)") },
                placeholder = { Text("e.g. If + past perfect") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 1,
                enabled = !state.isSaving
            )
            Button(
                onClick = { viewModel.onSave(deckId) },
                enabled = !state.isSaving && (
                    state.front.isNotBlank() && state.back.isNotBlank() ||
                    state.grammarPattern.isNotBlank() && state.front.isBlank() && state.back.isBlank()
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isSaving) CircularProgressIndicator(Modifier.size(18.dp))
                else Text("Save")
            }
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
