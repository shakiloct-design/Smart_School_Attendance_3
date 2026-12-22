package com.smartschool.attendance.ui.screens.classes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartschool.attendance.R
import com.smartschool.attendance.domain.model.SchoolClass
import com.smartschool.attendance.ui.components.SchoolTopBar

@Composable
fun ClassesScreen(
    onBack: () -> Unit,
    viewModel: ClassesViewModel = hiltViewModel()
) {
    val classes by viewModel.classes.collectAsState()
    val showArchived by viewModel.showArchived.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClass?>(null) }
    var deletingClass by remember { mutableStateOf<SchoolClass?>(null) }

    Scaffold(
        topBar = { SchoolTopBar(stringResource(R.string.menu_add_class), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                viewModel.clearError()
                showCreateDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.menu_add_class))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.show_archived), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = showArchived, onCheckedChange = viewModel::toggleShowArchived)
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(classes, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                val stateLabel = if (item.isArchived) "Archived" else "Active"
                                Text(
                                    text = "${item.studentCount} students · $stateLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    viewModel.clearError()
                                    editingClass = item
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { viewModel.setArchived(item.id, !item.isArchived) }) {
                                    Icon(
                                        imageVector = if (item.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                        contentDescription = stringResource(
                                            if (item.isArchived) R.string.unarchive else R.string.archive
                                        )
                                    )
                                }
                                IconButton(onClick = { deletingClass = item }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateDialog) {
        ClassNameDialog(
            title = stringResource(R.string.menu_add_class),
            initialValue = "",
            errorMessage = errorMessage,
            onDismiss = { showCreateDialog = false },
            onSave = { name -> viewModel.createClass(name) { showCreateDialog = false } }
        )
    }

    editingClass?.let { target ->
        ClassNameDialog(
            title = stringResource(R.string.edit),
            initialValue = target.name,
            errorMessage = errorMessage,
            onDismiss = { editingClass = null },
            onSave = { name -> viewModel.renameClass(target.id, name) { editingClass = null } }
        )
    }

    deletingClass?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingClass = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This permanently deletes ${target.name}, its enrolled students, encrypted photos, attendance records, and fee deposits.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteClass(target.id)
                    deletingClass = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingClass = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ClassNameDialog(
    title: String,
    initialValue: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.class_name_label)) },
                    singleLine = true,
                    isError = errorMessage != null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(text) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
