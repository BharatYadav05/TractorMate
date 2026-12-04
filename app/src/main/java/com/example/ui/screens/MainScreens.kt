package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import android.Manifest
import android.content.pm.PackageManager
import com.example.ui.components.VoiceEntryBottomSheet
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.*

@Composable
fun AppNavigation(viewModel: AppViewModel) {
    val navController = rememberNavController()
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val isChangingLanguage by viewModel.isChangingLanguage.collectAsState()
    val S = LocalizationManager.getStrings(currentLanguage)

    // Monitor screen off event dynamically to trigger lock ONLY if screen goes off
    val context = LocalContext.current
    var screenOffOccurred by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    screenOffOccurred = true
                }
            }
        }
        val filter = android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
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

    CompositionLocalProvider(
        LocalAppStrings provides S,
        LocalAppLanguage provides currentLanguage
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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

            AnimatedVisibility(
                visible = isChangingLanguage,
                enter = fadeIn(animationSpec = tween(150)),
                exit = fadeOut(animationSpec = tween(200)),
                modifier = Modifier.zIndex(100f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .padding(32.dp)
                            .widthIn(min = 210.dp, max = 280.dp)
                            .testTag("language_loading_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 24.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("language_progress_spinner"),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 4.dp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = S.changingLanguage,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = S.pleaseWait,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------- SPLASH SCREEN ----------------
@Composable
fun SplashScreen(navController: NavController, viewModel: AppViewModel) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(400)
        try {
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
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback navigation in case of unexpected state
            navController.navigate(Routes.MAIN_APP) {
                popUpTo(Routes.SPLASH) { inclusive = true }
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
            modifier = Modifier
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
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

// ---------------- PRIMARY BOTTOM SCAFFOLD ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(viewModel: AppViewModel, rootNavController: NavController) {
    val S = LocalAppStrings.current
    val navController = rememberNavController()
    var currentAddTab by remember { mutableStateOf(0) }

    val context = LocalContext.current
    val contactPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        val permission = android.Manifest.permission.READ_CONTACTS
        if (ContextCompat.checkSelfPermission(context, permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            contactPermissionLauncher.launch(permission)
        }
    }

    val localBackupFolderUri by viewModel.localBackupFolderUri.collectAsState()
    var dismissedBackupPrompt by remember { mutableStateOf(false) }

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

    if (localBackupFolderUri.isEmpty() && !dismissedBackupPrompt) {
        AlertDialog(
            onDismissRequest = { dismissedBackupPrompt = true },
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
                    Text(S.backupFolderTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Text(
                    text = S.backupFolderDesc,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissedBackupPrompt = true
                        folderPickerLauncher.launch(null)
                    }
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(S.chooseDefaultFolderBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dismissedBackupPrompt = true }
                ) {
                    Text(if (LocalAppLanguage.current == AppLanguage.HINDI) "बाद में चुनें" else "Later / Skip")
                }
            },
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        )
    }

    val isNetworkOnline by viewModel.isNetworkOnline.collectAsState()
    val isCrudLoading by viewModel.isCrudLoading.collectAsState()
    val crudLoadingMessage by viewModel.crudLoadingMessage.collectAsState()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.openVoiceEntry(hasAudioPermission = isGranted)
    }

    val onVoiceMicClick: () -> Unit = {
        if (!isNetworkOnline) {
            viewModel.openVoiceEntry(hasAudioPermission = false)
        } else {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMicPermission) {
                viewModel.openVoiceEntry(hasAudioPermission = true)
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onVoiceMicClick,
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_voice_ai")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = S.voiceMicContentDesc,
                        modifier = Modifier.size(28.dp)
                    )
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
                        BottomNavItem(S.tabHome, Routes.HOME, Icons.Default.Home, Icons.Outlined.Home),
                        BottomNavItem(S.tabFarmers, Routes.FARMERS, Icons.Default.People, Icons.Outlined.People),
                        BottomNavItem(S.tabAdd, Routes.ADD, Icons.Default.AddCircle, Icons.Outlined.AddCircle),
                        BottomNavItem(S.tabReports, Routes.REPORTS, Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List),
                        BottomNavItem(S.tabSettings, Routes.SETTINGS, Icons.Default.Settings, Icons.Outlined.Settings)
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
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            alwaysShowLabel = true,
                            modifier = Modifier.testTag("nav_${item.route}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                AnimatedVisibility(
                    visible = !isNetworkOnline,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("no_internet_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = S.offlineMode,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = S.offlineMode,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = S.offlineModeBanner,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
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
    }

        if (isCrudLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .zIndex(99f)
                    .clickable(enabled = false, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = crudLoadingMessage.ifBlank { S.updating },
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        VoiceEntryBottomSheet(
            viewModel = viewModel,
            onRequestMicPermission = {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onOpenManualAdd = {
                currentAddTab = 1
                navController.navigate(Routes.ADD) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                }
            }
        )
    }
}

data class BottomNavItem(
    val title: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)
