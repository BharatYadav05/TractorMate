package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.*
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.data.*
import com.example.ui.viewmodel.*
import com.example.ui.components.FirebaseAuthDialog
import com.example.ui.components.AuthDialogMode
import com.example.utils.PdfExporter
import com.example.utils.DeviceContact
import com.example.utils.fetchContacts
import java.io.File
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.android.gms.common.api.ApiException
import com.google.api.services.drive.DriveScopes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import android.content.ContextWrapper
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.text.SimpleDateFormat
import java.util.*

fun formatTractorNo(input: String): String {
    val cleaned = input.filter { it.isLetterOrDigit() }.take(10)
    val sb = StringBuilder()
    for (i in cleaned.indices) {
        val char = cleaned[i]
        val isExpectedLetter = (i == 0 || i == 1 || i == 4 || i == 5)
        val isExpectedDigit = (i == 2 || i == 3 || i == 6 || i == 7 || i == 8 || i == 9)
        if (isExpectedLetter && char.isLetter()) {
            sb.append(char.uppercaseChar())
        } else if (isExpectedDigit && char.isDigit()) {
            sb.append(char)
        }
    }
    return sb.toString()
}

fun capitalizeWords(input: String): String {
    if (input.isEmpty()) return ""
    val chars = input.toCharArray()
    var capitalizeNext = true
    for (i in chars.indices) {
        if (chars[i].isWhitespace()) {
            capitalizeNext = true
        } else if (capitalizeNext) {
            chars[i] = chars[i].uppercaseChar()
            capitalizeNext = false
        }
    }
    return String(chars)
}

fun capitalizeSentences(input: String): String {
    if (input.isEmpty()) return ""
    val chars = input.toCharArray()
    var capitalizeNext = true
    for (i in chars.indices) {
        if (chars[i] == '.' || chars[i] == '?' || chars[i] == '!') {
            capitalizeNext = true
        } else if (chars[i].isLetter()) {
            if (capitalizeNext) {
                chars[i] = chars[i].uppercaseChar()
                capitalizeNext = false
            }
        }
    }
    return String(chars)
}

fun filterTextOnly(input: String): String {
    return input.filter { it.isLetter() || it.isWhitespace() }
}

fun filterNoDigits(input: String): String {
    return input.filter { !it.isDigit() }
}

fun filterDecimal(input: String): String {
    var hasDot = false
    return input.filter { char ->
        if (char.isDigit()) {
            true
        } else if (char == '.' && !hasDot) {
            hasDot = true
            true
        } else {
            false
        }
    }
}

fun filterInteger(input: String): String {
    return input.filter { it.isDigit() }
}

// Screen routing constants
object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PIN_LOCK = "pin_lock"
    const val MAIN_APP = "main_app"
    
    // Bottom bar routes
    const val HOME = "home"
    const val FARMERS = "farmers"
    const val ADD = "add"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavigation(viewModel: AppViewModel) {
    val navController = rememberNavController()

    // Monitor screen off event dynamically to trigger lock ONLY if screen goes off
    val context = LocalContext.current
    var screenOffOccurred by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action == android.content.Intent.ACTION_SCREEN_OFF) {
                    screenOffOccurred = true
                }
            }
        }
        val filter = android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF)
        context.registerReceiver(receiver, filter)
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Monitor lifecycle to trigger lock on screen-off
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                if (screenOffOccurred) {
                    val pin = viewModel.getSecurityPin()
                    if (pin.isNotEmpty()) {
                        val currentRoute = navController.currentBackStackEntry?.destination?.route
                        if (currentRoute != Routes.PIN_LOCK &&
                            currentRoute != Routes.SPLASH &&
                            currentRoute != Routes.ONBOARDING
                        ) {
                            navController.navigate(Routes.PIN_LOCK)
                        }
                    }
                    screenOffOccurred = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(navController, viewModel)
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(viewModel, navController)
        }
        composable(Routes.PIN_LOCK) {
            PinLockScreen(viewModel, navController)
        }
        composable(Routes.MAIN_APP) {
            MainScaffold(viewModel, navController)
        }
    }
}

// ---------------- SPLASH SCREEN ----------------
@Composable
fun SplashScreen(navController: NavController, viewModel: AppViewModel) {
    val authState by viewModel.authState.collectAsState()

    LaunchedEffect(authState) {
        if (authState != AuthState.Initial) {
            if (!viewModel.isOnboardingCompleted()) {
                navController.navigate(Routes.ONBOARDING) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            } else {
                val pin = viewModel.getSecurityPin()
                if (pin.isNotEmpty()) {
                    navController.navigate(Routes.PIN_LOCK) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                } else {
                    navController.navigate(Routes.MAIN_APP) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Agriculture,
                contentDescription = "Tractor Icon",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(110.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(16.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "TRACTORMATE",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your Reliable Tractor Partner",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(48.dp))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

// ---------------- ONBOARDING SCREEN ----------------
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
    var isCheckingBackup by remember { mutableStateOf(false) }
    var showOnboardingAuthDialog by remember { mutableStateOf(false) }
    var onboardingAuthMode by remember { mutableStateOf(AuthDialogMode.SIGN_UP) }
    
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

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

    // Load pre-filled/restored values if we navigate here after Google Drive restore
    LaunchedEffect(Unit) {
        val savedName = viewModel.getUserName()
        val savedTractor = viewModel.getTractorName()
        if (savedName.isNotEmpty() && viewModel.googleDriveConnected.value) {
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
            .requestIdToken("14694293389-qu7uj5s7l27eg7l6tr1d3aai7n2kifdc.apps.googleusercontent.com")
            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    val basicGso = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
            .build()
    }
    val basicGoogleSignInClient = remember { GoogleSignIn.getClient(context, basicGso) }

    val basicGoogleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val task = GoogleSignIn.getSignedInAccountFromIntent(data)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account != null) {
                val name = account.displayName ?: "Google User"
                val email = account.email ?: ""
                ownerName = name
                if (tractorName.isBlank()) {
                    tractorName = "${name.split(" ").first()}'s Tractor"
                }
                viewModel.loginWithGoogle(name, email)
                isCheckingBackup = true
                viewModel.connectGoogleDrive(name, email, account.id ?: "") { restored ->
                    isCheckingBackup = false
                    if (restored) {
                        viewModel.setSecurityPin("")
                        viewModel.setOnboardingCompleted(false)
                        isRestoringByBackup = true
                        ownerName = viewModel.getUserName()
                        tractorName = viewModel.getTractorName()
                        coroutineScope.launch {
                            regNumber = viewModel.getRestoredTractorRegNo()
                        }
                        Toast.makeText(context, "Welcome back! App data restored automatically.", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "Signed in as $email", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                Toast.makeText(context, "Sign-in failed: Account is null", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Sign-in failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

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
                        } else {
                            viewModel.loginWithGoogle(name, email)
                        }
                    }
                } else {
                    viewModel.loginWithGoogle(name, email)
                }

                isCheckingBackup = true
                viewModel.connectGoogleDrive(name, email, account.id ?: "") { restored ->
                    isCheckingBackup = false
                    if (restored) {
                        viewModel.setSecurityPin("")
                        viewModel.setOnboardingCompleted(false)
                        isRestoringByBackup = true
                        ownerName = viewModel.getUserName()
                        tractorName = viewModel.getTractorName()
                        coroutineScope.launch {
                            regNumber = viewModel.getRestoredTractorRegNo()
                        }
                        Toast.makeText(context, "Welcome back! App data restored automatically.", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(context, "Sign-in failed: Account is null", Toast.LENGTH_LONG).show()
            }
        } catch (e: ApiException) {
            e.printStackTrace()
            if (e.statusCode == 10) {
                // Seamlessly fall back to basic Google Sign In so the user is never blocked
                basicGoogleSignInClient.signOut().addOnCompleteListener {
                    basicGoogleSignInLauncher.launch(basicGoogleSignInClient.signInIntent)
                }
            } else if (e.statusCode != 12501) {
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
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isCheckingBackup) {
            androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Checking Drive...", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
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

            Text(
                text = "Welcome to TractorMate",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            if (currentStep == 1) {
                Text(
                    text = "Let's set up your profile to start recording works offline safely.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { if (it.length <= 20) ownerName = capitalizeWords(filterTextOnly(it)) },
                    label = { Text("Your Name (Owner)") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                OutlinedTextField(
                    value = tractorName,
                    onValueChange = { if (it.length <= 20) tractorName = capitalizeWords(it) },
                    label = { Text("Tractor Name") },
                    leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                OutlinedTextField(
                    value = regNumber,
                    onValueChange = { regNumber = formatTractorNo(it) },
                    label = { Text("Tractor No. (Optional)") },
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (ownerName.isBlank() || tractorName.isBlank()) {
                            Toast.makeText(context, "Please enter your name and tractor name", Toast.LENGTH_SHORT).show()
                        } else {
                            currentStep = 2
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Next", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Step")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val googleDriveConnected by viewModel.googleDriveConnected.collectAsState()
                val googleDriveEmail by viewModel.googleDriveAccountEmail.collectAsState()
                val isUserSignedIn = isFirebaseConnected || googleDriveConnected
                val userDisplayEmail = if (firebaseUserEmail.isNotBlank()) firebaseUserEmail else googleDriveEmail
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
                                    userDisplayName.ifBlank { "Signed in with Google" },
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
                                Text("Sign out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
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
                        Text("Continue with Google", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
                        Text("Or sign in / register with Email", fontSize = 13.sp)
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
                    Text("Already have a backup? Restore", fontWeight = FontWeight.Medium)
                }
            } else {
                Text(
                    text = "Create a 4-Digit Security PIN to keep your records safe and private",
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
                    label = { Text("Create 4-Digit Security PIN") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) confirmPin = it },
                    label = { Text("Confirm Security PIN") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().focusRequester(confirmPinFocusRequester),
                    singleLine = true
                )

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
                            Text("Back", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Button(
                        onClick = {
                            if (securityPin.length != 4) {
                                Toast.makeText(context, "Security PIN must be exactly 4 digits", Toast.LENGTH_SHORT).show()
                            } else if (securityPin != confirmPin) {
                                Toast.makeText(context, "PINs do not match", Toast.LENGTH_SHORT).show()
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
                                
                                if (viewModel.googleDriveConnected.value) {
                                    // Already logged in via Google, keep auth state and set logged_in true
                                    val sharedPrefs = context.getSharedPreferences("tractor_prefs", android.content.Context.MODE_PRIVATE)
                                    sharedPrefs.edit().putBoolean("user_logged_in", true).apply()
                                } else {
                                    // Automatically login as guest so they enter dashboard
                                    viewModel.loginAsGuest()
                                }

                                Toast.makeText(context, "Profile Created Successfully", Toast.LENGTH_LONG).show()

                                navController.navigate(Routes.MAIN_APP) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .height(54.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Create Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

fun Context.findActivity(): FragmentActivity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is FragmentActivity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}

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
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    val confirmPinFocusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New App PIN", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Please set a new 4-digit Security PIN for your TractorMate app.",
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
                    label = { Text("New 4-digit PIN") },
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
                    label = { Text("Confirm New PIN") },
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
                        errorMsg = "PIN must be exactly 4 digits."
                    } else if (newPin != confirmPin) {
                        errorMsg = "PINs do not match."
                    } else {
                        onSuccess(newPin)
                    }
                },
                modifier = Modifier.testTag("recovery_confirm_btn")
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("recovery_cancel_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun NoDeviceSecurityDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Text(
                "Device Security Required", 
                fontWeight = FontWeight.Bold, 
                color = MaterialTheme.colorScheme.error
            ) 
        },
        text = {
            Text(
                "Device security is not enabled. Please enable Fingerprint, Face Unlock, PIN, Pattern, or Password in your device settings to recover your App PIN.",
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("no_security_ok_btn")
            ) {
                Text("OK")
            }
        }
    )
}

// ---------------- PIN LOCK SCREEN ----------------
@Composable
fun PinLockScreen(viewModel: AppViewModel, navController: NavController) {
    val correctPin = viewModel.getSecurityPin()
    var enteredPin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    val context = LocalContext.current

    androidx.activity.compose.BackHandler {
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
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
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
                text = "Enter Security PIN to Unlock",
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
                    text = "Incorrect PIN, please try again",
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
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                keys.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxWidth(0.8f)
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
                    text = "Forgot Security PIN?",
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
    var enteredPin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.92f)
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
                    text = "Security Check",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Please enter your 4-digit Security PIN to proceed.",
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
                        text = "Incorrect PIN, please try again.",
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
                Text("Cancel", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

// ---------------- PRIMARY BOTTOM SCAFFOLD ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(viewModel: AppViewModel, rootNavController: NavController) {
    val navController = rememberNavController()
    val authState by viewModel.authState.collectAsState()
    val syncing by viewModel.syncing.collectAsState()
    var currentAddTab by remember { mutableStateOf(0) } // Helper to route Dashboard quick-adds

    val context = LocalContext.current
    val contactPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Permission handled
    }

    LaunchedEffect(Unit) {
        val permission = android.Manifest.permission.READ_CONTACTS
        if (ContextCompat.checkSelfPermission(context, permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            contactPermissionLauncher.launch(permission)
        }
    }

    val localBackupFolderUri by viewModel.localBackupFolderUri.collectAsState()

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val takeFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
                viewModel.setLocalBackupFolderUri(uri.toString())
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    if (localBackupFolderUri.isEmpty()) {
        AlertDialog(
            onDismissRequest = { /* Mandatory: do not dismiss on click outside or back */ },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Backup Folder Required", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Text(
                    text = "TractorMate requires you to select a default folder for saving your automatic backup records. This step is mandatory and required to prevent any potential data loss.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        folderPickerLauncher.launch(null)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose Default Folder")
                }
            },
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        )
    }

    Scaffold(
        floatingActionButton = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            if (currentRoute == Routes.HOME || currentRoute == Routes.FARMERS) {
                FloatingActionButton(
                    onClick = {
                        currentAddTab = 1 // Work Entry Tab
                        navController.navigate(Routes.ADD) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_record_work")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Record Work",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding(),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val items = listOf(
                    BottomNavItem("Home", Routes.HOME, Icons.Default.Home, Icons.Outlined.Home),
                    BottomNavItem("Farmers", Routes.FARMERS, Icons.Default.People, Icons.Outlined.People),
                    BottomNavItem("Add New", Routes.ADD, Icons.Default.AddCircle, Icons.Outlined.AddCircle),
                    BottomNavItem("Reports", Routes.REPORTS, Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List),
                    BottomNavItem("Settings", Routes.SETTINGS, Icons.Default.Settings, Icons.Outlined.Settings)
                )

                items.forEach { item ->
                    val isSelected = currentRoute == item.route
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            if (currentRoute != item.route) {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.title,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = {
                            Text(
                                text = item.title,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier.testTag("nav_${item.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                DashboardScreen(
                    viewModel = viewModel,
                    onQuickAction = { tabId ->
                        currentAddTab = tabId
                        navController.navigate(Routes.ADD) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Routes.FARMERS) {
                FarmersScreen(viewModel)
            }
            composable(Routes.ADD) {
                AddScreen(viewModel, initialTab = currentAddTab)
            }
            composable(Routes.REPORTS) {
                ReportsScreen(viewModel)
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(viewModel, rootNavController)
            }
        }
    }
}

data class BottomNavItem(
    val title: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

// ---------------- HOME / DASHBOARD SCREEN ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: AppViewModel, onQuickAction: (Int) -> Unit) {
    val stats by viewModel.dashboardStats.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val searchQ by viewModel.dashboardSearchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val recentActivities by viewModel.recentActivities.collectAsState()

    var isSearching by remember { mutableStateOf(false) }
    var showOverviewStats by remember { mutableStateOf(false) }
    var showPinCheckForOverview by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showOverviewStats = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Premium Header Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(0.dp)
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 5.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        val greetingName = viewModel.getUserName().ifBlank {
                            when (val auth = authState) {
                                is AuthState.Authenticated -> auth.name
                                else -> "Tractor Partner"
                            }
                        }
                        Text(
                            text = "Hello, $greetingName 👋",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "TractorMate",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isFirebaseConnected by viewModel.isFirebaseConnected.collectAsState()
                        val firebaseSyncStatus by viewModel.firebaseSyncStatus.collectAsState()
                        if (isFirebaseConnected) {
                            IconButton(
                                onClick = {
                                    viewModel.syncWithFirebase()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                if (firebaseSyncStatus == "SYNCING") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Cloud Synced",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Icon(
                            imageVector = Icons.Default.Agriculture,
                            contentDescription = "App Icon",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(46.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search field
                TextField(
                    value = searchQ,
                    onValueChange = {
                        viewModel.dashboardSearchQuery.value = it
                        isSearching = it.isNotBlank()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input"),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                    placeholder = { Text("Search farmer, village, tractor...", fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = if (isSearching) {
                        {
                            IconButton(onClick = {
                                viewModel.dashboardSearchQuery.value = ""
                                isSearching = false
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.onPrimary,
                        unfocusedContainerColor = MaterialTheme.colorScheme.onPrimary,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )
            }
        }

        // Search Results list
        if (isSearching) {
            Text(
                text = "Search Results for \"$searchQ\"",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
            )

            if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.SearchOff, contentDescription = "No results", modifier = Modifier.size(48.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No matching transactions found", color = Color.Gray, fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(searchResults) { result ->
                        ActivityRowItem(result)
                    }
                }
            }
        } else {
            // Standard Dashboard View
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
            ) {
                // Key Metrics
                item {
                    Text("Today's Summary", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricCard(
                            title = "Today's Work",
                            value = "₹${formatCurrency(stats.todayWork)}",
                            icon = Icons.Default.TrendingUp,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onQuickAction(1) }
                        )
                        MetricCard(
                            title = "Today's Cash",
                            value = "₹${formatCurrency(stats.todayCollection)}",
                            icon = Icons.Default.Payments,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onQuickAction(2) }
                        )
                    }
                }

                // Balance Sheet Overview
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Overview", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                IconButton(
                                    onClick = {
                                        if (showOverviewStats) {
                                            showOverviewStats = false
                                        } else {
                                            if (viewModel.getSecurityPin().isNotEmpty()) {
                                                showPinCheckForOverview = true
                                            } else {
                                                showOverviewStats = true
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showOverviewStats) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle Overview Stats",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Farmers", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        if (showOverviewStats) "${stats.totalFarmersCount}" else "••",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column {
                                    Text("Pending Payment", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        if (showOverviewStats) "₹${formatCurrency(stats.totalPendingAmount)}" else "₹ ••••",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = Color(0xFFC62828)
                                    )
                                }
                                Column {
                                    Text("This Month Work", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        if (showOverviewStats) "₹${formatCurrency(stats.monthlyIncome)}" else "₹ ••••",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            
                            Divider(modifier = Modifier.padding(vertical = 12.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Total Revenue", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        if (showOverviewStats) "₹${formatCurrency(stats.totalIncome)}" else "₹ ••••",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                Column {
                                    Text("Total Expenses", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        if (showOverviewStats) "₹${formatCurrency(stats.totalExpenses)}" else "₹ ••••",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = Color(0xFFC62828)
                                    )
                                }
                                Column {
                                    Text("Net Profit", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        if (showOverviewStats) "₹${formatCurrency(stats.profit)}" else "₹ ••••",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (stats.profit >= 0) MaterialTheme.colorScheme.primary else Color.Red
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Actions Module
                item {
                    Text("Quick Action", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionBtn(label = "New Work", icon = Icons.Default.PostAdd, onClick = { onQuickAction(1) }, modifier = Modifier.weight(1f))
                        QuickActionBtn(label = "Payment Recv", icon = Icons.Default.AddCard, onClick = { onQuickAction(2) }, modifier = Modifier.weight(1f))
                        QuickActionBtn(label = "Add Farmer", icon = Icons.Default.PersonAdd, onClick = { onQuickAction(0) }, modifier = Modifier.weight(1f))
                        QuickActionBtn(label = "Expense", icon = Icons.Default.MoneyOff, onClick = { onQuickAction(3) }, modifier = Modifier.weight(1f))
                    }
                }

                // Recent Activities
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Activity", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }

                if (recentActivities.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = "Empty", modifier = Modifier.size(42.dp), tint = Color.LightGray)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("No records entered yet", color = Color.Gray, fontSize = 13.sp)
                                Text("Use the bottom buttons to start adding records", color = Color.Gray, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    items(recentActivities) { activity ->
                        ActivityRowItem(activity)
                    }
                }
            }
        }
    }

    if (showPinCheckForOverview) {
        PinVerificationDialog(
            correctPin = viewModel.getSecurityPin(),
            onDismiss = { showPinCheckForOverview = false },
            onVerified = {
                showPinCheckForOverview = false
                showOverviewStats = true
            }
        )
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(title, fontSize = 11.sp, color = textColor.copy(alpha = 0.8f))
                Spacer(modifier = Modifier.height(4.dp))
                Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = textColor)
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor.copy(alpha = 0.5f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun QuickActionBtn(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick)
            .testTag("quick_add_${label.replace(" ", "_").lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun ActivityRowItem(activity: RecentActivity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when (activity.type) {
                "WORK" -> Icons.Default.Agriculture
                "PAYMENT" -> Icons.Default.Payments
                "FARMER" -> Icons.Default.Person
                "FIELD" -> Icons.Default.LocationOn
                "EXPENSE" -> Icons.Default.MoneyOff
                else -> Icons.Default.Info
            }
            val color = when (activity.type) {
                "WORK" -> MaterialTheme.colorScheme.primary
                "PAYMENT" -> Color(0xFF2E7D32)
                "FARMER" -> MaterialTheme.colorScheme.secondary
                "FIELD" -> Color(0xFF8D6E63)
                "EXPENSE" -> Color(0xFFC62828)
                else -> Color.Gray
            }
            
            val hasAmount = activity.type != "FIELD"

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activity.subtitle,
                    fontSize = 11.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasAmount) {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    val amtPrefix = when (activity.type) {
                        "WORK" -> "₹"
                        "PAYMENT" -> "+ ₹"
                        "EXPENSE" -> "- ₹"
                        "FARMER" -> "Bal: ₹"
                        else -> "₹"
                    }
                    val amtColor = when (activity.type) {
                        "WORK" -> MaterialTheme.colorScheme.onSurface
                        "PAYMENT" -> Color(0xFF2E7D32)
                        "EXPENSE" -> Color(0xFFC62828)
                        "FARMER" -> if (activity.amount > 0) Color(0xFFC62828) else Color(0xFF2E7D32)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = "$amtPrefix${formatCurrency(activity.amount)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = amtColor
                    )
                    Text(
                        text = formatDate(activity.date),
                        fontSize = 9.sp,
                        color = Color.Gray
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Field",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = color
                    )
                    Text(
                        text = formatDate(activity.date),
                        fontSize = 9.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

// ---------------- FARMERS SCREEN ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmersScreen(viewModel: AppViewModel) {
    val searchQ by viewModel.farmerSearchQuery.collectAsState()
    val list by viewModel.filteredFarmers.collectAsState()
    val uniqueVillages by viewModel.uniqueVillages.collectAsState()
    val selectedVillage by viewModel.selectedVillageFilter.collectAsState()
    val selectedStatus by viewModel.selectedFilterStatus.collectAsState()

    var expandedFarmerId by remember { mutableStateOf<Long?>(null) }
    var showAddFieldsDialogForFarmerId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteFarmer by remember { mutableStateOf<FarmerWithStats?>(null) }
    var showPinCheckForDeleteFarmer by remember { mutableStateOf(false) }
    var editingFarmer by remember { mutableStateOf<Farmer?>(null) }

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Upper Title Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Farmer Records Directory",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        // Filters Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            // Search field
            OutlinedTextField(
                value = searchQ,
                onValueChange = { viewModel.farmerSearchQuery.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farmer_search_input"),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                placeholder = { Text("Search by name, village, phone...", fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filtering Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status Filter
                FilterChip(
                    selected = selectedStatus == null || selectedStatus == "All",
                    onClick = { viewModel.selectedFilterStatus.value = "All" },
                    label = { Text("All Status") }
                )
                FilterChip(
                    selected = selectedStatus == "Pending",
                    onClick = { viewModel.selectedFilterStatus.value = "Pending" },
                    label = { Text("Pending Payments") }
                )
                FilterChip(
                    selected = selectedStatus == "Paid",
                    onClick = { viewModel.selectedFilterStatus.value = "Paid" },
                    label = { Text("Fully Paid") }
                )

                if (uniqueVillages.isNotEmpty()) {
                    VerticalDivider(modifier = Modifier.height(20.dp))
                    
                    // Village Filters
                    FilterChip(
                        selected = selectedVillage == null,
                        onClick = { viewModel.selectedVillageFilter.value = null },
                        label = { Text("All Villages") }
                    )

                    uniqueVillages.forEach { village ->
                        FilterChip(
                            selected = selectedVillage == village,
                            onClick = { viewModel.selectedVillageFilter.value = village },
                            label = { Text(village) }
                        )
                    }
                }
            }
        }

        // List representation
        if (list.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(imageVector = Icons.Default.Group, contentDescription = null, modifier = Modifier.size(52.dp), tint = Color.LightGray)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No farmers match criteria", fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    Text("Add your first customer in the 'Add New' screen", fontSize = 12.sp, color = Color.Gray)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list) { item ->
                    FarmerItemCard(
                        item = item,
                        isExpanded = expandedFarmerId == item.farmer.id,
                        onExpandToggle = {
                            expandedFarmerId = if (expandedFarmerId == item.farmer.id) null else item.farmer.id
                        },
                        onCall = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${item.farmer.phone}"))
                            context.startActivity(intent)
                        },
                        onAddField = {
                            showAddFieldsDialogForFarmerId = item.farmer.id
                        },
                        onDelete = {
                            val pin = viewModel.getSecurityPin()
                            if (pin.isNotEmpty()) {
                                pendingDeleteFarmer = item
                                showPinCheckForDeleteFarmer = true
                            } else {
                                pendingDeleteFarmer = item
                            }
                        },
                        onEdit = {
                            editingFarmer = item.farmer
                        }
                    )
                }
            }
        }
    }

    // Modal dialog to Add Field
    if (showAddFieldsDialogForFarmerId != null) {
        val farmerId = showAddFieldsDialogForFarmerId!!
        val farmerName = list.find { it.farmer.id == farmerId }?.farmer?.name ?: ""
        var fieldName by remember { mutableStateOf("") }
        var bighaInput by remember { mutableStateOf("") }
        var bissaInput by remember { mutableStateOf("") }

        Dialog(onDismissRequest = { showAddFieldsDialogForFarmerId = null }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Add Field for $farmerName", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = fieldName,
                        onValueChange = { if (it.length <= 20) fieldName = capitalizeWords(filterNoDigits(it)) },
                        label = { Text("Field Name") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bighaInput,
                            onValueChange = { bighaInput = filterDecimal(it) },
                            label = { Text("Bigha") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = bissaInput,
                            onValueChange = { bissaInput = filterDecimal(it) },
                            label = { Text("Bissa") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showAddFieldsDialogForFarmerId = null }, modifier = Modifier.weight(1f)) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val dBigha = bighaInput.toDoubleOrNull() ?: 0.0
                                val dBissa = bissaInput.toDoubleOrNull() ?: 0.0
                                val dArea = dBigha + (dBissa / 20.0)
                                if (fieldName.isNotBlank() && dArea > 0) {
                                    viewModel.addField(farmerId, fieldName, dArea, "Bigha", "")
                                    showAddFieldsDialogForFarmerId = null
                                } else {
                                    Toast.makeText(context, "Please enter valid field details", Toast.LENGTH_SHORT).show()
                                }
                              },
                            modifier = Modifier.weight(1f).testTag("dialog_submit_field")
                        ) {
                            Text("Save Field")
                        }
                    }
                }
            }
        }
    }

    if (showPinCheckForDeleteFarmer && pendingDeleteFarmer != null) {
        val correctPin = viewModel.getSecurityPin()
        PinVerificationDialog(
            correctPin = correctPin,
            onDismiss = {
                showPinCheckForDeleteFarmer = false
                pendingDeleteFarmer = null
            },
            onVerified = {
                showPinCheckForDeleteFarmer = false
            }
        )
    }

    if (pendingDeleteFarmer != null && !showPinCheckForDeleteFarmer) {
        val farmerWithStats = pendingDeleteFarmer!!
        AlertDialog(
            onDismissRequest = { pendingDeleteFarmer = null },
            title = { Text("Delete Customer Profile?") },
            text = { Text("Are you sure you want to delete ${farmerWithStats.farmer.name} and all associated records? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteFarmer(farmerWithStats.farmer.id, farmerWithStats.farmer.name)
                        Toast.makeText(context, "Deleted ${farmerWithStats.farmer.name}", Toast.LENGTH_SHORT).show()
                        pendingDeleteFarmer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFarmer = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (editingFarmer != null) {
        val original = editingFarmer!!
        var editName by remember(original) { mutableStateOf(original.name) }
        var editPhone by remember(original) { mutableStateOf(original.phone) }
        var editVillage by remember(original) { mutableStateOf(original.village) }
        var editNotes by remember(original) { mutableStateOf(original.notes) }
        var showEditPinCheck by remember { mutableStateOf(false) }

        val uniqueVillages by viewModel.uniqueVillages.collectAsState()
        var editVillageSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
        var showEditVillageSuggestions by remember { mutableStateOf(false) }
        var isAutofillingEditVillage by remember { mutableStateOf(false) }

        LaunchedEffect(editVillage, uniqueVillages) {
            if (isAutofillingEditVillage) {
                isAutofillingEditVillage = false
                editVillageSuggestions = emptyList()
                showEditVillageSuggestions = false
                return@LaunchedEffect
            }
            if (editVillage.isBlank()) {
                editVillageSuggestions = emptyList()
                showEditVillageSuggestions = false
            } else {
                val filtered = uniqueVillages.filter {
                    it.contains(editVillage, ignoreCase = true) && !it.equals(editVillage, ignoreCase = true)
                }
                editVillageSuggestions = filtered
                showEditVillageSuggestions = filtered.isNotEmpty()
            }
        }

        Dialog(onDismissRequest = { editingFarmer = null }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Edit Farmer Details", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { if (it.length <= 20) editName = capitalizeWords(filterTextOnly(it)) },
                        label = { Text("Farmer Name") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_farmer_name"),
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = {
                            val filtered = filterInteger(it)
                            if (filtered.length <= 10) {
                                editPhone = filtered
                            }
                        },
                        label = { Text("Mobile Number") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_farmer_phone"),
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editVillage,
                        onValueChange = { if (it.length <= 20) editVillage = capitalizeWords(filterTextOnly(it)) },
                        label = { Text("Village / Location Name") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_farmer_village"),
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true
                    )

                    if (showEditVillageSuggestions && editVillageSuggestions.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Suggested Villages",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    fontWeight = FontWeight.Bold
                                )
                                editVillageSuggestions.forEach { suggestedVillage ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                isAutofillingEditVillage = true
                                                editVillage = suggestedVillage
                                                editVillageSuggestions = emptyList()
                                                showEditVillageSuggestions = false
                                            }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = suggestedVillage,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowForward,
                                            contentDescription = "Select suggestion",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            onClick = { editingFarmer = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = {
                                if (editName.isBlank() || editPhone.isBlank() || editVillage.isBlank()) {
                                    Toast.makeText(context, "Full Name, Mobile, and Village are required", Toast.LENGTH_SHORT).show()
                                } else {
                                    val pin = viewModel.getSecurityPin()
                                    if (pin.isNotEmpty()) {
                                        showEditPinCheck = true
                                    } else {
                                        val updated = original.copy(
                                            name = editName.trim(),
                                            phone = editPhone.trim(),
                                            village = editVillage.trim(),
                                            notes = ""
                                        )
                                        viewModel.editFarmer(updated)
                                        Toast.makeText(context, "Farmer details updated successfully!", Toast.LENGTH_SHORT).show()
                                        editingFarmer = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("edit_farmer_save_btn")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        if (showEditPinCheck) {
            val correctPin = viewModel.getSecurityPin()
            PinVerificationDialog(
                correctPin = correctPin,
                onDismiss = { showEditPinCheck = false },
                onVerified = {
                    showEditPinCheck = false
                    val updated = original.copy(
                        name = editName.trim(),
                        phone = editPhone.trim(),
                        village = editVillage.trim(),
                        notes = ""
                    )
                    viewModel.editFarmer(updated)
                    Toast.makeText(context, "Farmer details updated successfully!", Toast.LENGTH_SHORT).show()
                    editingFarmer = null
                }
            )
        }
    }
}

@Composable
fun FarmerItemCard(
    item: FarmerWithStats,
    isExpanded: Boolean,
    onExpandToggle: () -> Unit,
    onCall: () -> Unit,
    onAddField: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onExpandToggle),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = item.farmer.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(24.dp).testTag("farmer_edit_${item.farmer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Farmer Details",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = item.farmer.village, fontSize = 12.sp, color = Color.Gray)
                    }
                }

                Row {
                    // Call Button
                    IconButton(
                        onClick = onCall,
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50.dp)
                            )
                            .testTag("farmer_call_${item.farmer.id}")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call Customer", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete customer", tint = Color.Red, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick calculations display
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Work", fontSize = 10.sp, color = Color.Gray)
                    Text("₹${formatCurrency(item.totalWorkAmount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Column {
                    Text("Paid Amount", fontSize = 10.sp, color = Color.Gray)
                    Text("₹${formatCurrency(item.totalPaidAmount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
                Column {
                    Text("Pending Balance", fontSize = 10.sp, color = Color.Gray)
                    val color = if (item.pendingAmount > 0) Color(0xFFC62828) else Color.DarkGray
                    Text("₹${formatCurrency(item.pendingAmount)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = color)
                }
            }

            // Expanded view containing Fields list, work logs, past payments
            if (isExpanded) {
                Spacer(modifier = Modifier.height(16.dp))
                Divider()
                Spacer(modifier = Modifier.height(10.dp))

                // Fields summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fields (${item.fields.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = onAddField) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Field", fontSize = 11.sp)
                    }
                }

                if (item.fields.isEmpty()) {
                    Text("No fields recorded. Touch 'Add Field' to log farm details.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    item.fields.forEach { field ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("• ${field.name}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(formatArea(field.area, field.unit), fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }



                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total works: ${item.workCount}", fontSize = 11.sp, color = Color.Gray)
                    Text("Last work: ${item.lastActivityDate?.let { formatDate(it) } ?: "Never"}", fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
    }
}

// ---------------- ADD MODULE SCREEN ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(viewModel: AppViewModel, initialTab: Int) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    val context = LocalContext.current

    val tabTitles = listOf("Farmer", "Work Entry", "Payment", "Expense")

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
                text = "Record Entry Hub",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        // Subtabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(20.dp)
        ) {
            when (selectedTab) {
                0 -> AddFarmerForm(viewModel)
                1 -> AddWorkEntryForm(viewModel, onAddNewFarmer = { selectedTab = 0 })
                2 -> AddPaymentForm(viewModel, onAddNewFarmer = { selectedTab = 0 })
                3 -> AddExpenseForm(viewModel)
            }
        }
    }
}

// Subform 1: Farmer
@Composable
fun AddFarmerForm(viewModel: AppViewModel) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    
    // Contact Suggestions State
    var suggestedContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(false) }
    var isAutofilling by remember { mutableStateOf(false) }
    var lastModifiedField by remember { mutableStateOf("") } // "name" or "phone"

    // Village Suggestions State
    val uniqueVillages by viewModel.uniqueVillages.collectAsState()
    var villageSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var showVillageSuggestions by remember { mutableStateOf(false) }
    var isAutofillingVillage by remember { mutableStateOf(false) }
    
    // Initial Field States (Optional)
    var fieldName by remember { mutableStateOf("") }
    var fieldBighaInput by remember { mutableStateOf("") }
    var fieldBissaInput by remember { mutableStateOf("") }
    var fieldNotes by remember { mutableStateOf("") }
    
    val context = LocalContext.current

    LaunchedEffect(name, phone) {
        if (isAutofilling) {
            isAutofilling = false
            suggestedContacts = emptyList()
            showSuggestions = false
            return@LaunchedEffect
        }
        val searchByPhone = (lastModifiedField == "phone")
        val query = if (searchByPhone) phone else name
        if (query.trim().isNotEmpty()) {
            val permission = android.Manifest.permission.READ_CONTACTS
            if (ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                val results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    fetchContacts(context, query, searchByPhone)
                }
                suggestedContacts = results
                showSuggestions = results.isNotEmpty()
            } else {
                suggestedContacts = emptyList()
                showSuggestions = false
            }
        } else {
            suggestedContacts = emptyList()
            showSuggestions = false
        }
    }

    LaunchedEffect(village, uniqueVillages) {
        if (isAutofillingVillage) {
            isAutofillingVillage = false
            villageSuggestions = emptyList()
            showVillageSuggestions = false
            return@LaunchedEffect
        }
        if (village.isBlank()) {
            villageSuggestions = emptyList()
            showVillageSuggestions = false
        } else {
            val filtered = uniqueVillages.filter {
                it.contains(village, ignoreCase = true) && !it.equals(village, ignoreCase = true)
            }
            villageSuggestions = filtered
            showVillageSuggestions = filtered.isNotEmpty()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("New Farmer", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            Button(
                onClick = {
                    if (name.isBlank() || phone.isBlank() || village.isBlank()) {
                        Toast.makeText(context, "Full Name, Mobile, and Village are required", Toast.LENGTH_SHORT).show()
                    } else if (fieldName.isBlank()) {
                        Toast.makeText(context, "Initial Field Name is required", Toast.LENGTH_SHORT).show()
                    } else {
                        val bigha = fieldBighaInput.toDoubleOrNull() ?: 0.0
                        val bissa = fieldBissaInput.toDoubleOrNull() ?: 0.0
                        val areaParsed = bigha + (bissa / 20.0)
                        if (areaParsed <= 0) {
                            Toast.makeText(context, "Please enter a valid numeric field area size (Bigha / Bissa)", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.addFarmer(
                                name = name,
                                phone = phone,
                                village = village,
                                notes = notes,
                                fieldName = fieldName,
                                fieldArea = areaParsed,
                                fieldUnit = "Bigha",
                                fieldNotes = if (fieldNotes.isBlank()) null else fieldNotes
                            )
                            Toast.makeText(context, "Saved farmer customer: $name", Toast.LENGTH_SHORT).show()
                            name = ""
                            phone = ""
                            village = ""
                            notes = ""
                            fieldName = ""
                            fieldBighaInput = ""
                            fieldBissaInput = ""
                            fieldNotes = ""
                        }
                    }
                },
                modifier = Modifier
                    .height(40.dp)
                    .testTag("submit_farmer_btn"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 20) {
                        name = capitalizeWords(filterTextOnly(it))
                        lastModifiedField = "name"
                    }
                },
                label = { Text("Farmer Name") },
                modifier = Modifier.fillMaxWidth().testTag("add_farmer_name"),
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true
            )

            DropdownMenu(
                expanded = showSuggestions && suggestedContacts.isNotEmpty() && lastModifiedField == "name",
                onDismissRequest = { showSuggestions = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContactPhone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Suggested Contacts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    suggestedContacts.forEachIndexed { index, contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    isAutofilling = true
                                    name = capitalizeWords(contact.name)
                                    val cleanedPhone = contact.phone.filter { it.isDigit() }.takeLast(10)
                                    phone = cleanedPhone
                                    suggestedContacts = emptyList()
                                    showSuggestions = false
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = contact.name.take(1).uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = contact.phone,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Select suggestion",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (index < suggestedContacts.size - 1) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 58.dp, end = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = phone,
                onValueChange = {
                    val filtered = filterInteger(it)
                    if (filtered.length <= 10) {
                        phone = filtered
                        lastModifiedField = "phone"
                    }
                },
                label = { Text("Mobile Number") },
                modifier = Modifier.fillMaxWidth().testTag("add_farmer_phone"),
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true
            )

            DropdownMenu(
                expanded = showSuggestions && suggestedContacts.isNotEmpty() && lastModifiedField == "phone",
                onDismissRequest = { showSuggestions = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContactPhone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Suggested Contacts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    suggestedContacts.forEachIndexed { index, contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    isAutofilling = true
                                    name = capitalizeWords(contact.name)
                                    val cleanedPhone = contact.phone.filter { it.isDigit() }.takeLast(10)
                                    phone = cleanedPhone
                                    suggestedContacts = emptyList()
                                    showSuggestions = false
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = contact.name.take(1).uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = contact.phone,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Select suggestion",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (index < suggestedContacts.size - 1) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 58.dp, end = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = village,
                onValueChange = { if (it.length <= 20) village = capitalizeWords(filterTextOnly(it)) },
                label = { Text("Village / Location Name") },
                modifier = Modifier.fillMaxWidth().testTag("add_farmer_village"),
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true
            )

            DropdownMenu(
                expanded = showVillageSuggestions && villageSuggestions.isNotEmpty(),
                onDismissRequest = { showVillageSuggestions = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Suggested Villages",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.Bold
                        )
                        villageSuggestions.forEach { suggestedVillage ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        isAutofillingVillage = true
                                        village = suggestedVillage
                                        villageSuggestions = emptyList()
                                        showVillageSuggestions = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = suggestedVillage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = "Select suggestion",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }

        // Expandable or optional field details section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Add Initial Field", 
                    fontWeight = FontWeight.Bold, 
                    fontSize = 14.sp, 
                    color = MaterialTheme.colorScheme.primary
                )
                
                OutlinedTextField(
                    value = fieldName,
                    onValueChange = { if (it.length <= 20) fieldName = capitalizeWords(filterNoDigits(it)) },
                    label = { Text("Field Name") },
                    modifier = Modifier.fillMaxWidth().testTag("add_farmer_field_name"),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(), 
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = fieldBighaInput,
                        onValueChange = { fieldBighaInput = filterDecimal(it) },
                        label = { Text("Bigha") },
                        modifier = Modifier.weight(1f).testTag("add_farmer_field_bigha"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fieldBissaInput,
                        onValueChange = { fieldBissaInput = filterDecimal(it) },
                        label = { Text("Bissa") },
                        modifier = Modifier.weight(1f).testTag("add_farmer_field_bissa"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            }
        }
    }
}

// Subform 2: Tractor
@Composable
fun AddTractorForm(viewModel: AppViewModel) {
    val context = LocalContext.current
    val tractors by viewModel.rawTractors.collectAsState(initial = emptyList())
    var showDeleteConfirmation by remember { mutableStateOf<Long?>(null) }
    var showPinCheckForDelete by remember { mutableStateOf(false) }

    if (tractors.isNotEmpty()) {
        val tractor = tractors.first()
        
        // Show PIN check dialog if needed
        if (showPinCheckForDelete) {
            val correctPin = viewModel.getSecurityPin()
            if (correctPin.isNotEmpty()) {
                PinVerificationDialog(
                    correctPin = correctPin,
                    onDismiss = { showPinCheckForDelete = false },
                    onVerified = {
                        showPinCheckForDelete = false
                        showDeleteConfirmation = tractor.id
                    }
                )
            } else {
                showPinCheckForDelete = false
                showDeleteConfirmation = tractor.id
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Active Tractor", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                        }
                        Column {
                            Text(tractor.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            if (tractor.model.isNotBlank()) {
                                Text(tractor.model, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Tractor Number", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                            Text(tractor.registrationNumber, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        
                        Text(
                            text = if (tractor.syncStatus == "SYNCED") "Synced with Cloud" else "Saved",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (tractor.syncStatus == "SYNCED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .background(
                                    if (tractor.syncStatus == "SYNCED") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = {
                    val correctPin = viewModel.getSecurityPin()
                    if (correctPin.isNotEmpty()) {
                        showPinCheckForDelete = true
                    } else {
                        showDeleteConfirmation = tractor.id
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("delete_tractor_btn"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Remove Tractor", fontWeight = FontWeight.Bold)
            }
        }

        if (showDeleteConfirmation != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmation = null },
                title = { Text("Remove Tractor?") },
                text = { Text("Are you sure you want to remove this tractor? All future works will require a new tractor to be registered.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteTractor(tractor.id)
                            Toast.makeText(context, "Tractor removed successfully", Toast.LENGTH_SHORT).show()
                            showDeleteConfirmation = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Remove")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmation = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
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
                        viewModel.addTractor(name, model, regNo)
                        Toast.makeText(context, "Saved Tractor registration", Toast.LENGTH_SHORT).show()
                        name = ""
                        model = ""
                        regNo = ""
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

// Subform 3: Work Entry
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWorkEntryForm(viewModel: AppViewModel, onAddNewFarmer: () -> Unit = {}) {
    val farmers by viewModel.farmersWithStats.collectAsState()
    val tractors by viewModel.rawTractors.collectAsState(initial = emptyList())

    var selectedFarmerId by remember { mutableStateOf<Long?>(null) }
    var selectedFieldId by remember { mutableStateOf<Long?>(null) }
    var selectedTractorId by remember { mutableStateOf<Long?>(null) }

    var workType by remember { mutableStateOf("") }
    var bighaInput by remember { mutableStateOf("") }
    var bissaInput by remember { mutableStateOf("") }
    var rateInput by remember { mutableStateOf("") }
    var trolleyAmountInput by remember { mutableStateOf("") }
    var roundOption by remember { mutableStateOf("1") } // "1", "2", "More"
    var customRoundsInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Text query state for the Farmer Input Box
    var farmerSearchText by remember { mutableStateOf("") }

    // Quick Add Field states
    var showQuickAddField by remember { mutableStateOf(false) }
    var quickFieldName by remember { mutableStateOf("") }
    var quickBighaInput by remember { mutableStateOf("") }
    var quickBissaInput by remember { mutableStateOf("") }
    var newlyAddedFieldName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(farmers, newlyAddedFieldName) {
        val nameToFind = newlyAddedFieldName
        if (nameToFind != null && selectedFarmerId != null) {
            val currentFarmerFields = farmers.find { it.farmer.id == selectedFarmerId }?.fields ?: emptyList()
            val matchedField = currentFarmerFields.find { it.name.equals(nameToFind, ignoreCase = true) }
            if (matchedField != null) {
                selectedFieldId = matchedField.id
                val bVal = matchedField.area.toInt()
                val bisVal = Math.round((matchedField.area - bVal) * 20.0).toInt()
                bighaInput = bVal.toString()
                bissaInput = if (bisVal > 0) bisVal.toString() else "0"
                newlyAddedFieldName = null
            }
        }
    }

    // Whenever selectedFarmerId is set or changed to non-null, sync the text field value
    LaunchedEffect(selectedFarmerId) {
        val currentSelectedName = farmers.find { it.farmer.id == selectedFarmerId }?.farmer?.name
        if (currentSelectedName != null) {
            farmerSearchText = currentSelectedName
        }
    }

    LaunchedEffect(workType) {
        if (workType.equals("Cultivator", ignoreCase = true)) {
            val defRate = viewModel.getDefaultRateCultivator()
            if (defRate > 0.0) {
                rateInput = if (defRate % 1.0 == 0.0) {
                    defRate.toInt().toString()
                } else {
                    String.format(Locale.getDefault(), "%.2f", defRate)
                }
            } else {
                rateInput = ""
            }
        } else if (workType.equals("Rotavator", ignoreCase = true)) {
            val defRate = viewModel.getDefaultRateRotavator()
            if (defRate > 0.0) {
                rateInput = if (defRate % 1.0 == 0.0) {
                    defRate.toInt().toString()
                } else {
                    String.format(Locale.getDefault(), "%.2f", defRate)
                }
            } else {
                rateInput = ""
            }
        } else {
            rateInput = ""
        }
    }

    val isTrolleyOrThresher = workType.equals("Trolley (Mitti)", ignoreCase = true) || 
                              workType.equals("Trolley (Gobar)", ignoreCase = true) || 
                              workType.equals("Thresher", ignoreCase = true)
    val isRoundApplicable = workType.equals("Rotavator", ignoreCase = true) || 
                            workType.equals("Cultivator", ignoreCase = true)

    val currentRounds = when (roundOption) {
        "1" -> 1
        "2" -> 2
        else -> customRoundsInput.toIntOrNull()?.coerceAtLeast(3) ?: 3
    }

    // Instant Interactive Amount Calculation
    val computedAmount by remember(workType, bighaInput, bissaInput, rateInput, trolleyAmountInput, roundOption, customRoundsInput) {
        derivedStateOf {
            if (isTrolleyOrThresher) {
                trolleyAmountInput.toDoubleOrNull() ?: 0.0
            } else {
                val bigha = bighaInput.toDoubleOrNull() ?: 0.0
                val bissa = bissaInput.toDoubleOrNull() ?: 0.0
                val rate = rateInput.toDoubleOrNull() ?: 0.0
                val base = (bigha + (bissa / 20.0)) * rate
                if (isRoundApplicable) {
                    base * currentRounds
                } else {
                    base
                }
            }
        }
    }

    val context = LocalContext.current

    // Expanded drop states
    var farmExp by remember { mutableStateOf(false) }
    var fieldExp by remember { mutableStateOf(false) }
    var tractExp by remember { mutableStateOf(false) }
    var workTypeExp by remember { mutableStateOf(false) }

    val workTypes = listOf("Rotavator", "Cultivator", "Trolley (Mitti)", "Trolley (Gobar)", "Thresher")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Record Daily Tractor Work Completed", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)

        if (farmers.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("⚠️ No farmers in directory. Please record a farmer customer first before compiling work logs.", color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    Button(
                        onClick = onAddNewFarmer,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Add New Farmer")
                    }
                }
            }
        } else {
            // Select Farmer via Searchable Autocomplete Text Field
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = farmerSearchText,
                    onValueChange = { query ->
                        val filtered = capitalizeWords(filterTextOnly(query))
                        farmerSearchText = filtered
                        val matchedFarmer = farmers.find { it.farmer.name.equals(filtered, ignoreCase = true) }
                        if (matchedFarmer != null) {
                            selectedFarmerId = matchedFarmer.farmer.id
                        } else {
                            selectedFarmerId = null
                        }
                        farmExp = true
                    },
                    label = { Text("Select Farmer Customer") },
                    placeholder = { Text("Type name or village...") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { farmExp = !farmExp }) {
                            Icon(if (farmExp) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("select_farmer_trigger"),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                val filteredFarmers = if (farmerSearchText.isBlank()) {
                    farmers
                } else {
                    farmers.filter {
                        it.farmer.name.contains(farmerSearchText, ignoreCase = true) ||
                        it.farmer.village.contains(farmerSearchText, ignoreCase = true)
                    }
                }

                DropdownMenu(
                    expanded = farmExp,
                    onDismissRequest = { farmExp = false },
                    properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                    modifier = Modifier.fillMaxWidth(0.85f)
                ) {
                    if (filteredFarmers.isEmpty()) {
                        DropdownMenuItem(
                            text = { 
                                Text(
                                    text = "No farmer exists. + Add New Farmer", 
                                    color = MaterialTheme.colorScheme.primary, 
                                    fontWeight = FontWeight.Bold
                                ) 
                            },
                            onClick = {
                                farmExp = false
                                onAddNewFarmer()
                            }
                        )
                    } else {
                        filteredFarmers.forEach { fw ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(fw.farmer.name, fontWeight = FontWeight.SemiBold)
                                        Text("Village: ${fw.farmer.village}", fontSize = 11.sp, color = Color.Gray)
                                    }
                                },
                                onClick = {
                                    selectedFarmerId = fw.farmer.id
                                    selectedFieldId = null
                                    farmerSearchText = fw.farmer.name
                                    farmExp = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("+ Add New Farmer", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                            onClick = {
                                farmExp = false
                                onAddNewFarmer()
                            }
                        )
                    }
                }
            }

            if (selectedFarmerId != null) {
                // Work Type Selection with NO default selection
                Box {
                    val workBtnText = if (workType.isEmpty()) "Select Work Type" else workType
                    OutlinedButton(onClick = { workTypeExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("select_work_type_trigger")) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(workBtnText, color = if (workType.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    }
                    DropdownMenu(expanded = workTypeExp, onDismissRequest = { workTypeExp = false }) {
                        workTypes.forEach { wt ->
                            DropdownMenuItem(text = { Text(wt) }, onClick = {
                                if (!wt.equals("Cultivator", ignoreCase = true) && !wt.equals("Rotavator", ignoreCase = true)) {
                                    selectedFieldId = null
                                }
                                workType = wt
                                workTypeExp = false
                            })
                        }
                    }
                }

                // If work type is cultivator or rotavator then show select field
                if (workType.equals("Cultivator", ignoreCase = true) || workType.equals("Rotavator", ignoreCase = true)) {
                    val selectedFarmerFields = farmers.find { it.farmer.id == selectedFarmerId }?.fields ?: emptyList()
                    Box {
                        val buttonText = selectedFarmerFields.find { it.id == selectedFieldId }?.name ?: "Select Field (Optional)"
                        OutlinedButton(onClick = { fieldExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(buttonText)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = fieldExp, onDismissRequest = { fieldExp = false }) {
                            DropdownMenuItem(text = { Text("None") }, onClick = { selectedFieldId = null; fieldExp = false })
                            selectedFarmerFields.forEach { fld ->
                                val displayArea = formatArea(fld.area, fld.unit)
                                DropdownMenuItem(text = { Text("${fld.name} ($displayArea)") }, onClick = {
                                    selectedFieldId = fld.id
                                    val bVal = fld.area.toInt()
                                    val bisVal = Math.round((fld.area - bVal) * 20.0).toInt()
                                    bighaInput = bVal.toString()
                                    bissaInput = if (bisVal > 0) bisVal.toString() else "0"
                                    fieldExp = false
                                })
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("+ Add New Field", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    fieldExp = false
                                    showQuickAddField = true
                                }
                            )
                        }
                    }
                }
            }

            // Only show other inputs when a work type is selected
            if (selectedFarmerId != null && workType.isNotEmpty()) {
                if (isTrolleyOrThresher) {
                    OutlinedTextField(
                        value = trolleyAmountInput,
                        onValueChange = { trolleyAmountInput = filterDecimal(it) },
                        label = { Text("Enter Amount (₹)") },
                        modifier = Modifier.fillMaxWidth().testTag("work_trolley_amount_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        leadingIcon = { Text("₹", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, end = 4.dp)) },
                        singleLine = true
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = bighaInput,
                            onValueChange = { if (selectedFieldId == null) bighaInput = filterDecimal(it) },
                            enabled = selectedFieldId == null,
                            label = { Text("Bigha") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            modifier = Modifier.weight(1f).height(72.dp).testTag("work_bigha_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = bissaInput,
                            onValueChange = { if (selectedFieldId == null) bissaInput = filterDecimal(it) },
                            enabled = selectedFieldId == null,
                            label = { Text("Bissa") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            modifier = Modifier.weight(1f).height(72.dp).testTag("work_bissa_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = rateInput,
                            onValueChange = { rateInput = filterDecimal(it) },
                            label = { Text("Rate") },
                            placeholder = { Text("Rate") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            modifier = Modifier.weight(1.3f).height(72.dp).testTag("work_rate_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                }

                // Rounds option for Rotavator or Cultivator
                if (isRoundApplicable) {
                    val roundsFocusRequester = remember { FocusRequester() }

                    LaunchedEffect(roundOption) {
                        if (roundOption == "More") {
                            kotlinx.coroutines.delay(100)
                            try {
                                roundsFocusRequester.requestFocus()
                            } catch (_: Exception) {}
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select Rounds", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Radio button for 1
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { roundOption = "1" }
                            ) {
                                RadioButton(
                                    selected = roundOption == "1",
                                    onClick = { roundOption = "1" }
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("1", fontSize = 13.sp)
                            }

                            // Radio button for 2
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { roundOption = "2" }
                            ) {
                                RadioButton(
                                    selected = roundOption == "2",
                                    onClick = { roundOption = "2" }
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("2", fontSize = 13.sp)
                            }

                            // Radio button for More
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { roundOption = "More" }
                            ) {
                                RadioButton(
                                    selected = roundOption == "More",
                                    onClick = { roundOption = "More" }
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("More", fontSize = 13.sp)
                            }

                            // Small square size box at the right of More (the 3rd button)
                            if (roundOption == "More") {
                                androidx.compose.foundation.text.BasicTextField(
                                    value = customRoundsInput,
                                    onValueChange = { input ->
                                        val digitsOnly = input.filter { it.isDigit() }
                                        if (digitsOnly.isEmpty()) {
                                            customRoundsInput = ""
                                        } else {
                                            val num = digitsOnly.toIntOrNull()
                                            if (num != null && num in 3..9) {
                                                customRoundsInput = digitsOnly
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                                        .focusRequester(roundsFocusRequester)
                                        .testTag("custom_rounds_input"),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    decorationBox = { innerTextField ->
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            innerTextField()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Display Interactive Calculation (only shown for non-manual amount work types)
                if (!isTrolleyOrThresher) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Amount", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("₹${formatCurrency(computedAmount)}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Button(
                    onClick = {
                        val finalArea: Double
                        val finalRate: Double
                        val finalNotes: String

                        if (isTrolleyOrThresher) {
                            val amt = trolleyAmountInput.toDoubleOrNull() ?: 0.0
                            if (amt <= 0) {
                                Toast.makeText(context, "Amount is required and must be greater than zero", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            finalArea = 1.0
                            finalRate = amt
                            finalNotes = notes
                        } else {
                            val dBigha = bighaInput.toDoubleOrNull() ?: 0.0
                            val dBissa = bissaInput.toDoubleOrNull() ?: 0.0
                            val baseArea = dBigha + (dBissa / 20.0)
                            val dRate = rateInput.toDoubleOrNull() ?: 0.0

                            if (baseArea <= 0 || dRate <= 0) {
                                Toast.makeText(context, "Area (Bigha/Bissa) and rate are required", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            if (isRoundApplicable) {
                                finalArea = baseArea * currentRounds
                                finalRate = dRate
                                finalNotes = if (currentRounds > 1) {
                                    if (notes.isNotBlank()) "$notes (Rounds: $currentRounds)" else "Rounds: $currentRounds"
                                } else {
                                    notes
                                }
                            } else {
                                finalArea = baseArea
                                finalRate = dRate
                                finalNotes = notes
                            }
                        }

                        viewModel.addWorkEntry(
                            date = System.currentTimeMillis(),
                            farmerId = selectedFarmerId!!,
                            fieldId = selectedFieldId,
                            workType = workType,
                            area = finalArea,
                            rate = finalRate,
                            tractorId = selectedTractorId ?: 0L,
                            notes = finalNotes
                        )
                        Toast.makeText(context, "Work record compiled successfully", Toast.LENGTH_SHORT).show()
                        bighaInput = ""
                        bissaInput = ""
                        rateInput = ""
                        trolleyAmountInput = ""
                        roundOption = "1"
                        customRoundsInput = ""
                        notes = ""
                        selectedFieldId = null
                        selectedFarmerId = null
                        farmerSearchText = ""
                        workType = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_work_entry_btn")
                ) {
                    Text("Confirm & Record Work", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    if (showQuickAddField && selectedFarmerId != null) {
        val farmerName = farmers.find { it.farmer.id == selectedFarmerId }?.farmer?.name ?: ""
        Dialog(onDismissRequest = { showQuickAddField = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Add Field for $farmerName", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = quickFieldName,
                        onValueChange = { if (it.length <= 20) quickFieldName = capitalizeWords(filterNoDigits(it)) },
                        label = { Text("Field Name") },
                        modifier = Modifier.fillMaxWidth().testTag("quick_field_name_input"),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quickBighaInput,
                            onValueChange = { quickBighaInput = filterDecimal(it) },
                            label = { Text("Bigha") },
                            modifier = Modifier.weight(1f).testTag("quick_field_bigha_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = quickBissaInput,
                            onValueChange = { quickBissaInput = filterDecimal(it) },
                            label = { Text("Bissa") },
                            modifier = Modifier.weight(1f).testTag("quick_field_bissa_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showQuickAddField = false }, modifier = Modifier.weight(1f)) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val dBigha = quickBighaInput.toDoubleOrNull() ?: 0.0
                                val dBissa = quickBissaInput.toDoubleOrNull() ?: 0.0
                                val dArea = dBigha + (dBissa / 20.0)
                                if (quickFieldName.isNotBlank() && dArea > 0) {
                                    viewModel.addField(selectedFarmerId!!, quickFieldName, dArea, "Bigha", "")
                                    newlyAddedFieldName = quickFieldName
                                    // Reset inputs
                                    quickFieldName = ""
                                    quickBighaInput = ""
                                    quickBissaInput = ""
                                    showQuickAddField = false
                                } else {
                                    Toast.makeText(context, "Please enter valid field details", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("quick_field_save_btn")
                        ) {
                            Text("Save Field")
                        }
                    }
                }
            }
        }
    }
}

// Subform 4: Payment
@Composable
fun AddPaymentForm(viewModel: AppViewModel, onAddNewFarmer: () -> Unit = {}) {
    val farmers by viewModel.farmersWithStats.collectAsState()
    var selectedFarmerId by remember { mutableStateOf<Long?>(null) }
    var amountInput by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("Cash") }
    var notes by remember { mutableStateOf("") }

    val methods = listOf("Cash", "UPI", "Bank Transfer", "Other")
    val context = LocalContext.current

    var farmerExp by remember { mutableStateOf(false) }
    var methodExp by remember { mutableStateOf(false) }

    // Text query state for the Farmer Input Box
    var farmerSearchText by remember { mutableStateOf("") }

    // Whenever selectedFarmerId is set or changed to non-null, sync the text field value
    LaunchedEffect(selectedFarmerId) {
        val currentSelectedName = farmers.find { it.farmer.id == selectedFarmerId }?.farmer?.name
        if (currentSelectedName != null) {
            farmerSearchText = currentSelectedName
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Record Payment Collected", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)

        if (farmers.isEmpty()) {
            Text("⚠️ Record a farmer first to compile payment history logs.", color = Color.Gray, fontSize = 13.sp)
        } else {
            // Select Farmer Customer via Searchable Autocomplete Text Field
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = farmerSearchText,
                    onValueChange = { query ->
                        val filtered = capitalizeWords(filterTextOnly(query))
                        farmerSearchText = filtered
                        // When user types, clear selection if the typed text doesn't match the selected farmer's name exactly
                        val matchedFarmer = farmers.find { it.farmer.name.equals(filtered, ignoreCase = true) }
                        if (matchedFarmer != null) {
                            selectedFarmerId = matchedFarmer.farmer.id
                        } else {
                            selectedFarmerId = null
                        }
                        farmerExp = true
                    },
                    label = { Text("Select Farmer Customer") },
                    placeholder = { Text("Type name or mobile...") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { farmerExp = !farmerExp }) {
                            Icon(if (farmerExp) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("select_payment_farmer_trigger"),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true
                )

                val filteredFarmers = if (farmerSearchText.isBlank()) {
                    farmers
                } else {
                    farmers.filter {
                        it.farmer.name.contains(farmerSearchText, ignoreCase = true) ||
                        it.farmer.phone.contains(farmerSearchText)
                    }
                }

                DropdownMenu(
                    expanded = farmerExp,
                    onDismissRequest = { farmerExp = false },
                    properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                    modifier = Modifier.fillMaxWidth(0.85f)
                ) {
                    if (filteredFarmers.isEmpty()) {
                        DropdownMenuItem(
                            text = { 
                                Text(
                                    text = "No farmer found", 
                                    color = Color.Gray, 
                                    fontSize = 13.sp
                                ) 
                            },
                            onClick = {
                                farmerExp = false
                            }
                        )
                    } else {
                        filteredFarmers.forEach { fw ->
                            val balance = fw.pendingAmount
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(fw.farmer.name, fontWeight = FontWeight.SemiBold)
                                        Text("Village: ${fw.farmer.village} | Pending: ₹${formatCurrency(balance)}", fontSize = 11.sp, color = Color.Gray)
                                    }
                                },
                                onClick = {
                                    selectedFarmerId = fw.farmer.id
                                    farmerSearchText = fw.farmer.name
                                    if (balance > 0) amountInput = balance.toString()
                                    farmerExp = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = filterDecimal(it) },
                label = { Text("Payment Amount Received (₹)") },
                modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                leadingIcon = { Text("₹", modifier = Modifier.padding(start = 12.dp)) },
                singleLine = true
            )

            // Select payment method
            Box {
                OutlinedButton(onClick = { methodExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Payment Mode: $paymentMethod")
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                }
                DropdownMenu(expanded = methodExp, onDismissRequest = { methodExp = false }) {
                    methods.forEach { m ->
                        DropdownMenuItem(text = { Text(m) }, onClick = { paymentMethod = m; methodExp = false })
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 50) notes = capitalizeSentences(filterNoDigits(it)) },
                label = { Text("Receipt Notes (UPI Ref no, Bank branch, etc.)") },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                maxLines = 1
            )

            Button(
                onClick = {
                    val dAmt = amountInput.toDoubleOrNull() ?: 0.0
                    val selectedFarmer = farmers.find { it.farmer.id == selectedFarmerId }
                    if (selectedFarmerId == null || dAmt <= 0) {
                        Toast.makeText(context, "Farmer and valid payment amount are required", Toast.LENGTH_SHORT).show()
                    } else if (selectedFarmer != null && selectedFarmer.pendingAmount <= 0.0) {
                        Toast.makeText(context, "Cannot accept payment as pending balance for this customer is ₹0.00", Toast.LENGTH_LONG).show()
                    } else {
                        viewModel.addPayment(
                            date = System.currentTimeMillis(),
                            farmerId = selectedFarmerId!!,
                            amount = dAmt,
                            method = paymentMethod,
                            notes = notes
                        )
                        Toast.makeText(context, "Payment ledger recorded successfully!", Toast.LENGTH_SHORT).show()
                        amountInput = ""
                        notes = ""
                        selectedFarmerId = null
                        farmerSearchText = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_payment_btn")
            ) {
                Text("Confirm Payment Receipt", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

// Subform 5: Expense
@Composable
fun AddExpenseForm(viewModel: AppViewModel) {
    var category by remember { mutableStateOf("Diesel") }
    var amountInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val categories = listOf("Diesel", "Maintenance")
    val context = LocalContext.current
    var catExp by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Record Business Operation Expense", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)

        Box {
            OutlinedButton(onClick = { catExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("select_expense_category_trigger")) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Expense Category: $category")
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = catExp, onDismissRequest = { catExp = false }) {
                categories.forEach { c ->
                    DropdownMenuItem(text = { Text(c) }, onClick = { category = c; catExp = false })
                }
            }
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = filterDecimal(it) },
            label = { Text("Expense Cost Amount (₹)") },
            modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            leadingIcon = { Text("₹", modifier = Modifier.padding(start = 12.dp)) },
            singleLine = true
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { if (it.length <= 50) notes = capitalizeSentences(filterNoDigits(it)) },
            label = { Text("Expense Details (Vendor, fuel quantities...)") },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            singleLine = true,
            maxLines = 1
        )

        Button(
            onClick = {
                val dAmt = amountInput.toDoubleOrNull() ?: 0.0
                if (dAmt <= 0) {
                    Toast.makeText(context, "Valid cost required", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.addExpense(
                        date = System.currentTimeMillis(),
                        category = category,
                        amount = dAmt,
                        notes = notes
                    )
                    Toast.makeText(context, "Saved Expense entry: ₹$dAmt", Toast.LENGTH_SHORT).show()
                    amountInput = ""
                    notes = ""
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_expense_btn")
        ) {
            Text("Confirm Expense Record", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

// ---------------- REPORTS MODULE SCREEN ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(viewModel: AppViewModel) {
    val farmers by viewModel.farmersWithStats.collectAsState()
    val works by viewModel.rawWorkEntries.collectAsState(initial = emptyList())
    val payments by viewModel.rawPayments.collectAsState(initial = emptyList())
    val expenses by viewModel.rawExpenses.collectAsState(initial = emptyList())

    var selectedReportType by remember { mutableStateOf("Pending Balance") } // Monthly Report, Farmer Statement, Pending Balance
    var selectedFarmerStatementId by remember { mutableStateOf<Long?>(null) }
    var farmerSearchText by remember { mutableStateOf("") }

    var filterByDateRange by remember { mutableStateOf(false) } // All = false, Choose date = true
    val regTime = viewModel.getRegistrationTime()
    var startDate by remember(regTime) {
        mutableStateOf<Long?>(
            maxOf(
                Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis,
                regTime
            )
        )
    }
    var endDate by remember { mutableStateOf<Long?>(System.currentTimeMillis()) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(selectedReportType) {
        filterByDateRange = false
    }

    // Disabled default automatic selection of farmer

    val filteredWorks = remember(works, filterByDateRange, startDate, endDate) {
        if (filterByDateRange && startDate != null && endDate != null) {
            works.filter { it.date in startDate!!..endDate!! }
        } else {
            works
        }
    }

    val filteredPayments = remember(payments, filterByDateRange, startDate, endDate) {
        if (filterByDateRange && startDate != null && endDate != null) {
            payments.filter { it.date in startDate!!..endDate!! }
        } else {
            payments
        }
    }

    val finalFarmersList = remember(farmers, filteredWorks, filteredPayments, filterByDateRange) {
        if (!filterByDateRange) {
            farmers
        } else {
            farmers.map { fw ->
                val fWorks = filteredWorks.filter { it.farmerId == fw.farmer.id }
                val fPayments = filteredPayments.filter { it.farmerId == fw.farmer.id }
                
                val totalWork = fWorks.sumOf { it.amount }
                val totalPaid = fPayments.sumOf { it.amount }
                val pending = totalWork - totalPaid
                
                val lastWorkDate = fWorks.maxOfOrNull { it.date }
                val lastPaymentDate = fPayments.maxOfOrNull { it.date }
                val lastActivity = listOfNotNull(lastWorkDate, lastPaymentDate).maxOrNull()
                
                fw.copy(
                    totalWorkAmount = totalWork,
                    totalPaidAmount = totalPaid,
                    pendingAmount = pending,
                    lastActivityDate = lastActivity,
                    workCount = fWorks.size,
                    paymentCount = fPayments.size
                )
            }
        }
    }
    
    // Lock state
    var reportUnlocked by remember { mutableStateOf(false) }
    var showPinCheckForReport by remember { mutableStateOf(false) }

    val reportTypes = listOf("Pending Balance", "Monthly Report", "Farmer Statement", "Income & Expenses")
    val context = LocalContext.current

    val monthFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val monthList = remember(regTime) {
        val list = mutableListOf<String>()
        val regCal = Calendar.getInstance().apply { timeInMillis = regTime }
        regCal.set(Calendar.DAY_OF_MONTH, 1)
        regCal.set(Calendar.HOUR_OF_DAY, 0)
        regCal.set(Calendar.MINUTE, 0)
        regCal.set(Calendar.SECOND, 0)
        regCal.set(Calendar.MILLISECOND, 0)

        val currentCal = Calendar.getInstance()
        currentCal.set(Calendar.DAY_OF_MONTH, 1)
        currentCal.set(Calendar.HOUR_OF_DAY, 0)
        currentCal.set(Calendar.MINUTE, 0)
        currentCal.set(Calendar.SECOND, 0)
        currentCal.set(Calendar.MILLISECOND, 0)

        if (regCal.after(currentCal)) {
            list.add(monthFormat.format(currentCal.time))
        } else {
            val tempCal = currentCal.clone() as Calendar
            while (!tempCal.before(regCal)) {
                list.add(monthFormat.format(tempCal.time))
                tempCal.add(Calendar.MONTH, -1)
            }
        }
        if (list.isEmpty()) {
            list.add(monthFormat.format(Calendar.getInstance().time))
        }
        list
    }
    var selectedMonthStr by remember(monthList) { mutableStateOf(monthList.first()) }

    var repTypeMenu by remember { mutableStateOf(false) }
    var stmtFarmerExp by remember { mutableStateOf(false) }

    LaunchedEffect(selectedFarmerStatementId) {
        val currentSelectedName = farmers.find { it.farmer.id == selectedFarmerStatementId }?.farmer?.name
        if (currentSelectedName != null && farmerSearchText != currentSelectedName) {
            farmerSearchText = currentSelectedName
        }
    }

    // Re-lock or check PIN whenever report selection changes
    LaunchedEffect(selectedReportType, selectedFarmerStatementId, selectedMonthStr, startDate, endDate, filterByDateRange) {
        reportUnlocked = viewModel.getSecurityPin().isEmpty()
    }

    if (showPinCheckForReport) {
        val correctPin = viewModel.getSecurityPin()
        PinVerificationDialog(
            correctPin = correctPin,
            onDismiss = { showPinCheckForReport = false },
            onVerified = {
                showPinCheckForReport = false
                reportUnlocked = true
            }
        )
    }

    if (showStartDatePicker) {
        val cal = Calendar.getInstance()
        val regTime = viewModel.getRegistrationTime()
        val defaultTime = maxOf(startDate ?: System.currentTimeMillis(), regTime)
        cal.timeInMillis = defaultTime
        val dialog = android.app.DatePickerDialog(
            context,
            { _, year, month, day ->
                val selCal = Calendar.getInstance()
                selCal.set(year, month, day, 0, 0, 0)
                selCal.set(Calendar.MILLISECOND, 0)
                startDate = maxOf(selCal.timeInMillis, regTime)
                showStartDatePicker = false
                showEndDatePicker = true // Auto-chain to end date!
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
        dialog.datePicker.minDate = regTime
        dialog.datePicker.maxDate = endDate?.let { minOf(it, System.currentTimeMillis()) } ?: System.currentTimeMillis()
        dialog.setOnDismissListener { showStartDatePicker = false }
        dialog.show()
    }

    if (showEndDatePicker) {
        val cal = Calendar.getInstance()
        endDate?.let { cal.timeInMillis = it }
        val dialog = android.app.DatePickerDialog(
            context,
            { _, year, month, day ->
                val selCal = Calendar.getInstance()
                selCal.set(year, month, day, 23, 59, 59)
                selCal.set(Calendar.MILLISECOND, 999)
                endDate = selCal.timeInMillis
                showEndDatePicker = false
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
        startDate?.let { dialog.datePicker.minDate = it }
        dialog.datePicker.maxDate = System.currentTimeMillis()
        dialog.setOnDismissListener { showEndDatePicker = false }
        dialog.show()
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
                text = "Business Report",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        // Configuration Card
        Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Choose a Statement", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Report type selector
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { repTypeMenu = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("select_report_trigger")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(selectedReportType, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = repTypeMenu, onDismissRequest = { repTypeMenu = false }) {
                            reportTypes.forEach { rt ->
                                DropdownMenuItem(text = { Text(rt) }, onClick = { selectedReportType = rt; repTypeMenu = false })
                            }
                        }
                    }
                }

                // If Monthly Report selected, show month selector
                if (selectedReportType == "Monthly Report") {
                    var monthExp by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { monthExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("report_month_trigger")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Selected Month: $selectedMonthStr", fontSize = 13.sp)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = monthExp, onDismissRequest = { monthExp = false }) {
                            monthList.forEach { m ->
                                DropdownMenuItem(text = { Text(m) }, onClick = { selectedMonthStr = m; monthExp = false })
                            }
                        }
                    }
                }

                // If Farmer Statement selected, show farmer selector
                if (selectedReportType == "Farmer Statement") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = farmerSearchText,
                            onValueChange = { query ->
                                val filtered = capitalizeWords(filterTextOnly(query))
                                farmerSearchText = filtered
                                val matchedFarmer = farmers.find { it.farmer.name.equals(filtered, ignoreCase = true) }
                                if (matchedFarmer != null) {
                                    selectedFarmerStatementId = matchedFarmer.farmer.id
                                } else {
                                    selectedFarmerStatementId = null
                                }
                                stmtFarmerExp = true
                            },
                            label = { Text("Select Farmer Customer") },
                            placeholder = { Text("Type name or village...") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { stmtFarmerExp = !stmtFarmerExp }) {
                                    Icon(if (stmtFarmerExp) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("select_report_farmer_trigger"),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            singleLine = true
                        )

                        val filteredFarmers = if (farmerSearchText.isBlank()) {
                            farmers
                        } else {
                            farmers.filter {
                                it.farmer.name.contains(farmerSearchText, ignoreCase = true) ||
                                it.farmer.village.contains(farmerSearchText, ignoreCase = true)
                            }
                        }

                        DropdownMenu(
                            expanded = stmtFarmerExp,
                            onDismissRequest = { stmtFarmerExp = false },
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            if (filteredFarmers.isEmpty()) {
                                DropdownMenuItem(
                                    text = { 
                                        Text(
                                            text = "No farmer found", 
                                            color = Color.Gray, 
                                            fontSize = 13.sp
                                        ) 
                                    },
                                    onClick = {
                                        stmtFarmerExp = false
                                    }
                                )
                            } else {
                                filteredFarmers.forEach { fw ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(fw.farmer.name, fontWeight = FontWeight.SemiBold)
                                                Text("Village: ${fw.farmer.village} | Pending: ₹${formatCurrency(fw.pendingAmount)}", fontSize = 11.sp, color = Color.Gray)
                                            }
                                        },
                                        onClick = {
                                            selectedFarmerStatementId = fw.farmer.id
                                            farmerSearchText = fw.farmer.name
                                            stmtFarmerExp = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Radio buttons for All or Choose date (only for Pending Balance, Farmer Statement or Income & Expenses)
                if (selectedReportType == "Pending Balance" || selectedReportType == "Farmer Statement" || selectedReportType == "Income & Expenses") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Date Range Filter", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { 
                                filterByDateRange = false 
                            }
                        ) {
                            RadioButton(
                                selected = !filterByDateRange,
                                onClick = { filterByDateRange = false },
                                modifier = Modifier.testTag("date_range_all_radio")
                            )
                            Text("All", fontSize = 13.sp)
                        }
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { 
                                filterByDateRange = true
                                showStartDatePicker = true
                            }
                        ) {
                            RadioButton(
                                selected = filterByDateRange,
                                onClick = { 
                                    filterByDateRange = true
                                    showStartDatePicker = true
                                },
                                modifier = Modifier.testTag("date_range_choose_radio")
                            )
                            Text("Choose date", fontSize = 13.sp)
                        }
                    }

                    if (filterByDateRange) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showStartDatePicker = true },
                                modifier = Modifier.weight(1f).height(72.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.Start,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Start Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                        Text(startDate?.let { formatDate(it) } ?: "Select Start", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                            
                            OutlinedButton(
                                onClick = { showEndDatePicker = true },
                                modifier = Modifier.weight(1f).height(72.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.Start,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("End Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                        Text(endDate?.let { formatDate(it) } ?: "Select End", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Render Generated Report Preview or Lock Screen
        if (!reportUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(60.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .padding(14.dp)
                        )
                        Text(
                            text = "Statement Is Secured",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Button(
                            onClick = {
                                if (viewModel.getSecurityPin().isNotEmpty()) {
                                    showPinCheckForReport = true
                                } else {
                                    reportUnlocked = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("view_report_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("View Report", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                when (selectedReportType) {
                    "Pending Balance" -> PendingBalancesReportView(finalFarmersList)
                    "Monthly Report" -> {
                        val fWorks = works.filter { isTimestampInSelectedMonth(it.date, selectedMonthStr) }
                        val fPayments = payments.filter { isTimestampInSelectedMonth(it.date, selectedMonthStr) }
                        LedgerReportView(
                            title = "$selectedMonthStr Statements",
                            works = fWorks,
                            payments = fPayments,
                            farmers = farmers
                        )
                    }
                    "Farmer Statement" -> {
                        val selectId = selectedFarmerStatementId
                        if (selectId == null) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No Farmer Selected", color = Color.Gray, fontSize = 14.sp)
                            }
                        } else {
                            val fldWorks = filteredWorks.filter { it.farmerId == selectId }
                            val fldPays = filteredPayments.filter { it.farmerId == selectId }
                            val selFarmer = finalFarmersList.find { it.farmer.id == selectId }
                            val pBalance = selFarmer?.pendingAmount ?: 0.0
                            val fName = selFarmer?.farmer?.name ?: "Farmer"
                            
                            val dateRangeStr = if (filterByDateRange && startDate != null && endDate != null) {
                                " (${formatDate(startDate!!)} - ${formatDate(endDate!!)})"
                            } else ""

                            LedgerReportView(
                                title = "$fName's Statement$dateRangeStr (Bal: ₹${formatCurrency(pBalance)})",
                                works = fldWorks,
                                payments = fldPays,
                                farmers = finalFarmersList,
                                onExportPdf = {
                                    if (selFarmer != null) {
                                        PdfExporter.exportFarmerStatementPdf(
                                            context = context,
                                            farmer = selFarmer,
                                            works = fldWorks,
                                            payments = fldPays,
                                            startDate = if (filterByDateRange) startDate else null,
                                            endDate = if (filterByDateRange) endDate else null
                                        )
                                    } else {
                                        Toast.makeText(context, "Farmer details not found", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                    "Income & Expenses" -> {
                        val fWorks = if (filterByDateRange && startDate != null && endDate != null) {
                            works.filter { it.date in startDate!!..endDate!! }
                        } else works
                        
                        val fPayments = if (filterByDateRange && startDate != null && endDate != null) {
                            payments.filter { it.date in startDate!!..endDate!! }
                        } else payments
                        
                        val fExpenses = if (filterByDateRange && startDate != null && endDate != null) {
                            expenses.filter { it.date in startDate!!..endDate!! }
                        } else expenses
                        
                        IncomeExpensesReportView(
                            startDate = if (filterByDateRange) startDate else null,
                            endDate = if (filterByDateRange) endDate else null,
                            works = fWorks,
                            payments = fPayments,
                            expenses = fExpenses,
                            onExportPdf = {
                                PdfExporter.exportIncomeExpensesPdf(
                                    context = context,
                                    startDate = if (filterByDateRange) startDate else null,
                                    endDate = if (filterByDateRange) endDate else null,
                                    works = fWorks,
                                    payments = fPayments,
                                    expenses = fExpenses
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PendingBalancesReportView(farmers: List<FarmerWithStats>) {
    val pendingList = farmers.filter { it.pendingAmount > 0 }.sortedByDescending { it.pendingAmount }
    val context = LocalContext.current

    if (pendingList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Perfect ! No Pending Payments", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pendingList.size} Pending Balances",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = {
                        PdfExporter.exportPendingPaymentsPdf(context, farmers)
                    },
                    modifier = Modifier.testTag("export_pending_balances_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)).padding(12.dp)) {
                Text("Farmer / Village", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Total", modifier = Modifier.weight(0.8f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Outstanding", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.End)
            }
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(pendingList) { item ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1.5f)) {
                                Text(item.farmer.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(item.farmer.village, fontSize = 11.sp, color = Color.Gray)
                            }
                            Text("₹${formatCurrency(item.totalWorkAmount)}", modifier = Modifier.weight(0.8f), fontSize = 13.sp)
                            Text("₹${formatCurrency(item.pendingAmount)}", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFC62828), textAlign = TextAlign.End)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LedgerReportView(
    title: String,
    works: List<WorkEntry>,
    payments: List<Payment>,
    farmers: List<FarmerWithStats>,
    onExportPdf: (() -> Unit)? = null
) {
    val combinedList = (works.map { "WORK" to it.date } + payments.map { "PAYMENT" to it.date })
        .sortedByDescending { it.second }

    if (combinedList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No Data Found", color = Color.Gray, fontSize = 14.sp)
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                if (onExportPdf != null) {
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("export_ledger_pdf_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(combinedList) { pair ->
                    if (pair.first == "WORK") {
                        val work = works.find { it.date == pair.second }
                        if (work != null) {
                            val name = farmers.find { it.farmer.id == work.farmerId }?.farmer?.name ?: "Unknown Farmer"
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Work: ${work.workType}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("For $name", fontSize = 11.sp, color = Color.Gray)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("₹${formatCurrency(work.amount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(formatDate(work.date), fontSize = 10.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    } else {
                        val pay = payments.find { it.date == pair.second }
                        if (pay != null) {
                            val name = farmers.find { it.farmer.id == pay.farmerId }?.farmer?.name ?: "Unknown Farmer"
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Received Cash: ${pay.paymentMethod}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text("From $name", fontSize = 11.sp, color = Color.Gray)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("+ ₹${formatCurrency(pay.amount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                                        Text(formatDate(pay.date), fontSize = 10.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IncomeExpensesReportView(
    startDate: Long?,
    endDate: Long?,
    works: List<WorkEntry>,
    payments: List<Payment>,
    expenses: List<Expense>,
    onExportPdf: () -> Unit
) {
    val totalBilled = works.sumOf { it.amount }
    val totalReceived = payments.sumOf { it.amount }
    val totalExpenses = expenses.sumOf { it.amount }
    val netCashFlow = totalReceived - totalExpenses

    val combinedList = remember(works, payments, expenses) {
        (works.map { Triple("WORK", it.date, it.amount) } +
         payments.map { Triple("PAYMENT", it.date, it.amount) } +
         expenses.map { Triple("EXPENSE", it.date, -it.amount) })
        .sortedByDescending { it.second }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Income & Expenses Summary",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (startDate != null && endDate != null) {
                        "${formatDate(startDate)} - ${formatDate(endDate)}"
                    } else "All Time",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
            Button(
                onClick = onExportPdf,
                modifier = Modifier.testTag("export_income_expenses_pdf_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Summary Cards
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Total Billed", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("₹${formatCurrency(totalBilled)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Total Collected", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("₹${formatCurrency(totalReceived)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Total Expenses", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("₹${formatCurrency(totalExpenses)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Net Cash Flow", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(2.dp))
                            val netColor = if (netCashFlow >= 0) Color(0xFF2E7D32) else Color(0xFFC62828)
                            val prefix = if (netCashFlow >= 0) "+" else ""
                            Text("$prefix₹${formatCurrency(netCashFlow)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = netColor)
                        }
                    }
                }
            }
        }

        Text(
            text = "Transaction History (${combinedList.size})",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.primary
        )

        if (combinedList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No Data Found", color = Color.Gray, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(combinedList) { triple ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val title = when (triple.first) {
                                    "WORK" -> "Billed Work"
                                    "PAYMENT" -> "Cash Collection"
                                    else -> "Expense Spent"
                                }
                                Text(
                                    text = title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = formatDate(triple.second),
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            
                            val amtColor = when (triple.first) {
                                "WORK" -> MaterialTheme.colorScheme.primary
                                "PAYMENT" -> Color(0xFF2E7D32)
                                else -> Color(0xFFC62828)
                            }
                            
                            val amtPrefix = when (triple.first) {
                                "WORK" -> "₹"
                                "PAYMENT" -> "+₹"
                                else -> "-₹"
                            }
                            
                            Text(
                                text = "$amtPrefix${formatCurrency(Math.abs(triple.third))}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = amtColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FarmerStatementView(
    farmer: FarmerWithStats,
    works: List<WorkEntry>,
    payments: List<Payment>
) {
    val logs = (works.map { "WORK" to it.date } + payments.map { "PAY" to it.date })
        .sortedByDescending { it.second }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Stats Card
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(farmer.farmer.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Village: ${farmer.farmer.village}", fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(10.dp))
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Bill Total", fontSize = 9.sp, color = Color.Gray)
                        Text("₹${formatCurrency(farmer.totalWorkAmount)}", fontWeight = FontWeight.SemiBold)
                    }
                    Column {
                        Text("Total Paid", fontSize = 9.sp, color = Color.Gray)
                        Text("₹${formatCurrency(farmer.totalPaidAmount)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    Column {
                        Text("Balance Due", fontSize = 9.sp, color = Color.Gray)
                        Text("₹${formatCurrency(farmer.pendingAmount)}", color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Text("Statement Ledger History", fontWeight = FontWeight.Bold, fontSize = 13.sp)

        if (logs.isEmpty()) {
            Text("No transactions logged yet.", color = Color.Gray, fontSize = 12.sp)
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(logs) { pair ->
                    if (pair.first == "WORK") {
                        val work = works.find { it.date == pair.second }
                        if (work != null) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Work: ${work.workType}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("₹${formatCurrency(work.amount)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(formatDate(work.date), fontSize = 10.sp, color = Color.Gray)
                                }
                            }
                        }
                    } else {
                        val pay = payments.find { it.date == pair.second }
                        if (pay != null) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Paid: ${pay.paymentMethod}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("- ₹${formatCurrency(pay.amount)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(formatDate(pay.date), fontSize = 10.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- SETTINGS & BACKUP SCREEN ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: AppViewModel, rootNavController: NavController) {
    val authState by viewModel.authState.collectAsState()
    val syncing by viewModel.syncing.collectAsState()
    val logs by viewModel.syncLogs.collectAsState()
    var showDeleteAlert by remember { mutableStateOf(false) }

    val context = LocalContext.current

    var tempExportedFile by remember { mutableStateOf<File?>(null) }
    var showRestoreConfirmDialog by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null && tempExportedFile != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    tempExportedFile?.inputStream()?.use { input ->
                        input.copyTo(output)
                    }
                }
                Toast.makeText(context, "Backup exported successfully!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Failed to save file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                tempExportedFile?.delete()
                tempExportedFile = null
            }
        } else {
            tempExportedFile?.delete()
            tempExportedFile = null
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            showRestoreConfirmDialog = uri
        }
    }

    val prefTrigger by viewModel.preferencesUpdatedTrigger.collectAsState()

    val localAutoBackupEnabled by viewModel.localAutoBackupEnabled.collectAsState()
    val localBackupFolderUri by viewModel.localBackupFolderUri.collectAsState()
    val localLastBackupTime by viewModel.localLastBackupTime.collectAsState()
    val localLastBackupSize by viewModel.localLastBackupSize.collectAsState()

    val googleDriveConnected by viewModel.googleDriveConnected.collectAsState()
    val googleDriveAccountEmail by viewModel.googleDriveAccountEmail.collectAsState()
    val googleDriveAccountName by viewModel.googleDriveAccountName.collectAsState()
    val googleDriveLastBackupTime by viewModel.googleDriveLastBackupTime.collectAsState()
    val googleDriveLastBackupSize by viewModel.googleDriveLastBackupSize.collectAsState()
    val autoBackupEnabled by viewModel.autoBackupEnabled.collectAsState()
    val driveBackupsList by viewModel.driveBackupsList.collectAsState()
    val isBackupInProgress by viewModel.isBackupInProgress.collectAsState()
    val isRestoreInProgress by viewModel.isRestoreInProgress.collectAsState()

    LaunchedEffect(googleDriveConnected) {
        if (googleDriveConnected) {
            viewModel.refreshDriveBackups()
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val takeFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
                viewModel.setLocalBackupFolderUri(uri.toString())
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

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

    if (showRestoreConfirmDialog != null) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = null },
            title = { Text("Restore Database Backup?", fontWeight = FontWeight.Bold) },
            text = { Text("Warning: Restoring a backup will completely overwrite your current database. All existing data in the app will be replaced. This action cannot be undone. Are you sure you want to proceed?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uriToRestore = showRestoreConfirmDialog
                        showRestoreConfirmDialog = null
                        if (uriToRestore != null) {
                            runWithPinCheck {
                                val tempFile = File(context.cacheDir, "temp_restore.db.enc")
                                try {
                                    context.contentResolver.openInputStream(uriToRestore)?.use { input ->
                                        tempFile.outputStream().use { output ->
                                            input.copyTo(output)
                                        }
                                    }
                                    viewModel.restoreLocalBackup(context, tempFile) { restoreResult ->
                                        tempFile.delete()
                                        if (restoreResult.isSuccess) {
                                            Toast.makeText(context, "Database restored successfully!", Toast.LENGTH_LONG).show()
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
                    }
                ) {
                    Text("Restore", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmDialog = null }) {
                    Text("Cancel")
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

            // Database Backup & Restore block
            item {
                var backupExpanded by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("backup_restore_card"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { backupExpanded = !backupExpanded }
                                .testTag("backup_restore_header"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Backup,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    "Database Backup & Restore",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                            Icon(
                                imageVector = if (backupExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = "Toggle Backup & Restore",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (backupExpanded) {
                            Spacer(modifier = Modifier.height(16.dp))

                            // Local Auto Backup Section
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto Backup to Local Folder",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Saves an encrypted copy of your data locally when exiting or backgrounding the app.",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                }
                                Switch(
                                    checked = localAutoBackupEnabled,
                                    onCheckedChange = { viewModel.setLocalAutoBackupEnabled(it) },
                                    modifier = Modifier.testTag("local_auto_backup_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Custom folder display name and picker
                            val folderDisplayName = remember(localBackupFolderUri) {
                                if (localBackupFolderUri.isNotEmpty()) {
                                    try {
                                        val uri = Uri.parse(localBackupFolderUri)
                                        val docFile = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)
                                        docFile?.name ?: uri.lastPathSegment ?: "Custom Selected Folder"
                                    } catch (e: Exception) {
                                        "Custom Selected Folder"
                                    }
                                } else {
                                    "No folder selected"
                                }
                            }

                            OutlinedButton(
                                onClick = { folderPickerLauncher.launch(null) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("select_backup_folder_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = "Select Folder",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (localBackupFolderUri.isEmpty()) "Select Backup Folder" else "Change Backup Folder")
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Details of the Auto Backup status
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Column {
                                        Text("Folder Path / Name: ", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                        if (localBackupFolderUri.isEmpty()) {
                                            Text(
                                                text = "⚠️ No folder selected. Auto backup will be disabled until you choose a folder.",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Medium
                                            )
                                        } else {
                                            Text(
                                                text = folderDisplayName,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row {
                                        Text("Last Backup: ", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                        val backupTimeText = if (localLastBackupTime > 0) {
                                            SimpleDateFormat("dd-MMM-yyyy hh:mm a", Locale.getDefault()).format(Date(localLastBackupTime))
                                        } else {
                                            "Never (Exiting or backgrounding the app triggers backup)"
                                        }
                                        Text(
                                            text = "$backupTimeText (${localLastBackupSize})",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Text(
                                text = "Manual Database Export & Restore",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.exportLocalBackup(context) { result ->
                                            if (result.isSuccess) {
                                                tempExportedFile = result.getOrNull()
                                                exportLauncher.launch("TractorMate_Backup_${SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault()).format(Date())}.db.enc")
                                            } else {
                                                Toast.makeText(context, "Backup failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_db_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }

                                OutlinedButton(
                                    onClick = {
                                        restoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("restore_db_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Unified Cloud Sync & Backup item
            item {
                var cloudBackupExpanded by remember { mutableStateOf(false) }
                val isUserCloudConnected = isFirebaseConnected || googleDriveConnected
                val displayEmail = if (firebaseUserEmail.isNotBlank()) firebaseUserEmail else googleDriveAccountEmail
                val displayName = if (firebaseUserName.isNotBlank()) firebaseUserName else googleDriveAccountName

                // Unified Google Sign In for Settings
                val gso = remember {
                    GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestEmail()
                        .requestIdToken("14694293389-qu7uj5s7l27eg7l6tr1d3aai7n2kifdc.apps.googleusercontent.com")
                        .requestScopes(Scope(DriveScopes.DRIVE_FILE))
                        .build()
                }
                val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

                val basicGso = remember {
                    GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestEmail()
                        .requestScopes(Scope(DriveScopes.DRIVE_FILE))
                        .build()
                }
                val basicGoogleSignInClient = remember { GoogleSignIn.getClient(context, basicGso) }

                val basicGoogleSignInLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val data = result.data
                    val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                    try {
                        val account = task.getResult(ApiException::class.java)
                        if (account != null) {
                            val name = account.displayName ?: "Google User"
                            val email = account.email ?: ""
                            viewModel.loginWithGoogle(name, email)
                            viewModel.connectGoogleDrive(name, email, account.id ?: "")
                            Toast.makeText(context, "Signed in with Google ($email)", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Sign-in failed: Account is null", Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        Toast.makeText(context, "Sign-in failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }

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

                            if (!idToken.isNullOrBlank()) {
                                viewModel.signInWithFirebaseGoogle(idToken) { authRes ->
                                    if (authRes.isSuccess) {
                                        Toast.makeText(context, "Welcome $name! Cloud sync active.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.loginWithGoogle(name, email)
                                    }
                                }
                            } else {
                                viewModel.loginWithGoogle(name, email)
                            }
                            viewModel.connectGoogleDrive(name, email, account.id ?: "")
                        } else {
                            Toast.makeText(context, "Sign-in failed: Account is null", Toast.LENGTH_LONG).show()
                        }
                    } catch (e: ApiException) {
                        e.printStackTrace()
                        if (e.statusCode == 10) {
                            // Seamless fallback to basic Google Sign In
                            basicGoogleSignInClient.signOut().addOnCompleteListener {
                                basicGoogleSignInLauncher.launch(basicGoogleSignInClient.signInIntent)
                            }
                        } else if (e.statusCode != 12501) {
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
                                    Icons.Default.CloudSync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "Cloud Sync & Backup",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        if (isUserCloudConnected) "Active & Synced" else "Store & Sync records safely",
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
                                        text = when (firebaseSyncStatus) {
                                            "SYNCING" -> "Syncing..."
                                            "SYNCED" -> "Synced"
                                            "ERROR" -> "Sync Error"
                                            else -> "Connected"
                                        },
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
                                                text = displayName.ifBlank { "Cloud User" },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = displayEmail,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (lastFirebaseSyncTime > 0L) {
                                                val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                                                Text(
                                                    text = "Last synced: ${sdf.format(Date(lastFirebaseSyncTime))}",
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
                                                Toast.makeText(context, "Signed out from Cloud Account", Toast.LENGTH_SHORT).show()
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

                            Spacer(modifier = Modifier.height(12.dp))

                            // Automatic Real-Time Cloud Sync Status Indicator
                            Surface(
                                color = if (firebaseSyncStatus == "SYNCING") {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                } else {
                                    Color(0xFFE8F5E9)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (firebaseSyncStatus == "SYNCING") {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            "Syncing changes to Cloud in background...",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.CloudDone,
                                            contentDescription = "Auto Cloud Sync",
                                            tint = Color(0xFF2E7D32),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                "Automatic Cloud Sync Active",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1B5E20)
                                            )
                                            Text(
                                                "All changes, records & edits save automatically to the cloud.",
                                                fontSize = 11.sp,
                                                color = Color(0xFF2E7D32)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
                            Spacer(modifier = Modifier.height(16.dp))

                            // Auto Backup Switch
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto Cloud Backup",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Saves an encrypted copy to your Google Drive when exiting or backgrounding the app.",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                }
                                Switch(
                                    checked = autoBackupEnabled,
                                    onCheckedChange = { viewModel.setAutoBackupEnabled(it) },
                                    modifier = Modifier.testTag("cloud_auto_backup_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Last Cloud Backup Status
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row {
                                        Text("Last Cloud Backup: ", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                        val backupTimeText = if (googleDriveLastBackupTime > 0) {
                                            SimpleDateFormat("dd-MMM-yyyy hh:mm a", Locale.getDefault()).format(Date(googleDriveLastBackupTime))
                                        } else {
                                            "Never"
                                        }
                                        Text(
                                            text = "$backupTimeText (${googleDriveLastBackupSize})",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Manual Back up and Restore options
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.performManualBackup(context) { result ->
                                            if (result.isSuccess) {
                                                Toast.makeText(context, "Cloud backup completed successfully!", Toast.LENGTH_LONG).show()
                                            } else {
                                                Toast.makeText(context, "Cloud backup failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    enabled = !isBackupInProgress,
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("cloud_backup_now_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isBackupInProgress) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Backup Now", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.refreshDriveBackups()
                                    },
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("cloud_refresh_backups_btn"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh List", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // List of Backups on Drive
                            var showDeleteConfirm by remember { mutableStateOf(false) }

                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.fillMaxWidth().testTag("delete_all_cloud_backups_btn"),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete All Cloud Backups", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            if (showDeleteConfirm) {
                                AlertDialog(
                                    onDismissRequest = { showDeleteConfirm = false },
                                    title = { Text("Delete All Backups?") },
                                    text = { Text("This will permanently delete the 'TractorMate_Backup' folder and all your cloud backups from Google Drive. This action cannot be undone.") },
                                    confirmButton = {
                                        Button(
                                            onClick = {
                                                showDeleteConfirm = false
                                                runWithPinCheck {
                                                    viewModel.deleteCloudBackupGoogleDrive { result ->
                                                        if (result.isSuccess) {
                                                            Toast.makeText(context, "All cloud backups deleted successfully!", Toast.LENGTH_LONG).show()
                                                        } else {
                                                            Toast.makeText(context, "Failed to delete backups: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                                        }
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                        ) {
                                            Text("Delete Everything", color = Color.White)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showDeleteConfirm = false }) {
                                            Text("Cancel")
                                        }
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text("Available Backups on Drive", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(modifier = Modifier.height(8.dp))

                            if (driveBackupsList.isEmpty()) {
                                Text("No backups found on Drive. Click 'Backup Now' to create one.", fontSize = 12.sp, color = Color.Gray)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    driveBackupsList.take(3).forEach { backupItem ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val displayNameBackup = remember(backupItem.name, backupItem.modifiedTime) {
                                                        val dateStr = SimpleDateFormat("dd-MMM-yyyy_hh-mm-a", Locale.getDefault()).format(Date(backupItem.modifiedTime)).lowercase()
                                                        if (backupItem.name.startsWith("latest")) {
                                                            "latest_$dateStr"
                                                        } else {
                                                            "backup_$dateStr"
                                                        }
                                                    }
                                                    Text(displayNameBackup, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                                    Text(
                                                        text = "${SimpleDateFormat("dd-MMM-yyyy hh:mm a", Locale.getDefault()).format(Date(backupItem.modifiedTime))} (${viewModel.formatFileSize(backupItem.size)})",
                                                        fontSize = 11.sp,
                                                        color = Color.Gray
                                                    )
                                                }
                                                Button(
                                                    onClick = {
                                                        runWithPinCheck {
                                                            viewModel.restoreBackup(backupItem.fileId) { result ->
                                                                if (result.isSuccess) {
                                                                    Toast.makeText(context, "Cloud backup restored successfully!", Toast.LENGTH_LONG).show()
                                                                } else {
                                                                    Toast.makeText(context, "Restore failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                                                }
                                                            }
                                                        }
                                                    },
                                                    enabled = !isRestoreInProgress,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    if (isRestoreInProgress) {
                                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                                    } else {
                                                        Text("Restore", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // User is NOT signed in
                            Text(
                                "Sign in with your Google or Cloud account to keep your records synchronized and backed up across devices.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Single Google Sign In Button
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
                                Text("Continue with Google", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = {
                                    authDialogMode = AuthDialogMode.SIGN_IN
                                    showAuthDialog = true
                                },
                                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("email_auth_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign In / Register with Email", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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
                            runWithPinCheck {
                                showLogoutConfirmDialog = true
                            }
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

// ---------------- FORMAT UTILITIES ----------------
fun formatCurrency(amount: Double): String {
    return String.format(Locale.getDefault(), "%,.2f", amount)
}

fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

fun isTimestampInSelectedMonth(timestamp: Long, selectedMonthStr: String): Boolean {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val dateStr = sdf.format(Date(timestamp))
    return dateStr.equals(selectedMonthStr, ignoreCase = true)
}

fun formatArea(area: Double, unit: String): String {
    if (unit.equals("Bigha", ignoreCase = true)) {
        val bigha = area.toInt()
        val bissa = Math.round((area - bigha) * 20.0).toInt()
        return if (bissa > 0) {
            "$bigha Bigha $bissa Bissa"
        } else {
            "$bigha Bigha"
        }
    }
    val formattedArea = String.format(Locale.getDefault(), "%.2f", area)
    val trimmed = if (formattedArea.endsWith(".00")) {
        formattedArea.substring(0, formattedArea.length - 3)
    } else if (formattedArea.contains(".") && formattedArea.endsWith("0")) {
        formattedArea.substring(0, formattedArea.length - 1)
    } else {
        formattedArea
    }
    return "$trimmed $unit"
}

fun getStartOfDay(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    return cal.timeInMillis
}

fun getStartOfMonth(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    return cal.timeInMillis
}
