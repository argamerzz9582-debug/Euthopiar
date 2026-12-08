package com.cinemo.ui.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.cinemo.data.sync.supabase.AdminRoleVerifier
import com.cinemo.data.sync.supabase.AdminVerification
import com.cinemo.data.sync.supabase.SupabaseSyncManager
import kotlinx.coroutines.launch

private enum class AdminPanelSection { HOME, PLUGINS, CATALOG }

/** Email/password entry point for the protected plugin administration area. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    onBack: () -> Unit,
    onNavigateToRepo: (String) -> Unit,
    openGlobalCatalogAfterLogin: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncManager = remember { SupabaseSyncManager.getInstance(context) }
    val verifier = remember { AdminRoleVerifier.getInstance(context) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isAdminAuthenticated by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var section by remember {
        mutableStateOf(if (openGlobalCatalogAfterLogin) AdminPanelSection.CATALOG else AdminPanelSection.HOME)
    }

    // A successful email/password login from the app's opening auth screen establishes the
    // Supabase session used here; reuse it only after server-side role verification.
    LaunchedEffect(Unit) {
        when (verifier.verifyRole()) {
            AdminVerification.ADMIN -> isAdminAuthenticated = true
            AdminVerification.NON_ADMIN -> {
                syncManager.signOut()
                errorMessage = "This email account is not authorized for the admin panel."
            }
            AdminVerification.NO_SESSION -> Unit
            AdminVerification.UNVERIFIED -> {
                errorMessage = "Supabase could not verify the current session. Sign in again when online."
            }
        }
    }

    // Re-check if this destination is restored from the back stack; never trust saved UI state alone.
    LaunchedEffect(isAdminAuthenticated) {
        if (isAdminAuthenticated) {
            when (verifier.verifyRole()) {
                AdminVerification.ADMIN -> Unit
                AdminVerification.NON_ADMIN -> {
                    syncManager.signOut()
                    isAdminAuthenticated = false
                    errorMessage = "This email account is not authorized for the admin panel."
                }
                AdminVerification.NO_SESSION -> {
                    isAdminAuthenticated = false
                    errorMessage = "Sign in with an authorized email and password account."
                }
                AdminVerification.UNVERIFIED -> {
                    isAdminAuthenticated = false
                    errorMessage = "Supabase could not verify this account. Check your connection and sign in again."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAdminAuthenticated) "Cinemo Admin Panel" else "Admin Panel") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { insets ->
        if (!isAdminAuthenticated) {
            Column(
                modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Text("Admin sign-in", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text("Use the authorized Supabase email and password. Admin access is verified with Supabase before management controls appear.")
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = !isLoading) {
                            Icon(
                                if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = androidx.compose.ui.graphics.Color.White,
                        contentColor = androidx.compose.ui.graphics.Color(0xFF0B0B0F),
                        disabledContainerColor = androidx.compose.ui.graphics.Color(0xFF34343A),
                        disabledContentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading && email.contains('@') && password.length >= 6,
                    onClick = {
                        isLoading = true
                        errorMessage = null
                        scope.launch {
                            val authResult = syncManager.signInWithEmailPassword(
                                email = email.trim(),
                                password = password,
                                createAccount = false
                            )
                            isLoading = false
                            if (authResult.isFailure) {
                                errorMessage = authResult.exceptionOrNull()?.message ?: "Email/password sign-in failed."
                                return@launch
                            }
                            password = ""
                            when (verifier.verifyRole()) {
                                AdminVerification.ADMIN -> {
                                    isAdminAuthenticated = true
                                    errorMessage = null
                                }
                                AdminVerification.NON_ADMIN -> {
                                    syncManager.signOut()
                                    errorMessage = "This email account is not authorized for the admin panel."
                                }
                                AdminVerification.NO_SESSION -> errorMessage = "Sign-in did not create a valid session."
                                AdminVerification.UNVERIFIED -> errorMessage = "Supabase could not verify admin access. Check your connection and retry."
                            }
                        }
                    }
                ) {
                    if (isLoading) CircularProgressIndicator()
                    else {
                        Icon(Icons.Outlined.Lock, contentDescription = null)
                        Text("  Sign in")
                    }
                }
            }
        } else {
            when (section) {
                AdminPanelSection.HOME -> Column(
                    modifier = Modifier.fillMaxSize().padding(insets).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Admin access verified", style = MaterialTheme.typography.titleMedium)
                    AdminPanelAction(
                        title = "Plugins & Add-ons",
                        description = "Manage repositories, installed scrapers, and Stremio add-ons.",
                        icon = { Icon(Icons.Outlined.Extension, contentDescription = null) },
                        onClick = { section = AdminPanelSection.PLUGINS }
                    )
                    AdminPanelAction(
                        title = "Global Plugin Catalog",
                        description = "Publish, update, enable, or remove plugins for Cinemo users.",
                        icon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                        onClick = { section = AdminPanelSection.CATALOG }
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        scope.launch {
                            syncManager.signOut()
                            isAdminAuthenticated = false
                            section = AdminPanelSection.HOME
                            errorMessage = null
                        }
                    }) { Text("Sign out") }
                }
                AdminPanelSection.PLUGINS -> PluginsSettingsPage(
                    onBack = { section = AdminPanelSection.HOME },
                    onNavigateToRepo = onNavigateToRepo
                )
                AdminPanelSection.CATALOG -> AdminPluginPortalScreen(
                    onBack = { section = AdminPanelSection.HOME }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminPanelAction(
    title: String,
    description: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            icon()
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
