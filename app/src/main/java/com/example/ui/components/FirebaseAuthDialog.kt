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
import androidx.compose.ui.graphics.Color
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.AppLanguage
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings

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
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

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
                // Top Row with Language Switcher Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (currentLanguage == AppLanguage.ENGLISH) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .clickable { viewModel.setLanguage(AppLanguage.ENGLISH) }
                                    .testTag("auth_lang_toggle_en")
                            ) {
                                Text(
                                    text = "EN",
                                    color = if (currentLanguage == AppLanguage.ENGLISH) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (currentLanguage == AppLanguage.HINDI) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .clickable { viewModel.setLanguage(AppLanguage.HINDI) }
                                    .testTag("auth_lang_toggle_hi")
                            ) {
                                Text(
                                    text = "हिन्दी",
                                    color = if (currentLanguage == AppLanguage.HINDI) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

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
                            AuthDialogMode.SIGN_UP -> Icons.Default.PersonAdd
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
                        AuthDialogMode.SIGN_IN -> S.welcomeBack
                        AuthDialogMode.SIGN_UP -> S.tabRegister
                        AuthDialogMode.FORGOT_PASSWORD -> S.resetPasswordTitle
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = when (currentMode) {
                        AuthDialogMode.SIGN_IN -> S.signInSubtitle
                        AuthDialogMode.SIGN_UP -> S.signUpSubtitle
                        AuthDialogMode.FORGOT_PASSWORD -> S.forgotPasswordSubtitle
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
                            text = { Text(S.tabSignIn, fontWeight = FontWeight.SemiBold) }
                        )
                        Tab(
                            selected = currentMode == AuthDialogMode.SIGN_UP,
                            onClick = {
                                currentMode = AuthDialogMode.SIGN_UP
                                errorMessage = null
                            },
                            text = { Text(S.tabRegister, fontWeight = FontWeight.SemiBold) }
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
                        label = { Text(S.fullNameOwner) },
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
                    label = { Text(S.emailAddress) },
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
                        label = { Text(S.password) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) S.hidePassword else S.showPassword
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
                        label = { Text(S.confirmPassword) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    imageVector = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (confirmPasswordVisible) S.hidePassword else S.showPassword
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
                                S.forgotPassword,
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
                            errorMessage = S.enterValidEmail
                            return@Button
                        }

                        when (currentMode) {
                            AuthDialogMode.SIGN_IN -> {
                                if (password.isBlank()) {
                                    errorMessage = S.enterPassword
                                    return@Button
                                }
                                isLoading = true
                                viewModel.signInWithFirebaseEmail(trimmedEmail, password) { result ->
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, S.signedInSuccess, Toast.LENGTH_SHORT).show()
                                        onSuccess()
                                        onDismiss()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: S.failedToSignIn
                                    }
                                }
                            }
                            AuthDialogMode.SIGN_UP -> {
                                val trimmedName = displayName.trim()
                                if (trimmedName.isBlank()) {
                                    errorMessage = S.enterYourName
                                    return@Button
                                }
                                if (password.length < 6) {
                                    errorMessage = S.passwordMinChars
                                    return@Button
                                }
                                if (password != confirmPassword) {
                                    errorMessage = S.passwordsDoNotMatch
                                    return@Button
                                }
                                isLoading = true
                                viewModel.signUpWithFirebaseEmail(trimmedEmail, password, trimmedName) { result ->
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, S.accountCreatedSuccess, Toast.LENGTH_SHORT).show()
                                        onSuccess()
                                        onDismiss()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: S.failedToCreateAccount
                                    }
                                }
                            }
                            AuthDialogMode.FORGOT_PASSWORD -> {
                                isLoading = true
                                viewModel.sendFirebasePasswordReset(trimmedEmail) { result ->
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, S.passwordResetSent, Toast.LENGTH_LONG).show()
                                        currentMode = AuthDialogMode.SIGN_IN
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: S.failedToSendResetEmail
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
                                AuthDialogMode.SIGN_IN -> S.tabSignIn
                                AuthDialogMode.SIGN_UP -> S.tabRegister
                                AuthDialogMode.FORGOT_PASSWORD -> S.sendResetLink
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
                        Text(S.backToSignIn)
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
                    Text(S.continueOfflineOrClose)
                }
            }
        }
    }
}
