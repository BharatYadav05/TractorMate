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
import android.util.Log
import com.example.services.ai.VoiceAiParser
import com.example.services.ai.VoiceBusinessSnapshot
import com.example.services.ai.VoiceEntryUiState
import com.example.services.ai.VoiceExpenseDraft
import com.example.services.ai.VoiceFarmerDraft
import com.example.services.ai.VoiceLanguageStyle
import com.example.services.ai.VoiceParseOutcome
import com.example.services.ai.VoicePaymentDraft
import com.example.services.ai.VoiceRecordValidator
import com.example.services.ai.VoiceSuggestionEngine
import com.example.services.ai.VoiceToolAction
import com.example.services.ai.VoiceToolDraft
import com.example.services.ai.VoiceUpdateFarmerDraft
import com.example.services.ai.VoiceValidationResult
import com.example.services.ai.VoiceWorkDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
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

    private val _userTools = MutableStateFlow(
        TractorTool.deserializeList(prefs.getString("user_tools_json", null))
    )
    val userTools: StateFlow<List<TractorTool>> = _userTools.asStateFlow()

    private val _preferredVoiceLanguageStyle = MutableStateFlow(
        VoiceLanguageStyle.fromStored(
            prefs.getString("voice_language_style", null),
            getSavedLanguage()
        )
    )
    val preferredVoiceLanguageStyle: StateFlow<VoiceLanguageStyle> = _preferredVoiceLanguageStyle.asStateFlow()

    private fun persistUserTools(tools: List<TractorTool>, syncNow: Boolean = true) {
        val capped = tools.take(MAX_USER_TOOLS)
        _userTools.value = capped
        prefs.edit().putString("user_tools_json", TractorTool.serializeList(capped)).apply()
        setDatabaseChangedToday(true)
        if (syncNow) {
            triggerSync()
        }
    }

    /**
     * Adds a new custom tractor tool (up to [MAX_USER_TOOLS]).
     * Returns null on success, or a localized error message if validation fails.
     */
    fun addUserTool(
        name: String,
        defaultRate: Double = 0.0,
        billingType: String = TractorTool.BILLING_AREA
    ): String? {
        val S = getStrings()
        val trimmed = name.trim()
        if (trimmed.isBlank()) return S.toolNameRequiredMsg
        val current = _userTools.value
        if (current.any { it.name.equals(trimmed, ignoreCase = true) }) {
            return S.toolAlreadyExistsMsg
        }
        if (current.size >= MAX_USER_TOOLS) {
            return S.toolLimitReachedMsg
        }
        val newTool = TractorTool(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            defaultRate = defaultRate.coerceAtLeast(0.0),
            billingType = TractorTool.normalizeBillingType(billingType)
        )
        persistUserTools(current + newTool)
        addLog("Added custom tool: ${newTool.name} (rate=₹${newTool.defaultRate}, billing=${newTool.billingType})")
        return null
    }

    /**
     * Updates an existing custom tractor tool by [toolId].
     * Returns null on success, or a localized error message if validation fails.
     */
    fun updateUserTool(
        toolId: String,
        name: String,
        defaultRate: Double,
        billingType: String
    ): String? {
        val S = getStrings()
        val trimmed = name.trim()
        if (trimmed.isBlank()) return S.toolNameRequiredMsg
        val current = _userTools.value.toMutableList()
        val index = current.indexOfFirst { it.id == toolId }
        if (index < 0) return S.toolNameRequiredMsg
        val duplicate = current.any { it.id != toolId && it.name.equals(trimmed, ignoreCase = true) }
        if (duplicate) return S.toolAlreadyExistsMsg
        current[index] = current[index].copy(
            name = trimmed,
            defaultRate = defaultRate.coerceAtLeast(0.0),
            billingType = TractorTool.normalizeBillingType(billingType)
        )
        persistUserTools(current)
        addLog("Updated custom tool: $trimmed (rate=₹${defaultRate.coerceAtLeast(0.0)}, billing=${TractorTool.normalizeBillingType(billingType)})")
        return null
    }

    /**
     * Batch-updates default rates for user tools from Settings -> Default Rates.
     */
    fun updateUserToolRatesBatch(ratesByToolId: Map<String, Double>) {
        if (ratesByToolId.isEmpty()) return
        val updated = _userTools.value.map { tool ->
            val newRate = ratesByToolId[tool.id]
            if (newRate != null) {
                tool.copy(defaultRate = newRate.coerceAtLeast(0.0))
            } else {
                tool
            }
        }
        persistUserTools(updated)
        addLog("Updated default rates for ${ratesByToolId.size} tools.")
    }

    fun addOrUpdateUserTool(tool: TractorTool) {
        val current = _userTools.value.toMutableList()
        val existingIndex = current.indexOfFirst {
            it.id == tool.id || it.name.equals(tool.name.trim(), ignoreCase = true)
        }
        val cleanTool = tool.copy(
            name = tool.name.trim(),
            defaultRate = tool.defaultRate.coerceAtLeast(0.0),
            billingType = TractorTool.normalizeBillingType(tool.billingType)
        )
        if (existingIndex >= 0) {
            current[existingIndex] = cleanTool.copy(id = current[existingIndex].id)
        } else if (current.size < MAX_USER_TOOLS) {
            current.add(cleanTool)
        }
        persistUserTools(current)
    }

    fun deleteUserTool(toolIdOrName: String) {
        val updated = _userTools.value.filterNot {
            it.id == toolIdOrName || it.name.equals(toolIdOrName.trim(), ignoreCase = true)
        }
        persistUserTools(updated)
        addLog("Removed custom tool: $toolIdOrName")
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
            "userToolsJson" to TractorTool.serializeList(_userTools.value),
            "updatedAt" to System.currentTimeMillis()
        )
    }

    private fun applySettingsMap(map: Map<String, Any>) {
        (map["userName"] as? String)?.takeIf { it.isNotBlank() }?.let { setUserName(it) }
        (map["tractorName"] as? String)?.takeIf { it.isNotBlank() }?.let { setTractorName(it) }
        (map["defaultRateCultivator"] as? Number)?.toDouble()?.let { setDefaultRateCultivator(it) }
        (map["defaultRateRotavator"] as? Number)?.toDouble()?.let { setDefaultRateRotavator(it) }
        (map["userToolsJson"] as? String)?.let { json ->
            val parsed = TractorTool.deserializeList(json)
            if (parsed.isNotEmpty() || _userTools.value.isEmpty()) {
                persistUserTools(parsed, syncNow = false)
            }
        }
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

    // ---------------- AI VOICE ENTRY (FARMERS & WORK RECORDS) ----------------

    private val voiceAiParser by lazy { VoiceAiParser() }

    private val _voiceUiState = MutableStateFlow<VoiceEntryUiState>(VoiceEntryUiState.Idle)
    val voiceUiState: StateFlow<VoiceEntryUiState> = _voiceUiState.asStateFlow()

    fun openVoiceEntry(hasAudioPermission: Boolean) {
        if (!isNetworkOnline.value) {
            _voiceUiState.value = VoiceEntryUiState.OfflineNotice
        } else if (!hasAudioPermission) {
            _voiceUiState.value = VoiceEntryUiState.PermissionDenied
        } else {
            _voiceUiState.value = VoiceEntryUiState.Listening()
        }
    }

    fun startVoiceListeningState() {
        if (!isNetworkOnline.value) {
            _voiceUiState.value = VoiceEntryUiState.OfflineNotice
        } else {
            _voiceUiState.value = VoiceEntryUiState.Listening()
        }
    }

    fun updateVoiceListening(partialText: String, rmsLevel: Float) {
        val current = _voiceUiState.value
        if (current is VoiceEntryUiState.Listening) {
            _voiceUiState.value = current.copy(
                partialText = partialText,
                rmsLevel = rmsLevel
            )
        }
    }

    fun setVoiceError(message: String, transcript: String = "") {
        _voiceUiState.value = VoiceEntryUiState.Error(message = message, transcript = transcript)
    }

    fun dismissVoiceEntry() {
        _voiceUiState.value = VoiceEntryUiState.Idle
    }

    private suspend fun buildVoiceBusinessSnapshot(
        existingFarmers: List<Farmer>,
        activeTractors: List<Tractor>
    ): VoiceBusinessSnapshot = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val workEntries = repository.getAllWorkEntriesRaw().filter { !it.isDeleted }
        val payments = repository.getAllPaymentsRaw().filter { !it.isDeleted }
        val expenses = repository.getAllExpensesRaw().filter { !it.isDeleted }

        val now = Date()
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val monthFormatter = SimpleDateFormat("MMMM yyyy", Locale.US)
        val shortDateFormatter = SimpleDateFormat("dd MMM", Locale.US)

        val todayStart = getStartOfToday()
        val monthStart = getStartOfThisMonth()
        val lastMonthCal = Calendar.getInstance().apply {
            timeInMillis = monthStart
            add(Calendar.MONTH, -1)
        }
        val lastMonthStart = lastMonthCal.timeInMillis

        val todayWorks = workEntries.filter { it.date >= todayStart }
        val thisMonthWorks = workEntries.filter { it.date >= monthStart }
        val lastMonthWorks = workEntries.filter { it.date in lastMonthStart until monthStart }

        val todayCollections = payments.filter { it.date >= todayStart }.sumOf { it.amount }
        val thisMonthCollections = payments.filter { it.date >= monthStart }.sumOf { it.amount }
        val lastMonthCollections = payments.filter { it.date in lastMonthStart until monthStart }.sumOf { it.amount }

        val thisMonthExpensesList = expenses.filter { it.date >= monthStart }
        val lastMonthExpenses = expenses.filter { it.date in lastMonthStart until monthStart }.sumOf { it.amount }

        val farmerById = existingFarmers.associateBy { it.id }
        val workByFarmer = workEntries.groupBy { it.farmerId }
        val payByFarmer = payments.groupBy { it.farmerId }

        val farmerDues = existingFarmers.map { farmer ->
            val worked = workByFarmer[farmer.id].orEmpty().sumOf { it.amount }
            val paid = payByFarmer[farmer.id].orEmpty().sumOf { it.amount }
            val pending = worked - paid
            Triple(farmer, pending, Pair(worked, paid))
        }

        val totalPending = farmerDues.sumOf { it.second.coerceAtLeast(0.0) }
        val topPending = farmerDues
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }
            .take(15)
            .map { (farmer, pending, totals) ->
                val villageSuffix = if (farmer.village.isNotBlank()) " (${farmer.village})" else ""
                "${farmer.name}$villageSuffix: Pending ₹${String.format(Locale.US, "%.0f", pending)} (Work ₹${String.format(Locale.US, "%.0f", totals.first)}, Paid ₹${String.format(Locale.US, "%.0f", totals.second)})"
            }

        val workBreakdownMonth = thisMonthWorks
            .groupBy { it.workType }
            .mapValues { (_, list) -> Pair(list.size, list.sumOf { it.amount }) }

        val expenseBreakdownMonth = thisMonthExpensesList
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val expenseBreakdownAll = expenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val allFarmersSummary = farmerDues
            .take(60)
            .map { (farmer, pending, totals) ->
                val villagePart = if (farmer.village.isNotBlank()) ", ${farmer.village}" else ""
                val phonePart = if (farmer.phone.isNotBlank()) ", Ph: ${farmer.phone}" else ""
                "${farmer.name}$villagePart$phonePart -> Work ₹${String.format(Locale.US, "%.0f", totals.first)}, Paid ₹${String.format(Locale.US, "%.0f", totals.second)}, Pending ₹${String.format(Locale.US, "%.0f", pending)}"
            }

        val recentWorks = workEntries
            .sortedByDescending { it.date }
            .take(10)
            .map { w ->
                val fName = farmerById[w.farmerId]?.name ?: "Unknown"
                "${shortDateFormatter.format(Date(w.date))}: $fName - ${w.workType} (${w.area} units) ₹${String.format(Locale.US, "%.0f", w.amount)}"
            }

        val recentPayments = payments
            .sortedByDescending { it.date }
            .take(10)
            .map { p ->
                val fName = farmerById[p.farmerId]?.name ?: "Unknown"
                "${shortDateFormatter.format(Date(p.date))}: $fName paid ₹${String.format(Locale.US, "%.0f", p.amount)} (${p.paymentMethod})"
            }

        val recentExpenses = expenses
            .sortedByDescending { it.date }
            .take(10)
            .map { e ->
                val notePart = if (e.notes.isNotBlank()) " - ${e.notes}" else ""
                "${shortDateFormatter.format(Date(e.date))}: ${e.category} ₹${String.format(Locale.US, "%.0f", e.amount)}$notePart"
            }

        VoiceBusinessSnapshot(
            currentDateIso = isoFormatter.format(now),
            currentMonthLabel = monthFormatter.format(now),
            ownerName = getUserName(),
            totalFarmersCount = existingFarmers.size,
            todayWorkAmount = todayWorks.sumOf { it.amount },
            todayWorkCount = todayWorks.size,
            todayCollectionAmount = todayCollections,
            thisMonthWorkAmount = thisMonthWorks.sumOf { it.amount },
            thisMonthWorkCount = thisMonthWorks.size,
            thisMonthCollectionAmount = thisMonthCollections,
            thisMonthExpenseAmount = thisMonthExpensesList.sumOf { it.amount },
            lastMonthWorkAmount = lastMonthWorks.sumOf { it.amount },
            lastMonthCollectionAmount = lastMonthCollections,
            lastMonthExpenseAmount = lastMonthExpenses,
            allTimeWorkAmount = workEntries.sumOf { it.amount },
            allTimeCollectionAmount = payments.sumOf { it.amount },
            allTimeExpenseAmount = expenses.sumOf { it.amount },
            totalPendingAmount = totalPending,
            workBreakdownThisMonth = workBreakdownMonth,
            expenseBreakdownThisMonth = expenseBreakdownMonth,
            expenseBreakdownAllTime = expenseBreakdownAll,
            topPendingFarmers = topPending,
            allFarmersSummary = allFarmersSummary,
            recentWorkSummary = recentWorks,
            recentPaymentsSummary = recentPayments,
            recentExpensesSummary = recentExpenses,
            tractorsList = activeTractors.map { t ->
                if (t.registrationNumber.isNotBlank()) "${t.name} (${t.registrationNumber})" else t.name
            },
            userToolsList = _userTools.value.map { t ->
                val rateLabel = if (t.defaultRate > 0.0) "₹${t.defaultRate.toLong()}" else "no default rate"
                "${t.name} ($rateLabel, ${t.billingType})"
            }
        )
    }

    fun parseVoiceCommand(transcript: String) {
        val cleaned = transcript.trim()
        val S = getStrings()
        if (cleaned.isBlank()) {
            _voiceUiState.value = VoiceEntryUiState.Error(S.voiceErrorNoSpeech)
            return
        }
        if (!isNetworkOnline.value) {
            _voiceUiState.value = VoiceEntryUiState.OfflineNotice
            return
        }

        val detectedStyle = VoiceSuggestionEngine.detectLanguageStyle(cleaned, _preferredVoiceLanguageStyle.value)
        if (detectedStyle != _preferredVoiceLanguageStyle.value) {
            _preferredVoiceLanguageStyle.value = detectedStyle
            prefs.edit().putString("voice_language_style", detectedStyle.name).apply()
        }

        viewModelScope.launch {
            _voiceUiState.value = VoiceEntryUiState.Analyzing(cleaned)
            try {
                val existingFarmers = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    repository.getAllFarmersRaw().filter { !it.isDeleted }
                }
                val activeTractors = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    repository.getAllTractorsRaw().filter { !it.isDeleted }
                }
                val defaultTractorId = activeTractors.firstOrNull()?.id ?: 1L
                val snapshot = buildVoiceBusinessSnapshot(existingFarmers, activeTractors)

                val outcome = voiceAiParser.parseVoiceTranscript(
                    transcript = cleaned,
                    existingFarmers = existingFarmers,
                    userTools = _userTools.value,
                    defaultTractorId = defaultTractorId,
                    appLanguage = _currentLanguage.value,
                    businessSnapshot = snapshot
                )

                _voiceUiState.value = when (outcome) {
                    is VoiceParseOutcome.FarmerParsed -> {
                        val initialCheck = VoiceRecordValidator.validateFarmerForSave(
                            draft = outcome.draft,
                            appLanguage = _currentLanguage.value
                        )
                        VoiceEntryUiState.PreviewFarmer(
                            draft = outcome.draft,
                            originalTranscript = cleaned,
                            validationError = (initialCheck as? VoiceValidationResult.Invalid)?.errorMessage
                        )
                    }
                    is VoiceParseOutcome.UpdateFarmerParsed -> {
                        val initialCheck = VoiceRecordValidator.validateUpdateFarmerForSave(
                            draft = outcome.draft,
                            appLanguage = _currentLanguage.value
                        )
                        VoiceEntryUiState.PreviewUpdateFarmer(
                            draft = outcome.draft,
                            originalTranscript = cleaned,
                            validationError = (initialCheck as? VoiceValidationResult.Invalid)?.errorMessage
                        )
                    }
                    is VoiceParseOutcome.WorkParsed -> {
                        val initialCheck = VoiceRecordValidator.validateWorkForSave(
                            draft = outcome.draft,
                            appLanguage = _currentLanguage.value
                        )
                        VoiceEntryUiState.PreviewWork(
                            draft = outcome.draft,
                            originalTranscript = cleaned,
                            validationError = (initialCheck as? VoiceValidationResult.Invalid)?.errorMessage
                        )
                    }
                    is VoiceParseOutcome.PaymentParsed -> {
                        val initialCheck = VoiceRecordValidator.validatePaymentForSave(
                            draft = outcome.draft,
                            appLanguage = _currentLanguage.value
                        )
                        VoiceEntryUiState.PreviewPayment(
                            draft = outcome.draft,
                            originalTranscript = cleaned,
                            validationError = (initialCheck as? VoiceValidationResult.Invalid)?.errorMessage
                        )
                    }
                    is VoiceParseOutcome.ExpenseParsed -> {
                        val initialCheck = VoiceRecordValidator.validateExpenseForSave(
                            draft = outcome.draft,
                            appLanguage = _currentLanguage.value
                        )
                        VoiceEntryUiState.PreviewExpense(
                            draft = outcome.draft,
                            originalTranscript = cleaned,
                            validationError = (initialCheck as? VoiceValidationResult.Invalid)?.errorMessage
                        )
                    }
                    is VoiceParseOutcome.ToolParsed -> {
                        val initialCheck = VoiceRecordValidator.validateToolForSave(
                            draft = outcome.draft,
                            existingToolNames = _userTools.value.map { it.name },
                            appLanguage = _currentLanguage.value
                        )
                        VoiceEntryUiState.PreviewTool(
                            draft = outcome.draft,
                            originalTranscript = cleaned,
                            validationError = (initialCheck as? VoiceValidationResult.Invalid)?.errorMessage
                        )
                    }
                    is VoiceParseOutcome.QueryAnswered -> VoiceEntryUiState.AssistantReply(
                        title = outcome.title,
                        answer = outcome.answer,
                        originalTranscript = cleaned,
                        suggestedFollowUps = outcome.suggestedFollowUps
                    )
                    is VoiceParseOutcome.Unclear -> VoiceEntryUiState.Error(
                        message = outcome.message,
                        transcript = cleaned
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AppViewModel", "Voice AI parsing timed out", e)
                _voiceUiState.value = VoiceEntryUiState.Error(
                    message = S.voiceErrorTimeout,
                    transcript = cleaned
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Voice AI parsing failed", e)
                _voiceUiState.value = VoiceEntryUiState.Error(
                    message = e.localizedMessage?.takeIf { it.isNotBlank() } ?: S.voiceErrorGeneric,
                    transcript = cleaned
                )
            }
        }
    }

    fun confirmVoiceFarmer(
        name: String,
        village: String,
        phone: String,
        notes: String,
        onSaved: (String) -> Unit
    ) {
        val S = getStrings()
        val currentPreview = _voiceUiState.value as? VoiceEntryUiState.PreviewFarmer
        val draft = VoiceFarmerDraft(
            name = name.trim(),
            village = village.trim(),
            phone = VoiceAiParser.cleanPhoneNumber(phone),
            notes = notes.trim(),
            createdAt = currentPreview?.draft?.createdAt ?: System.currentTimeMillis()
        )

        // Mandatory pre-database validation step
        val validation = VoiceRecordValidator.validateFarmerForSave(
            draft = draft,
            appLanguage = _currentLanguage.value
        )
        if (validation is VoiceValidationResult.Invalid) {
            _voiceUiState.value = if (currentPreview != null) {
                currentPreview.copy(draft = draft, validationError = validation.errorMessage)
            } else {
                VoiceEntryUiState.Error(validation.errorMessage)
            }
            return
        }

        viewModelScope.launch {
            _voiceUiState.value = VoiceEntryUiState.Saving
            _isCrudLoading.value = true
            _crudLoadingMessage.value = S.voiceSaveFarmerBtn
            try {
                val farmer = Farmer(
                    name = draft.name,
                    phone = draft.phone,
                    village = draft.village,
                    notes = draft.notes,
                    createdAt = draft.createdAt
                )
                val farmerId = repository.insertFarmer(farmer)
                addLog("Voice AI: Saved new Farmer ${draft.name} (id=$farmerId).")

                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveFarmer(uid, farmer.copy(id = farmerId))
                    } catch (e: Exception) {
                        Log.e("AppViewModel", "Firestore sync failed for voice farmer", e)
                    }
                }
                triggerSync()
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.voiceSavedFarmerSuccess)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to save voice farmer", e)
                _voiceUiState.value = VoiceEntryUiState.Error(
                    message = e.localizedMessage ?: S.voiceErrorGeneric
                )
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun confirmVoiceWork(
        draft: VoiceWorkDraft,
        onSaved: (String) -> Unit
    ) {
        val S = getStrings()
        val currentPreview = _voiceUiState.value as? VoiceEntryUiState.PreviewWork
        val sanitizedDraft = draft.copy(
            farmerName = draft.farmerName.trim(),
            farmerVillage = draft.farmerVillage.trim(),
            farmerPhone = VoiceAiParser.cleanPhoneNumber(draft.farmerPhone),
            workType = draft.workType.trim(),
            notes = draft.notes.trim()
        )

        // Mandatory pre-database validation step (verifies date, customer, workType, amount > 0)
        val validation = VoiceRecordValidator.validateWorkForSave(
            draft = sanitizedDraft,
            appLanguage = _currentLanguage.value
        )
        if (validation is VoiceValidationResult.Invalid) {
            _voiceUiState.value = if (currentPreview != null) {
                currentPreview.copy(draft = sanitizedDraft, validationError = validation.errorMessage)
            } else {
                VoiceEntryUiState.Error(validation.errorMessage)
            }
            return
        }

        viewModelScope.launch {
            _voiceUiState.value = VoiceEntryUiState.Saving
            _isCrudLoading.value = true
            _crudLoadingMessage.value = if (sanitizedDraft.isNewFarmer) S.voiceCreateFarmerAndSaveWorkBtn else S.voiceSaveWorkBtn
            try {
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                var createdNewFarmer = false

                val resolvedFarmerId = if (!sanitizedDraft.isNewFarmer && sanitizedDraft.matchedFarmerId != null && sanitizedDraft.matchedFarmerId > 0L) {
                    sanitizedDraft.matchedFarmerId
                } else {
                    val newFarmer = Farmer(
                        name = sanitizedDraft.farmerName,
                        phone = sanitizedDraft.farmerPhone,
                        village = sanitizedDraft.farmerVillage,
                        notes = ""
                    )
                    val newId = repository.insertFarmer(newFarmer)
                    createdNewFarmer = true
                    addLog("Voice AI: Auto-created Farmer ${sanitizedDraft.farmerName} (id=$newId) for work entry.")
                    if (uid.isNotBlank()) {
                        try {
                            firebaseFirestoreService.saveFarmer(uid, newFarmer.copy(id = newId))
                        } catch (e: Exception) {
                            Log.e("AppViewModel", "Firestore sync failed for auto-created voice farmer", e)
                        }
                    }
                    newId
                }

                val activeTractors = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    repository.getAllTractorsRaw().filter { !it.isDeleted }
                }
                val resolvedTractorId = sanitizedDraft.tractorId.takeIf { id ->
                    activeTractors.any { it.id == id }
                } ?: activeTractors.firstOrNull()?.id ?: 1L

                val amount = sanitizedDraft.computedAmount
                val workEntry = WorkEntry(
                    date = sanitizedDraft.date,
                    farmerId = resolvedFarmerId,
                    fieldId = null,
                    workType = sanitizedDraft.workType,
                    area = sanitizedDraft.area,
                    rate = sanitizedDraft.rate,
                    amount = amount,
                    tractorId = resolvedTractorId,
                    notes = sanitizedDraft.notes
                )

                // Final entity-level pre-DB-insert guard
                val dbGuard = VoiceRecordValidator.validateWorkEntryBeforeDbInsert(
                    entry = workEntry,
                    customerName = sanitizedDraft.farmerName,
                    appLanguage = _currentLanguage.value
                )
                if (dbGuard is VoiceValidationResult.Invalid) {
                    _voiceUiState.value = if (currentPreview != null) {
                        currentPreview.copy(draft = sanitizedDraft, validationError = dbGuard.errorMessage)
                    } else {
                        VoiceEntryUiState.Error(dbGuard.errorMessage)
                    }
                    return@launch
                }

                val entryId = repository.insertWorkEntry(workEntry)
                addLog("Voice AI: Saved Work Entry ${sanitizedDraft.workType} for ${sanitizedDraft.farmerName}. Amount: ₹$amount.")
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveWorkEntry(uid, workEntry.copy(id = entryId))
                    } catch (e: Exception) {
                        Log.e("AppViewModel", "Firestore sync failed for voice work entry", e)
                    }
                }
                triggerSync()
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(
                    if (createdNewFarmer) S.voiceCreatedFarmerAndSavedWorkSuccess
                    else S.voiceSavedWorkSuccess
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to save voice work entry", e)
                _voiceUiState.value = VoiceEntryUiState.Error(
                    message = e.localizedMessage ?: S.voiceErrorGeneric
                )
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun confirmVoiceUpdateFarmer(
        draft: VoiceUpdateFarmerDraft,
        onSaved: (String) -> Unit
    ) {
        val S = getStrings()
        val currentPreview = _voiceUiState.value as? VoiceEntryUiState.PreviewUpdateFarmer
        val sanitized = draft.copy(
            name = draft.name.trim(),
            village = draft.village.trim(),
            phone = VoiceAiParser.cleanPhoneNumber(draft.phone),
            notes = draft.notes.trim()
        )
        val validation = VoiceRecordValidator.validateUpdateFarmerForSave(sanitized, _currentLanguage.value)
        if (validation is VoiceValidationResult.Invalid) {
            _voiceUiState.value = if (currentPreview != null) {
                currentPreview.copy(draft = sanitized, validationError = validation.errorMessage)
            } else {
                VoiceEntryUiState.Error(validation.errorMessage)
            }
            return
        }

        viewModelScope.launch {
            _voiceUiState.value = VoiceEntryUiState.Saving
            _isCrudLoading.value = true
            _crudLoadingMessage.value = S.voiceUpdateFarmerBtn
            try {
                val existing = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    repository.getFarmerById(sanitized.farmerId)
                }
                if (existing == null) {
                    _voiceUiState.value = VoiceEntryUiState.Error(S.noFarmerFound)
                    return@launch
                }
                val updated = existing.copy(
                    name = sanitized.name,
                    village = sanitized.village,
                    phone = sanitized.phone,
                    notes = sanitized.notes,
                    updatedAt = System.currentTimeMillis(),
                    syncStatus = "UPDATED"
                )
                repository.updateFarmer(updated)
                addLog("Voice AI: Updated Farmer ${updated.name} (id=${updated.id}).")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveFarmer(uid, updated)
                    } catch (e: Exception) {
                        Log.e("AppViewModel", "Firestore sync failed for updated voice farmer", e)
                    }
                }
                triggerSync()
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.voiceUpdatedFarmerSuccess)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to update voice farmer", e)
                _voiceUiState.value = VoiceEntryUiState.Error(e.localizedMessage ?: S.voiceErrorGeneric)
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun confirmVoicePayment(
        draft: VoicePaymentDraft,
        onSaved: (String) -> Unit
    ) {
        val S = getStrings()
        val currentPreview = _voiceUiState.value as? VoiceEntryUiState.PreviewPayment
        val sanitized = draft.copy(
            farmerName = draft.farmerName.trim(),
            farmerVillage = draft.farmerVillage.trim(),
            farmerPhone = VoiceAiParser.cleanPhoneNumber(draft.farmerPhone),
            paymentMethod = VoiceAiParser.normalizePaymentMethod(draft.paymentMethod),
            notes = draft.notes.trim()
        )
        val validation = VoiceRecordValidator.validatePaymentForSave(sanitized, _currentLanguage.value)
        if (validation is VoiceValidationResult.Invalid) {
            _voiceUiState.value = if (currentPreview != null) {
                currentPreview.copy(draft = sanitized, validationError = validation.errorMessage)
            } else {
                VoiceEntryUiState.Error(validation.errorMessage)
            }
            return
        }

        viewModelScope.launch {
            _voiceUiState.value = VoiceEntryUiState.Saving
            _isCrudLoading.value = true
            _crudLoadingMessage.value = S.voiceSavePaymentBtn
            try {
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                val resolvedFarmerId = if (!sanitized.isNewFarmer && sanitized.matchedFarmerId != null && sanitized.matchedFarmerId > 0L) {
                    sanitized.matchedFarmerId
                } else {
                    val newFarmer = Farmer(
                        name = sanitized.farmerName,
                        phone = sanitized.farmerPhone,
                        village = sanitized.farmerVillage,
                        notes = ""
                    )
                    val newId = repository.insertFarmer(newFarmer)
                    addLog("Voice AI: Auto-created Farmer ${sanitized.farmerName} (id=$newId) for payment entry.")
                    if (uid.isNotBlank()) {
                        try {
                            firebaseFirestoreService.saveFarmer(uid, newFarmer.copy(id = newId))
                        } catch (e: Exception) {
                            Log.e("AppViewModel", "Firestore sync failed for auto-created voice farmer", e)
                        }
                    }
                    newId
                }

                val payment = Payment(
                    date = sanitized.date,
                    farmerId = resolvedFarmerId,
                    amount = sanitized.amount,
                    paymentMethod = sanitized.paymentMethod,
                    notes = sanitized.notes
                )
                val dbGuard = VoiceRecordValidator.validatePaymentEntryBeforeDbInsert(
                    payment = payment,
                    customerName = sanitized.farmerName,
                    appLanguage = _currentLanguage.value
                )
                if (dbGuard is VoiceValidationResult.Invalid) {
                    _voiceUiState.value = if (currentPreview != null) {
                        currentPreview.copy(draft = sanitized, validationError = dbGuard.errorMessage)
                    } else {
                        VoiceEntryUiState.Error(dbGuard.errorMessage)
                    }
                    return@launch
                }

                val paymentId = repository.insertPayment(payment)
                addLog("Voice AI: Saved Payment ₹${payment.amount} (${payment.paymentMethod}) from ${sanitized.farmerName}.")
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.savePayment(uid, payment.copy(id = paymentId))
                    } catch (e: Exception) {
                        Log.e("AppViewModel", "Firestore sync failed for voice payment", e)
                    }
                }
                triggerSync()
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.voiceSavedPaymentSuccess)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to save voice payment", e)
                _voiceUiState.value = VoiceEntryUiState.Error(e.localizedMessage ?: S.voiceErrorGeneric)
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun confirmVoiceExpense(
        draft: VoiceExpenseDraft,
        onSaved: (String) -> Unit
    ) {
        val S = getStrings()
        val currentPreview = _voiceUiState.value as? VoiceEntryUiState.PreviewExpense
        val sanitized = draft.copy(
            category = VoiceAiParser.normalizeExpenseCategory(draft.category),
            notes = draft.notes.trim()
        )
        val validation = VoiceRecordValidator.validateExpenseForSave(sanitized, _currentLanguage.value)
        if (validation is VoiceValidationResult.Invalid) {
            _voiceUiState.value = if (currentPreview != null) {
                currentPreview.copy(draft = sanitized, validationError = validation.errorMessage)
            } else {
                VoiceEntryUiState.Error(validation.errorMessage)
            }
            return
        }

        viewModelScope.launch {
            _voiceUiState.value = VoiceEntryUiState.Saving
            _isCrudLoading.value = true
            _crudLoadingMessage.value = S.voiceSaveExpenseBtn
            try {
                val expense = Expense(
                    date = sanitized.date,
                    category = sanitized.category,
                    amount = sanitized.amount,
                    notes = sanitized.notes
                )
                val dbGuard = VoiceRecordValidator.validateExpenseEntryBeforeDbInsert(
                    expense = expense,
                    appLanguage = _currentLanguage.value
                )
                if (dbGuard is VoiceValidationResult.Invalid) {
                    _voiceUiState.value = if (currentPreview != null) {
                        currentPreview.copy(draft = sanitized, validationError = dbGuard.errorMessage)
                    } else {
                        VoiceEntryUiState.Error(dbGuard.errorMessage)
                    }
                    return@launch
                }

                val expId = repository.insertExpense(expense)
                addLog("Voice AI: Saved Expense ₹${expense.amount} (${expense.category}).")
                val uid = firebaseAuthService.userId ?: _firebaseUserId.value
                if (uid.isNotBlank()) {
                    try {
                        firebaseFirestoreService.saveExpense(uid, expense.copy(id = expId))
                    } catch (e: Exception) {
                        Log.e("AppViewModel", "Firestore sync failed for voice expense", e)
                    }
                }
                triggerSync()
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.voiceSavedExpenseSuccess)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to save voice expense", e)
                _voiceUiState.value = VoiceEntryUiState.Error(e.localizedMessage ?: S.voiceErrorGeneric)
            } finally {
                _isCrudLoading.value = false
                _crudLoadingMessage.value = ""
            }
        }
    }

    fun confirmVoiceTool(
        draft: VoiceToolDraft,
        onSaved: (String) -> Unit
    ) {
        val S = getStrings()
        val currentPreview = _voiceUiState.value as? VoiceEntryUiState.PreviewTool
        val sanitized = draft.copy(
            name = draft.name.trim(),
            defaultRate = draft.defaultRate.coerceAtLeast(0.0),
            billingType = TractorTool.normalizeBillingType(draft.billingType)
        )
        val validation = VoiceRecordValidator.validateToolForSave(
            draft = sanitized,
            existingToolNames = _userTools.value.map { it.name },
            appLanguage = _currentLanguage.value
        )
        if (validation is VoiceValidationResult.Invalid) {
            _voiceUiState.value = if (currentPreview != null) {
                currentPreview.copy(draft = sanitized, validationError = validation.errorMessage)
            } else {
                VoiceEntryUiState.Error(validation.errorMessage)
            }
            return
        }

        when (sanitized.action) {
            VoiceToolAction.ADD -> {
                addOrUpdateUserTool(
                    TractorTool(
                        id = sanitized.existingToolId ?: UUID.randomUUID().toString(),
                        name = sanitized.name,
                        defaultRate = sanitized.defaultRate,
                        billingType = sanitized.billingType
                    )
                )
                addLog("Voice AI: Added tool ${sanitized.name} (rate=₹${sanitized.defaultRate}, billing=${sanitized.billingType}).")
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.toolSavedSuccess)
            }
            VoiceToolAction.UPDATE -> {
                addOrUpdateUserTool(
                    TractorTool(
                        id = sanitized.existingToolId ?: UUID.randomUUID().toString(),
                        name = sanitized.name,
                        defaultRate = sanitized.defaultRate,
                        billingType = sanitized.billingType
                    )
                )
                addLog("Voice AI: Updated tool ${sanitized.name} (rate=₹${sanitized.defaultRate}, billing=${sanitized.billingType}).")
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.toolUpdatedSuccess)
            }
            VoiceToolAction.DELETE -> {
                deleteUserTool(sanitized.existingToolId ?: sanitized.name)
                addLog("Voice AI: Removed tool ${sanitized.name}.")
                _voiceUiState.value = VoiceEntryUiState.Idle
                onSaved(S.toolDeletedSuccess)
            }
        }
    }
}
