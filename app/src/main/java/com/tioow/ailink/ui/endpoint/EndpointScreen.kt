package com.tioow.ailink.ui.endpoint

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tioow.ailink.data.db.CachedModelEntity
import com.tioow.ailink.data.db.EndpointEntity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndpointScreen(
    viewModel: EndpointViewModel,
    modifier: Modifier = Modifier
) {
    val endpoints by viewModel.endpoints.collectAsState()
    val activeEndpoint by viewModel.activeEndpoint.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedEndpointId by remember { mutableStateOf<Long?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(error) {
        error?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.clearError()
        }
    }

    if (selectedEndpointId != null) {
        val endpoint = endpoints.find { it.id == selectedEndpointId }
        if (endpoint != null) {
            EndpointDetailScreen(
                endpoint = endpoint,
                viewModel = viewModel,
                isActive = endpoint.id == activeEndpoint?.id,
                onBack = { selectedEndpointId = null }
            )
            return
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Endpoints") },
                actions = {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .padding(end = 8.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Endpoint")
            }
        },
        modifier = modifier
    ) { padding ->
        if (endpoints.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Cloud,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("No endpoints configured", style = MaterialTheme.typography.titleMedium)
                    Text("Tap + to add your first endpoint", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(endpoints) { endpoint ->
                    EndpointCard(
                        endpoint = endpoint,
                        isActive = endpoint.id == activeEndpoint?.id,
                        onClick = { selectedEndpointId = endpoint.id },
                        onSetActive = { viewModel.setActive(endpoint.id) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddEndpointDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, url, user, pass ->
                viewModel.addEndpoint(name, url, user, pass)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun EndpointCard(
    endpoint: EndpointEntity,
    isActive: Boolean,
    onClick: () -> Unit,
    onSetActive: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = if (isActive) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        endpoint.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isActive) {
                        Spacer(Modifier.width(8.dp))
                        Badge { Text("Active") }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    endpoint.baseUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (endpoint.lastSyncTime > 0) {
                    Text(
                        "Last sync: ${formatTime(endpoint.lastSyncTime)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!isActive) {
                TextButton(onClick = onSetActive) {
                    Text("Use")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EndpointDetailScreen(
    endpoint: EndpointEntity,
    viewModel: EndpointViewModel,
    isActive: Boolean,
    onBack: () -> Unit
) {
    val models by viewModel.filteredModels.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val searchQuery by viewModel.modelSearchQuery.collectAsState()
    val sortOption by viewModel.modelSortOption.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val password = remember { viewModel.getPassword(endpoint.id) }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(endpoint.id) {
        viewModel.loadModelsForEndpoint(endpoint.id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(endpoint.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Endpoint info card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Endpoint Details", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        DetailRow("URL", endpoint.baseUrl)
                        DetailRow("Username", endpoint.username)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Password: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (showPassword) password ?: "N/A" else "••••••••",
                                style = MaterialTheme.typography.bodySmall
                            )
                            IconButton(onClick = { showPassword = !showPassword }, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (endpoint.lastSyncTime > 0) {
                            DetailRow("Last Sync", formatTime(endpoint.lastSyncTime))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isActive) {
                                Button(onClick = { viewModel.setActive(endpoint.id) }) {
                                    Text("Set Active")
                                }
                            } else {
                                OutlinedButton(onClick = {}, enabled = false) {
                                    Text("Active")
                                }
                            }
                            OutlinedButton(
                                onClick = { viewModel.refreshModels(endpoint) },
                                enabled = !isLoading
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text("Refresh Models")
                            }
                        }
                    }
                }
            }

            // Model search and sort
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setModelSearchQuery(it) },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Search models...") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setModelSearchQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.Sort, contentDescription = "Sort")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            ModelSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            when (option) {
                                                ModelSortOption.NAME -> "Name"
                                                ModelSortOption.CONTEXT_WINDOW -> "Context Window"
                                                ModelSortOption.FAMILY -> "Family"
                                            }
                                        )
                                    },
                                    onClick = {
                                        viewModel.setModelSortOption(option)
                                        showSortMenu = false
                                    },
                                    trailingIcon = {
                                        if (sortOption == option) {
                                            Icon(Icons.Default.Check, contentDescription = null)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "${models.size} model(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Model list
            items(models) { model ->
                ModelCard(model = model)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Endpoint") },
            text = { Text("Delete \"${endpoint.name}\"? This will also remove all cached models for this endpoint.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteEndpoint(endpoint)
                        showDeleteConfirm = false
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            "$label: ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ModelCard(model: CachedModelEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(model.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                model.modelId,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (model.vendor.isNotEmpty()) {
                    InfoChip("Vendor: ${model.vendor}")
                }
                if (model.contextWindow > 0) {
                    InfoChip("Context: ${formatTokens(model.contextWindow)}")
                }
                if (model.maxOutputTokens > 0) {
                    InfoChip("Output: ${formatTokens(model.maxOutputTokens)}")
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (model.supportsVision) FeatureBadge("Vision")
                if (model.supportsStreaming) FeatureBadge("Streaming")
                if (model.supportsToolCalls) FeatureBadge("Tools")
            }
            if (model.supportedEndpoints.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "APIs: ${model.supportedEndpoints}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InfoChip(text: String) {
    Text(text, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun FeatureBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}

@Composable
private fun AddEndpointDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, username: String, password: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Endpoint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("e.g., Company Cluster") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Base URL") },
                    placeholder = { Text("https://api.example.com/v1") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name.trim(), url.trim(), username.trim(), password) },
                enabled = name.isNotBlank() && url.isNotBlank() && username.isNotBlank() && password.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatTokens(tokens: Int): String {
    return when {
        tokens >= 1_000_000 -> "${tokens / 1_000_000}M"
        tokens >= 1_000 -> "${tokens / 1_000}k"
        else -> "$tokens"
    }
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
