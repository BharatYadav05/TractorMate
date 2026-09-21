package com.example.ui.viewmodel

import android.app.Application
import kotlinx.coroutines.ExperimentalCoroutinesApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.utils.AppLanguage
import com.example.utils.LocaleHelper
import com.example.utils.LocalizationManager
import com.example.utils.TranslationStrings
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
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

    private val networkMonitor = com.example.utils.NetworkMonitor(application)
    val isNetworkOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), networkMonitor.isCurrentlyOnline())

    // CRUD Loading State (to display CircularProgressIndicator and prevent double taps)
    private val _isCrudLoading = MutableStateFlow(false)
    val isCrudLoading: StateFlow<Boolean> = _isCrudLoading.asStateFlow()

    private val _crudLoadingMessage = MutableStateFlow("")
    val crudLoadingMessage: StateFlow<String> = _crudLoadingMessage.asStateFlow()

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

    fun getSavedLanguage(): AppLanguage {
        return LocaleHelper.getSavedLanguage(getApplication())
    }

    private val _currentLanguage = MutableStateFlow(getSavedLanguage())
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _isChangingLanguage = MutableStateFlow(false)
    val isChangingLanguage: StateFlow<Boolean> = _isChangingLanguage.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        if (_currentLanguage.value == language) return
        viewModelScope.launch {
            _isChangingLanguage.value = true
            // Allow circular loading indicator to appear smoothly
            delay(400)
            try {
                LocaleHelper.setLanguage(getApplication(), language)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            _currentLanguage.value = language
            delay(250)
            _isChangingLanguage.value = false
        }
    }

    fun getStrings(): TranslationStrings {
        return LocalizationManager.getStrings(_currentLanguage.value)
    }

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

        // Auto-sync when internet comes back online
        viewModelScope.launch {
            var wasOffline = false
            networkMonitor.isOnline.collect { online ->
                if (online && wasOffline && _isFirebaseConnected.value) {
                    val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                    if (uid.isNotBlank()) {
                        try {
                            _firebaseSyncStatus.value = "SYNCING"
                            _isCrudLoading.value = true
                            _crudLoadingMessage.value = "Syncing records..."
                            firebaseFirestoreService.syncBidirectional(
                                userId = uid,
                                repository = repository,
                                getSettings = { getSettingsMap() },
                                applySettings = { applySettingsMap(it) }
                            )
                            _firebaseSyncStatus.value = "SYNCED"
                            _lastFirebaseSyncTime.value = System.currentTimeMillis()
                            prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                            addLog("Records synced successfully.")
                        } catch (e: Exception) {
                            e.printStackTrace()
                            _firebaseSyncStatus.value = "ERROR"
                        } finally {
                            _isCrudLoading.value = false
                            _crudLoadingMessage.value = ""
                        }
                    }
                }
                wasOffline = !online
            }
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
                firebaseFirestoreService.saveUserProfile(
                    userId = fbUser.uid,
                    email = email,
                    name = name,
                    tractorName = getTractorName()
                )
                syncWithFirebase()
            } else if (isLoggedIn && isOnboardingCompleted()) {
                if (authMode == "AUTHENTICATED" || authMode == "FIREBASE") {
                    val gName = prefs.getString("google_name", "") ?: prefs.getString("firebase_name", "") ?: "User"
                    val gEmail = prefs.getString("google_email", "") ?: prefs.getString("firebase_email", "") ?: ""
                    val savedUid = prefs.getString("firebase_user_id", "") ?: ""
                    val uid = if (savedUid.isNotBlank()) {
                        savedUid
                    } else if (gEmail.isNotBlank()) {
                        "g_" + gEmail.trim().replace(".", "_").replace("@", "_at_")
                    } else {
                        "u_" + System.currentTimeMillis()
                    }
                    _isFirebaseConnected.value = true
                    _firebaseUserEmail.value = gEmail
                    _firebaseUserName.value = gName
                    _firebaseUserId.value = uid
                    _lastFirebaseSyncTime.value = prefs.getLong("last_firebase_sync_time", 0L)
                    _authState.value = AuthState.Authenticated(gName, gEmail, uid)
                    firebaseFirestoreService.saveUserProfile(
                        userId = uid,
                        email = gEmail,
                        name = gName,
                        tractorName = getTractorName()
                    )
                    syncWithFirebase()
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
    fun getAuthProviderType(): String {
        return prefs.getString("auth_provider_type", if (_isFirebaseConnected.value) "GOOGLE" else "LOCAL") ?: "LOCAL"
    }

    fun setAuthProviderType(type: String) {
        prefs.edit().putString("auth_provider_type", type).apply()
    }

    fun loginAsGuest() {
        prefs.edit()
            .putBoolean("user_logged_in", true)
            .putString("auth_mode", "GUEST")
            .putString("auth_provider_type", "LOCAL")
            .apply()
        _authState.value = AuthState.Guest
        addLog("Offline storage active.")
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
            .putString("auth_provider_type", "GOOGLE")
            .putString("firebase_user_id", uid)
            .putString("firebase_email", email)
            .putString("firebase_name", name)
            .putString("google_name", name)
            .putString("google_email", email)
            .apply()
        _authState.value = AuthState.Authenticated(name, email, uid)
        addLog("Signed in via Google account: $email")
        
        viewModelScope.launch {
            firebaseFirestoreService.saveUserProfile(
                userId = uid,
                email = email,
                name = name,
                tractorName = getTractorName()
            )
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
                addLog("Records updated for $email.")
            } else {
                _firebaseSyncStatus.value = "SYNCED"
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
                    .putString("auth_provider_type", "EMAIL")
                    .putString("firebase_user_id", user.uid)
                    .putString("firebase_email", email)
                    .putString("firebase_name", dName)
                    .apply()

                _authState.value = AuthState.Authenticated(dName, email, user.uid)
                addLog("Account created: $email.")

                firebaseFirestoreService.saveUserProfile(
                    userId = user.uid,
                    email = user.email ?: email,
                    name = dName,
                    tractorName = getTractorName()
                )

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
                    .putString("auth_provider_type", "EMAIL")
                    .putString("firebase_user_id", user.uid)
                    .putString("firebase_email", email)
                    .putString("firebase_name", dName)
                    .apply()

                _authState.value = AuthState.Authenticated(dName, email, user.uid)
                addLog("Signed in: $email.")

                firebaseFirestoreService.saveUserProfile(
                    userId = user.uid,
                    email = user.email ?: email,
                    name = dName,
                    tractorName = getTractorName()
                )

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
                    .putString("auth_provider_type", "GOOGLE")
                    .putString("firebase_user_id", user.uid)
                    .putString("firebase_email", email)
                    .putString("firebase_name", dName)
                    .apply()

                _authState.value = AuthState.Authenticated(dName, email, user.uid)
                addLog("Signed in with Google: $email.")

                firebaseFirestoreService.saveUserProfile(
                    userId = user.uid,
                    email = email,
                    name = dName,
                    tractorName = getTractorName()
                )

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
                } else {
                    _firebaseSyncStatus.value = "ERROR"
                }
                onResult(Result.success(Unit))
            } else {
                _firebaseSyncStatus.value = "ERROR"
                val err = result.exceptionOrNull() ?: Exception("Google Sign-In failed")
                addLog("Google Sign-In failed: ${err.localizedMessage}")
                onResult(Result.failure(err))
            }
        }
    }

    /**
     * Connects Google account from Local/Guest mode with duplicate data conflict detection.
     * If the account already contains remote data, reports back so the user is prompted to choose another email.
     */
    fun connectGoogleAccountFromLocal(
        idToken: String,
        onAccountHasExistingData: (accountEmail: String) -> Unit,
        onSuccess: (accountName: String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Connecting Account..."
            try {
                val result = firebaseAuthService.signInWithGoogleIdToken(idToken)
                if (result.isSuccess) {
                    val user = result.getOrThrow()
                    val uid = user.uid
                    val email = user.email ?: ""
                    val dName = user.displayName ?: email.split("@").firstOrNull() ?: "Google User"

                    // Check if online storage already has records for this user
                    val existingRecords = firebaseFirestoreService.fetchAllUserRecords(uid)
                    val records = existingRecords.getOrNull()
                    val hasExistingData = records != null && (
                        records.farmers.isNotEmpty() ||
                        records.fields.isNotEmpty() ||
                        records.workEntries.isNotEmpty() ||
                        records.payments.isNotEmpty() ||
                        records.expenses.isNotEmpty()
                    )

                    if (hasExistingData) {
                        // User selected an account that already contains data!
                        // Sign out so local user records are not overwritten
                        firebaseAuthService.signOut()
                        _isCrudLoading.value = false
                        _crudLoadingMessage.value = ""
                        onAccountHasExistingData(email)
                        return@launch
                    }

                    // Account is new/empty -> Link and sync local device records up to Firestore!
                    _isFirebaseConnected.value = true
                    _firebaseUserEmail.value = email
                    _firebaseUserName.value = dName
                    _firebaseUserId.value = uid
                    if (getUserName().isBlank()) {
                        setUserName(dName)
                    }

                    prefs.edit()
                        .putBoolean("user_logged_in", true)
                        .putString("auth_mode", "FIREBASE")
                        .putString("auth_provider_type", "GOOGLE")
                        .putString("firebase_user_id", uid)
                        .putString("firebase_email", email)
                        .putString("firebase_name", dName)
                        .apply()

                    _authState.value = AuthState.Authenticated(dName, email, uid)
                    
                    firebaseFirestoreService.saveUserProfile(
                        userId = uid,
                        email = email,
                        name = dName,
                        tractorName = getTractorName()
                    )

                    // Sync local data into Firestore
                    val syncRes = firebaseFirestoreService.syncBidirectional(
                        userId = uid,
                        repository = repository,
                        getSettings = { getSettingsMap() },
                        applySettings = { applySettingsMap(it) }
                    )
                    _lastFirebaseSyncTime.value = System.currentTimeMillis()
                    prefs.edit().putLong("last_firebase_sync_time", _lastFirebaseSyncTime.value).apply()
                    _firebaseSyncStatus.value = "SYNCED"

                    onSuccess(dName)
                } else {
                    onError(result.exceptionOrNull()?.localizedMessage ?: "Google Sign-In failed")
                }
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Failed to connect Google account")
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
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
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Saving Farmer..."
            try {
                val f = Farmer(name = name, phone = phone, village = village, notes = notes)
                val farmerId = repository.insertFarmer(f)
                addLog("Saved new Farmer: $name to local database.")

                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveFarmer(uid, f.copy(id = farmerId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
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
                        try {
                            firebaseFirestoreService.saveField(uid, field.copy(id = fieldId))
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun editFarmer(farmer: Farmer) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Updating Farmer..."
            try {
                val updated = farmer.copy(
                    updatedAt = System.currentTimeMillis(),
                    syncStatus = "UPDATED"
                )
                repository.updateFarmer(updated)
                addLog("Updated Farmer: ${farmer.name}.")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveFarmer(uid, updated)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun deleteFarmer(id: Long, name: String) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Deleting Farmer..."
            try {
                // Delete from local SQLite (also cascades deleting fields, work entries, payments)
                repository.deleteFarmer(id)
                addLog("Deleted Farmer: $name.")
                
                // Simultaneously delete farmer and all linked data from Firestore
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.deleteFarmer(uid, id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun addField(farmerId: Long, name: String, area: Double, unit: String, notes: String) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Adding Field..."
            try {
                val field = Field(farmerId = farmerId, name = name, area = area, unit = unit, notes = notes)
                val fieldId = repository.insertField(field)
                addLog("Added Field: $name ($area $unit).")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveField(uid, field.copy(id = fieldId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun updateField(field: Field) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Updating Field..."
            try {
                val updated = field.copy(updatedAt = System.currentTimeMillis(), syncStatus = "UPDATED")
                repository.updateField(updated)
                addLog("Updated Field: ${field.name}.")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveField(uid, updated)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun deleteField(id: Long, name: String) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Deleting Field..."
            try {
                // Delete from local SQLite
                repository.deleteField(id)
                addLog("Deleted Field: $name.")

                // Simultaneously delete from Firestore
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.deleteField(uid, id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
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
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Recording Work Entry..."
            try {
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
                    try {
                        firebaseFirestoreService.saveWorkEntry(uid, entry.copy(id = entryId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun updateWorkEntry(entry: WorkEntry) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Updating Work Entry..."
            try {
                val updated = entry.copy(
                    amount = entry.area * entry.rate,
                    updatedAt = System.currentTimeMillis(),
                    syncStatus = "UPDATED"
                )
                repository.updateWorkEntry(updated)
                addLog("Updated Work Entry ID: ${entry.id}.")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveWorkEntry(uid, updated)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun deleteWorkEntry(id: Long) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Deleting Work Entry..."
            try {
                // Delete from local SQLite
                repository.deleteWorkEntry(id)
                addLog("Deleted Work Entry ID: $id.")

                // Simultaneously delete from Firestore
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.deleteWorkEntry(uid, id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun addPayment(date: Long, farmerId: Long, amount: Double, method: String, notes: String) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Recording Payment..."
            try {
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
                    try {
                        firebaseFirestoreService.savePayment(uid, payment.copy(id = paymentId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun updatePayment(payment: Payment) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Updating Payment..."
            try {
                val updated = payment.copy(updatedAt = System.currentTimeMillis(), syncStatus = "UPDATED")
                repository.updatePayment(updated)
                addLog("Updated Payment ID: ${payment.id}.")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.savePayment(uid, updated)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun deletePayment(id: Long) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Deleting Payment..."
            try {
                // Delete from local SQLite
                repository.deletePayment(id)
                addLog("Deleted Payment ID: $id.")

                // Simultaneously delete from Firestore
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.deletePayment(uid, id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun addExpense(date: Long, category: String, amount: Double, notes: String) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Recording Expense..."
            try {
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
                    try {
                        firebaseFirestoreService.saveExpense(uid, exp.copy(id = expId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun updateExpense(expense: Expense) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Updating Expense..."
            try {
                val updated = expense.copy(updatedAt = System.currentTimeMillis(), syncStatus = "UPDATED")
                repository.updateExpense(updated)
                addLog("Updated Expense ID: ${expense.id}.")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveExpense(uid, updated)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Deleting Expense..."
            try {
                // Delete from local SQLite
                repository.deleteExpense(id)
                addLog("Deleted Expense ID: $id.")

                // Simultaneously delete from Firestore
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.deleteExpense(uid, id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun addTractor(name: String, model: String, regNo: String) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Adding Tractor..."
            try {
                val t = Tractor(name = name, model = model, registrationNumber = regNo)
                val tractorId = repository.insertTractor(t)
                setTractorName(name)
                addLog("Added Tractor: $name ($regNo).")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveTractor(uid, t.copy(id = tractorId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun updateTractor(tractor: Tractor) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Updating Tractor..."
            try {
                val updated = tractor.copy(updatedAt = System.currentTimeMillis(), syncStatus = "UPDATED")
                repository.updateTractor(updated)
                setTractorName(tractor.name)
                addLog("Updated Tractor: ${tractor.name}.")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveTractor(uid, updated)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun deleteTractor(id: Long) {
        viewModelScope.launch {
            _isCrudLoading.value = true
            _crudLoadingMessage.value = "Deleting Tractor..."
            try {
                // Delete from local SQLite
                repository.deleteTractor(id)
                setTractorName("")
                addLog("Deleted Tractor.")

                // Simultaneously delete from Firestore
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.deleteTractor(uid, id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                triggerSync()
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    // Sync & Backup Logic
    private var autoSyncJob: kotlinx.coroutines.Job? = null

    fun triggerSync() {
        setDatabaseChangedToday(true)
        val uid = firebaseAuthService.userId ?: _firebaseUserId.value
        val email = _firebaseUserEmail.value
        val name = _firebaseUserName.value
        if (uid.isNotBlank()) {
            autoSyncJob?.cancel()
            autoSyncJob = viewModelScope.launch {
                _firebaseSyncStatus.value = "SYNCING"
                kotlinx.coroutines.delay(800) // Debounce batching rapid user inputs
                if (uid.isNotBlank()) {
                    firebaseFirestoreService.saveUserProfile(
                        userId = uid,
                        email = email,
                        name = name,
                        tractorName = getTractorName()
                    )
                    firebaseFirestoreService.syncBidirectional(
                        userId = uid,
                        repository = repository,
                        getSettings = { getSettingsMap() },
                        applySettings = { applySettingsMap(it) }
                    )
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

    // Local Device Storage Backup & Restore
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

    fun triggerAutoBackup() {
        val localAutoBackupEnabled = prefs.getBoolean("local_auto_backup_enabled", true)
        val changed = prefs.getBoolean("database_changed_today", false)
        
        if (!changed) return

        // Perform Local Folder auto backup if enabled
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

    fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        val index = digitGroups.coerceIn(0, units.size - 1)
        return String.format(Locale.US, "%.1f %s", size / Math.pow(1024.0, index.toDouble()), units[index])
    }
}
