package com.campusconnect.ui.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.ui.components.InfoPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountsScreen(
    uiState: AccountsUiState,
    @Suppress("UNUSED_PARAMETER") onSetSelectionMode: (AccountSelectionMode) -> Unit,
    onAddAccount: (String, String, String) -> Unit,
    onUpdateAccount: (Long, String, String, String?, Int) -> Unit,
    onSetEnabled: (Long, Boolean) -> Unit,
    onSetDefault: (Long) -> Unit,
    onMoveUp: (AuthenticationAccount) -> Unit,
    onMoveDown: (AuthenticationAccount) -> Unit,
    onDeleteAccount: (Long) -> Unit,
    onTestCredentials: (AuthenticationAccount) -> Unit,
    onClearMessages: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AuthenticationAccount?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Accounts", style = MaterialTheme.typography.headlineMedium)
                if (uiState.activeProfile != null) {
                    Button(onClick = { showAddDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add")
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            item {
                MessageBanner(text = err, isError = true, onDismiss = onClearMessages)
            }
        }

        uiState.testResultMessage?.let { msg ->
            item {
                MessageBanner(text = msg, isError = false, onDismiss = onClearMessages)
            }
        }

        if (uiState.accounts.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "No accounts added yet. Tap Add to save your Wi-Fi credentials.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
            }
        } else {
            itemsIndexed(uiState.accounts, key = { _, item -> item.id }) { index, account ->
                val isDefault = uiState.activeProfile?.defaultAccountId == account.id
                AccountCard(
                    account = account,
                    isDefault = isDefault,
                    canMoveUp = index > 0,
                    canMoveDown = index < uiState.accounts.lastIndex,
                    isTesting = uiState.isTestingAccount,
                    onSetDefault = { onSetDefault(account.id) },
                    onSetEnabled = { onSetEnabled(account.id, it) },
                    onMoveUp = { onMoveUp(account) },
                    onMoveDown = { onMoveDown(account) },
                    onEdit = { editingAccount = account },
                    onDelete = { onDeleteAccount(account.id) },
                    onTest = { onTestCredentials(account) }
                )
            }
        }
    }

    if (showAddDialog) {
        AccountEditorDialog(
            title = "Add Account",
            initialUsername = "",
            requirePassword = true,
            onDismiss = { showAddDialog = false },
            onSave = { user, pass ->
                onAddAccount(user, user, pass)
                showAddDialog = false
            }
        )
    }

    editingAccount?.let { account ->
        AccountEditorDialog(
            title = "Edit Account",
            initialUsername = account.username,
            requirePassword = false,
            onDismiss = { editingAccount = null },
            onSave = { user, pass ->
                onUpdateAccount(account.id, user, user, pass.takeIf { it.isNotEmpty() }, account.priority)
                editingAccount = null
            }
        )
    }
}

@Composable
private fun AccountCard(
    account: AuthenticationAccount,
    isDefault: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isTesting: Boolean,
    onSetDefault: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(account.displayName, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.width(8.dp))
                        InfoPill("#${account.priority}")
                        if (isDefault) {
                            Spacer(modifier = Modifier.width(6.dp))
                            InfoPill(
                                text = "Default",
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = account.username,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = account.isEnabled, onCheckedChange = onSetEnabled)
            }

            Spacer(modifier = Modifier.height(10.dp))

            val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
            val lastLoginText = account.lastSuccessAt?.let {
                dateFormat.format(Date(it))
            } ?: "Never"
            Text(
                text = "Last login: $lastLoginText • OK: ${account.successCount} • Fail: ${account.failureCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(onClick = onSetDefault) {
                        Icon(
                            imageVector = if (isDefault) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Set as default",
                            tint = if (isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                    }
                }
                OutlinedButton(onClick = onTest, enabled = !isTesting) {
                    Text(if (isTesting) "Testing..." else "Test")
                }
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    title: String,
    initialUsername: String,
    requirePassword: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    label = { Text(if (requirePassword) "Password" else "New Password (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(username, password) },
                enabled = username.isNotBlank() && (!requirePassword || password.isNotEmpty())
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MessageBanner(text: String, isError: Boolean, onDismiss: () -> Unit) {
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    }
}
