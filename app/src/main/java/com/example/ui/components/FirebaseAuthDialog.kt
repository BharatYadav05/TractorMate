package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.viewmodel.AppViewModel

enum class AuthDialogMode {
    SIGN_IN,
    SIGN_UP,
    FORGOT_PASSWORD
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirebaseAuthDialog(
    viewModel: AppViewModel,
    initialMode: AuthDialogMode = AuthDialogMode.SIGN_IN,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var currentMode by remember { mutableStateOf(initialMode) }

    // Form fields
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun validateEmail(text: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(text.trim()).matches()
    }

    Dialog(
        onDismissRequest = {
            if (!isLoading) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 24.dp)
                .testTag("firebase_auth_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Icon
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (currentMode) {
                            AuthDialogMode.SIGN_IN -> Icons.Default.Lock
                            AuthDialogMode.SIGN_UP -> Icons.Default.CloudSync
                            AuthDialogMode.FORGOT_PASSWORD -> Icons.Default.LockReset
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Title
                Text(
                    text = when (currentMode) {
                        AuthDialogMode.SIGN_IN -> "Welcome Back"
                        AuthDialogMode.SIGN_UP -> "Create Cloud Account"
                        AuthDialogMode.FORGOT_PASSWORD -> "Reset Password"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = when (currentMode) {
                        AuthDialogMode.SIGN_IN -> "Sign in to sync your tractor works & records to Firebase (tractormate-54881)"
                        AuthDialogMode.SIGN_UP -> "Create an account to securely store your data in your individual cloud storage"
                        AuthDialogMode.FORGOT_PASSWORD -> "Enter your registered email to receive a password reset link"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
                )

                // Mode Tabs
                if (currentMode != AuthDialogMode.FORGOT_PASSWORD) {
                    TabRow(
                        selectedTabIndex = if (currentMode == AuthDialogMode.SIGN_IN) 0 else 1,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Tab(
                            selected = currentMode == AuthDialogMode.SIGN_IN,
                            onClick = {
                                currentMode = AuthDialogMode.SIGN_IN
                                errorMessage = null
                            },
                            text = { Text("Sign In", fontWeight = FontWeight.SemiBold) }
                        )
                        Tab(
                            selected = currentMode == AuthDialogMode.SIGN_UP,
                            onClick = {
                                currentMode = AuthDialogMode.SIGN_UP
                                errorMessage = null
                            },
                            text = { Text("Register", fontWeight = FontWeight.SemiBold) }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Error Message Card
                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage ?: "",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Form Inputs
                if (currentMode == AuthDialogMode.SIGN_UP) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it
                            errorMessage = null
                        },
                        label = { Text("Full Name / Tractor Owner") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("auth_name_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = if (currentMode == AuthDialogMode.FORGOT_PASSWORD) ImeAction.Done else ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (currentMode != AuthDialogMode.FORGOT_PASSWORD) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (currentMode == AuthDialogMode.SIGN_UP) ImeAction.Next else ImeAction.Done
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (currentMode == AuthDialogMode.SIGN_UP) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                        },
                        label = { Text("Confirm Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    imageVector = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (confirmPasswordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (currentMode == AuthDialogMode.SIGN_IN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                currentMode = AuthDialogMode.FORGOT_PASSWORD
                                errorMessage = null
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                "Forgot Password?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Action Button
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        val trimmedEmail = email.trim()
                        if (!validateEmail(trimmedEmail)) {
                            errorMessage = "Please enter a valid email address."
                            return@Button
                        }

                        when (currentMode) {
                            AuthDialogMode.SIGN_IN -> {
                                if (password.isBlank()) {
                                    errorMessage = "Please enter your password."
                                    return@Button
                                }
                                isLoading = true
                                viewModel.signInWithFirebaseEmail(trimmedEmail, password) { result ->
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, "Signed in successfully! Cloud records synced.", Toast.LENGTH_SHORT).show()
                                        onSuccess()
                                        onDismiss()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to sign in. Please verify credentials."
                                    }
                                }
                            }
                            AuthDialogMode.SIGN_UP -> {
                                val trimmedName = displayName.trim()
                                if (trimmedName.isBlank()) {
                                    errorMessage = "Please enter your name."
                                    return@Button
                                }
                                if (password.length < 6) {
                                    errorMessage = "Password must be at least 6 characters."
                                    return@Button
                                }
                                if (password != confirmPassword) {
                                    errorMessage = "Passwords do not match."
                                    return@Button
                                }
                                isLoading = true
                                viewModel.signUpWithFirebaseEmail(trimmedEmail, password, trimmedName) { result ->
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, "Account created successfully! Cloud database ready.", Toast.LENGTH_SHORT).show()
                                        onSuccess()
                                        onDismiss()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to create account. Please try again."
                                    }
                                }
                            }
                            AuthDialogMode.FORGOT_PASSWORD -> {
                                isLoading = true
                                viewModel.sendFirebasePasswordReset(trimmedEmail) { result ->
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, "Password reset email sent. Please check your inbox.", Toast.LENGTH_LONG).show()
                                        currentMode = AuthDialogMode.SIGN_IN
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to send reset email."
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_submit_button"),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = when (currentMode) {
                                AuthDialogMode.SIGN_IN -> "Sign In"
                                AuthDialogMode.SIGN_UP -> "Create Account"
                                AuthDialogMode.FORGOT_PASSWORD -> "Send Reset Link"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }

                if (currentMode == AuthDialogMode.FORGOT_PASSWORD) {
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(
                        onClick = {
                            currentMode = AuthDialogMode.SIGN_IN
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back to Sign In")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Cancel / Close
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isLoading
                ) {
                    Text("Continue Offline / Close")
                }
            }
        }
    }
}
