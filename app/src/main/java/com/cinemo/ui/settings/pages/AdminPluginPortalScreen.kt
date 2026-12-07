package com.cinemo.ui.settings.pages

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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cinemo.app.plugin.GlobalPluginCatalogRepository
import com.cinemo.app.plugin.GlobalPluginRecord
import com.cinemo.core.model.PluginManifest
import com.cinemo.data.sync.supabase.AdminRoleVerifier
import com.cinemo.data.sync.supabase.AdminVerification
import com.cinemo.data.sync.supabase.SupabaseSyncManager
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.parseToJsonElement

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPluginPortalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { GlobalPluginCatalogRepository.getInstance(context) }
    val verifier = remember { AdminRoleVerifier.getInstance(context) }
    val records by repository.records.collectAsState()
    var verified by remember { mutableStateOf<Boolean?>(null) }
    var verificationMessage by remember { mutableStateOf("Verifying access…") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var id by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1") }
    var siteUrl by remember { mutableStateOf("") }
    var downloadUrl by remember { mutableStateOf("") }
    var sha256 by remember { mutableStateOf("") }

    val verifyAccess: suspend () -> Unit = {
        when (verifier.verifyRole()) {
            AdminVerification.ADMIN -> {
                verified = true
                verificationMessage = "Verified admin access."
                repository.refreshOnResume()
            }
            AdminVerification.NON_ADMIN -> {
                verified = false
                verificationMessage = "This account is not an admin. The session has been signed out."
                SupabaseSyncManager.getInstance(context).signOut()
            }
            AdminVerification.NO_SESSION -> {
                verified = false
                verificationMessage = "Sign in with an email/password account before opening the admin portal."
            }
            AdminVerification.UNVERIFIED -> {
                verified = false
                verificationMessage = "Supabase could not verify this session. Check connectivity and retry; no role is assumed."
            }
        }
    }

    LaunchedEffect(Unit) { verifyAccess() }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cinemo Admin · Global plugins") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { insets ->
        when (verified) {
            null -> Column(Modifier.fillMaxSize().padding(insets), verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator(Modifier.padding(24.dp))
                Text("Server-verifying admin access…", Modifier.padding(horizontal = 24.dp))
            }
            false -> Column(Modifier.fillMaxSize().padding(insets).padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("Admin access denied", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(verificationMessage)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { scope.launch { verified = null; verifyAccess() } }) { Text("Retry verification") }
                    Button(onClick = onBack) { Text("Back") }
                }
            }
            true -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Publish or manage plugins for all Cinemo users. Supabase RLS remains the final authorization boundary.", Modifier.padding(top = 12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(id, { id = it }, Modifier.fillMaxWidth(), label = { Text("Plugin ID") }, singleLine = true)
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description") })
                    OutlinedTextField(version, { version = it }, Modifier.fillMaxWidth(), label = { Text("Version number") }, singleLine = true)
                    OutlinedTextField(siteUrl, { siteUrl = it }, Modifier.fillMaxWidth(), label = { Text("Website / repository URL") }, singleLine = true)
                    OutlinedTextField(downloadUrl, { downloadUrl = it }, Modifier.fillMaxWidth(), label = { Text("Plugin JavaScript HTTPS download URL") }, singleLine = true)
                    OutlinedTextField(sha256, { sha256 = it }, Modifier.fillMaxWidth(), label = { Text("Reviewed artifact SHA-256 (64 hex characters)") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            val pluginVersion = version.toIntOrNull()
                            val safeId = id.trim()
                            val plugin = if (pluginVersion != null && safeId.isNotBlank() && downloadUrl.startsWith("https://") && sha256.trim().matches(Regex("[0-9a-fA-F]{64}"))) {
                                PluginManifest(
                                    id = safeId,
                                    name = name.trim(),
                                    version = pluginVersion,
                                    versionName = version.trim(),
                                    author = "Cinemo Admin",
                                    siteUrl = siteUrl.trim(),
                                    description = description.trim(),
                                    className = "js:$safeId",
                                    downloadUrl = downloadUrl.trim(),
                                    sha256 = sha256.trim().lowercase(),
                                    isEnabled = true
                                )
                            } else null
                            val result = if (plugin == null) {
                                Result.failure(IllegalArgumentException("Use a valid ID, integer version, HTTPS download URL, and 64-character SHA-256."))
                            } else {
                                val manifest = Json.parseToJsonElement(Json.encodeToString(plugin))
                                repository.upsert(
                                    GlobalPluginRecord(
                                        id = plugin.id,
                                        name = plugin.name,
                                        description = plugin.description,
                                        version = plugin.versionName,
                                        manifest = manifest,
                                        enabled = true
                                    )
                                )
                            }
                            message = result.fold({ "Published ${plugin?.name}." }, { it.message ?: "Publish failed." })
                            if (result.isSuccess) {
                                id = ""; name = ""; description = ""; version = "1"; siteUrl = ""; downloadUrl = ""; sha256 = ""
                            }
                            busy = false
                        }
                    }) { Text(if (busy) "Saving…" else "Publish / update plugin") }
                    message?.let { Text(it, Modifier.padding(top = 8.dp)) }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Catalog records (${records.size})", style = MaterialTheme.typography.titleLarge)
                        Button(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                message = repository.refresh().fold({ "Catalog refreshed." }, { it.message ?: "Refresh failed." })
                                busy = false
                            }
                        }) { Text("Refresh") }
                    }
                }
                items(records, key = { it.id }) { record ->
                    CatalogRecordCard(
                        record = record,
                        busy = busy,
                        onEnabled = { enabled ->
                            scope.launch {
                                busy = true
                                message = repository.setEnabled(record.id, enabled).fold({ "Updated ${record.name}." }, { it.message ?: "Update failed." })
                                busy = false
                            }
                        },
                        onDelete = {
                            scope.launch {
                                busy = true
                                message = repository.delete(record.id).fold({ "Deleted ${record.name}." }, { it.message ?: "Delete failed." })
                                busy = false
                            }
                        }
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun CatalogRecordCard(
    record: GlobalPluginRecord,
    busy: Boolean,
    onEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(record.name, style = MaterialTheme.typography.titleMedium)
                    Text("${record.id} · v${record.version}", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = record.enabled, onCheckedChange = onEnabled, enabled = !busy)
                IconButton(onClick = onDelete, enabled = !busy) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${record.name}")
                }
            }
            if (record.description.isNotBlank()) Text(record.description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
