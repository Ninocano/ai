package com.example.feature.memory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.memory.MemoryEngine
import com.example.core.memory.MemoryItem
import com.example.core.memory.MemorySearch
import com.example.core.memory.MemoryType
import com.example.ui.theme.CapkidiBackground
import com.example.ui.theme.CapkidiCoralError
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiEmerald
import com.example.ui.theme.CapkidiIndigo
import com.example.ui.theme.CapkidiSurface
import com.example.ui.theme.CapkidiSurfaceBorder
import com.example.ui.theme.CapkidiSurfaceElevated
import com.example.ui.theme.CapkidiTextMuted
import com.example.ui.theme.CapkidiTextPrimary
import com.example.ui.theme.CapkidiTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryManagementScreen(
    memoryEngine: MemoryEngine,
    memorySearch: MemorySearch,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val scope = rememberCoroutineScope()
    val allMemories by memoryEngine.observeActiveMemories().collectAsState(initial = emptyList())
    val summaries by memoryEngine.observeRecentSummaries(5).collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<MemoryItem>?>(null) }

    var inputType by remember { mutableStateOf(MemoryType.USER_PREFERENCE) }
    var inputKey by remember { mutableStateOf("response_style") }
    var inputValue by remember { mutableStateOf("Gue suka jawaban singkat") }
    var statusMessage by remember { mutableStateOf("Ready • 100% Local Room SQLite Storage") }

    var editingItem by remember { mutableStateOf<MemoryItem?>(null) }
    var editValueText by remember { mutableStateOf("") }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val displayedMemories = searchResults ?: allMemories
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.getDefault()) }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            containerColor = CapkidiSurfaceElevated,
            titleContentColor = CapkidiTextPrimary,
            textContentColor = CapkidiTextSecondary,
            title = {
                Text(
                    text = "Clear All Memory?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin menghapus semua memory lokal (${allMemories.size} item) secara permanen?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            memoryEngine.clearAllMemories()
                            searchResults = null
                            statusMessage = "All local memories and summaries cleared."
                        }
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CapkidiCoralError,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("memory_confirm_clear_all_button")
                ) {
                    Text("CLEAR ALL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Batal", color = CapkidiTextSecondary)
                }
            }
        )
    }

    editingItem?.let { target ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = CapkidiSurfaceElevated,
            titleContentColor = CapkidiTextPrimary,
            textContentColor = CapkidiTextSecondary,
            title = {
                Text(
                    text = "Edit Memory (${target.key})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Type: ${target.type.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CapkidiCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editValueText,
                        onValueChange = { editValueText = it },
                        label = { Text("Memory Value") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_edit_value_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CapkidiCyan,
                            unfocusedBorderColor = CapkidiSurfaceBorder,
                            focusedTextColor = CapkidiTextPrimary,
                            unfocusedTextColor = CapkidiTextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val outcome = memoryEngine.update(
                                id = target.id,
                                newKey = target.key,
                                newValue = editValueText,
                                newType = target.type
                            )
                            statusMessage = if (outcome.success && outcome.item != null) {
                                "Updated memory '${target.key}' = '${outcome.item.value}'"
                            } else {
                                outcome.userMessage
                            }
                            searchResults = null
                        }
                        editingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CapkidiCyan,
                        contentColor = Color(0xFF04131D)
                    ),
                    modifier = Modifier.testTag("memory_save_edit_button")
                ) {
                    Text("UPDATE")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Batal", color = CapkidiTextSecondary)
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Manage Memory & Test",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "STEP 6 Local Room Memory • ${allMemories.size} items stored",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("memory_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = CapkidiTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CapkidiBackground)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // STATUS & CONSENT CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (memoryEngine.isMemoryEnabled()) CapkidiCyan.copy(alpha = 0.5f) else CapkidiCoralError
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Memory,
                                    contentDescription = null,
                                    tint = if (memoryEngine.isMemoryEnabled()) CapkidiCyan else CapkidiCoralError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (memoryEngine.isMemoryEnabled()) {
                                        "MEMORY CONSENT: ON"
                                    } else {
                                        "MEMORY CONSENT: OFF (New memory disabled)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (memoryEngine.isMemoryEnabled()) CapkidiEmerald else CapkidiCoralError,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val next = !memoryEngine.isMemoryEnabled()
                                    memoryEngine.setMemoryEnabled(next)
                                    statusMessage = if (next) {
                                        "Memory Consent ON • New memories enabled"
                                    } else {
                                        "Memory Consent OFF • New memories blocked"
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("memory_toggle_consent_button")
                            ) {
                                Text(
                                    text = if (memoryEngine.isMemoryEnabled()) "Turn OFF" else "Turn ON",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CapkidiCyan
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextSecondary,
                            modifier = Modifier.testTag("memory_status_text")
                        )
                    }
                }
            }

            // ADD / SAVE MEMORY TEST CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SAVE / UPDATE MEMORY",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Type selector row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                MemoryType.USER_PREFERENCE,
                                MemoryType.USER_FACT,
                                MemoryType.IMPORTANT_CONTEXT,
                                MemoryType.TASK
                            ).forEach { type ->
                                val selected = inputType == type
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { inputType = type }
                                        .testTag("memory_type_chip_${type.name}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CapkidiCyan.copy(alpha = 0.2f) else CapkidiSurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CapkidiCyan else CapkidiSurfaceBorder
                                    )
                                ) {
                                    Text(
                                        text = type.name.substringAfter("USER_").take(8),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) CapkidiCyan else CapkidiTextSecondary,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = inputKey,
                            onValueChange = { inputKey = it },
                            label = { Text("Memory Key (e.g., location, response_style)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("memory_key_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CapkidiCyan,
                                unfocusedBorderColor = CapkidiSurfaceBorder,
                                focusedTextColor = CapkidiTextPrimary,
                                unfocusedTextColor = CapkidiTextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = inputValue,
                            onValueChange = { inputValue = it },
                            label = { Text("Memory Value (e.g., Jakarta, Gue suka jawaban singkat)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("memory_value_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CapkidiCyan,
                                unfocusedBorderColor = CapkidiSurfaceBorder,
                                focusedTextColor = CapkidiTextPrimary,
                                unfocusedTextColor = CapkidiTextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        if (!memoryEngine.isMemoryEnabled()) {
                                            statusMessage = "MEMORY_DISABLED: Fitur Memory sedang OFF. Memory baru tidak disimpan."
                                            return@launch
                                        }
                                        val outcome = memoryEngine.save(
                                            type = inputType,
                                            key = inputKey,
                                            value = inputValue,
                                            importance = 4,
                                            source = "memory_test_console"
                                        )
                                        val savedItem = outcome.item
                                        statusMessage = if (outcome.success && savedItem != null) {
                                            "Saved ${savedItem.type.name}: ${savedItem.key} = ${savedItem.value}"
                                        } else {
                                            outcome.userMessage
                                        }
                                        searchResults = null
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("memory_save_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SAVE", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    inputType = MemoryType.USER_FACT
                                    inputKey = "location"
                                    inputValue = "Jakarta"
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiIndigo)
                            ) {
                                Text("Preset: Jakarta", color = CapkidiIndigo)
                            }
                        }
                    }
                }
            }

            // SEARCH & CLEAR ALL CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SEARCH & MANAGE LOCAL MEMORIES",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("Search key or value...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("memory_search_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CapkidiCyan,
                                    unfocusedBorderColor = CapkidiSurfaceBorder,
                                    focusedTextColor = CapkidiTextPrimary,
                                    unfocusedTextColor = CapkidiTextPrimary
                                )
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        val outcome = memorySearch.search(searchQuery)
                                        searchResults = outcome.items
                                        statusMessage = "Search '$searchQuery' returned ${outcome.items.size} item(s)."
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiIndigo,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("memory_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search Memory",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SEARCH")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    searchQuery = ""
                                    searchResults = null
                                    statusMessage = "Showing all ${allMemories.size} active local memories."
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f))
                            ) {
                                Text("Show All (${allMemories.size})", color = CapkidiCyan)
                            }

                            Button(
                                onClick = { showClearAllDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("memory_clear_all_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCoralError,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CLEAR ALL")
                            }
                        }
                    }
                }
            }

            // MEMORY ITEMS LIST
            if (displayedMemories.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Belum ada memory lokal yang tersimpan.",
                                style = MaterialTheme.typography.titleMedium,
                                color = CapkidiTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Gunakan form di atas atau katakan kepada Capkidi: \"Simpan bahwa gue suka jawaban singkat.\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiTextSecondary
                            )
                        }
                    }
                }
            } else {
                items(displayedMemories, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_item_card_${item.key}"),
                        shape = RoundedCornerShape(18.dp),
                        color = CapkidiSurfaceElevated,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.type.name} • Importance ${item.importance}/5",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CapkidiCyan
                                    )
                                    Text(
                                        text = item.key,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CapkidiTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingItem = item
                                            editValueText = item.value
                                        },
                                        modifier = Modifier.testTag("memory_edit_btn_${item.key}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit Memory",
                                            tint = CapkidiCyan
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                memoryEngine.delete(item.id)
                                                searchResults = searchResults?.filterNot { it.id == item.id }
                                                statusMessage = "Deleted memory '${item.key}'"
                                            }
                                        },
                                        modifier = Modifier.testTag("memory_delete_btn_${item.key}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete Memory",
                                            tint = CapkidiCoralError
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.value,
                                style = MaterialTheme.typography.bodyLarge,
                                color = CapkidiTextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Updated: ${dateFormat.format(Date(item.updatedAt))} • Source: ${item.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CapkidiTextMuted
                            )
                        }
                    }
                }
            }

            // CONVERSATION SUMMARIES SECTION
            if (summaries.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiIndigo.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "RECENT CONVERSATION SUMMARIES (${summaries.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiIndigo
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            summaries.forEach { summary ->
                                Text(
                                    text = "• ${summary.toFormattedSummaryText()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiTextSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
