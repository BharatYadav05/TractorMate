package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import com.example.data.Tractor
import com.example.ui.components.AuthDialogMode
import com.example.ui.components.FirebaseAuthDialog
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.*
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: AppViewModel, rootNavController: NavController) {
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val S = LocalizationManager.getStrings(currentLanguage)
    val authState by viewModel.authState.collectAsState()
    val syncing by viewModel.syncing.collectAsState()
    val logs by viewModel.syncLogs.collectAsState()
    var showDeleteAlert by remember { mutableStateOf(false) }

    val context = LocalContext.current

    val prefTrigger by viewModel.preferencesUpdatedTrigger.collectAsState()

    var defaultCultivatorInput by remember(prefTrigger) {
        val rate = viewModel.getDefaultRateCultivator()
        val str = if (rate > 0) {
            if (rate % 1.0 == 0.0) rate.toInt().toString() else rate.toString()
        } else ""
        mutableStateOf(str)
    }
    var defaultRotavatorInput by remember(prefTrigger) {
        val rate = viewModel.getDefaultRateRotavator()
        val str = if (rate > 0) {
            if (rate % 1.0 == 0.0) rate.toInt().toString() else rate.toString()
        } else ""
        mutableStateOf(str)
    }

    val isFirebaseConnected by viewModel.isFirebaseConnected.collectAsState()
    val firebaseUserEmail by viewModel.firebaseUserEmail.collectAsState()
    val firebaseUserName by viewModel.firebaseUserName.collectAsState()
    val firebaseSyncStatus by viewModel.firebaseSyncStatus.collectAsState()
    val lastFirebaseSyncTime by viewModel.lastFirebaseSyncTime.collectAsState()

    var showAuthDialog by remember { mutableStateOf(false) }
    var authDialogMode by remember { mutableStateOf(AuthDialogMode.SIGN_IN) }
    var showAccountConflictDialogForEmail by remember { mutableStateOf<String?>(null) }

    val tractors by viewModel.rawTractors.collectAsState(initial = emptyList())
    var showEditTractorDialog by remember { mutableStateOf<Tractor?>(null) }
    var showDeleteTractorDialog by remember { mutableStateOf<Tractor?>(null) }

    // PIN check helper states
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPinCheck by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    fun runWithPinCheck(action: () -> Unit) {
        val correctPin = viewModel.getSecurityPin()
        if (correctPin.isNotEmpty()) {
            pendingAction = action
            showPinCheck = true
        } else {
            action()
        }
    }

    if (showAccountConflictDialogForEmail != null) {
        val conflictEmail = showAccountConflictDialogForEmail ?: ""
        AlertDialog(
            onDismissRequest = { showAccountConflictDialogForEmail = null },
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    "Account Already Has Records",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    "The Google account ($conflictEmail) already contains records online. Please choose another Google account so your current records are not mixed up.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccountConflictDialogForEmail = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showAuthDialog) {
        FirebaseAuthDialog(
            viewModel = viewModel,
            initialMode = authDialogMode,
            onDismiss = { showAuthDialog = false },
            onSuccess = { showAuthDialog = false }
        )
    }

    if (showPinCheck) {
        val correctPin = viewModel.getSecurityPin()
        PinVerificationDialog(
            correctPin = correctPin,
            onDismiss = {
                showPinCheck = false
                pendingAction = null
            },
            onVerified = {
                showPinCheck = false
                pendingAction?.invoke()
                pendingAction = null
            }
        )
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false
            ),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Confirm Log Out",
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Are you sure you want to log out?",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        viewModel.setOnboardingCompleted(false)
                        Toast.makeText(context, "Logged out successfully", Toast.LENGTH_SHORT).show()
                        rootNavController.navigate(Routes.ONBOARDING) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Log Out", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLogoutConfirmDialog = false },
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Dialog for Editing Tractor details (like Farmer details)
    if (showEditTractorDialog != null) {
        val tractor = showEditTractorDialog!!
        var editName by remember(tractor) { mutableStateOf(tractor.name) }
        var editModel by remember(tractor) { mutableStateOf(tractor.model) }
        var editRegNo by remember(tractor) { mutableStateOf(tractor.registrationNumber) }

        Dialog(onDismissRequest = { showEditTractorDialog = null }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Edit Tractor Details", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { if (it.length <= 20) editName = capitalizeWords(it) },
                        label = { Text("Tractor Name") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_tractor_name"),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editModel,
                        onValueChange = { if (it.length <= 20) editModel = capitalizeWords(it) },
                        label = { Text("HP/Model") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_tractor_model"),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editRegNo,
                        onValueChange = { editRegNo = formatTractorNo(it) },
                        label = { Text("Tractor Number") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_tractor_reg_no"),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            onClick = { showEditTractorDialog = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = {
                                if (editName.isBlank() || editRegNo.isBlank()) {
                                    Toast.makeText(context, "Name and Registration details required", Toast.LENGTH_SHORT).show()
                                } else {
                                    runWithPinCheck {
                                        viewModel.updateTractor(
                                            tractor.copy(
                                                name = editName.trim(),
                                                model = editModel.trim(),
                                                registrationNumber = editRegNo.trim()
                                            )
                                        )
                                        Toast.makeText(context, "Tractor details updated successfully!", Toast.LENGTH_SHORT).show()
                                        showEditTractorDialog = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("edit_tractor_save_btn")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }

    // Dialog for Removing Tractor
    if (showDeleteTractorDialog != null) {
        val tractor = showDeleteTractorDialog!!
        AlertDialog(
            onDismissRequest = { showDeleteTractorDialog = null },
            title = { Text("Remove Tractor?") },
            text = { Text("Are you sure you want to remove this tractor? All future works will require a new tractor to be registered.") },
            confirmButton = {
                Button(
                    onClick = {
                        runWithPinCheck {
                            viewModel.deleteTractor(tractor.id)
                            Toast.makeText(context, "Tractor removed successfully", Toast.LENGTH_SHORT).show()
                            showDeleteTractorDialog = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteTractorDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings & Backup",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Language Selection block
            item {
                var showLanguageDialog by remember { mutableStateOf(false) }

                if (showLanguageDialog) {
                    AlertDialog(
                        onDismissRequest = { showLanguageDialog = false },
                        shape = RoundedCornerShape(20.dp),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = S.selectLanguageDialogTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        },
                        text = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Hindi Option
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.setLanguage(AppLanguage.HINDI)
                                            showLanguageDialog = false
                                        }
                                        .testTag("setting_lang_hindi_option"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (currentLanguage == AppLanguage.HINDI)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    border = if (currentLanguage == AppLanguage.HINDI)
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "हिन्दी (Hindi)",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = if (currentLanguage == AppLanguage.HINDI)
                                                    MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "गाँव और किसानों के लिए सरल हिन्दी",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        RadioButton(
                                            selected = currentLanguage == AppLanguage.HINDI,
                                            onClick = {
                                                viewModel.setLanguage(AppLanguage.HINDI)
                                                showLanguageDialog = false
                                            }
                                        )
                                    }
                                }

                                // English Option
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.setLanguage(AppLanguage.ENGLISH)
                                            showLanguageDialog = false
                                        }
                                        .testTag("setting_lang_english_option"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (currentLanguage == AppLanguage.ENGLISH)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    border = if (currentLanguage == AppLanguage.ENGLISH)
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "English",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = if (currentLanguage == AppLanguage.ENGLISH)
                                                    MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Standard English",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        RadioButton(
                                            selected = currentLanguage == AppLanguage.ENGLISH,
                                            onClick = {
                                                viewModel.setLanguage(AppLanguage.ENGLISH)
                                                showLanguageDialog = false
                                            }
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showLanguageDialog = false }) {
                                Text(S.cancel, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLanguageDialog = true }
                        .testTag("setting_language_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = S.languageSettingTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (currentLanguage == AppLanguage.HINDI) "हिन्दी (Hindi)" else "English",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = if (currentLanguage == AppLanguage.HINDI) "बदलें / Change" else "Change",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Default Rates per Bigha block
            item {
                var ratesExpanded by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { ratesExpanded = !ratesExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Default Rates", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Icon(
                                imageVector = if (ratesExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = "Toggle Rates View",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        if (ratesExpanded) {
                             Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = defaultCultivatorInput,
                                    onValueChange = { defaultCultivatorInput = filterDecimal(it) },
                                    label = { Text("Cultivator") },
                                    placeholder = { Text("₹/Bigha") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                    modifier = Modifier.weight(1f).height(72.dp).testTag("setting_cultivator_rate"),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true
                                )
                                
                                OutlinedTextField(
                                    value = defaultRotavatorInput,
                                    onValueChange = { defaultRotavatorInput = filterDecimal(it) },
                                    label = { Text("Rotavator") },
                                    placeholder = { Text("₹/Bigha") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                    modifier = Modifier.weight(1f).height(72.dp).testTag("setting_rotavator_rate"),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true
                                )
                            }
                            
                            Button(
                                onClick = {
                                    runWithPinCheck {
                                        val cultVal = defaultCultivatorInput.toDoubleOrNull() ?: 0.0
                                        val rotVal = defaultRotavatorInput.toDoubleOrNull() ?: 0.0
                                        viewModel.setDefaultRateCultivator(cultVal)
                                        viewModel.setDefaultRateRotavator(rotVal)
                                        Toast.makeText(context, "Default rates saved successfully!", Toast.LENGTH_SHORT).show()
                                        ratesExpanded = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_default_rates_btn")
                            ) {
                                Text("Save Rates", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Owner Name Settings block
            item {
                var userNameExpanded by remember { mutableStateOf(false) }
                var userNameInput by remember(prefTrigger) { mutableStateOf(viewModel.getUserName()) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { userNameExpanded = !userNameExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Owner Name", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Icon(
                                imageVector = if (userNameExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = "Toggle Owner Name View",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        if (userNameExpanded) {
                            OutlinedTextField(
                                value = userNameInput,
                                onValueChange = { if (it.length <= 20) userNameInput = it },
                                label = { Text("Owner Name") },
                                placeholder = { Text("Enter owner name") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                modifier = Modifier.fillMaxWidth().height(72.dp).testTag("setting_user_name_input"),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                singleLine = true
                            )
                            
                            Button(
                                onClick = {
                                    runWithPinCheck {
                                        if (userNameInput.isBlank()) {
                                            Toast.makeText(context, "Owner name cannot be empty", Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.setUserName(userNameInput.trim())
                                            Toast.makeText(context, "Owner name updated successfully!", Toast.LENGTH_SHORT).show()
                                            userNameExpanded = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_user_name_btn")
                            ) {
                                Text("Save Name", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Tractor Settings block
            item {
                var tractorExpanded by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { tractorExpanded = !tractorExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Agriculture, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tractor", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Icon(
                                imageVector = if (tractorExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = "Toggle Tractor View",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        if (tractorExpanded) {
                            if (tractors.isNotEmpty()) {
                                val tractor = tractors.first()
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Build,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = tractor.name,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 18.sp,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                    if (tractor.model.isNotBlank()) {
                                                        Text(
                                                            text = tractor.model,
                                                            fontSize = 14.sp,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                        )
                                                    }
                                                }
                                            }
                                            
                                            IconButton(
                                                onClick = {
                                                    showEditTractorDialog = tractor
                                                },
                                                modifier = Modifier.size(36.dp).testTag("tractor_edit_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit Tractor Details",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Tractor Number",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                                )
                                                Text(
                                                    text = tractor.registrationNumber,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            
                                            Text(
                                                text = if (tractor.syncStatus == "SYNCED") "Synced" else "Saved",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .background(
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedButton(
                                    onClick = {
                                        showDeleteTractorDialog = tractor
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_tractor_btn"),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC62828))
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Remove Tractor", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text("Register New Tractor", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                                    var name by remember { mutableStateOf("") }
                                    var model by remember { mutableStateOf("") }
                                    var regNo by remember { mutableStateOf("") }

                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { if (it.length <= 20) name = capitalizeWords(it) },
                                        label = { Text("Tractor Name") },
                                        modifier = Modifier.fillMaxWidth().testTag("tractor_name_input"),
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = model,
                                        onValueChange = { if (it.length <= 20) model = capitalizeWords(it) },
                                        label = { Text("HP/Model") },
                                        modifier = Modifier.fillMaxWidth(),
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = regNo,
                                        onValueChange = { regNo = formatTractorNo(it) },
                                        label = { Text("Tractor Number") },
                                        modifier = Modifier.fillMaxWidth(),
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                        singleLine = true
                                    )

                                    Button(
                                        onClick = {
                                            if (name.isBlank() || regNo.isBlank()) {
                                                Toast.makeText(context, "Name and Registration details required", Toast.LENGTH_SHORT).show()
                                            } else {
                                                runWithPinCheck {
                                                    viewModel.addTractor(name, model, regNo)
                                                    Toast.makeText(context, "Saved Tractor registration", Toast.LENGTH_SHORT).show()
                                                    name = ""
                                                    model = ""
                                                    regNo = ""
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("submit_tractor_btn"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Save Tractor Specs", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Account & Online Backup block
            item {
                val isUserCloudConnected = isFirebaseConnected
                val displayEmail = firebaseUserEmail
                val displayName = firebaseUserName
                val authProviderType = viewModel.getAuthProviderType()

                // Unified Google Sign In for Settings
                val gso = remember {
                    GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestEmail()
                        .requestIdToken("934962375619-j0lrp23ehh099vbc3jss5isdvrqajjit.apps.googleusercontent.com")
                        .build()
                }
                val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

                val googleSignInLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val data = result.data
                    val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                    try {
                        val account = task.getResult(ApiException::class.java)
                        if (account != null) {
                            val idToken = account.idToken
                            val email = account.email ?: ""
                            val name = account.displayName ?: "User"

                            if (!idToken.isNullOrBlank()) {
                                viewModel.connectGoogleAccountFromLocal(
                                    idToken = idToken,
                                    onAccountHasExistingData = { existingEmail ->
                                        showAccountConflictDialogForEmail = existingEmail
                                    },
                                    onSuccess = { accName ->
                                        Toast.makeText(context, "Google account connected! Records are now saved online.", Toast.LENGTH_SHORT).show()
                                    },
                                    onError = { err ->
                                        Toast.makeText(context, "Connection failed: $err", Toast.LENGTH_LONG).show()
                                    }
                                )
                            } else {
                                viewModel.loginWithGoogle(name, email)
                            }
                        }
                    } catch (e: ApiException) {
                        e.printStackTrace()
                        if (e.statusCode != 12501) {
                            val statusMsg = when (e.statusCode) {
                                7 -> "Please check internet connection"
                                else -> "Sign-in failed (${e.statusCode})"
                            }
                            Toast.makeText(context, statusMsg, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        Toast.makeText(context, "Sign-in failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth().testTag("unified_cloud_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUserCloudConnected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isUserCloudConnected) Icons.Default.CloudDone else Icons.Default.CloudSync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        when {
                                            isUserCloudConnected && authProviderType == "GOOGLE" -> "Google Account"
                                            isUserCloudConnected -> "Account"
                                            else -> "Account & Backup"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        if (isUserCloudConnected) "All records saved automatically" else "Keep your records safely saved",
                                        fontSize = 12.sp,
                                        color = if (isUserCloudConnected) MaterialTheme.colorScheme.primary else Color.Gray
                                    )
                                }
                            }
                            if (isUserCloudConnected) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = if (firebaseSyncStatus == "SYNCING") "Updating..." else "Saved Online",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (isUserCloudConnected) {
                            // User Info Row
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = (displayName.take(1).ifBlank { displayEmail.take(1) }).uppercase(),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = displayName.ifBlank { "User" },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (displayEmail.isNotBlank()) {
                                                Text(
                                                    text = displayEmail,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (lastFirebaseSyncTime > 0L) {
                                                val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                                                Text(
                                                    text = "Last saved: ${sdf.format(Date(lastFirebaseSyncTime))}",
                                                    fontSize = 10.sp,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            googleSignInClient.signOut().addOnCompleteListener {
                                                viewModel.signOutFirebase()
                                                Toast.makeText(context, "Signed out successfully", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Logout,
                                            contentDescription = "Sign Out",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        } else {
                            // User is currently in LOCAL mode -> Show Option to Connect Google Account
                            Text(
                                "Connect your Google account to automatically save and protect all your records.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    googleSignInClient.signOut().addOnCompleteListener {
                                        googleSignInLauncher.launch(googleSignInClient.signInIntent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("connect_google_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .background(Color.White, shape = CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "G",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Connect Google Account", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            // Log Out block
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showLogoutConfirmDialog = true
                        }
                        .testTag("logout_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Logout,
                                contentDescription = "Log Out",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = "Log Out",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Feedback block
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://forms.gle/H8TKMN9kNHJJUcUH9"))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Unable to open feedback link", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .testTag("feedback_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Feedback,
                                contentDescription = "Feedback",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "Feedback",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Share your suggestions or report issues",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // About block
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("About TractorMate", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Version: 1.0.0", fontSize = 12.sp)
                        Text("Your simple personal log book to record tractor work, customer field details, fuel logs, expenses, and pending balances.", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }
    }
}
