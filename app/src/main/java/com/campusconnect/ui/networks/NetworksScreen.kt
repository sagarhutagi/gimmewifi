package com.campusconnect.ui.networks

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.ui.components.InfoPill
import com.campusconnect.ui.components.SectionHeader

@Composable
fun NetworksScreen(
    uiState: NetworksUiState,
    onCreateProfile: (String) -> Unit,
    onRenameProfile: (Long, String) -> Unit,
    onToggleProfileEnabled: (Long, Boolean) -> Unit,
    onSelectActiveProfile: (Long) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onAddSsid: (String) -> Unit,
    onToggleSsidEnabled: (Long, Boolean) -> Unit,
    onRemoveSsid: (Long) -> Unit,
    onSavePortal: (
        portalUrl: String,
        loginUrl: String,
        httpMethod: PortalHttpMethod,
        usernameSelector: String,
        passwordSelector: String,
        submitSelector: String,
        allowedRedirectHosts: String,
        timeoutSeconds: Int,
        allowHttpCleartext: Boolean,
        isUserApproved: Boolean
    ) -> Unit,
    onTestPortal: () -> Unit,
    onClearMessages: () -> Unit
) {
    var showCreateProfileDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showDeleteProfileConfirm by remember { mutableStateOf(false) }
    var showAddSsidDialog by remember { mutableStateOf(false) }
    var showPortalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Networks", style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = { showCreateProfileDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Profile")
                }
            }
        }

        uiState.errorMessage?.let { err ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearMessages) { Text("Dismiss") }
                    }
                }
            }
        }

        uiState.portalTestStatus?.let { msg ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearMessages) { Text("OK") }
                    }
                }
            }
        }

        if (uiState.profiles.size > 1) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.profiles.forEach { profile ->
                        FilterChip(
                            selected = profile.id == uiState.activeProfile?.id,
                            onClick = { onSelectActiveProfile(profile.id) },
                            label = { Text(profile.name) }
                        )
                    }
                }
            }
        }

        item {
            val active = uiState.activeProfile
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (active == null) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("No College Profile", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Create a college profile to group all campus Wi-Fi SSIDs under one shared captive portal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { showCreateProfileDialog = true }) {
                            Text("Create College Profile")
                        }
                    }
                } else {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(active.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${uiState.registeredNetworks.size} registered SSID(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { showEditProfileDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename profile")
                                }
                                IconButton(onClick = { showDeleteProfileConfirm = true }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete profile")
                                }
                                Switch(
                                    checked = active.isEnabled,
                                    onCheckedChange = { onToggleProfileEnabled(active.id, it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.activeProfile != null) {
            if (uiState.connectedSsid != null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Connected Wi-Fi", style = MaterialTheme.typography.labelSmall)
                                Text(uiState.connectedSsid, style = MaterialTheme.typography.titleSmall)
                                uiState.connectedBssid?.let {
                                    InfoPill(text = "BSSID $it", modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            if (!uiState.isConnectedSsidRegistered) {
                                Button(onClick = { onAddSsid(uiState.connectedSsid) }) {
                                    Text("Add SSID")
                                }
                            } else {
                                InfoPill("Registered")
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Shared Captive Portal",
                    action = {
                        Row {
                            TextButton(onClick = onTestPortal) { Text("Test") }
                            TextButton(onClick = { showPortalDialog = true }) {
                                Text(if (uiState.portalConfig == null) "Configure" else "Edit")
                            }
                        }
                    }
                )
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.portalConfig?.portalUrl ?: "Not configured",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = uiState.portalConfig?.let {
                                    "Mode: ${it.httpMethod.name} • Timeout: ${it.timeoutSeconds}s"
                                } ?: "Configure once to authenticate across all campus SSIDs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Registered SSIDs",
                    action = {
                        TextButton(onClick = { showAddSsidDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add SSID")
                        }
                    }
                )
            }

            if (uiState.registeredNetworks.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "No SSIDs added yet. Tap Add SSID or connect to your campus Wi-Fi to detect it automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.registeredNetworks, key = { it.id }) { network ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = if (network.ssid == uiState.connectedSsid) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(network.ssid, style = MaterialTheme.typography.titleSmall)
                                    network.lastBssid?.let {
                                        Text(
                                            text = "Last AP: $it",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = network.isEnabled,
                                    onCheckedChange = { onToggleSsidEnabled(network.id, it) }
                                )
                                IconButton(onClick = { onRemoveSsid(network.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove SSID")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateProfileDialog) {
        SingleInputDialog(
            title = "Create College Profile",
            label = "College Name",
            initialValue = "",
            onDismiss = { showCreateProfileDialog = false },
            onConfirm = {
                onCreateProfile(it)
                showCreateProfileDialog = false
            }
        )
    }

    if (showEditProfileDialog && uiState.activeProfile != null) {
        SingleInputDialog(
            title = "Rename College Profile",
            label = "College Name",
            initialValue = uiState.activeProfile.name,
            onDismiss = { showEditProfileDialog = false },
            onConfirm = {
                onRenameProfile(uiState.activeProfile.id, it)
                showEditProfileDialog = false
            }
        )
    }

    if (showDeleteProfileConfirm && uiState.activeProfile != null) {
        AlertDialog(
            onDismissRequest = { showDeleteProfileConfirm = false },
            title = { Text("Delete ${uiState.activeProfile.name}?") },
            text = { Text("This removes its registered SSIDs and encrypted accounts.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProfile(uiState.activeProfile.id)
                    showDeleteProfileConfirm = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteProfileConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddSsidDialog) {
        SingleInputDialog(
            title = "Add Wi-Fi SSID",
            label = "Network SSID",
            initialValue = uiState.connectedSsid.orEmpty(),
            onDismiss = { showAddSsidDialog = false },
            onConfirm = {
                onAddSsid(it)
                showAddSsidDialog = false
            }
        )
    }

    if (showPortalDialog) {
        PortalConfigDialog(
            initial = uiState.portalConfig,
            onDismiss = { showPortalDialog = false },
            onSave = { url, login, method, userSel, passSel, subSel, hosts, timeout, cleartext, approved ->
                onSavePortal(url, login, method, userSel, passSel, subSel, hosts, timeout, cleartext, approved)
                showPortalDialog = false
            }
        )
    }
}

@Composable
private fun SingleInputDialog(
    title: String,
    label: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PortalConfigDialog(
    initial: PortalConfiguration?,
    onDismiss: () -> Unit,
    onSave: (
        portalUrl: String,
        loginUrl: String,
        httpMethod: PortalHttpMethod,
        usernameSelector: String,
        passwordSelector: String,
        submitSelector: String,
        allowedRedirectHosts: String,
        timeoutSeconds: Int,
        allowHttpCleartext: Boolean,
        isUserApproved: Boolean
    ) -> Unit
) {
    var portalUrl by remember { mutableStateOf(initial?.portalUrl.orEmpty()) }
    var loginUrl by remember { mutableStateOf(initial?.loginUrl.orEmpty()) }
    var method by remember { mutableStateOf(initial?.httpMethod ?: PortalHttpMethod.WEBVIEW_AUTO) }
    var usernameSel by remember { mutableStateOf(initial?.usernameFieldIdentifier ?: "username") }
    var passwordSel by remember { mutableStateOf(initial?.passwordFieldIdentifier ?: "password") }
    var submitSel by remember { mutableStateOf(initial?.submitButtonIdentifier.orEmpty()) }
    var redirectHosts by remember {
        mutableStateOf(initial?.allowedRedirectHosts?.joinToString(", ").orEmpty())
    }
    var timeoutStr by remember { mutableStateOf((initial?.timeoutSeconds ?: 25).toString()) }
    var allowCleartext by remember { mutableStateOf(initial?.allowHttpCleartext ?: false) }
    var userApproved by remember { mutableStateOf(initial?.isUserApproved ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shared Portal Configuration") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    OutlinedTextField(
                        value = portalUrl,
                        onValueChange = { portalUrl = it },
                        label = { Text("Portal URL (e.g. https://portal.college.edu)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = loginUrl,
                        onValueChange = { loginUrl = it },
                        label = { Text("Login URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PortalHttpMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.name.replace("_", " ")) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = usernameSel,
                        onValueChange = { usernameSel = it },
                        label = { Text("Username Field (name/id/CSS)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = passwordSel,
                        onValueChange = { passwordSel = it },
                        label = { Text("Password Field (name/id/CSS)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = submitSel,
                        onValueChange = { submitSel = it },
                        label = { Text("Submit Selector (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = redirectHosts,
                        onValueChange = { redirectHosts = it },
                        label = { Text("Allowed Redirect Hosts (comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = timeoutStr,
                        onValueChange = { timeoutStr = it.filter(Char::isDigit) },
                        label = { Text("Timeout (seconds)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allowCleartext, onCheckedChange = { allowCleartext = it })
                        Text("Allow HTTP portal (if HTTPS unavailable)", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = userApproved, onCheckedChange = { userApproved = it })
                        Text("Approve script automation on this portal", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        portalUrl,
                        loginUrl,
                        method,
                        usernameSel,
                        passwordSel,
                        submitSel,
                        redirectHosts,
                        timeoutStr.toIntOrNull() ?: 25,
                        allowCleartext,
                        userApproved
                    )
                },
                enabled = portalUrl.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
