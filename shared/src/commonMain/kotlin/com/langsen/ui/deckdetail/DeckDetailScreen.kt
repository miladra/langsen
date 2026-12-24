package com.langsen.ui.deckdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.langsen.domain.model.Card
import com.langsen.domain.model.CefrLevel
import com.langsen.domain.model.Deck
import com.langsen.presentation.deckdetail.DailyWordState
import com.langsen.presentation.deckdetail.DeckDetailViewModel
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckDetailScreen(
    deckId: Long,
    onAddCard: (Deck) -> Unit,
    onEditCard: (Deck, Card) -> Unit,
    onStartPractice: (Deck) -> Unit,
    onOpenPracticeHistory: (Deck) -> Unit,
    onBack: () -> Unit
) {
    val viewModel: DeckDetailViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    val dailyWordState by viewModel.dailyWordState.collectAsState()
    val deck = state.deck
    var searchQuery by remember { mutableStateOf("") }
    val displayedCards = remember(state.cards, searchQuery) {
        if (searchQuery.isBlank()) state.cards
        else state.cards.filter {
            it.front.contains(searchQuery, ignoreCase = true) ||
            it.back.contains(searchQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(deckId) {
        viewModel.loadDeck(deckId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(deck?.name ?: "Deck") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                modifier = Modifier.height(56.dp)
            )
        },
        floatingActionButton = {
            deck?.let {
                FloatingActionButton(onClick = { onAddCard(it) }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Card")
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            deck?.let { currentDeck ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${state.cards.size} ${if (state.cards.size == 1) "card" else "cards"}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "${currentDeck.targetLanguage} • ${CefrLevel.normalize(currentDeck.cefrLevel)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Button(
                            onClick = { onStartPractice(currentDeck) },
                            enabled = state.cards.isNotEmpty()
                        ) {
                            Text("Practice")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search cards…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Box(Modifier.weight(1f)) {
                when {
                    state.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.cards.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No cards yet. Tap + to add one.", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    displayedCards.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No cards match \"$searchQuery\"", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    else -> {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(displayedCards, key = { it.id }) { card ->
                                ListItem(
                                    headlineContent = { Text(card.front) },
                                    supportingContent = { Text(card.back) },
                                    trailingContent = {
                                        Row {
                                            deck?.let {
                                                if (card.grammarPattern.isNotBlank()) {
                                                    IconButton(onClick = { /* no-op for grammar pattern action until practice route is wired */ }) {
                                                        Icon(Icons.Default.Edit, contentDescription = "Edit grammar pattern")
                                                    }
                                                }
                                                IconButton(onClick = { onEditCard(it, card) }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                                                }
                                            }
                                            IconButton(onClick = { viewModel.onDeleteCard(card.id) }) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                )
                                if (card.id != displayedCards.last().id) {
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }

            deck?.let { currentDeck ->
                Surface(shadowElevation = 8.dp) {
                    Column {
                        OutlinedButton(
                            onClick = { onOpenPracticeHistory(currentDeck) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) { Text("Practice history") }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        DailyWordSection(
                            state = dailyWordState,
                            onGetWord = { viewModel.onGetWord(currentDeck) },
                            onGetAnother = { viewModel.onGetAnother(currentDeck) },
                            onSaveWord = { viewModel.onSaveWord(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyWordSection(
    state: DailyWordState,
    onGetWord: () -> Unit,
    onGetAnother: () -> Unit,
    onSaveWord: (Card) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Daily Word / Idiom",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "Useful for daily conversation",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        when (state) {
            is DailyWordState.Idle -> {
                OutlinedButton(
                    onClick = onGetWord,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Get Word") }
            }
            is DailyWordState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            is DailyWordState.Ready -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = state.card.front,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = state.card.back,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onGetAnother,
                        modifier = Modifier.weight(1f)
                    ) { Text("Get Another") }
                    Button(
                        onClick = { onSaveWord(state.card) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save to Deck") }
                }
            }
            is DailyWordState.Error -> {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(
                    onClick = onGetWord,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Retry") }
            }
        }
    }
}
