package com.euthopiar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors

@Composable
fun EmailPasswordAuthDialog(
    isLoading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onSubmit: (email: String, password: String, createAccount: Boolean) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }

    val normalizedEmail = email.trim()
    val isEmailValid = normalizedEmail.contains('@') && normalizedEmail.substringAfter('@').contains('.')

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (createAccount) "Create your Cinemo account" else "Sign in with email") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12),
            ) {
                Text(
                    text = if (createAccount) {
                        "Use your email and password to sync your Cinemo account across devices."
                    } else {
                        "Sign in to sync your watchlist and continue watching across devices."
                    },
                    style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite72),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; onClearError() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email address") },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    singleLine = true,
                    enabled = !isLoading,
                    isError = email.isNotBlank() && !isEmailValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; onClearError() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = !isLoading) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                )
                if (createAccount && password.isNotEmpty() && password.length < 6) {
                    Text(
                        text = "Use at least 6 characters for your password.",
                        style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite54),
                    )
                }
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error,
                        style = AppGlassTypography.caption.copy(color = EuthopiarColors.DestructiveText),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(normalizedEmail, password, createAccount) },
                enabled = !isLoading && isEmailValid && password.length >= 6,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.iconM),
                        color = Color.White,
                        strokeWidth = Dimens.spacing2,
                    )
                } else {
                    Text(if (createAccount) "Create account" else "Sign in")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    createAccount = !createAccount
                    passwordVisible = false
                    onClearError()
                },
                enabled = !isLoading,
            ) {
                Text(if (createAccount) "Already have an account? Sign in" else "Create account")
            }
        },
    )
}
