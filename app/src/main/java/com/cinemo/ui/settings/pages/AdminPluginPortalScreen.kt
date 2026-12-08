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
import androidx.compose.material3.ButtonDefaults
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
import com.cinemo.data.sync.supabase.AdminRoleVerifier
import com.cinemo.data.sync.supabase.AdminVerification
import com.cinemo.data.sync.supabase.SupabaseSyncManager
import kotlinx.coroutines.launch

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
    var manifestUrl by remember { mutableStateOf("") }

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
                    val actionColors = ButtonDefaults.buttonColors(
                        containerColor = androidx.compose.ui.graphics.Color.White,
                        contentColor = androidx.compose.ui.graphics.Color(0xFF0B0B0F),
                        disabledContainerColor = androidx.compose.ui.graphics.Color(0xFF34343A),
                        disabledContentColor = androidx.compose.ui.graphics.Color.White
                    )
                    Button(colors = actionColors, onClick = { scope.launch { verified = null; verifyAccess() } }) {
                        Text("Retry verification")
                    }
                    Button(colors = actionColors, onClick = onBack) { Text("Back") }
                }
            }
            true -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Paste the same Cinemo plugin repository manifest (.json) you add in Plugins & Add-ons, or a direct HTTPS plugin script (.js) URL. Cinemo checks each script and creates its SHA-256 automatically.", Modifier.padding(top = 12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = manifestUrl,
                        onValueChange = { manifestUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Manifest URL (.json) or plugin URL (.js)") },
                        placeholder = { Text("https://example.com/manifest.json") },
                        singleLine = true,
                        enabled = !busy
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(
                            containerColor = androidx.compose.ui.graphics.Color.White,
                            contentColor = androidx.compose.ui.graphics.Color(0xFF0B0B0F),
                            disabledContainerColor = androidx.compose.ui.graphics.Color(0xFF34343A),
                            disabledContentColor = androidx.compose.ui.graphics.Color.White
                        ),
                        enabled = !busy && manifestUrl.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                val result = repository.publishRepositoryManifest(manifestUrl)
                                message = result.fold(
                                    { count -> "Published $count plugin${if (count == 1) "" else "s"} to the global catalog." },
                                    { it.message ?: "Import failed." }
                                )
                                if (result.isSuccess) manifestUrl = ""
                                busy = false
                            }
                        }
                    ) {
                        if (busy) CircularProgressIndicator()
                        else Text("Import & publish")
                    }
                    message?.let { Text(it, Modifier.padding(top = 8.dp)) }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Catalog records (${records.size})", style = MaterialTheme.typography.titleLarge)
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = androidx.compose.ui.graphics.Color.White,
                                contentColor = androidx.compose.ui.graphics.Color(0xFF0B0B0F),
                                disabledContainerColor = androidx.compose.ui.graphics.Color(0xFF34343A),
                                disabledContentColor = androidx.compose.ui.graphics.Color.White
                            ),
                            enabled = !busy,
                            onClick = {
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
