package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.ui.components.AuthDialogMode
import com.example.ui.components.FirebaseAuthDialog
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.AppLanguage
import com.example.utils.LocalizationManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(viewModel: AppViewModel, navController: NavController) {
    var ownerName by remember { mutableStateOf("") }
    var tractorName by remember { mutableStateOf("") }
    var regNumber by remember { mutableStateOf("") }
    var securityPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val confirmPinFocusRequester = remember { FocusRequester() }
    
    var currentStep by remember { mutableStateOf(1) }
    var isRestoringByBackup by remember { mutableStateOf(false) }
    var showOnboardingAuthDialog by remember { mutableStateOf(false) }
    var onboardingAuthMode by remember { mutableStateOf(AuthDialogMode.SIGN_UP) }
    
    val context = LocalContext.current

    val isFirebaseConnected by viewModel.isFirebaseConnected.collectAsState()
    val firebaseUserEmail by viewModel.firebaseUserEmail.collectAsState()
    val firebaseUserName by viewModel.firebaseUserName.collectAsState()

    if (showOnboardingAuthDialog) {
        FirebaseAuthDialog(
            viewModel = viewModel,
            initialMode = onboardingAuthMode,
            onDismiss = { showOnboardingAuthDialog = false },
            onSuccess = {
                showOnboardingAuthDialog = false
                val name = viewModel.firebaseUserName.value
                if (name.isNotBlank()) {
                    ownerName = name
                    if (tractorName.isBlank()) {
                        tractorName = "${name.split(" ").first()}'s Tractor"
                    }
                }
            }
        )
    }

    // Load pre-filled/restored values if we navigate here after cloud restore
    LaunchedEffect(Unit) {
        val savedName = viewModel.getUserName()
        val savedTractor = viewModel.getTractorName()
        if (savedName.isNotEmpty() && isFirebaseConnected) {
            ownerName = savedName
            tractorName = savedTractor
            isRestoringByBackup = true
            regNumber = viewModel.getRestoredTractorRegNo()
        }
    }

    // Google Sign In configuration for Onboarding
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
                val name = account.displayName ?: "Google User"
                val email = account.email ?: ""
                val idToken = account.idToken
                ownerName = name
                if (tractorName.isBlank()) {
                    tractorName = "${name.split(" ").first()}'s Tractor"
                }
                
                if (!idToken.isNullOrBlank()) {
                    viewModel.signInWithFirebaseGoogle(idToken) { authRes ->
                        if (authRes.isSuccess) {
                            Toast.makeText(context, "Welcome $name! Signed in with Google.", Toast.LENGTH_SHORT).show()
                            val restoredName = viewModel.getUserName()
                            val restoredTractor = viewModel.getTractorName()
                            if (restoredName.isNotBlank()) {
                                ownerName = restoredName
                                tractorName = restoredTractor
                                isRestoringByBackup = true
                            }
                        } else {
                            viewModel.loginWithGoogle(name, email)
                        }
                    }
                } else {
                    viewModel.loginWithGoogle(name, email)
                }
            } else {
                Toast.makeText(context, "Sign-in failed: Account is null", Toast.LENGTH_LONG).show()
            }
        } catch (e: ApiException) {
            e.printStackTrace()
            if (e.statusCode != 12501) {
                val statusMsg = when (e.statusCode) {
                    7 -> "Network Error (Please check internet connection)"
                    else -> "Error code: ${e.statusCode} - ${e.localizedMessage}"
                }
                Toast.makeText(context, "Sign-in failed: $statusMsg", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Sign-in failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    val onboardingRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val tempFile = File(context.cacheDir, "temp_onboarding_restore.db.enc")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                viewModel.restoreLocalBackup(context, tempFile) { restoreResult ->
                    tempFile.delete()
                    if (restoreResult.isSuccess) {
                        viewModel.setSecurityPin("")
                        viewModel.setOnboardingCompleted(false)
                        isRestoringByBackup = true
                        ownerName = viewModel.getUserName()
                        tractorName = viewModel.getTractorName()
                        currentStep = 2
                        Toast.makeText(context, "Backup restored! Now please create your 4-Digit Security PIN to complete setup.", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "Restore failed: ${restoreResult.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Failed to read selected file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            
            // Icon
            Icon(
                imageVector = Icons.Default.Agriculture,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(80.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(12.dp)
            )

            val currentLanguage by viewModel.currentLanguage.collectAsState()
            val S = LocalizationManager.getStrings(currentLanguage)

            Text(
                text = "TractorMate",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            // Prominent English / Hindi Language Toggle for Signup & Onboarding
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (currentLanguage == AppLanguage.ENGLISH) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .clickable { viewModel.setLanguage(AppLanguage.ENGLISH) }
                            .testTag("onboarding_top_lang_en")
                    ) {
                        Text(
                            text = "English",
                            color = if (currentLanguage == AppLanguage.ENGLISH) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (currentLanguage == AppLanguage.HINDI) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .clickable { viewModel.setLanguage(AppLanguage.HINDI) }
                            .testTag("onboarding_top_lang_hi")
                    ) {
                        Text(
                            text = "हिन्दी",
                            color = if (currentLanguage == AppLanguage.HINDI) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Step Indicator Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            ) {
                Text(
                    text = when (currentStep) {
                        1 -> S.stepProfileDetails
                        2 -> S.stepChooseLanguage
                        else -> S.stepSecurityPin
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            if (currentStep == 1) {
                Text(
                    text = S.onboardingProfileDesc,
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { if (it.length <= 20) ownerName = capitalizeWords(filterTextOnly(it)) },
                    label = { Text(S.yourNameOwnerLabel) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_owner_name"),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                OutlinedTextField(
                    value = tractorName,
                    onValueChange = { if (it.length <= 20) tractorName = capitalizeWords(it) },
                    label = { Text(S.tractorNameInputLabel) },
                    leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_tractor_name"),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                OutlinedTextField(
                    value = regNumber,
                    onValueChange = { regNumber = formatTractorNo(it) },
                    label = { Text(S.tractorNoOptionalLabel) },
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_tractor_reg"),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (ownerName.isBlank() || tractorName.isBlank()) {
                            Toast.makeText(context, S.enterNameAndTractorPrompt, Toast.LENGTH_SHORT).show()
                        } else {
                            currentStep = 2
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_step1_next_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(S.nextStepLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Step")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val isUserSignedIn = isFirebaseConnected
                val userDisplayEmail = firebaseUserEmail
                val userDisplayName = if (firebaseUserName.isNotBlank()) firebaseUserName else ownerName

                if (isUserSignedIn) {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("google_connected_card_onboarding"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Signed In",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    userDisplayName.ifBlank { S.signedInSuccess },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(userDisplayEmail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(
                                onClick = {
                                    googleSignInClient.signOut().addOnCompleteListener {
                                        viewModel.signOutFirebase()
                                    }
                                }
                            ) {
                                Text(S.logOut, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Single Google Sign In Button
                    OutlinedButton(
                        onClick = {
                            googleSignInClient.signOut().addOnCompleteListener {
                                val signInIntent = googleSignInClient.signInIntent
                                googleSignInLauncher.launch(signInIntent)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_onboarding_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "G",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(S.continueWithGoogle, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = {
                            onboardingAuthMode = AuthDialogMode.SIGN_IN
                            showOnboardingAuthDialog = true
                        },
                        modifier = Modifier.testTag("onboarding_email_auth_btn")
                    ) {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(S.emailAuthPrompt, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = {
                        onboardingRestoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                    modifier = Modifier.testTag("onboarding_restore_text_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsBackupRestore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(S.restoreBackupPrompt, fontWeight = FontWeight.Medium)
                }
            } else if (currentStep == 2) {
                // STEP 2: Language Selection before PIN setup
                Text(
                    text = "अपनी पसंदीदा भाषा चुनें / Choose Language",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "गाँव और किसानों के हिसाब-किताब के लिए ऐप की भाषा चुनें। इसे आप बाद में सेटिंग्स से भी बदल सकते हैं।",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Hindi Language Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.setLanguage(AppLanguage.HINDI)
                        }
                        .testTag("onboarding_lang_hindi"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (currentLanguage == AppLanguage.HINDI)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surface
                    ),
                    border = if (currentLanguage == AppLanguage.HINDI)
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    else
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        if (currentLanguage == AppLanguage.HINDI) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "हि",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = if (currentLanguage == AppLanguage.HINDI) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "हिन्दी (Hindi)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "गाँव और किसानों के लिए सरल हिन्दी",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        RadioButton(
                            selected = currentLanguage == AppLanguage.HINDI,
                            onClick = { viewModel.setLanguage(AppLanguage.HINDI) }
                        )
                    }
                }

                // English Language Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.setLanguage(AppLanguage.ENGLISH)
                        }
                        .testTag("onboarding_lang_english"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (currentLanguage == AppLanguage.ENGLISH)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surface
                    ),
                    border = if (currentLanguage == AppLanguage.ENGLISH)
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    else
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        if (currentLanguage == AppLanguage.ENGLISH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "EN",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = if (currentLanguage == AppLanguage.ENGLISH) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "English",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Standard English",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        RadioButton(
                            selected = currentLanguage == AppLanguage.ENGLISH,
                            onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { currentStep = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go Back")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (currentLanguage == AppLanguage.HINDI) "पीछे" else "Back", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Button(
                        onClick = { currentStep = 3 },
                        modifier = Modifier
                            .weight(1.5f)
                            .height(54.dp)
                            .testTag("onboarding_step2_next_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (currentLanguage == AppLanguage.HINDI) "आगे बढ़ें" else "Next", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Step")
                        }
                    }
                }
            } else {
                // STEP 3: Security PIN Setup
                Text(
                    text = S.createPinSubtitle,
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = securityPin,
                    onValueChange = { 
                        if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                            securityPin = it
                            if (it.length == 4) {
                                confirmPinFocusRequester.requestFocus()
                            }
                        }
                    },
                    label = { Text(S.createPinLabel) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_pin_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) confirmPin = it },
                    label = { Text(S.confirmPinLabel) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().focusRequester(confirmPinFocusRequester).testTag("onboarding_confirm_pin_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { currentStep = 2 },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go Back")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(S.back, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Button(
                        onClick = {
                            if (securityPin.length != 4) {
                                Toast.makeText(context, S.pinMustBe4Digits, Toast.LENGTH_SHORT).show()
                            } else if (securityPin != confirmPin) {
                                Toast.makeText(context, S.pinsDoNotMatch, Toast.LENGTH_SHORT).show()
                            } else {
                                // Save to preferences
                                viewModel.setUserName(ownerName)
                                viewModel.setTractorName(tractorName)
                                viewModel.setSecurityPin(securityPin)
                                viewModel.setOnboardingCompleted(true)
                                
                                if (!isRestoringByBackup) {
                                    // Automatically register tractor in database
                                    viewModel.addTractor(tractorName, "Standard Model", regNumber.ifBlank { "Registered" })
                                }
                                
                                if (isFirebaseConnected) {
                                    // Already logged in via Google/Email, set logged_in true
                                    val sharedPrefs = context.getSharedPreferences("tractor_prefs", android.content.Context.MODE_PRIVATE)
                                    sharedPrefs.edit().putBoolean("user_logged_in", true).apply()
                                } else {
                                    // Automatically login as guest (local-only mode) so they enter dashboard
                                    viewModel.loginAsGuest()
                                }

                                Toast.makeText(context, S.profileUpdatedSuccess, Toast.LENGTH_LONG).show()

                                navController.navigate(Routes.MAIN_APP) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .height(54.dp)
                            .testTag("onboarding_create_profile_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(S.startUsingApp, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
