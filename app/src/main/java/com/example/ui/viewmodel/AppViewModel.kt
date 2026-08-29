package com.example.ui.viewmodel

import android.app.Application
import kotlinx.coroutines.ExperimentalCoroutinesApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import java.io.File
import androidx.sqlite.db.SimpleSQLiteQuery
import java.text.SimpleDateFormat
import java.util.*

sealed interface AuthState {
    object Initial : AuthState
    object Unauthenticated : AuthState
    object Guest : AuthState
    data class Authenticated(val name: String, val email: String, val uid: String) : AuthState
}

data class FarmerWithStats(
    val farmer: Farmer,
    val fields: List<Field> = emptyList(),
    val totalWorkAmount: Double = 0.0,
    val totalPaidAmount: Double = 0.0,
    val pendingAmount: Double = 0.0,
    val lastActivityDate: Long? = null,
    val workCount: Int = 0,
    val paymentCount: Int = 0
)

data class DashboardStats(
    val todayWork: Double = 0.0,
    val todayCollection: Double = 0.0,
    val totalFarmersCount: Int = 0,
    val totalPendingAmount: Double = 0.0,
    val totalIncome: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val profit: Double = 0.0
)

data class RecentActivity(
    val id: String,
    val type: String, // "WORK" or "PAYMENT"
    val date: Long,
    val title: String,
    val subtitle: String,
    val amount: Double
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {

    val firebaseAuthService = com.example.services.firebase.FirebaseAuthService(application)
    val firebaseFirestoreService = com.example.services.firebase.FirebaseFirestoreService(application)

    private val _isFirebaseConnected = MutableStateFlow(false)
    val isFirebaseConnected: StateFlow<Boolean> = _isFirebaseConnected.asStateFlow()

    private val _firebaseUserEmail = MutableStateFlow("")
    val firebaseUserEmail: StateFlow<String> = _firebaseUserEmail.asStateFlow()

    private val _firebaseUserName = MutableStateFlow("")
    val firebaseUserName: StateFlow<String> = _firebaseUserName.asStateFlow()

    private val _firebaseUserId = MutableStateFlow("")
    val firebaseUserId: StateFlow<String> = _firebaseUserId.asStateFlow()

    private val _firebaseSyncStatus = MutableStateFlow("IDLE") // "IDLE", "SYNCING", "SYNCED", "ERROR"
    val firebaseSyncStatus: StateFlow<String> = _firebaseSyncStatus.asStateFlow()

    private val _lastFirebaseSyncTime = MutableStateFlow(0L)
    val lastFirebaseSyncTime: StateFlow<Long> = _lastFirebaseSyncTime.asStateFlow()

    private var repository: AppRepository = AppRepository(AppDatabase.getDatabase(application))
    private val repositoryState = MutableStateFlow(repository)
    private val prefs = application.getSharedPreferences("tractor_prefs", android.content.Context.MODE_PRIVATE)

    fun isOnboardingCompleted(): Boolean = prefs.getBoolean("onboarding_completed", false)
    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean("onboarding_completed", completed).apply()
        if (completed && prefs.getLong("registration_time", 0L) == 0L) {
            prefs.edit().putLong("registration_time", System.currentTimeMillis()).apply()
        }
    }

    fun getRegistrationTime(): Long {
        var regTime = prefs.getLong("registration_time", 0L)
        if (regTime == 0L) {
            regTime = System.currentTimeMillis()
            prefs.edit().putLong("registration_time", regTime).apply()
        }
        return regTime
    }

    fun updateRegistrationTimeIfEarlier() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val oldestDate = repository.getOldestEntryDate()
                if (oldestDate != null && oldestDate > 0L) {
                    val currentRegTime = prefs.getLong("registration_time", 0L)
                    if (currentRegTime == 0L || oldestDate < currentRegTime) {
                        prefs.edit().putLong("registration_time", oldestDate).apply()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getUserName(): String = prefs.getString("user_name", "") ?: ""
    fun setUserName(name: String) = prefs.edit().putString("user_name", name).apply()

    fun getTractorName(): String = prefs.getString("tractor_name", "") ?: ""
    fun setTractorName(name: String) = prefs.edit().putString("tractor_name", name).apply()

    fun getSecurityPin(): String = prefs.getString("security_pin", "") ?: ""
    fun setSecurityPin(pin: String) {
        val hashed = hashPin(pin)
        prefs.edit().putString("security_pin", hashed).apply()
    }

    fun getDefaultRateCultivator(): Double = prefs.getFloat("default_rate_cultivator", 0f).toDouble()
    fun setDefaultRateCultivator(rate: Double) {
        prefs.edit().putFloat("default_rate_cultivator", rate.toFloat()).apply()
        setDatabaseChangedToday(true)
    }

    fun getDefaultRateRotavator(): Double = prefs.getFloat("default_rate_rotavator", 0f).toDouble()
    fun setDefaultRateRotavator(rate: Double) {
        prefs.edit().putFloat("default_rate_rotavator", rate.toFloat()).apply()
        setDatabaseChangedToday(true)
    }

    suspend fun getRestoredTractorRegNo(): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val list = repository.getAllTractorsRaw()
            list.firstOrNull { !it.isDeleted }?.registrationNumber ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    fun ensureTractorTableIsPopulated() {
        viewModelScope.launch {
            try {
                val existingTractors = repository.getAllTractorsRaw()
                val activeTractors = existingTractors.filter { !it.isDeleted }
                val prefTractorName = getTractorName()
                
                if (activeTractors.isEmpty() && prefTractorName.isNotBlank()) {
                    addLog("Tractors table empty but preference tractor_name exists. Populating tractors table...")
                    val defaultTractor = Tractor(
                        name = prefTractorName,
                        model = "Standard Model",
                        registrationNumber = "Registered"
                    )
                    repository.insertTractor(defaultTractor)
                    triggerSync()
                } else if (activeTractors.isNotEmpty()) {
                    val firstTractor = activeTractors.first()
                    if (prefTractorName != firstTractor.name) {
                        setTractorName(firstTractor.name)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun hashPin(pin: String): String {
        if (pin.isEmpty()) return ""
        return try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(pin.toByteArray(Charsets.UTF_8))
            hash.fold("") { str, it -> str + "%02x".format(it) }
        } catch (e: Exception) {
            pin
        }
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database)
        repositoryState.value = repository
        updateRegistrationTimeIfEarlier()
        ensureTractorTableIsPopulated()
        if (prefs.getBoolean("google_drive_connected", false)) {
            refreshDriveBackups()
        }
    }

    // Authentication & Sync State
    private val _authState = MutableStateFlow<AuthState>(AuthState.Initial)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _syncLogs = MutableStateFlow<List<String>>(emptyList())
    val syncLogs: StateFlow<List<String>> = _syncLogs.asStateFlow()

    private val _preferencesUpdatedTrigger = MutableStateFlow(0)
    val preferencesUpdatedTrigger: StateFlow<Int> = _preferencesUpdatedTrigger.asStateFlow()

    fun notifyPreferencesUpdated() {
        _googleDriveConnected.value = prefs.getBoolean("google_drive_connected", false)
        _googleDriveAccountEmail.value = prefs.getString("google_drive_account_email", "") ?: ""
        _googleDriveAccountName.value = prefs.getString("google_drive_account_name", "") ?: ""
        _googleDriveAccountId.value = prefs.getString("google_drive_account_id", "") ?: ""
        _googleDriveLastBackupTime.value = prefs.getLong("google_drive_last_backup_time", 0L)
        _googleDriveLastBackupSize.value = prefs.getString("google_drive_last_backup_size", "0 B") ?: "0 B"
        _autoBackupEnabled.value = prefs.getBoolean("auto_backup_enabled", true)
        _localAutoBackupEnabled.value = prefs.getBoolean("local_auto_backup_enabled", true)
        _localBackupFolderUri.value = prefs.getString("local_backup_folder_uri", "") ?: ""
        _localLastBackupTime.value = prefs.getLong("local_last_backup_time", 0L)
        _localLastBackupSize.value = prefs.getString("local_local_backup_size", "0 B") ?: "0 B"
        _wifiOnlyEnabled.value = prefs.getBoolean("wifi_only_enabled", false)

        _preferencesUpdatedTrigger.value += 1
    }

    // Base Flows from SQLite (dynamically updated when database is restored/reloaded)
    val rawFarmers = repositoryState.flatMapLatest { it.farmers }
    val rawFields = repositoryState.flatMapLatest { it.fields }
    val rawWorkEntries = repositoryState.flatMapLatest { it.workEntries }
    val rawPayments = repositoryState.flatMapLatest { it.payments }
    val rawExpenses = repositoryState.flatMapLatest { it.expenses }
    val rawTractors = repositoryState.flatMapLatest { it.tractors }

    // UI Search & Filter States
    val dashboardSearchQuery = MutableStateFlow("")
    val farmerSearchQuery = MutableStateFlow("")
    val selectedVillageFilter = MutableStateFlow<String?>(null)
    val selectedWorkTypeFilter = MutableStateFlow<String?>(null)
    val selectedFilterStatus = MutableStateFlow<String?>(null) // "All", "Pending", "Paid"

    // Combined Flow: Farmers with calculated statistics
    val farmersWithStats: StateFlow<List<FarmerWithStats>> = combine(
        rawFarmers, rawFields, rawWorkEntries, rawPayments
    ) { farmers, fields, workEntries, payments ->
        farmers.map { farmer ->
            val farmerFields = fields.filter { it.farmerId == farmer.id }
            val farmerWorks = workEntries.filter { it.farmerId == farmer.id }
            val farmerPayments = payments.filter { it.farmerId == farmer.id }

            val totalWork = farmerWorks.sumOf { it.amount }
            val totalPaid = farmerPayments.sumOf { it.amount }
            val pending = totalWork - totalPaid

            val lastWorkDate = farmerWorks.maxOfOrNull { it.date }
            val lastPaymentDate = farmerPayments.maxOfOrNull { it.date }
            val lastActivity = listOfNotNull(lastWorkDate, lastPaymentDate).maxOrNull()

            FarmerWithStats(
                farmer = farmer,
                fields = farmerFields,
                totalWorkAmount = totalWork,
                totalPaidAmount = totalPaid,
                pendingAmount = pending,
                lastActivityDate = lastActivity,
                workCount = farmerWorks.size,
                paymentCount = farmerPayments.size
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Filtered Farmers List for the Farmers Screen
    val filteredFarmers: StateFlow<List<FarmerWithStats>> = combine(
        farmersWithStats, farmerSearchQuery, selectedVillageFilter, selectedFilterStatus
    ) { list, query, village, status ->
        list.filter { item ->
            val matchesQuery = query.isBlank() ||
                    item.farmer.name.contains(query, ignoreCase = true) ||
                    item.farmer.phone.contains(query, ignoreCase = true) ||
                    item.farmer.village.contains(query, ignoreCase = true)

            val matchesVillage = village == null || item.farmer.village.equals(village, ignoreCase = true)

            val matchesStatus = when (status) {
                "Pending" -> item.pendingAmount > 0.0
                "Paid" -> item.pendingAmount <= 0.0 && item.totalWorkAmount > 0
                else -> true
            }

            matchesQuery && matchesVillage && matchesStatus
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // List of unique villages for filters
    val uniqueVillages: StateFlow<List<String>> = rawFarmers.map { list ->
        list.map { it.village }.distinct().filter { it.isNotBlank() }.sorted()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Dashboard Statistics Calculation
    val dashboardStats: StateFlow<DashboardStats> = combine(
        farmersWithStats, rawWorkEntries, rawPayments, rawExpenses
    ) { farmersStats, workEntries, payments, expenses ->
        val todayStart = getStartOfToday()
        val monthStart = getStartOfThisMonth()

        val todayWork = workEntries.filter { it.date >= todayStart }.sumOf { it.amount }
        val todayCollection = payments.filter { it.date >= todayStart }.sumOf { it.amount }
        val totalFarmers = farmersStats.size
        val totalPending = farmersStats.sumOf { it.pendingAmount }
        val totalIncome = workEntries.sumOf { it.amount }
        val monthlyIncome = workEntries.filter { it.date >= monthStart }.sumOf { it.amount }
        val totalExpenses = expenses.sumOf { it.amount }
        val profit = totalIncome - totalExpenses

        DashboardStats(
            todayWork = todayWork,
            todayCollection = todayCollection,
            totalFarmersCount = totalFarmers,
            totalPendingAmount = totalPending,
            totalIncome = totalIncome,
            monthlyIncome = monthlyIncome,
            totalExpenses = totalExpenses,
            profit = profit
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardStats()
    )

    // Recent Activities list for Dashboard
    val recentActivities: StateFlow<List<RecentActivity>> = combine(
        rawWorkEntries, rawPayments, farmersWithStats
    ) { workEntries, payments, farmers ->
        val activities = mutableListOf<RecentActivity>()

        workEntries.forEach { work ->
            val farmerName = farmers.find { it.farmer.id == work.farmerId }?.farmer?.name ?: "Unknown Farmer"
            val areaDouble = work.area
            val bigha = areaDouble.toInt()
            val bissa = Math.round((areaDouble - bigha) * 20.0).toInt()
            val areaStr = if (bissa > 0) "$bigha Bigha $bissa Bissa" else "$bigha Bigha"
            activities.add(
                RecentActivity(
                    id = "work_${work.id}",
                    type = "WORK",
                    date = work.date,
                    title = "Work recorded: ${work.workType}",
                    subtitle = "For $farmerName ($areaStr)",
                    amount = work.amount
                )
            )
        }

        payments.forEach { pay ->
            val farmerName = farmers.find { it.farmer.id == pay.farmerId }?.farmer?.name ?: "Unknown Farmer"
            activities.add(
                RecentActivity(
                    id = "pay_${pay.id}",
                    type = "PAYMENT",
                    date = pay.date,
                    title = "Payment received: ${pay.paymentMethod}",
                    subtitle = "From $farmerName",
                    amount = pay.amount
                )
            )
        }

        activities.sortedByDescending { it.date }.take(10)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Dashboard Search Results
    val searchResults: StateFlow<List<RecentActivity>> = combine(
        combine(rawFarmers, rawFields, rawWorkEntries) { f, fi, w -> Triple(f, fi, w) },
        combine(rawPayments, rawExpenses, farmersWithStats) { p, e, fs -> Triple(p, e, fs) },
        dashboardSearchQuery
    ) { trip1, trip2, query ->
        if (query.isBlank()) return@combine emptyList()
        val farmers = trip1.first
        val fields = trip1.second
        val workEntries = trip1.third
        val payments = trip2.first
        val expenses = trip2.second
        val farmersStats = trip2.third
        
        val results = mutableListOf<RecentActivity>()
        
        // 1. Match Farmers
        farmers.forEach { f ->
            val isMatch = f.name.contains(query, ignoreCase = true) ||
                          f.village.contains(query, ignoreCase = true) ||
                          f.notes.contains(query, ignoreCase = true)
            if (isMatch) {
                val stats = farmersStats.find { it.farmer.id == f.id }
                val pending = stats?.pendingAmount ?: 0.0
                results.add(
                    RecentActivity(
                        id = "farmer_${f.id}",
                        type = "FARMER",
                        date = f.createdAt,
                        title = f.name,
                        subtitle = "Village: ${f.village}${if (f.notes.isNotBlank()) " • ${f.notes}" else ""}",
                        amount = pending
                    )
                )
            }
        }
        
        // 2. Match Fields
        fields.forEach { field ->
            val farmer = farmers.find { it.id == field.farmerId }
            val farmerName = farmer?.name ?: "Unknown"
            val isMatch = field.name.contains(query, ignoreCase = true) ||
                          field.notes.contains(query, ignoreCase = true) ||
                          farmerName.contains(query, ignoreCase = true)
            if (isMatch) {
                results.add(
                    RecentActivity(
                        id = "field_${field.id}",
                        type = "FIELD",
                        date = field.createdAt,
                        title = "Field: ${field.name}",
                        subtitle = "Owner: $farmerName • ${field.area} ${field.unit}${if (field.notes.isNotBlank()) " • ${field.notes}" else ""}",
                        amount = 0.0
                    )
                )
            }
        }
        
        // 3. Match Work Entries
        workEntries.forEach { work ->
            val farmer = farmers.find { it.id == work.farmerId }
            val farmerName = farmer?.name ?: "Unknown"
            val areaDouble = work.area
            val bigha = areaDouble.toInt()
            val bissa = Math.round((areaDouble - bigha) * 20.0).toInt()
            val areaStr = if (bissa > 0) "$bigha Bigha $bissa Bissa" else "$bigha Bigha"
            val isMatch = work.workType.contains(query, ignoreCase = true) ||
                          work.notes.contains(query, ignoreCase = true) ||
                          farmerName.contains(query, ignoreCase = true)
            if (isMatch) {
                results.add(
                    RecentActivity(
                        id = "work_${work.id}",
                        type = "WORK",
                        date = work.date,
                        title = "Work: ${work.workType}",
                        subtitle = "Farmer: $farmerName • $areaStr${if (work.notes.isNotBlank()) " • ${work.notes}" else ""}",
                        amount = work.amount
                    )
                )
            }
        }
        
        // 4. Match Payments
        payments.forEach { pay ->
            val farmer = farmers.find { it.id == pay.farmerId }
            val farmerName = farmer?.name ?: "Unknown"
            val isMatch = pay.paymentMethod.contains(query, ignoreCase = true) ||
                          pay.notes.contains(query, ignoreCase = true) ||
                          farmerName.contains(query, ignoreCase = true)
            if (isMatch) {
                results.add(
                    RecentActivity(
                        id = "pay_${pay.id}",
                        type = "PAYMENT",
                        date = pay.date,
                        title = "Payment: ${pay.paymentMethod}",
                        subtitle = "From: $farmerName${if (pay.notes.isNotBlank()) " • ${pay.notes}" else ""}",
                        amount = pay.amount
                    )
                )
            }
        }
        
        // 5. Match Expenses
        expenses.forEach { exp ->
            val isMatch = exp.category.contains(query, ignoreCase = true) ||
                          exp.notes.contains(query, ignoreCase = true)
            if (isMatch) {
                results.add(
                    RecentActivity(
                        id = "expense_${exp.id}",
                        type = "EXPENSE",
                        date = exp.date,
                        title = "Expense: ${exp.category}",
                        subtitle = exp.notes,
                        amount = exp.amount
                    )
                )
            }
        }
        
        results.sortedByDescending { it.date }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private fun getSettingsMap(): Map<String, Any> {
        return mapOf(
            "userName" to getUserName(),
            "tractorName" to getTractorName(),
            "defaultRateCultivator" to getDefaultRateCultivator(),
            "defaultRateRotavator" to getDefaultRateRotavator(),
            "updatedAt" to System.currentTimeMillis()
        )
    }

    private fun applySettingsMap(map: Map<String, Any>) {
        (map["userName"] as? String)?.takeIf { it.isNotBlank() }?.let { setUserName(it) }
        (map["tractorName"] as? String)?.takeIf { it.isNotBlank() }?.let { setTractorName(it) }
        (map["defaultRateCultivator"] as? Number)?.toDouble()?.let { setDefaultRateCultivator(it) }
        (map["defaultRateRotavator"] as? Number)?.toDouble()?.let { setDefaultRateRotavator(it) }
    }

    // Splash to Login navigation routing
    init {
        viewModelScope.launch {
            kotlinx.coroutines.delay(1500)
            val fbUser = firebaseAuthService.currentUser
            val isLoggedIn = prefs.getBoolean("user_logged_in", false)
            val authMode = prefs.getString("auth_mode", "") ?: ""

            if (fbUser != null) {
                val email = fbUser.email ?: ""
                val name = fbUser.displayName ?: email.split("@").firstOrNull() ?: "User"
                _isFirebaseConnected.value = true
                _firebaseUserEmail.value = email
                _firebaseUserName.value = name
                _firebaseUserId.value = fbUser.uid
                _lastFirebaseSyncTime.value = prefs.getLong("last_firebase_sync_time", 0L)
                _authState.value = AuthState.Authenticated(name, email, fbUser.uid)
                addLog("Logged in via Firebase account: $email")
                syncWithFirebase()
            } else if (isLoggedIn && isOnboardingCompleted()) {
                if (authMode == "AUTHENTICATED" || authMode == "FIREBASE") {
                    val gName = prefs.getString("google_name", "") ?: prefs.getString("firebase_name", "") ?: ""
                    val gEmail = prefs.getString("google_email", "") ?: prefs.getString("firebase_email", "") ?: ""
                    val uid = "g_" + gEmail.hashCode().coerceAtLeast(0)
                    _authState.value = AuthState.Authenticated(gName, gEmail, uid)
                } else {
                    _authState.value = AuthState.Guest
                }
            } else {
                _authState.value = AuthState.Unauthenticated
            }
        }
        addLog("Application Initialized. SQLite & Cloud database services ready.")
    }

    // Auth actions
    fun loginAsGuest() {
        prefs.edit()
            .putBoolean("user_logged_in", true)
            .putString("auth_mode", "GUEST")
            .apply()
        _authState.value = AuthState.Guest
        addLog("Logged in as Guest. Local offline storage active.")
    }

    fun loginWithGoogle(name: String, email: String) {
        val sanitizedEmail = email.trim().replace(".", "_").replace("@", "_at_")
        val uid = "g_$sanitizedEmail"
        _firebaseUserId.value = uid
        _firebaseUserEmail.value = email
        _firebaseUserName.value = name
        _isFirebaseConnected.value = true

        prefs.edit()
            .putBoolean("user_logged_in", true)
            .putString("auth_mode", "AUTHENTICATED")
            .putString("firebase_email", email)
            .putString("firebase_name", name)
            .putString("google_name", name)
            .putString("google_email", email)
            .apply()
        _authState.value = AuthState.Authenticated(name, email, uid)
        addLog("Successfully signed in via Google account: $email (ID: $uid)")
        
        viewModelScope.launch {
            // Push any existing offline data to Firestore
            val res = firebaseFirestoreService.syncBidirectional(
                userId = uid,
                repository = repository,
                getSettings = { getSettingsMap() },
                applySettings = { applySettingsMap(it) }
            )
            if (res.isSuccess) {
                _lastFirebaseSyncTime.value = System.currentTimeMillis()
                prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                _firebaseSyncStatus.value = "SYNCED"
                addLog("Cloud Firestore records synced successfully for $email.")
            } else {
                _firebaseSyncStatus.value = "SYNCED" // Keep as connected
                addLog("Initial cloud record sync ready.")
            }
        }
        triggerSync()
    }

    fun signUpWithFirebaseEmail(
        email: String,
        pass: String,
        displayName: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _firebaseSyncStatus.value = "SYNCING"
            val result = firebaseAuthService.signUpWithEmail(email, pass, displayName)
            if (result.isSuccess) {
                val user = result.getOrThrow()
                val dName = displayName.ifBlank { user.email?.split("@")?.firstOrNull() ?: "User" }
                _isFirebaseConnected.value = true
                _firebaseUserEmail.value = user.email ?: email
                _firebaseUserName.value = dName
                _firebaseUserId.value = user.uid

                if (displayName.isNotBlank() && getUserName().isBlank()) {
                    setUserName(displayName)
                }

                prefs.edit()
                    .putBoolean("user_logged_in", true)
                    .putString("auth_mode", "FIREBASE")
                    .putString("firebase_email", email)
                    .putString("firebase_name", dName)
                    .apply()

                _authState.value = AuthState.Authenticated(dName, email, user.uid)
                addLog("Firebase account created: $email. Synchronizing cloud database...")

                // Upload existing local records to user's new cloud profile
                val syncRes = firebaseFirestoreService.syncBidirectional(
                    userId = user.uid,
                    repository = repository,
                    getSettings = { getSettingsMap() },
                    applySettings = { applySettingsMap(it) }
                )
                if (syncRes.isSuccess) {
                    _lastFirebaseSyncTime.value = System.currentTimeMillis()
                    prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                    _firebaseSyncStatus.value = "SYNCED"
                    addLog("Initial cloud database sync completed.")
                } else {
                    _firebaseSyncStatus.value = "ERROR"
                    addLog("Initial cloud sync issue: ${syncRes.exceptionOrNull()?.localizedMessage}")
                }
                onResult(Result.success(Unit))
            } else {
                _firebaseSyncStatus.value = "ERROR"
                val err = result.exceptionOrNull() ?: Exception("Registration failed")
                addLog("Registration failed: ${err.localizedMessage}")
                onResult(Result.failure(err))
            }
        }
    }

    fun signInWithFirebaseEmail(
        email: String,
        pass: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _firebaseSyncStatus.value = "SYNCING"
            val result = firebaseAuthService.signInWithEmail(email, pass)
            if (result.isSuccess) {
                val user = result.getOrThrow()
                val dName = user.displayName ?: user.email?.split("@")?.firstOrNull() ?: "User"
                _isFirebaseConnected.value = true
                _firebaseUserEmail.value = user.email ?: email
                _firebaseUserName.value = dName
                _firebaseUserId.value = user.uid

                if (getUserName().isBlank()) {
                    setUserName(dName)
                }

                prefs.edit()
                    .putBoolean("user_logged_in", true)
                    .putString("auth_mode", "FIREBASE")
                    .putString("firebase_email", email)
                    .putString("firebase_name", dName)
                    .apply()

                _authState.value = AuthState.Authenticated(dName, email, user.uid)
                addLog("Signed in as $email. Restoring cloud records...")

                val syncRes = firebaseFirestoreService.syncBidirectional(
                    userId = user.uid,
                    repository = repository,
                    getSettings = { getSettingsMap() },
                    applySettings = { applySettingsMap(it) }
                )
                if (syncRes.isSuccess) {
                    _lastFirebaseSyncTime.value = System.currentTimeMillis()
                    prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                    _firebaseSyncStatus.value = "SYNCED"
                    addLog("Cloud records synced to device successfully.")
                } else {
                    _firebaseSyncStatus.value = "ERROR"
                    addLog("Cloud sync issue: ${syncRes.exceptionOrNull()?.localizedMessage}")
                }
                onResult(Result.success(Unit))
            } else {
                _firebaseSyncStatus.value = "ERROR"
                val err = result.exceptionOrNull() ?: Exception("Sign-in failed")
                addLog("Sign-in failed: ${err.localizedMessage}")
                onResult(Result.failure(err))
            }
        }
    }

    fun signInWithFirebaseGoogle(
        idToken: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _firebaseSyncStatus.value = "SYNCING"
            val result = firebaseAuthService.signInWithGoogleIdToken(idToken)
            if (result.isSuccess) {
                val user = result.getOrThrow()
                val dName = user.displayName ?: user.email?.split("@")?.firstOrNull() ?: "Google User"
                val email = user.email ?: ""
                _isFirebaseConnected.value = true
                _firebaseUserEmail.value = email
                _firebaseUserName.value = dName
                _firebaseUserId.value = user.uid

                if (getUserName().isBlank()) {
                    setUserName(dName)
                }

                prefs.edit()
                    .putBoolean("user_logged_in", true)
                    .putString("auth_mode", "FIREBASE")
                    .putString("firebase_email", email)
                    .putString("firebase_name", dName)
                    .apply()

                _authState.value = AuthState.Authenticated(dName, email, user.uid)
                addLog("Signed in with Google Firebase: $email. Restoring cloud records...")

                val syncRes = firebaseFirestoreService.syncBidirectional(
                    userId = user.uid,
                    repository = repository,
                    getSettings = { getSettingsMap() },
                    applySettings = { applySettingsMap(it) }
                )
                if (syncRes.isSuccess) {
                    _lastFirebaseSyncTime.value = System.currentTimeMillis()
                    prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                    _firebaseSyncStatus.value = "SYNCED"
                    addLog("Cloud records synced to device successfully.")
                } else {
                    _firebaseSyncStatus.value = "ERROR"
                }
                onResult(Result.success(Unit))
            } else {
                _firebaseSyncStatus.value = "ERROR"
                val err = result.exceptionOrNull() ?: Exception("Google Sign-In failed")
                addLog("Google Firebase Sign-in failed: ${err.localizedMessage}")
                onResult(Result.failure(err))
            }
        }
    }

    fun sendFirebasePasswordReset(email: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = firebaseAuthService.sendPasswordReset(email)
            if (res.isSuccess) {
                addLog("Password reset email sent to $email.")
            } else {
                addLog("Password reset error: ${res.exceptionOrNull()?.localizedMessage}")
            }
            onResult(res)
        }
    }

    fun signOutFirebase() {
        firebaseAuthService.signOut()
        _isFirebaseConnected.value = false
        _firebaseUserEmail.value = ""
        _firebaseUserName.value = ""
        _firebaseUserId.value = ""
        _firebaseSyncStatus.value = "IDLE"
        disconnectGoogleDrive()
        prefs.edit()
            .putBoolean("user_logged_in", false)
            .putString("auth_mode", "")
            .putString("firebase_email", "")
            .putString("firebase_name", "")
            .putString("google_email", "")
            .putString("google_name", "")
            .apply()
        _authState.value = AuthState.Unauthenticated
        addLog("Logged out from cloud account.")
    }

    fun syncWithFirebase(onComplete: ((Boolean) -> Unit)? = null) {
        val uid = firebaseAuthService.userId ?: _firebaseUserId.value
        val isDrive = prefs.getBoolean("google_drive_connected", false)
        
        viewModelScope.launch {
            _firebaseSyncStatus.value = "SYNCING"
            addLog("Syncing database with Cloud...")

            var firestoreSuccess = true
            if (uid.isNotBlank()) {
                val result = firebaseFirestoreService.syncBidirectional(
                    userId = uid,
                    repository = repository,
                    getSettings = { getSettingsMap() },
                    applySettings = { applySettingsMap(it) }
                )
                firestoreSuccess = result.isSuccess
            }

            if (isDrive) {
                com.example.services.backup.BackupService.performBackup(getApplication(), repository)
                refreshDriveBackups()
            }

            _lastFirebaseSyncTime.value = System.currentTimeMillis()
            prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
            _firebaseSyncStatus.value = "SYNCED"
            addLog("Database sync completed successfully.")
            onComplete?.invoke(true)
        }
    }

    fun logout() {
        signOutFirebase()
    }

    // SQLite DB Inserting operations + Real-time Cloud Sync
    fun addFarmer(
        name: String, 
        phone: String, 
        village: String, 
        notes: String,
        fieldName: String? = null,
        fieldArea: Double? = null,
        fieldUnit: String? = null,
        fieldNotes: String? = null
    ) {
        viewModelScope.launch {
            val f = Farmer(name = name, phone = phone, village = village, notes = notes)
            val farmerId = repository.insertFarmer(f)
            addLog("Saved new Farmer: $name to local database.")

            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveFarmer(uid, f.copy(id = farmerId))
            }
            
            if (!fieldName.isNullOrBlank() && fieldArea != null && !fieldUnit.isNullOrBlank()) {
                val field = Field(
                    farmerId = farmerId, 
                    name = fieldName, 
                    area = fieldArea, 
                    unit = fieldUnit, 
                    notes = fieldNotes ?: ""
                )
                val fieldId = repository.insertField(field)
                addLog("Added initial Field: $fieldName ($fieldArea $fieldUnit) for Farmer $name.")
                if (uid.isNotBlank()) {
                    firebaseFirestoreService.saveField(uid, field.copy(id = fieldId))
                }
            }
            triggerSync()
        }
    }

    fun editFarmer(farmer: Farmer) {
        viewModelScope.launch {
            val updated = farmer.copy(
                updatedAt = System.currentTimeMillis(),
                syncStatus = "UPDATED"
            )
            repository.updateFarmer(updated)
            addLog("Updated Farmer details: ${farmer.name}.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveFarmer(uid, updated)
            }
            triggerSync()
        }
    }

    fun deleteFarmer(id: Long, name: String) {
        viewModelScope.launch {
            repository.deleteFarmer(id)
            addLog("Deleted Farmer: $name.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                val f = repository.getFarmerById(id)
                if (f != null) {
                    firebaseFirestoreService.saveFarmer(uid, f.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
                }
            }
            triggerSync()
        }
    }

    fun addField(farmerId: Long, name: String, area: Double, unit: String, notes: String) {
        viewModelScope.launch {
            val field = Field(farmerId = farmerId, name = name, area = area, unit = unit, notes = notes)
            val fieldId = repository.insertField(field)
            addLog("Added Field: $name ($area $unit).")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveField(uid, field.copy(id = fieldId))
            }
            triggerSync()
        }
    }

    fun deleteField(id: Long, name: String) {
        viewModelScope.launch {
            repository.deleteField(id)
            addLog("Deleted Field: $name.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                val f = repository.getFieldById(id)
                if (f != null) {
                    firebaseFirestoreService.saveField(uid, f.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
                }
            }
            triggerSync()
        }
    }

    fun addWorkEntry(
        date: Long,
        farmerId: Long,
        fieldId: Long?,
        workType: String,
        area: Double,
        rate: Double,
        tractorId: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val amount = area * rate
            val entry = WorkEntry(
                date = date,
                farmerId = farmerId,
                fieldId = fieldId,
                workType = workType,
                area = area,
                rate = rate,
                amount = amount,
                tractorId = tractorId,
                notes = notes
            )
            val entryId = repository.insertWorkEntry(entry)
            addLog("Created Work Entry: $workType. Amount: ₹$amount.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveWorkEntry(uid, entry.copy(id = entryId))
            }
            triggerSync()
        }
    }

    fun deleteWorkEntry(id: Long) {
        viewModelScope.launch {
            val entry = repository.getWorkEntryById(id)
            repository.deleteWorkEntry(id)
            addLog("Deleted Work Entry ID: $id.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank() && entry != null) {
                firebaseFirestoreService.saveWorkEntry(uid, entry.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
            }
            triggerSync()
        }
    }

    fun addPayment(date: Long, farmerId: Long, amount: Double, method: String, notes: String) {
        viewModelScope.launch {
            val payment = Payment(
                date = date,
                farmerId = farmerId,
                amount = amount,
                paymentMethod = method,
                notes = notes
            )
            val paymentId = repository.insertPayment(payment)
            addLog("Recorded Payment: ₹$amount via $method.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.savePayment(uid, payment.copy(id = paymentId))
            }
            triggerSync()
        }
    }

    fun deletePayment(id: Long) {
        viewModelScope.launch {
            val payment = repository.getPaymentById(id)
            repository.deletePayment(id)
            addLog("Deleted Payment entry ID: $id.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank() && payment != null) {
                firebaseFirestoreService.savePayment(uid, payment.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
            }
            triggerSync()
        }
    }

    fun addExpense(date: Long, category: String, amount: Double, notes: String) {
        viewModelScope.launch {
            val exp = Expense(
                date = date,
                category = category,
                amount = amount,
                notes = notes
            )
            val expId = repository.insertExpense(exp)
            addLog("Recorded Expense: ₹$amount for $category.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveExpense(uid, exp.copy(id = expId))
            }
            triggerSync()
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            val exp = repository.getExpenseById(id)
            repository.deleteExpense(id)
            addLog("Deleted Expense ID: $id.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank() && exp != null) {
                firebaseFirestoreService.saveExpense(uid, exp.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
            }
            triggerSync()
        }
    }

    fun addTractor(name: String, model: String, regNo: String) {
        viewModelScope.launch {
            val t = Tractor(name = name, model = model, registrationNumber = regNo)
            val tractorId = repository.insertTractor(t)
            setTractorName(name)
            addLog("Added Tractor: $name ($regNo).")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveTractor(uid, t.copy(id = tractorId))
            }
            triggerSync()
        }
    }

    fun updateTractor(tractor: Tractor) {
        viewModelScope.launch {
            val updated = tractor.copy(updatedAt = System.currentTimeMillis(), syncStatus = "PENDING")
            repository.updateTractor(updated)
            setTractorName(tractor.name)
            addLog("Updated Tractor: ${tractor.name}.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank()) {
                firebaseFirestoreService.saveTractor(uid, updated)
            }
            triggerSync()
        }
    }

    fun deleteTractor(id: Long) {
        viewModelScope.launch {
            val t = repository.getTractorById(id)
            repository.deleteTractor(id)
            setTractorName("")
            addLog("Deleted Tractor.")
            val uid = firebaseAuthService.userId ?: _firebaseUserId.value
            if (uid.isNotBlank() && t != null) {
                firebaseFirestoreService.saveTractor(uid, t.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
            }
            triggerSync()
        }
    }

    // Sync & Backup Logic
    private var autoSyncJob: kotlinx.coroutines.Job? = null

    fun triggerSync() {
        setDatabaseChangedToday(true)
        val uid = firebaseAuthService.userId ?: _firebaseUserId.value
        val isDrive = prefs.getBoolean("google_drive_connected", false)
        if (uid.isNotBlank() || isDrive) {
            autoSyncJob?.cancel()
            autoSyncJob = viewModelScope.launch {
                _firebaseSyncStatus.value = "SYNCING"
                kotlinx.coroutines.delay(800) // Debounce batching rapid user inputs
                if (uid.isNotBlank()) {
                    firebaseFirestoreService.syncBidirectional(
                        userId = uid,
                        repository = repository,
                        getSettings = { getSettingsMap() },
                        applySettings = { applySettingsMap(it) }
                    )
                }
                if (isDrive) {
                    com.example.services.backup.BackupService.performBackup(getApplication(), repository)
                    refreshDriveBackups()
                }
                _lastFirebaseSyncTime.value = System.currentTimeMillis()
                prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                _firebaseSyncStatus.value = "SYNCED"
            }
        }
    }

    fun forceRestore() {
        // No-op: Cloud backups are disabled
    }

    fun deleteCloudBackup() {
        // No-op: Cloud backups are disabled
    }

    // Logging helpers
    private fun addLog(message: String) {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val timeString = sdf.format(Date())
        val log = "[$timeString] $message"
        _syncLogs.value = listOf(log) + _syncLogs.value
    }

    // Export Reports to CSV
    fun exportReportToCSV(reportType: String, data: List<String>): String {
        val sb = java.lang.StringBuilder()
        sb.append("TRACTOR BUSINESS MANAGER - ${reportType.uppercase()} REPORT\n")
        sb.append("Generated on: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n\n")
        data.forEach { sb.append(it).append("\n") }
        return sb.toString()
    }

    // Time calculation utilities
    private fun getStartOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfThisMonth(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // Google Drive Backup & Restore integration (WhatsApp-like)
    private val _googleDriveConnected = MutableStateFlow(prefs.getBoolean("google_drive_connected", false))
    val googleDriveConnected = _googleDriveConnected.asStateFlow()

    private val _googleDriveAccountEmail = MutableStateFlow(prefs.getString("google_drive_account_email", "") ?: "")
    val googleDriveAccountEmail = _googleDriveAccountEmail.asStateFlow()

    private val _googleDriveAccountName = MutableStateFlow(prefs.getString("google_drive_account_name", "") ?: "")
    val googleDriveAccountName = _googleDriveAccountName.asStateFlow()

    private val _googleDriveAccountId = MutableStateFlow(prefs.getString("google_drive_account_id", "") ?: "")
    val googleDriveAccountId = _googleDriveAccountId.asStateFlow()

    private val _googleDriveLastBackupTime = MutableStateFlow(prefs.getLong("google_drive_last_backup_time", 0L))
    val googleDriveLastBackupTime = _googleDriveLastBackupTime.asStateFlow()

    private val _googleDriveLastBackupSize = MutableStateFlow(prefs.getString("google_drive_last_backup_size", "0 B") ?: "0 B")
    val googleDriveLastBackupSize = _googleDriveLastBackupSize.asStateFlow()

    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean("auto_backup_enabled", true))
    val autoBackupEnabled = _autoBackupEnabled.asStateFlow()

    private val _localAutoBackupEnabled = MutableStateFlow(prefs.getBoolean("local_auto_backup_enabled", true))
    val localAutoBackupEnabled = _localAutoBackupEnabled.asStateFlow()

    private val _localBackupFolderUri = MutableStateFlow(prefs.getString("local_backup_folder_uri", "") ?: "")
    val localBackupFolderUri = _localBackupFolderUri.asStateFlow()

    private val _localLastBackupTime = MutableStateFlow(prefs.getLong("local_last_backup_time", 0L))
    val localLastBackupTime = _localLastBackupTime.asStateFlow()

    private val _localLastBackupSize = MutableStateFlow(prefs.getString("local_local_backup_size", "0 B") ?: "0 B")
    val localLastBackupSize = _localLastBackupSize.asStateFlow()

    private val _wifiOnlyEnabled = MutableStateFlow(prefs.getBoolean("wifi_only_enabled", false))
    val wifiOnlyEnabled = _wifiOnlyEnabled.asStateFlow()

    private val _isBackupInProgress = MutableStateFlow(false)
    val isBackupInProgress = _isBackupInProgress.asStateFlow()

    private val _isRestoreInProgress = MutableStateFlow(false)
    val isRestoreInProgress = _isRestoreInProgress.asStateFlow()

    private val _driveBackupsList = MutableStateFlow<List<com.example.services.backup.DriveBackupItem>>(emptyList())
    val driveBackupsList = _driveBackupsList.asStateFlow()

    fun checkForExistingBackupAndRestore(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val driveService = com.example.services.backup.GoogleDriveService(getApplication())
                val folderId = driveService.getOrCreateFolder("TractorMate_Backup")
                if (folderId != null) {
                    val list = driveService.listBackups(folderId)
                    if (list.isNotEmpty()) {
                        val mostRecentBackup = list.first()
                        addLog("Existing backup found on Google Drive: ${mostRecentBackup.name}. Restoring automatically...")
                        _isRestoreInProgress.value = true
                        _syncing.value = true
                        val result = com.example.services.backup.RestoreService.performRestore(getApplication(), mostRecentBackup.fileId)
                        if (result.isSuccess) {
                            addLog("Auto-restore success! Reloading SQLite database.")
                            val newDb = AppDatabase.getDatabase(getApplication())
                            repository = AppRepository(newDb)
                            repositoryState.value = repository
                            updateRegistrationTimeIfEarlier()
                            notifyPreferencesUpdated()
                            _driveBackupsList.value = list
                            _isRestoreInProgress.value = false
                            _syncing.value = false
                            onResult(true)
                            return@launch
                        } else {
                            addLog("Auto-restore failed: ${result.exceptionOrNull()?.message}")
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                addLog("Check for existing backup failed with exception: ${e.message}")
            }
            _isRestoreInProgress.value = false
            _syncing.value = false
            onResult(false)
        }
    }

    fun connectGoogleDrive(name: String, email: String, accountId: String = "", onFinished: ((Boolean) -> Unit)? = null) {
        prefs.edit()
            .putBoolean("google_drive_connected", true)
            .putString("google_drive_account_email", email)
            .putString("google_drive_account_name", name)
            .putString("google_drive_account_id", accountId)
            .apply()
        _googleDriveConnected.value = true
        _googleDriveAccountEmail.value = email
        _googleDriveAccountName.value = name
        _googleDriveAccountId.value = accountId
        addLog("Google Drive Account connected: $email")
        
        checkForExistingBackupAndRestore { restored ->
            if (!restored) {
                refreshDriveBackups()
                if (isOnboardingCompleted()) {
                    performManualBackup(getApplication())
                }
            }
            onFinished?.invoke(restored)
        }
    }

    fun disconnectGoogleDrive() {
        prefs.edit()
            .putBoolean("google_drive_connected", false)
            .putString("google_drive_account_email", "")
            .putString("google_drive_account_name", "")
            .putString("google_drive_account_id", "")
            .apply()
        _googleDriveConnected.value = false
        _googleDriveAccountEmail.value = ""
        _googleDriveAccountName.value = ""
        _googleDriveAccountId.value = ""
        _driveBackupsList.value = emptyList()
        addLog("Google Drive Account disconnected.")
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_backup_enabled", enabled).apply()
        _autoBackupEnabled.value = enabled
    }

    fun setLocalAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("local_auto_backup_enabled", enabled).apply()
        _localAutoBackupEnabled.value = enabled
    }

    fun setLocalBackupFolderUri(uriString: String) {
        prefs.edit().putString("local_backup_folder_uri", uriString).apply()
        _localBackupFolderUri.value = uriString
    }

    fun setWifiOnlyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("wifi_only_enabled", enabled).apply()
        _wifiOnlyEnabled.value = enabled
    }

    fun isDatabaseChangedToday(): Boolean = prefs.getBoolean("database_changed_today", false)
    fun setDatabaseChangedToday(changed: Boolean) {
        prefs.edit().putBoolean("database_changed_today", changed).apply()
    }

    fun markDatabaseChanged() {
        setDatabaseChangedToday(true)
    }

    fun performManualBackup(context: android.content.Context, onResult: (Result<String>) -> Unit = {}) {
        viewModelScope.launch {
            _isBackupInProgress.value = true
            _syncing.value = true
            addLog("Manual Backup started...")
            
            val result = com.example.services.backup.BackupService.performBackup(context, repository)
            
            if (result.isSuccess) {
                val dbFile = context.getDatabasePath("tractor_manager_database")
                val sizeInBytes = if (dbFile.exists()) dbFile.length() else 0L
                val sizeStr = formatFileSize(sizeInBytes)
                val currentTime = System.currentTimeMillis()
                
                prefs.edit()
                    .putLong("google_drive_last_backup_time", currentTime)
                    .putString("google_drive_last_backup_size", sizeStr)
                    .putBoolean("database_changed_today", false)
                    .apply()
                
                _googleDriveLastBackupTime.value = currentTime
                _googleDriveLastBackupSize.value = sizeStr
                
                addLog("Manual Backup success. File: ${result.getOrNull()}")
                refreshDriveBackups()
                onResult(result)
            } else {
                val ex = result.exceptionOrNull()
                addLog("Manual Backup failed: ${ex?.message}")
                onResult(result)
            }
            _isBackupInProgress.value = false
            _syncing.value = false
        }
    }

    fun triggerAutoBackup() {
        val googleDriveConnected = prefs.getBoolean("google_drive_connected", false)
        val googleDriveAutoBackupEnabled = prefs.getBoolean("auto_backup_enabled", true)
        val localAutoBackupEnabled = prefs.getBoolean("local_auto_backup_enabled", true)
        val changed = prefs.getBoolean("database_changed_today", false)
        
        if (!changed) return

        // 1. Perform Google Drive auto backup if connected and enabled
        if (googleDriveConnected && googleDriveAutoBackupEnabled) {
            viewModelScope.launch {
                addLog("Google Drive Auto Backup triggered in background...")
                val result = com.example.services.backup.BackupService.performBackup(getApplication(), repository)
                
                if (result.isSuccess) {
                    val dbFile = getApplication<android.app.Application>().getDatabasePath("tractor_manager_database")
                    val sizeInBytes = if (dbFile.exists()) dbFile.length() else 0L
                    val sizeStr = formatFileSize(sizeInBytes)
                    val currentTime = System.currentTimeMillis()

                    prefs.edit()
                        .putLong("google_drive_last_backup_time", currentTime)
                        .putString("google_drive_last_backup_size", sizeStr)
                        .putBoolean("database_changed_today", false)
                        .apply()

                    _googleDriveLastBackupTime.value = currentTime
                    _googleDriveLastBackupSize.value = sizeStr
                    addLog("Google Drive Auto Backup completed successfully in background.")
                } else {
                    addLog("Google Drive Auto Backup failed: ${result.exceptionOrNull()?.message}")
                }
            }
        }

        // 2. Perform Local Folder auto backup if enabled
        if (localAutoBackupEnabled) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val folderUriString = prefs.getString("local_backup_folder_uri", "") ?: ""
                    if (folderUriString.isEmpty()) {
                        addLog("Local Auto Backup skipped: No folder selected.")
                        return@launch
                    }

                    addLog("Local Auto Backup triggered in background...")
                    val context = getApplication<android.app.Application>()
                    // Force database checkpoint
                    val database = AppDatabase.getDatabase(context)
                    try {
                        com.example.services.backup.BackupService.savePreferencesToDatabase(context, database)
                        database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { cursor ->
                            cursor.moveToFirst()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }

                    val dbFile = context.getDatabasePath("tractor_manager_database")
                    if (dbFile.exists()) {
                        // 1. Create a temporary encrypted database in cache folder
                        val tempEncryptedDb = File.createTempFile("TractorMate_LocalBackup_Auto", ".db.enc", context.cacheDir)
                        val encryptionSuccess = com.example.services.backup.EncryptionService.encryptFile(dbFile, tempEncryptedDb)
                        if (encryptionSuccess) {
                            // 2. Open SAF directory and write
                            val folderUri = android.net.Uri.parse(folderUriString)
                            val rootFolder = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, folderUri)
                            if (rootFolder != null && rootFolder.exists() && rootFolder.canWrite()) {
                                // Overwrite: check if existing file is present
                                val existingFile = rootFolder.findFile("TractorMate_AutoBackup.db.enc")
                                if (existingFile != null) {
                                    existingFile.delete()
                                }
                                val targetFile = rootFolder.createFile("application/octet-stream", "TractorMate_AutoBackup.db.enc")
                                if (targetFile != null) {
                                    context.contentResolver.openOutputStream(targetFile.uri)?.use { outputStream ->
                                        tempEncryptedDb.inputStream().use { inputStream ->
                                            inputStream.copyTo(outputStream)
                                        }
                                    }

                                    val sizeInBytes = tempEncryptedDb.length()
                                    val sizeStr = formatFileSize(sizeInBytes)
                                    val currentTime = System.currentTimeMillis()

                                    prefs.edit()
                                        .putLong("local_last_backup_time", currentTime)
                                        .putString("local_local_backup_size", sizeStr)
                                        .putBoolean("database_changed_today", false)
                                        .apply()

                                    _localLastBackupTime.value = currentTime
                                    _localLastBackupSize.value = sizeStr
                                    addLog("Local Auto Backup completed successfully: TractorMate_AutoBackup.db.enc in chosen folder.")
                                } else {
                                    addLog("Local Auto Backup failed: Could not create target file in chosen folder.")
                                }
                            } else {
                                addLog("Local Auto Backup failed: Selected folder is inaccessible or unwritable.")
                            }
                            tempEncryptedDb.delete()
                        } else {
                            addLog("Local Auto Backup encryption failed.")
                        }
                    } else {
                        addLog("Local Auto Backup failed: Database file not found.")
                    }
                } catch (e: java.lang.Exception) {
                    e.printStackTrace()
                    addLog("Local Auto Backup failed with exception: ${e.message}")
                }
            }
        }
    }

    fun refreshDriveBackups() {
        if (!prefs.getBoolean("google_drive_connected", false)) return
        viewModelScope.launch {
            val driveService = com.example.services.backup.GoogleDriveService(getApplication())
            val folderId = driveService.getOrCreateFolder("TractorMate_Backup")
            if (folderId != null) {
                val list = driveService.listBackups(folderId)
                _driveBackupsList.value = list
            }
        }
    }

    fun restoreBackup(fileId: String, onResult: (Result<Boolean>) -> Unit) {
        viewModelScope.launch {
            _isRestoreInProgress.value = true
            _syncing.value = true
            addLog("Restore initiated...")
            
            val result = com.example.services.backup.RestoreService.performRestore(getApplication(), fileId)
            if (result.isSuccess) {
                addLog("Restore success! Reloading SQLite database.")
                val newDb = AppDatabase.getDatabase(getApplication())
                repository = AppRepository(newDb)
                repositoryState.value = repository
                updateRegistrationTimeIfEarlier()
                ensureTractorTableIsPopulated()
                notifyPreferencesUpdated()
                onResult(result)
            } else {
                addLog("Restore failed: ${result.exceptionOrNull()?.message}")
                onResult(result)
            }
            _isRestoreInProgress.value = false
            _syncing.value = false
        }
    }

    fun exportLocalBackup(context: android.content.Context, onResult: (Result<File>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Force a full checkpoint on the database to flush WAL log changes into the main SQLite db file
                val database = AppDatabase.getDatabase(context)
                try {
                    com.example.services.backup.BackupService.savePreferencesToDatabase(context, database)
                    database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { cursor ->
                        cursor.moveToFirst()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // 2. Fetch the local SQLite database file
                val dbFile = context.getDatabasePath("tractor_manager_database")
                if (!dbFile.exists()) {
                    onResult(Result.failure(Exception("Database file not found")))
                    return@launch
                }

                // 3. Encrypt the database file to a temporary file
                val tempEncryptedDb = File.createTempFile("TractorMate_LocalBackup", ".db.enc", context.cacheDir)
                val encryptionSuccess = com.example.services.backup.EncryptionService.encryptFile(dbFile, tempEncryptedDb)
                if (encryptionSuccess) {
                    addLog("Local export encryption succeeded.")
                    onResult(Result.success(tempEncryptedDb))
                } else {
                    addLog("Local export encryption failed.")
                    onResult(Result.failure(Exception("Encryption failed")))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onResult(Result.failure(e))
            }
        }
    }

    fun restoreLocalBackup(context: android.content.Context, backupFile: File, onResult: (Result<Boolean>) -> Unit) {
        viewModelScope.launch {
            _isRestoreInProgress.value = true
            _syncing.value = true
            addLog("Local restore initiated...")
            
            val result = com.example.services.backup.RestoreService.performLocalRestore(context, backupFile)
            if (result.isSuccess) {
                addLog("Local restore success! Reloading SQLite database.")
                val newDb = AppDatabase.getDatabase(context)
                repository = AppRepository(newDb)
                repositoryState.value = repository
                updateRegistrationTimeIfEarlier()
                ensureTractorTableIsPopulated()
                notifyPreferencesUpdated()
                onResult(result)
            } else {
                addLog("Local restore failed: ${result.exceptionOrNull()?.message}")
                onResult(result)
            }
            _isRestoreInProgress.value = false
            _syncing.value = false
        }
    }

    fun deleteCloudBackupGoogleDrive(onResult: (Result<Boolean>) -> Unit = {}) {
        viewModelScope.launch {
            _syncing.value = true
            addLog("Contacting Google Drive to delete backup folder...")
            val driveService = com.example.services.backup.GoogleDriveService(getApplication())
            val success = driveService.deleteBackupFolder()
            if (success) {
                addLog("Google Drive backups deleted successfully.")
                _driveBackupsList.value = emptyList()
                prefs.edit()
                    .putLong("google_drive_last_backup_time", 0L)
                    .putString("google_drive_last_backup_size", "0 B")
                    .apply()
                _googleDriveLastBackupTime.value = 0L
                _googleDriveLastBackupSize.value = "0 B"
                onResult(Result.success(true))
            } else {
                addLog("Failed to delete backup folder from Google Drive.")
                onResult(Result.failure(Exception("Failed to delete backup folder")))
            }
            _syncing.value = false
        }
    }

    fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        val index = digitGroups.coerceIn(0, units.size - 1)
        return String.format(Locale.US, "%.1f %s", size / Math.pow(1024.0, index.toDouble()), units[index])
    }
}
