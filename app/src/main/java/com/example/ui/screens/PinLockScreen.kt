package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.LocalAppStrings

fun launchBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            super.onAuthenticationError(errorCode, errString)
            onError(errString.toString())
        }

        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            onSuccess()
        }

        override fun onAuthenticationFailed() {
            super.onAuthenticationFailed()
        }
    }

    val biometricPrompt = BiometricPrompt(activity, executor, callback)

    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle("App PIN Recovery")
        .setSubtitle("Authenticate using your device security to reset your PIN")
        .setAllowedAuthenticators(
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or 
            androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        .build()

    try {
        biometricPrompt.authenticate(promptInfo)
    } catch (e: Exception) {
        onError(e.message ?: "Authentication failed to start")
    }
}

@Composable
fun RecoverPinResetDialog(
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val S = LocalAppStrings.current
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    val confirmPinFocusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(S.createNewAppPinHeading, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = S.createNewAppPinSubtitle,
                    fontSize = 14.sp,
                    color = Color.Gray
                )

                OutlinedTextField(
                    value = newPin,
                    onValueChange = { input ->
                        if (input.length <= 4 && input.all { it.isDigit() }) {
                            newPin = input
                            errorMsg = ""
                            if (input.length == 4) {
                                confirmPinFocusRequester.requestFocus()
                            }
                        }
                    },
                    label = { Text(S.newPin) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("recovery_new_pin_input")
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { input ->
                        if (input.length <= 4 && input.all { it.isDigit() }) {
                            confirmPin = input
                            errorMsg = ""
                        }
                    },
                    label = { Text(S.confirmPin) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().focusRequester(confirmPinFocusRequester).testTag("recovery_confirm_pin_input")
                )

                if (errorMsg.isNotEmpty()) {
                    Text(
                        text = errorMsg,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length != 4) {
                        errorMsg = S.pinMustBe4Digits
                    } else if (newPin != confirmPin) {
                        errorMsg = S.pinsDoNotMatch
                    } else {
                        onSuccess(newPin)
                    }
                },
                modifier = Modifier.testTag("recovery_confirm_btn")
            ) {
                Text(S.savePin)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("recovery_cancel_btn")
            ) {
                Text(S.cancel)
            }
        }
    )
}

@Composable
fun NoDeviceSecurityDialog(
    onDismiss: () -> Unit
) {
    val S = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Text(
                S.deviceSecurityRequiredHeading, 
                fontWeight = FontWeight.Bold, 
                color = MaterialTheme.colorScheme.error
            ) 
        },
        text = {
            Text(
                S.deviceSecurityRequiredMessage,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("no_security_ok_btn")
            ) {
                Text(S.ok)
            }
        }
    )
}

// ---------------- PIN LOCK SCREEN ----------------
@Composable
fun PinLockScreen(viewModel: AppViewModel, navController: NavController) {
    val S = LocalAppStrings.current
    val correctPin = viewModel.getSecurityPin()
    var enteredPin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    val context = LocalContext.current

    BackHandler {
        (context as? android.app.Activity)?.finish()
    }

    var showNoSecurityDialog by remember { mutableStateOf(false) }
    var showResetPinDialog by remember { mutableStateOf(false) }

    if (showNoSecurityDialog) {
        NoDeviceSecurityDialog(onDismiss = { showNoSecurityDialog = false })
    }

    if (showResetPinDialog) {
        RecoverPinResetDialog(
            onDismiss = { showResetPinDialog = false },
            onSuccess = { newPin ->
                viewModel.setSecurityPin(newPin)
                showResetPinDialog = false
                Toast.makeText(context, "App PIN reset successfully!", Toast.LENGTH_SHORT).show()
                navController.navigate(Routes.MAIN_APP) {
                    popUpTo(Routes.PIN_LOCK) { inclusive = true }
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    )
                    .padding(16.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "TractorMate",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = S.enterSecurityPinToUnlock,
                fontSize = 14.sp,
                color = Color.Gray,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Dot indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                for (i in 0 until 4) {
                    val isFilled = i < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(
                                if (isFilled) MaterialTheme.colorScheme.primary else Color.LightGray,
                                CircleShape
                            )
                    )
                }
            }

            if (showError) {
                Text(
                    text = S.incorrectPinTryAgain,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Custom Keypad
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "⌫")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 340.dp)
            ) {
                keys.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        row.forEach { char ->
                            if (char.isEmpty()) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        showError = false
                                        if (char == "⌫") {
                                            if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                            }
                                        } else {
                                            if (enteredPin.length < 4) {
                                                enteredPin += char
                                            }
                                            if (enteredPin.length == 4) {
                                                if (isPinCorrect(enteredPin, correctPin)) {
                                                    navController.navigate(Routes.MAIN_APP) {
                                                        popUpTo(Routes.PIN_LOCK) { inclusive = true }
                                                    }
                                                } else {
                                                    showError = true
                                                    enteredPin = ""
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.2f),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = char,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            TextButton(
                onClick = {
                    val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
                    if (keyguardManager == null || !keyguardManager.isDeviceSecure) {
                        showNoSecurityDialog = true
                    } else {
                        val activity = context.findActivity()
                        if (activity != null) {
                            launchBiometricPrompt(
                                activity = activity,
                                onSuccess = {
                                    showResetPinDialog = true
                                },
                                onError = { err ->
                                    Toast.makeText(context, "Authentication failed: $err", Toast.LENGTH_LONG).show()
                                }
                            )
                        } else {
                            Toast.makeText(context, "Error: Could not retrieve secure activity context.", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.testTag("forgot_pin_btn")
            ) {
                Text(
                    text = S.forgotSecurityPin,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

// Helper for cryptographic PIN validation with backwards compatibility
fun isPinCorrect(enteredPin: String, correctPin: String): Boolean {
    if (correctPin.isEmpty()) return true
    if (correctPin.length == 4) {
        return enteredPin == correctPin
    }
    return try {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(enteredPin.toByteArray(Charsets.UTF_8))
        val hashedEntered = hash.fold("") { str, it -> str + "%02x".format(it) }
        hashedEntered == correctPin
    } catch (e: Exception) {
        enteredPin == correctPin
    }
}

// ---------------- PIN VERIFICATION DIALOG ----------------
@Composable
fun PinVerificationDialog(
    correctPin: String,
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val S = LocalAppStrings.current
    var enteredPin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 400.dp)
            .padding(16.dp),
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = S.securityCheckTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = S.pleaseEnterPinToProceed,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                
                // PIN input dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    for (i in 0 until 4) {
                        val isFilled = i < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    if (isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    CircleShape
                                )
                        )
                    }
                }
                
                if (showError) {
                    Text(
                        text = S.incorrectPinTryAgain,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }

                // Simple numeric pad
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("", "0", "⌫")
                    )
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { char ->
                                if (char.isEmpty()) {
                                    Spacer(modifier = Modifier.size(68.dp))
                                } else {
                                    FilledTonalButton(
                                        onClick = {
                                            showError = false
                                            if (char == "⌫") {
                                                if (enteredPin.isNotEmpty()) {
                                                    enteredPin = enteredPin.dropLast(1)
                                                }
                                            } else {
                                                if (enteredPin.length < 4) {
                                                    enteredPin += char
                                                }
                                                if (enteredPin.length == 4) {
                                                    if (isPinCorrect(enteredPin, correctPin)) {
                                                        onVerified()
                                                    } else {
                                                        showError = true
                                                        enteredPin = ""
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(68.dp),
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(0.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    ) {
                                        Text(
                                            text = char,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(S.cancel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
