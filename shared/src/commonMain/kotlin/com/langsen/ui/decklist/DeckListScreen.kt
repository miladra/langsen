package com.langsen.ui.decklist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.langsen.domain.model.Deck
import com.langsen.domain.model.CefrLevel
import com.langsen.presentation.decklist.DeckListViewModel
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckListScreen(
    onDeckClick: (Deck) -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: DeckListViewModel = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var deckToDelete by remember { mutableStateOf<Deck?>(null) }

    LaunchedEffect(state.importExportError, state.importExportSuccess) {
        val message = state.importExportError ?: state.importExportSuccess ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        viewModel.onImportExportMessageShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "My decks",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.onExport() },
                        enabled = !state.isImportExportBusy,
                        modifier = Modifier.clip(CircleShape)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Export decks")
                    }
                    TextButton(
                        onClick = { viewModel.onImport() },
                        enabled = !state.isImportExportBusy
                    ) {
                        Text("Import")
                    }
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.clip(CircleShape)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .height(56.dp)
                    .padding(horizontal = 8.dp)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.onShowCreateDialog() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Deck")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (state.isImportExportBusy) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.decks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        tonalElevation = 0.dp
                    ) {
                        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text("No decks yet", style = MaterialTheme.typography.headlineSmall)
                    Text("Tap + to create your first deck.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 72.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    HeaderSummaryCard(
                        title = "${state.decks.size} ${if (state.decks.size == 1) "deck" else "decks"}",
                        subtitle = "Choose a deck to review",
                        accent = MaterialTheme.colorScheme.primary
                    )
                }
                items(state.decks, key = { it.id }) { deck ->
                    DeckListItem(
                        deck = deck,
                        onClick = { onDeckClick(deck) },
                        onEdit = { viewModel.onShowEditDialog(deck) },
                        onDelete = { deckToDelete = deck }
                    )
                }
            }
        }
    }

    deckToDelete?.let { deck ->
        AlertDialog(
            onDismissRequest = { deckToDelete = null },
            title = { Text("Delete deck?") },
            text = { Text("\"${deck.name}\" and all its cards will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.onDeleteDeck(deck.id); deckToDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deckToDelete = null }) { Text("Cancel") } }
        )
    }

    if (state.showCreateDialog) {
        CreateDeckDialog(
            name = state.newDeckName,
            language = state.newDeckLanguage,
            level = state.newDeckLevel,
            onNameChange = viewModel::onNewDeckNameChanged,
            onLanguageChange = viewModel::onNewDeckLanguageChanged,
            onLevelChange = viewModel::onNewDeckLevelChanged,
            onConfirm = { viewModel.onCreateDeck() },
            onDismiss = { viewModel.onDismissCreateDialog() }
        )
    }

    state.deckToEdit?.let {
        EditDeckDialog(
            name = state.editDeckName,
            language = state.editDeckLanguage,
            level = state.editDeckLevel,
            onNameChange = viewModel::onEditDeckNameChanged,
            onLanguageChange = viewModel::onEditDeckLanguageChanged,
            onLevelChange = viewModel::onEditDeckLevelChanged,
            onConfirm = { viewModel.onUpdateDeck() },
            onDismiss = { viewModel.onDismissEditDialog() }
        )
    }
}

@Composable
private fun HeaderSummaryCard(title: String, subtitle: String, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = accent.copy(alpha = 0.10f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.labelLarge, color = accent)
                Text(text = subtitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accent.copy(alpha = 0.18f),
                tonalElevation = 0.dp
            ) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = accent)
                }
            }
        }
    }
}

@Composable
private fun DeckListItem(deck: Deck, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 0.dp,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = deck.name.take(2).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = deck.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${deck.targetLanguage} • ${deck.cefrLevel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit deck"
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun EditDeckDialog(
    name: String, language: String, level: String,
    onNameChange: (String) -> Unit, onLanguageChange: (String) -> Unit,
    onLevelChange: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    var levelExpanded by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Deck") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = onNameChange, label = { Text("Deck name") }, singleLine = true)
                OutlinedTextField(value = language, onValueChange = onLanguageChange, label = { Text("Target language") }, singleLine = true)
                CefrLevelDropdown(
                    level = level,
                    expanded = levelExpanded,
                    onExpandedChange = { levelExpanded = it },
                    onLevelChange = {
                        onLevelChange(it)
                        levelExpanded = false
                    }
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateDeckDialog(
    name: String, language: String, level: String,
    onNameChange: (String) -> Unit, onLanguageChange: (String) -> Unit,
    onLevelChange: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    var levelExpanded by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Deck") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = onNameChange, label = { Text("Deck name") }, singleLine = true)
                OutlinedTextField(value = language, onValueChange = onLanguageChange, label = { Text("Target language") }, singleLine = true)
                CefrLevelDropdown(
                    level = level,
                    expanded = levelExpanded,
                    onExpandedChange = { levelExpanded = it },
                    onLevelChange = {
                        onLevelChange(it)
                        levelExpanded = false
                    }
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CefrLevelDropdown(
    level: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onLevelChange: (String) -> Unit
) {
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange
    ) {
        OutlinedTextField(
            value = level,
            onValueChange = {},
            readOnly = true,
            label = { Text("CEFR Level") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            CefrLevel.levels.forEach { cefrLevel ->
                DropdownMenuItem(
                    text = { Text(cefrLevel) },
                    onClick = { onLevelChange(cefrLevel) }
                )
            }
        }
    }
}
