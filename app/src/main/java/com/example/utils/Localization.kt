package com.example.utils

import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    HINDI("hi", "Hindi", "हिन्दी")
}

interface TranslationStrings {
    // App Bar & Global
    val appName: String
    val appSubtitle: String
    val onlineSaved: String
    val updating: String
    val offlineMode: String
    val offlineModeBanner: String
    val ok: String
    val cancel: String
    val save: String
    val delete: String
    val edit: String
    val next: String
    val back: String
    val confirm: String
    val search: String
    val loading: String
    val all: String
    val date: String
    val notes: String
    val amount: String
    val total: String
    val bigha: String
    val bissa: String
    val rate: String
    val clear: String
    val apply: String
    val startDate: String
    val endDate: String

    // Backup Folder
    val backupFolderTitle: String
    val backupFolderDesc: String
    val chooseDefaultFolderBtn: String

    // Navigation Tabs
    val tabHome: String
    val tabFarmers: String
    val tabAdd: String
    val tabReports: String
    val tabSettings: String

    // Onboarding & Signup
    val welcomeTitle: String
    val welcomeSubtitle: String
    val yourNameLabel: String
    val tractorNameLabel: String
    val tractorNoLabel: String
    val selectLanguageTitle: String
    val selectLanguageSubtitle: String
    val continueInEnglish: String
    val continueInHindi: String
    val createPinTitle: String
    val createPinSubtitle: String
    val createPinLabel: String
    val confirmPinLabel: String
    val createProfileBtn: String
    val continueWithGoogle: String
    val emailSignInBtn: String
    val restoreBackupBtn: String
    val signedInAs: String
    val signOut: String

    // Home Screen / Dashboard
    val greetingHello: String
    val todaySummary: String
    val todayWork: String
    val todayCash: String
    val todayCollection: String
    val overview: String
    val totalPending: String
    val pendingPayment: String
    val thisMonthWork: String
    val totalFarmers: String
    val totalIncome: String
    val totalRevenue: String
    val totalExpenses: String
    val netProfit: String
    val quickActions: String
    val actionNewWork: String
    val actionPaymentRecv: String
    val actionAddFarmer: String
    val actionRecordWork: String
    val actionRecordPayment: String
    val actionAddExpense: String
    val recentActivity: String
    val viewAll: String
    val noRecentActivity: String
    val searchPlaceholderDashboard: String
    val searchResultsFor: String
    val noMatchingTransactions: String
    val noRecordsEnteredYet: String
    val useBottomButtonsToAdd: String

    // Farmers Screen
    val farmerRecordsDirectory: String
    val searchFarmerPlaceholder: String
    val filterAll: String
    val filterAllStatus: String
    val filterPending: String
    val filterPendingPayments: String
    val filterSettled: String
    val filterFullyPaid: String
    val filterAllVillages: String
    val totalOutstanding: String
    val workTotal: String
    val paidTotal: String
    val pendingDue: String
    val villageLabel: String
    val mobileLabel: String
    val callBtn: String
    val whatsappBtn: String
    val reminderBtn: String
    val shareStatement: String
    val addNewFarmerBtn: String
    val noFarmersFound: String
    val noFarmersMatchCriteria: String
    val addFirstCustomerInAddScreen: String
    val addFieldForFarmer: String
    val fieldNameLabel: String
    val saveFieldBtn: String
    val deleteCustomerTitle: String
    val deleteCustomerMsg: String
    val editFarmerDetailsTitle: String
    val suggestedVillages: String
    val saveChangesBtn: String

    // Farmer Detail & Ledger
    val farmerLedgerTitle: String
    val fieldsLabel: String
    val addFieldBtn: String
    val tabAllLedger: String
    val tabAllTransactions: String
    val tabWorkHistory: String
    val tabPaymentHistory: String
    val downloadPdf: String
    val editFarmer: String
    val deleteFarmer: String
    val deleteFarmerConfirmTitle: String
    val deleteFarmerConfirmMsg: String
    val settleBalance: String
    val addWorkForFarmer: String
    val addPaymentForFarmer: String
    val sendReminderBtn: String
    val noTransactionsForFarmer: String
    val advanceBalance: String
    val netDue: String

    // Record Entry Hub (Add Screen)
    val entryHubTitle: String
    val subtabFarmer: String
    val subtabWork: String
    val subtabPayment: String
    val subtabExpense: String

    // Farmer Form
    val registerFarmerTitle: String
    val farmerNameLabel: String
    val farmerMobileLabel: String
    val farmerVillageLabel: String
    val fieldNameOptionalLabel: String
    val fieldSizeLabel: String
    val importFromContactsBtn: String
    val saveFarmerBtn: String
    val selectContactTitle: String
    val searchContactPlaceholder: String
    val noContactsFound: String

    // Work Entry Form
    val recordWorkTitle: String
    val selectFarmerPlaceholder: String
    val selectFieldOptional: String
    val workTypeLabel: String
    val billingMethodLabel: String
    val billingAreaWise: String
    val billingFixedAmount: String
    val selectTractorLabel: String
    val ratePerBighaLabel: String
    val fixedAmountLabel: String
    val workDetailsLabel: String
    val confirmWorkBtn: String
    val totalWorkCost: String

    // Payment Form
    val recordPaymentTitle: String
    val paymentAmountReceived: String
    val paymentModeLabel: String
    val paymentModeCash: String
    val paymentModeUpi: String
    val paymentModeBank: String
    val paymentReceiptNotes: String
    val confirmPaymentBtn: String
    val currentPendingBalance: String

    // Expense Form
    val recordExpenseTitle: String
    val expenseCategoryLabel: String
    val expenseCostAmount: String
    val expenseDetailsLabel: String
    val confirmExpenseBtn: String
    val selectTractorOptional: String

    // Reports Screen
    val reportsTitle: String
    val timeFilterLabel: String
    val timeFilterAllTime: String
    val timeFilterThisMonth: String
    val timeFilterLastMonth: String
    val timeFilterThisYear: String
    val timeFilterCustom: String
    val exportPdfReports: String
    val exportDuesPdf: String
    val exportWorkPdf: String
    val exportExpensePdf: String
    val tabWorkLogs: String
    val tabPaymentLogs: String
    val tabExpenseLogs: String
    val totalWorkRevenueSummary: String
    val totalCollectionsSummary: String
    val totalExpensesSummary: String
    val totalPendingDuesSummary: String

    // Settings Screen
    val settingsTitle: String
    val languageSettingTitle: String
    val languageSettingSubtitle: String
    val selectLanguageDialogTitle: String
    val englishOption: String
    val hindiOption: String
    val manageTractorsTitle: String
    val manageTractorsSubtitle: String
    val addTractorBtn: String
    val editTractorTitle: String
    val deleteTractorTitle: String
    val defaultRatesTitle: String
    val defaultRatesSubtitle: String
    val defaultCultivatorRate: String
    val defaultRotavatorRate: String
    val saveRatesBtn: String
    val securityPinTitle: String
    val securityPinSubtitle: String
    val changePinBtn: String
    val removePinBtn: String
    val ownerProfileTitle: String
    val ownerProfileSubtitle: String
    val editOwnerName: String
    val saveOwnerNameBtn: String
    val accountBackupTitle: String
    val accountBackupSubtitle: String
    val connectGoogleBtn: String
    val syncNowBtn: String
    val localBackupTitle: String
    val localBackupSubtitle: String
    val createBackupBtn: String
    val restoreBackupLocalBtn: String
    val logOutTitle: String
    val logOutConfirmMsg: String

    // PIN Lock Screen
    val enterPinTitle: String
    val enterPinSubtitle: String
    val forgotPinBtn: String
    val incorrectPinMsg: String
    val enterPinToProceed: String
    val createNewAppPin: String
    val new4DigitPin: String
    val confirmNewPin: String
    val savePinBtn: String
    val deviceSecurityRequired: String
    val deviceSecurityDesc: String

    // Work Types
    val workCultivator: String
    val workRotavator: String
    val workPlough: String
    val workHarrow: String
    val workSeeder: String
    val workTrolley: String
    val workThresher: String
    val workLaserLeveler: String
    val workOther: String

    // Expense Categories
    val expDiesel: String
    val expRepair: String
    val expDriverSalary: String
    val expSpareParts: String
    val expMobilOil: String
    val expInsuranceTax: String
    val expOther: String

    // CRUD Status & Toasts
    val workRecordedSuccess: String
    val paymentRecordedSuccess: String
    val savedExpensePrefix: String
    val farmerSavedSuccess: String
    val farmerDeletedSuccess: String
    val fieldAddedSuccess: String
    val defaultRatesSavedSuccess: String
    val ownerNameUpdatedSuccess: String
    val pinResetSuccess: String

    // Extended UI Strings & Prompts
    val tractorHpLabel: String
    val saveTractorSpecsBtn: String
    val removeTractorTitle: String
    val removeTractorConfirmMsg: String
    val removeBtn: String
    val recordDailyWorkSubtitle: String
    val noFarmersInDirectoryWarning: String
    val typeFarmerPlaceholder: String
    val typeMobilePlaceholder: String
    val noneOption: String
    val enterAmountLabel: String
    val selectRoundsLabel: String
    val roundsMore: String
    val totalAmountLabel: String
    val confirmRecordWorkBtn: String
    val recordPaymentCollectedSubtitle: String
    val noFarmersForPaymentWarning: String
    val receiptNotesHint: String
    val confirmPaymentReceiptBtn: String
    val recordBusinessExpenseSubtitle: String
    val expenseCostAmountLabel: String
    val expenseDetailsHint: String
    val confirmExpenseRecordBtn: String
    val chooseStatementTitle: String
    val dateRangeFilterLabel: String
    val chooseDateLabel: String
    val viewReportBtn: String
    val noFarmerSelectedMsg: String
    val perfectNoPendingPayments: String
    val exportPdfBtn: String
    val farmerVillageHeader: String
    val noDataFound: String
    val totalBilledLabel: String
    val totalCollectedLabel: String
    val netCashFlowLabel: String
    val billTotalLabel: String
    val totalPaidLabel: String
    val balanceDueLabel: String
    val statementLedgerHistory: String
    val noTransactionsLoggedYet: String
    val accountAlreadyHasRecordsTitle: String
    val cultivatorLabel: String
    val rotavatorLabel: String
    val ratePerBighaUnit: String
    val saveRatesBtnLabel: String
    val ownerNameTitle: String
    val enterOwnerNamePlaceholder: String
    val saveNameBtn: String
    val tractorLabel: String
    val googleAccountSyncBanner: String
    val connectGoogleAccountBtn: String
    val aboutTractorMateTitle: String
    val appVersionLabel: String
    val appAboutDescription: String
    val noFieldsRecordedTouchAdd: String
    val signInTitle: String
    val registerTitle: String
    val fullNameOrOwnerLabel: String
    val emailAddressLabel: String
    val passwordLabel: String
    val confirmPasswordLabel: String
    val forgotPasswordBtn: String
    val backToSignInBtn: String
    val continueOfflineCloseBtn: String
    val orSignInWithEmail: String
    val bighaUnit: String
    val bissaUnit: String
    val roundUnit: String
    val totalWorkAmountLabel: String
    val paidAmountLabel: String
    val pendingBalanceLabel: String
    val balanceShort: String
    val field: String
    val feedbackTitle: String
    val feedbackSubtitle: String
    val logOutSuccess: String
    val tractorRemovedSuccess: String
    val tractorDetailsUpdated: String
    val nameAndRegRequired: String
    val ownerNameCannotBeEmpty: String
    val reportPendingBalance: String
    val reportMonthly: String
    val reportFarmerStatement: String
    val reportIncomeExpenses: String
    val businessReportHeading: String
    val chooseStatementHeading: String
    val statementIsSecuredTitle: String
    val incomeExpensesSummaryTitle: String
    val transactionHistoryTitle: String
    val billedWorkLabel: String
    val cashCollectionLabel: String
    val expenseSpentLabel: String
    val enterSecurityPinToUnlock: String
    val incorrectPinTryAgain: String
    val forgotSecurityPin: String
    val securityCheckTitle: String
    val pleaseEnterPinToProceed: String
    val createNewAppPinHeading: String
    val createNewAppPinSubtitle: String
    val deviceSecurityRequiredHeading: String
    val deviceSecurityRequiredMessage: String
    val pinMustBe4Digits: String
    val pinsDoNotMatch: String
    val profileCreatedSuccess: String
    val getStartedBtn: String
    val allTimeLabel: String
    val settingsAndBackupTitle: String
    val editTractorDetailsTitle: String
    val hpModelLabel: String
    val tractorNumberLabel: String
    val removeTractorQuestion: String
    val removeTractorWarning: String
    val registerNewTractor: String
    val saveTractorSpecs: String
    val allRecordsSavedAuto: String
    val keepRecordsSafely: String
    val connectGoogleAccountToProtect: String
    val confirmLogOutHeading: String
    val areYouSureLogOut: String

    // Missing UI Strings & Aliases
    val tabFarmerSub: String
    val tabWorkEntrySub: String
    val tabPaymentSub: String
    val tabExpenseSub: String
    val recordEntryHub: String
    val newFarmerTitle: String
    val fullNameMobileVillageRequired: String
    val initialFieldNameRequired: String
    val enterValidFieldAreaNumeric: String
    val suggestedContacts: String
    val selectSuggestion: String
    val addInitialFieldTitle: String
    val activeTractorTitle: String
    val savedStatus: String
    val registerNewTractorTitle: String
    val nameAndRegDetailsRequired: String
    val savedTractorRegistration: String
    val selectFarmerCustomerLabel: String
    val noFarmerExistsAddBtn: String
    val villagePrefix: String
    val selectWorkTypePlaceholder: String
    val addNewFieldBtn: String
    val amountRequiredGreaterThanZero: String
    val areaAndRateRequired: String
    val roundsLabel: String
    val workRecordedSuccessfully: String
    val pleaseEnterValidFieldDetails: String
    val recordPaymentSubtitle: String
    val recordFarmerFirstPaymentWarning: String
    val noFarmerFound: String
    val pendingLabel: String
    val paymentAmountLabel: String
    val receiptNotesLabel: String
    val farmerAndValidAmountRequired: String
    val cannotAcceptPaymentZeroBalance: String
    val paymentRecordedSuccessfully: String
    val recordExpenseSubtitle: String
    val expenseAmountLabel: String
    val validCostRequired: String
    val callFarmerBtn: String
    val newPin: String
    val confirmPin: String
    val savePin: String
    val month: String
    val selectFarmer: String
    val searchFarmerHint: String
    val village: String
    val chooseDate: String
    val reports: String
    val pendingPayments: String
    val exportPdf: String
    val farmer: String
    val noRecordsFound: String
    val work: String
    val paid: String
    val totalPaid: String
    val expense: String

    val welcomeBack: String
    val resetPasswordTitle: String
    val signInSubtitle: String
    val signUpSubtitle: String
    val forgotPasswordSubtitle: String
    val tabSignIn: String
    val tabRegister: String
    val fullNameOwner: String
    val passwordMinChars: String
    val passwordsDoNotMatch: String
    val enterValidEmail: String
    val enterPassword: String
    val enterYourName: String
    val signedInSuccess: String
    val failedToSignIn: String
    val accountCreatedSuccess: String
    val failedToCreateAccount: String
    val passwordResetSent: String
    val failedToSendResetEmail: String
    val sendResetLink: String
    val backToSignIn: String
    val continueOfflineOrClose: String
    val languageToggleLabel: String
    val stepProfileDetails: String
    val stepChooseLanguage: String
    val stepSecurityPin: String
    val onboardingProfileDesc: String
    val yourNameOwnerLabel: String
    val tractorNameInputLabel: String
    val tractorNoOptionalLabel: String
    val enterNameAndTractorPrompt: String
    val nextStepLabel: String
    val emailAuthPrompt: String
    val restoreBackupPrompt: String
    val changeLanguageAction: String
    val emailAddress: String
    val password: String
    val confirmPassword: String
    val hidePassword: String
    val showPassword: String
    val forgotPassword: String
    val logOut: String
    val profileUpdatedSuccess: String
    val startUsingApp: String
    val changingLanguage: String
    val pleaseWait: String

    // AI Voice Entry
    val voiceEntryTitle: String
    val voiceListening: String
    val voiceTapToSpeak: String
    val voiceTapToStop: String
    val voiceAnalyzing: String
    val voiceOfflineTitle: String
    val voiceOfflineDesc: String
    val voiceOpenManualAdd: String
    val voicePermissionTitle: String
    val voicePermissionDesc: String
    val voiceGrantPermission: String
    val voiceTypeInstead: String
    val voiceTypeCommandHint: String
    val voiceParseCommand: String
    val voiceTryExamples: String
    val voiceExampleFarmer: String
    val voiceExampleWork: String
    val voiceSpeakAgain: String
    val voiceHeardLabel: String
    val voicePreviewFarmerTitle: String
    val voicePreviewWorkTitle: String
    val voiceExistingFarmerMatched: String
    val voiceNewFarmerWillBeCreated: String
    val voiceNewFarmerBadgeDesc: String
    val voiceSaveFarmerBtn: String
    val voiceSaveWorkBtn: String
    val voiceCreateFarmerAndSaveWorkBtn: String
    val voiceSavedFarmerSuccess: String
    val voiceSavedWorkSuccess: String
    val voiceCreatedFarmerAndSavedWorkSuccess: String
    val voiceErrorNoSpeech: String
    val voiceErrorMicUnavailable: String
    val voiceErrorTimeout: String
    val voiceErrorGeneric: String
    val voiceEditAndRetry: String
    val voiceMicContentDesc: String
    val voiceSpeechLangAuto: String
    val voiceAreaBighaLabel: String
    val voiceRatePerUnitLabel: String
    val voiceCalculatedTotalLabel: String
    val voiceValidationNameRequired: String
    val voiceValidationWorkInvalid: String
    val voiceExampleSummary: String
    val voiceAssistantReplyBadge: String
    val voiceDoneBtn: String
    val voiceSuggestedFollowUps: String
    val voiceMandatoryCheckTitle: String
    val voiceWorkDateLabel: String
    val voiceTodayLabel: String
    val voicePreviewUpdateFarmerTitle: String
    val voiceUpdateFarmerBtn: String
    val voiceUpdatedFarmerSuccess: String
    val voicePreviewPaymentTitle: String
    val voiceSavePaymentBtn: String
    val voiceCreateFarmerAndSavePaymentBtn: String
    val voiceSavedPaymentSuccess: String
    val voicePreviewExpenseTitle: String
    val voiceSaveExpenseBtn: String
    val voiceSavedExpenseSuccess: String
    val voiceRecordDateLabel: String
    val voiceExampleHinglish: String

    // Dynamic Tools & Rates
    val toolsSectionTitle: String
    val toolsSectionSubtitle: String
    val addToolBtn: String
    val editToolTitle: String
    val addNewToolTitle: String
    val toolNameLabel: String
    val toolNamePlaceholder: String
    val toolDefaultRateLabel: String
    val toolBillingTypeLabel: String
    val toolBillingAreaShort: String
    val toolBillingFixedShort: String
    val noToolsAddedTitle: String
    val noToolsAddedDesc: String
    val noToolsForRatesDesc: String
    val noToolsForWorkWarning: String
    val toolLimitReachedMsg: String
    val toolAlreadyExistsMsg: String
    val toolNameRequiredMsg: String
    val toolSavedSuccess: String
    val toolUpdatedSuccess: String
    val toolDeletedSuccess: String
    val deleteToolConfirmTitle: String
    val searchToolsPlaceholder: String
    val ratesSectionTitle: String
    val voicePreviewAddToolTitle: String
    val voicePreviewUpdateToolTitle: String
    val voicePreviewDeleteToolTitle: String
    val voiceSaveToolBtn: String
    val voiceUpdateToolBtn: String
    val voiceDeleteToolBtn: String
    val voiceSmartSuggestionsTitle: String
    val selectToolPlaceholder: String

    // Dynamic Helpers
    fun formatReminder(farmerName: String, ownerName: String, amount: String): String
    fun formatAccountConflict(email: String): String
    fun formatSelectedMonth(month: String): String
    fun formatPaymentMode(mode: String): String
    fun formatExpenseCategory(cat: String): String
    fun formatTotalWorks(count: Int): String
    fun formatLastWork(date: String): String
    fun formatDeleteCustomerMsg(name: String): String
    fun formatAddFieldFor(name: String): String
    fun formatWorkFor(workType: String, name: String): String
    fun formatReceivedFrom(mode: String, name: String): String
    fun formatPaidMode(mode: String): String
    fun formatSavedFarmerCustomer(name: String): String
    fun formatSavedExpense(title: String): String
}

object EnglishStrings : TranslationStrings {

    override val appName = "TractorMate"
    override val appSubtitle = "Your Reliable Tractor Partner"
    override val onlineSaved = "Saved Online"
    override val updating = "Updating..."
    override val offlineMode = "Offline Mode"
    override val offlineModeBanner = "Offline Mode (Changes will sync automatically when online)"
    override val ok = "OK"
    override val cancel = "Cancel"
    override val save = "Save"
    override val delete = "Delete"
    override val edit = "Edit"
    override val next = "Next"
    override val back = "Back"
    override val confirm = "Confirm"
    override val search = "Search"
    override val loading = "Please wait..."
    override val all = "All"
    override val date = "Date"
    override val notes = "Notes"
    override val amount = "Amount"
    override val total = "Total"
    override val bigha = "Bigha"
    override val bissa = "Bissa"
    override val rate = "Rate"
    override val clear = "Clear"
    override val apply = "Apply Filter"
    override val startDate = "Start Date"
    override val endDate = "End Date"

    override val backupFolderTitle = "Backup Folder Required"
    override val backupFolderDesc = "TractorMate requires you to select a default folder for saving your automatic backup records. This step is mandatory and required to prevent any potential data loss."
    override val chooseDefaultFolderBtn = "Choose Default Folder"

    override val tabHome = "Home"
    override val tabFarmers = "Farmers"
    override val tabAdd = "Add New"
    override val tabReports = "Reports"
    override val tabSettings = "Settings"

    override val welcomeTitle = "Welcome to TractorMate"
    override val welcomeSubtitle = "Let's set up your profile to start recording works offline safely."
    override val yourNameLabel = "Your Name (Owner)"
    override val tractorNameLabel = "Tractor Name"
    override val tractorNoLabel = "Tractor No. (Optional)"
    override val selectLanguageTitle = "Choose Your Language"
    override val selectLanguageSubtitle = "Select the language for the app. You can change this anytime in Settings."
    override val continueInEnglish = "English"
    override val continueInHindi = "हिन्दी (Hindi)"
    override val createPinTitle = "Create 4-Digit Security PIN"
    override val createPinSubtitle = "Create a 4-Digit Security PIN to keep your records safe and private"
    override val createPinLabel = "Create 4-Digit Security PIN"
    override val confirmPinLabel = "Confirm Security PIN"
    override val createProfileBtn = "Create Profile"
    override val continueWithGoogle = "Continue with Google"
    override val emailSignInBtn = "Or sign in / register with Email"
    override val restoreBackupBtn = "Already have a backup? Restore"
    override val signedInAs = "Signed in as"
    override val signOut = "Sign out"

    override val greetingHello = "Hello"
    override val todaySummary = "Today's Summary"
    override val todayWork = "Today's Work"
    override val todayCash = "Today's Cash"
    override val todayCollection = "Today's Collection"
    override val overview = "Overview"
    override val totalPending = "Total Pending"
    override val pendingPayment = "Pending Payment"
    override val thisMonthWork = "This Month Work"
    override val totalFarmers = "Farmers"
    override val totalIncome = "Total Revenue"
    override val totalRevenue = "Total Revenue"
    override val totalExpenses = "Total Expenses"
    override val netProfit = "Net Profit"
    override val quickActions = "Quick Action"
    override val actionNewWork = "New Work"
    override val actionPaymentRecv = "Payment Recv"
    override val actionAddFarmer = "Add Farmer"
    override val actionRecordWork = "Record Work"
    override val actionRecordPayment = "Payment"
    override val actionAddExpense = "Expense"
    override val recentActivity = "Recent Activity"
    override val viewAll = "View All"
    override val noRecentActivity = "No records entered yet"
    override val searchPlaceholderDashboard = "Search farmer, village, tractor..."
    override val searchResultsFor = "Search Results for"
    override val noMatchingTransactions = "No matching transactions found"
    override val noRecordsEnteredYet = "No records entered yet"
    override val useBottomButtonsToAdd = "Use the bottom buttons to start adding records"

    override val farmerRecordsDirectory = "Farmer Records Directory"
    override val searchFarmerPlaceholder = "Search by name, village, phone..."
    override val filterAll = "All"
    override val filterAllStatus = "All Status"
    override val filterPending = "Pending"
    override val filterPendingPayments = "Pending Payments"
    override val filterSettled = "Settled"
    override val filterFullyPaid = "Fully Paid"
    override val filterAllVillages = "All Villages"
    override val totalOutstanding = "Total Outstanding:"
    override val workTotal = "Total Work"
    override val paidTotal = "Paid Amount"
    override val pendingDue = "Pending Balance"
    override val villageLabel = "Village"
    override val mobileLabel = "Mobile"
    override val callBtn = "Call"
    override val whatsappBtn = "WhatsApp"
    override val reminderBtn = "Reminder"
    override val shareStatement = "Share"
    override val addNewFarmerBtn = "Add New Farmer"
    override val noFarmersFound = "No farmers found"
    override val noFarmersMatchCriteria = "No farmers match criteria"
    override val addFirstCustomerInAddScreen = "Add your first customer in the 'Add New' screen"
    override val addFieldForFarmer = "Add Field for"
    override val fieldNameLabel = "Field Name"
    override val saveFieldBtn = "Save Field"
    override val deleteCustomerTitle = "Delete Customer Profile?"
    override val deleteCustomerMsg = "Are you sure you want to delete this customer and all associated records? This action cannot be undone."
    override val editFarmerDetailsTitle = "Edit Farmer Details"
    override val suggestedVillages = "Suggested Villages"
    override val saveChangesBtn = "Save Changes"

    override val farmerLedgerTitle = "Farmer Ledger"
    override val fieldsLabel = "Fields"
    override val addFieldBtn = "Add Field"
    override val tabAllLedger = "All Ledger"
    override val tabAllTransactions = "All Transactions"
    override val tabWorkHistory = "Work Records"
    override val tabPaymentHistory = "Payments"
    override val downloadPdf = "Download Ledger PDF"
    override val editFarmer = "Edit Details"
    override val deleteFarmer = "Delete Farmer"
    override val deleteFarmerConfirmTitle = "Delete Farmer?"
    override val deleteFarmerConfirmMsg = "Are you sure you want to delete this farmer and all associated work records and payments?"
    override val settleBalance = "Clear Balance"
    override val addWorkForFarmer = "Add Work"
    override val addPaymentForFarmer = "Add Payment"
    override val sendReminderBtn = "Send Reminder"
    override val noTransactionsForFarmer = "No transactions recorded for this farmer yet"
    override val advanceBalance = "Advance Balance"
    override val netDue = "Net Due"

    override val entryHubTitle = "Record Entry Hub"
    override val subtabFarmer = "Farmer"
    override val subtabWork = "Work Entry"
    override val subtabPayment = "Payment"
    override val subtabExpense = "Expense"

    override val registerFarmerTitle = "Register Farmer Customer"
    override val farmerNameLabel = "Full Name"
    override val farmerMobileLabel = "Mobile Number (10 digits)"
    override val farmerVillageLabel = "Village / Town"
    override val fieldNameOptionalLabel = "Initial Field Name (Optional)"
    override val fieldSizeLabel = "Field Size"
    override val importFromContactsBtn = "Import from Contacts"
    override val saveFarmerBtn = "Save Farmer Customer"
    override val selectContactTitle = "Select Contact"
    override val searchContactPlaceholder = "Search contact by name or number..."
    override val noContactsFound = "No contacts found"

    override val recordWorkTitle = "Record Daily Tractor Work Completed"
    override val selectFarmerPlaceholder = "Select Farmer Customer"
    override val selectFieldOptional = "Select Field (Optional)"
    override val workTypeLabel = "Work Type"
    override val billingMethodLabel = "Billing Method"
    override val billingAreaWise = "Area Wise (Bigha & Bissa)"
    override val billingFixedAmount = "Fixed / Direct Amount"
    override val selectTractorLabel = "Select Tractor"
    override val ratePerBighaLabel = "Rate per Bigha (₹)"
    override val fixedAmountLabel = "Fixed Work Amount (₹)"
    override val workDetailsLabel = "Work Details / Notes"
    override val confirmWorkBtn = "Confirm Work Record"
    override val totalWorkCost = "Total Work Cost: ₹"

    override val recordPaymentTitle = "Record Payment Collected"
    override val paymentAmountReceived = "Payment Amount Received (₹)"
    override val paymentModeLabel = "Payment Mode"
    override val paymentModeCash = "Cash"
    override val paymentModeUpi = "UPI"
    override val paymentModeBank = "Bank Transfer"
    override val paymentReceiptNotes = "Receipt Notes (UPI Ref no, Bank branch, etc.)"
    override val confirmPaymentBtn = "Confirm Payment Receipt"
    override val currentPendingBalance = "Current Pending Balance: ₹"

    override val recordExpenseTitle = "Record Business Operation Expense"
    override val expenseCategoryLabel = "Expense Category"
    override val expenseCostAmount = "Expense Cost Amount (₹)"
    override val expenseDetailsLabel = "Expense Details (Vendor, fuel quantities...)"
    override val confirmExpenseBtn = "Confirm Expense Record"
    override val selectTractorOptional = "Select Tractor (Optional)"

    override val reportsTitle = "Business Analytics & Reports"
    override val timeFilterLabel = "Select Time Range"
    override val timeFilterAllTime = "All Time"
    override val timeFilterThisMonth = "This Month"
    override val timeFilterLastMonth = "Last Month"
    override val timeFilterThisYear = "This Year"
    override val timeFilterCustom = "Custom Range"
    override val exportPdfReports = "Export PDF Reports"
    override val exportDuesPdf = "Download All Dues PDF"
    override val exportWorkPdf = "Download Work Logs PDF"
    override val exportExpensePdf = "Download Expenses PDF"
    override val tabWorkLogs = "Work Logs"
    override val tabPaymentLogs = "Payment Logs"
    override val tabExpenseLogs = "Expenses"
    override val totalWorkRevenueSummary = "Total Work / Revenue"
    override val totalCollectionsSummary = "Total Collections"
    override val totalExpensesSummary = "Total Expenses"
    override val totalPendingDuesSummary = "Total Pending Dues"

    override val settingsTitle = "Settings & Backup"
    override val languageSettingTitle = "App Language / भाषा"
    override val languageSettingSubtitle = "Select English or हिन्दी"
    override val selectLanguageDialogTitle = "Select App Language"
    override val englishOption = "English"
    override val hindiOption = "हिन्दी (Hindi)"
    override val manageTractorsTitle = "Manage Tractors"
    override val manageTractorsSubtitle = "Add, edit or remove your tractors"
    override val addTractorBtn = "Add Tractor"
    override val editTractorTitle = "Edit Tractor Details"
    override val deleteTractorTitle = "Delete Tractor?"
    override val defaultRatesTitle = "Default Rate"
    override val defaultRatesSubtitle = "Auto-fill standard rates during work entry"
    override val defaultCultivatorRate = "Default Cultivator Rate (₹/Bigha)"
    override val defaultRotavatorRate = "Default Rotavator Rate (₹/Bigha)"
    override val saveRatesBtn = "Save Default Rates"
    override val securityPinTitle = "Security PIN Lock"
    override val securityPinSubtitle = "Secure app with a 4-digit PIN"
    override val changePinBtn = "Change Security PIN"
    override val removePinBtn = "Remove Security PIN"
    override val ownerProfileTitle = "Owner Profile Details"
    override val ownerProfileSubtitle = "Update your owner display name"
    override val editOwnerName = "Owner Name"
    override val saveOwnerNameBtn = "Save Owner Name"
    override val accountBackupTitle = "Account & Online Backup"
    override val accountBackupSubtitle = "Keep your records safely saved online"
    override val connectGoogleBtn = "Connect Google Account"
    override val syncNowBtn = "Sync Now"
    override val localBackupTitle = "Local Storage Backup"
    override val localBackupSubtitle = "Export or restore encrypted backup file"
    override val createBackupBtn = "Create Backup"
    override val restoreBackupLocalBtn = "Restore Backup"
    override val logOutTitle = "Confirm Log Out"
    override val logOutConfirmMsg = "Are you sure you want to log out?"

    override val enterPinTitle = "TractorMate"
    override val enterPinSubtitle = "Enter Security PIN to Unlock"
    override val forgotPinBtn = "Forgot Security PIN?"
    override val incorrectPinMsg = "Incorrect PIN, please try again"
    override val enterPinToProceed = "Please enter your 4-digit Security PIN to proceed."
    override val createNewAppPin = "Create New App PIN"
    override val new4DigitPin = "New 4-digit PIN"
    override val confirmNewPin = "Confirm New PIN"
    override val savePinBtn = "Save PIN"
    override val deviceSecurityRequired = "Device Security Required"
    override val deviceSecurityDesc = "Device security is not enabled. Please enable Fingerprint, Face Unlock, PIN, Pattern, or Password in your device settings to recover your App PIN."

    override val workCultivator = "Cultivator"
    override val workRotavator = "Rotavator"
    override val workPlough = "Plough"
    override val workHarrow = "Harrow"
    override val workSeeder = "Seeder"
    override val workTrolley = "Trolley"
    override val workThresher = "Thresher"
    override val workLaserLeveler = "Laser Leveler"
    override val workOther = "Other"

    override val expDiesel = "Diesel"
    override val expRepair = "Repair & Maintenance"
    override val expDriverSalary = "Driver Salary"
    override val expSpareParts = "Spare Parts"
    override val expMobilOil = "Mobil Oil"
    override val expInsuranceTax = "Insurance & Tax"
    override val expOther = "Other"

    override val workRecordedSuccess = "Work recorded successfully!"
    override val paymentRecordedSuccess = "Payment recorded successfully!"
    override val savedExpensePrefix = "Saved Expense : ₹"
    override val farmerSavedSuccess = "Farmer saved successfully!"
    override val farmerDeletedSuccess = "Farmer deleted successfully"
    override val fieldAddedSuccess = "Field added successfully!"
    override val defaultRatesSavedSuccess = "Default rates saved successfully!"
    override val ownerNameUpdatedSuccess = "Owner name updated successfully!"
    override val pinResetSuccess = "App PIN reset successfully!"

    override val tractorHpLabel = "HP/Model"
    override val saveTractorSpecsBtn = "Save Tractor Specs"
    override val removeTractorTitle = "Remove Tractor?"
    override val removeTractorConfirmMsg = "Are you sure you want to remove this tractor? All future works will require a new tractor to be registered."
    override val removeBtn = "Remove"
    override val recordDailyWorkSubtitle = "Record Daily Tractor Work Completed"
    override val noFarmersInDirectoryWarning = "⚠️ No farmers in directory. Please record a farmer customer first before compiling work logs."
    override val typeFarmerPlaceholder = "Type name or village…"
    override val typeMobilePlaceholder = "Type name or mobile…"
    override val noneOption = "None"
    override val enterAmountLabel = "Enter Amount (₹)"
    override val selectRoundsLabel = "Select Rounds"
    override val roundsMore = "More"
    override val totalAmountLabel = "Total Amount"
    override val confirmRecordWorkBtn = "Confirm & Record Work"
    override val recordPaymentCollectedSubtitle = "Record Payment Collected"
    override val noFarmersForPaymentWarning = "⚠️ Record a farmer first to compile payment history logs."
    override val receiptNotesHint = "Receipt Notes (UPI Ref no, Bank branch, etc.)"
    override val confirmPaymentReceiptBtn = "Confirm Payment Receipt"
    override val recordBusinessExpenseSubtitle = "Record Business Operation Expense"
    override val expenseCostAmountLabel = "Expense Cost Amount (₹)"
    override val expenseDetailsHint = "Expense Details (Vendor, fuel quantities…)"
    override val confirmExpenseRecordBtn = "Confirm Expense Record"
    override val chooseStatementTitle = "Choose a Statement"
    override val dateRangeFilterLabel = "Date Range Filter"
    override val chooseDateLabel = "Choose date"
    override val viewReportBtn = "View Report"
    override val noFarmerSelectedMsg = "No Farmer Selected"
    override val perfectNoPendingPayments = "Perfect! No Pending Payments"
    override val exportPdfBtn = "Export PDF"
    override val farmerVillageHeader = "Farmer / Village"
    override val noDataFound = "No Data Found"
    override val totalBilledLabel = "Total Billed"
    override val totalCollectedLabel = "Total Collected"
    override val netCashFlowLabel = "Net Cash Flow"
    override val billTotalLabel = "Bill Total"
    override val totalPaidLabel = "Total Paid"
    override val balanceDueLabel = "Balance Due"
    override val statementLedgerHistory = "Statement Ledger History"
    override val noTransactionsLoggedYet = "No transactions logged yet."
    override val accountAlreadyHasRecordsTitle = "Account Already Has Records"
    override val cultivatorLabel = "Cultivator"
    override val rotavatorLabel = "Rotavator"
    override val ratePerBighaUnit = "₹/Bigha"
    override val saveRatesBtnLabel = "Save Rates"
    override val ownerNameTitle = "Owner Name"
    override val enterOwnerNamePlaceholder = "Enter owner name"
    override val saveNameBtn = "Save Name"
    override val tractorLabel = "Tractor"
    override val googleAccountSyncBanner = "Connect your Google account to automatically save and protect all your records."
    override val connectGoogleAccountBtn = "Connect Google Account"
    override val aboutTractorMateTitle = "About TractorMate"
    override val appVersionLabel = "Version: 1.0.0"
    override val appAboutDescription = "Your simple personal log book to record tractor work, customer field details, fuel logs, expenses, and pending balances."
    override val noFieldsRecordedTouchAdd = "No fields recorded. Touch \'Add Field\' to log farm details."
    override val signInTitle = "Sign In"
    override val registerTitle = "Register"
    override val fullNameOrOwnerLabel = "Full Name / Tractor Owner"
    override val emailAddressLabel = "Email Address"
    override val passwordLabel = "Password"
    override val confirmPasswordLabel = "Confirm Password"
    override val forgotPasswordBtn = "Forgot Password?"
    override val backToSignInBtn = "Back to Sign In"
    override val continueOfflineCloseBtn = "Continue Offline / Close"
    override val orSignInWithEmail = "Or sign in / register with Email"
    override val bighaUnit = "Bigha"
    override val bissaUnit = "Bissa"
    override val roundUnit = "Round"
    override val totalWorkAmountLabel = "Total Work"
    override val paidAmountLabel = "Paid Amount"
    override val pendingBalanceLabel = "Pending Balance"
    override val balanceShort = "Bal"
    override val field = "Field"
    override val feedbackTitle = "Feedback"
    override val feedbackSubtitle = "Share your suggestions or report issues"
    override val logOutSuccess = "Logged out successfully"
    override val tractorRemovedSuccess = "Tractor removed successfully"
    override val tractorDetailsUpdated = "Tractor details updated successfully!"
    override val nameAndRegRequired = "Name and Registration details required"
    override val ownerNameCannotBeEmpty = "Owner name cannot be empty"
    override val reportPendingBalance = "Pending Balance"
    override val reportMonthly = "Monthly Report"
    override val reportFarmerStatement = "Farmer Statement"
    override val reportIncomeExpenses = "Income & Expenses"
    override val businessReportHeading = "Business Report"
    override val chooseStatementHeading = "Choose a Statement"
    override val statementIsSecuredTitle = "Statement Is Secured"
    override val incomeExpensesSummaryTitle = "Income & Expenses Summary"
    override val transactionHistoryTitle = "Transaction History"
    override val billedWorkLabel = "Billed Work"
    override val cashCollectionLabel = "Cash Collection"
    override val expenseSpentLabel = "Expense Spent"
    override val enterSecurityPinToUnlock = "Enter Security PIN to Unlock"
    override val incorrectPinTryAgain = "Incorrect PIN, please try again"
    override val forgotSecurityPin = "Forgot Security PIN?"
    override val securityCheckTitle = "Security Check"
    override val pleaseEnterPinToProceed = "Please enter your 4-digit Security PIN to proceed."
    override val createNewAppPinHeading = "Create New App PIN"
    override val createNewAppPinSubtitle = "Please set a new 4-digit Security PIN for your TractorMate app."
    override val deviceSecurityRequiredHeading = "Device Security Required"
    override val deviceSecurityRequiredMessage = "Device security is not enabled. Please enable Fingerprint, Face Unlock, PIN, Pattern, or Password in your device settings to recover your App PIN."
    override val pinMustBe4Digits = "Security PIN must be exactly 4 digits"
    override val pinsDoNotMatch = "PINs do not match"
    override val profileCreatedSuccess = "Profile Created Successfully"
    override val getStartedBtn = "Get Started"
    override val allTimeLabel = "All Time"
    override val settingsAndBackupTitle = "Settings & Backup"
    override val editTractorDetailsTitle = "Edit Tractor Details"
    override val hpModelLabel = "HP/Model"
    override val tractorNumberLabel = "Tractor Number"
    override val removeTractorQuestion = "Remove Tractor?"
    override val removeTractorWarning = "Are you sure you want to remove this tractor? All future works will require a new tractor to be registered."
    override val registerNewTractor = "Register New Tractor"
    override val saveTractorSpecs = "Save Tractor Specs"
    override val allRecordsSavedAuto = "All records saved automatically"
    override val keepRecordsSafely = "Keep your records safely saved"
    override val connectGoogleAccountToProtect = "Connect your Google account to automatically save and protect all your records."
    override val confirmLogOutHeading = "Confirm Log Out"
    override val areYouSureLogOut = "Are you sure you want to log out?"

    // Missing UI Strings & Aliases
    override val tabFarmerSub = "1. Farmer (Customer)"
    override val tabWorkEntrySub = "2. Record Work"
    override val tabPaymentSub = "3. Payment Recv"
    override val tabExpenseSub = "4. Expense"
    override val recordEntryHub = "Record Entry Hub"
    override val newFarmerTitle = "Add New Farmer / Customer"
    override val fullNameMobileVillageRequired = "Full Name, Mobile No. and Village are required."
    override val initialFieldNameRequired = "Initial Field Name is required."
    override val enterValidFieldAreaNumeric = "Please enter valid numeric values for Field Area."
    override val suggestedContacts = "Suggested Contacts"
    override val selectSuggestion = "Select"
    override val addInitialFieldTitle = "Add Initial Field Details"
    override val activeTractorTitle = "Active Tractor Profile"
    override val savedStatus = "Saved"
    override val registerNewTractorTitle = "Register New Tractor"
    override val nameAndRegDetailsRequired = "Tractor Name and Registration Number are required."
    override val savedTractorRegistration = "Tractor registered successfully!"
    override val selectFarmerCustomerLabel = "Select Farmer Customer"
    override val noFarmerExistsAddBtn = "No farmer found. Add new farmer?"
    override val villagePrefix = "Village"
    override val selectWorkTypePlaceholder = "Select Work Type"
    override val addNewFieldBtn = "Add New Field"
    override val amountRequiredGreaterThanZero = "Amount must be greater than zero."
    override val areaAndRateRequired = "Field Area and Rate per Bigha are required."
    override val roundsLabel = "Rounds"
    override val workRecordedSuccessfully = "Work record saved successfully!"
    override val pleaseEnterValidFieldDetails = "Please enter valid field details."
    override val recordPaymentSubtitle = "Record Payment Received"
    override val recordFarmerFirstPaymentWarning = "Please add at least one farmer customer before recording payments."
    override val noFarmerFound = "No farmer customer found matching query."
    override val pendingLabel = "Pending"
    override val paymentAmountLabel = "Payment Amount Received"
    override val receiptNotesLabel = "Receipt Notes / Reference (Optional)"
    override val farmerAndValidAmountRequired = "Please select a farmer and enter a valid amount."
    override val cannotAcceptPaymentZeroBalance = "This farmer has zero or negative pending balance."
    override val paymentRecordedSuccessfully = "Payment saved successfully!"
    override val recordExpenseSubtitle = "Record Business / Tractor Expense"
    override val expenseAmountLabel = "Expense Cost Amount"
    override val validCostRequired = "Please enter a valid expense cost amount."
    override val callFarmerBtn = "Call Farmer"
    override val newPin = "New 4-digit PIN"
    override val confirmPin = "Confirm New PIN"
    override val savePin = "Save PIN"
    override val month = "Month"
    override val selectFarmer = "Select Farmer Customer"
    override val searchFarmerHint = "Search farmer name or village..."
    override val village = "Village"
    override val chooseDate = "Choose Date"
    override val reports = "Reports"
    override val pendingPayments = "Perfect ! No Pending Payments"
    override val exportPdf = "Export PDF"
    override val farmer = "Farmer"
    override val noRecordsFound = "No Data Found"
    override val work = "Work"
    override val paid = "Paid"
    override val totalPaid = "Total Collected"
    override val expense = "Expense"

    override fun formatReminder(farmerName: String, ownerName: String, amount: String): String =
        "Dear $farmerName ji, this is a reminder from $ownerName regarding tractor work dues of ₹$amount. Please clear at your convenience."
    override fun formatAccountConflict(email: String): String =
        "The Google account ($email) already contains records online. Please choose another Google account so your current records are not mixed up."
    override fun formatSelectedMonth(month: String): String = "Selected Month: $month"
    override fun formatPaymentMode(mode: String): String = "Payment Mode: $mode"
    override fun formatExpenseCategory(cat: String): String = "Expense Category: $cat"
    override fun formatTotalWorks(count: Int): String = "Total works: $count"
    override fun formatLastWork(date: String): String = "Last work: $date"
    override fun formatDeleteCustomerMsg(name: String): String =
        "Are you sure you want to delete $name and all associated records? This action cannot be undone."
    override fun formatAddFieldFor(name: String): String = "Add Field for $name"
    override fun formatWorkFor(workType: String, name: String): String = "Work: $workType for $name"
    override fun formatReceivedFrom(mode: String, name: String): String = "Received Cash: $mode from $name"
    override fun formatPaidMode(mode: String): String = "Paid: $mode"
    override fun formatSavedFarmerCustomer(name: String): String = "Saved farmer: $name"
    override fun formatSavedExpense(title: String): String = "Saved expense: $title"

    override val welcomeBack = "Welcome Back"
    override val resetPasswordTitle = "Reset Password"
    override val signInSubtitle = "Sign in to keep all your tractor records securely saved"
    override val signUpSubtitle = "Create an account to keep your tractor records securely saved"
    override val forgotPasswordSubtitle = "Enter your registered email to receive a password reset link"
    override val tabSignIn = "Sign In"
    override val tabRegister = "Register"
    override val fullNameOwner = "Full Name / Tractor Owner"
    override val passwordMinChars = "Password must be at least 6 characters."
    override val passwordsDoNotMatch = "Passwords do not match."
    override val enterValidEmail = "Please enter a valid email address."
    override val enterPassword = "Please enter your password."
    override val enterYourName = "Please enter your name."
    override val signedInSuccess = "Signed in successfully!"
    override val failedToSignIn = "Failed to sign in. Please verify credentials."
    override val accountCreatedSuccess = "Account created successfully!"
    override val failedToCreateAccount = "Failed to create account. Please try again."
    override val passwordResetSent = "Password reset email sent. Please check your inbox."
    override val failedToSendResetEmail = "Failed to send reset email."
    override val sendResetLink = "Send Reset Link"
    override val backToSignIn = "Back to Sign In"
    override val continueOfflineOrClose = "Continue Offline / Close"
    override val languageToggleLabel = "Language / भाषा"
    override val stepProfileDetails = "Step 1/3: Profile Details"
    override val stepChooseLanguage = "Step 2/3: Choose Language"
    override val stepSecurityPin = "Step 3/3: Security PIN"
    override val onboardingProfileDesc = "Let's set up your profile to start recording works offline safely."
    override val yourNameOwnerLabel = "Your Name (Owner)"
    override val tractorNameInputLabel = "Tractor Name"
    override val tractorNoOptionalLabel = "Tractor No. (Optional)"
    override val enterNameAndTractorPrompt = "Please enter your name and tractor name"
    override val nextStepLabel = "Next"
    override val emailAuthPrompt = "Or sign in / register with Email"
    override val restoreBackupPrompt = "Already have a backup? Restore"
    override val changeLanguageAction = "Change"
    override val emailAddress = "Email Address"
    override val password = "Password"
    override val confirmPassword = "Confirm Password"
    override val hidePassword = "Hide password"
    override val showPassword = "Show password"
    override val forgotPassword = "Forgot Password?"
    override val logOut = "Sign Out"
    override val profileUpdatedSuccess = "Profile Created Successfully!"
    override val startUsingApp = "Create Profile"
    override val changingLanguage = "Switching language..."
    override val pleaseWait = "Please wait a moment"

    // AI Voice Entry
    override val voiceEntryTitle = "AI Voice Entry"
    override val voiceListening = "Listening..."
    override val voiceTapToSpeak = "Tap Mic to Speak"
    override val voiceTapToStop = "Done Speaking"
    override val voiceAnalyzing = "AI is understanding your voice..."
    override val voiceOfflineTitle = "No Internet Connection"
    override val voiceOfflineDesc = "AI Voice Entry needs internet to understand speech. You can still add Farmers or Work manually offline."
    override val voiceOpenManualAdd = "Open Manual Entry"
    override val voicePermissionTitle = "Microphone Access Needed"
    override val voicePermissionDesc = "Allow microphone access to speak and add Farmers or Work records hands-free."
    override val voiceGrantPermission = "Allow Microphone"
    override val voiceTypeInstead = "Or type command"
    override val voiceTypeCommandHint = "e.g., Add Ram as farmer village India mobile 1234567890"
    override val voiceParseCommand = "Understand with AI"
    override val voiceTryExamples = "Try saying:"
    override val voiceExampleFarmer = "\"Add Ram as farmer, village India, mobile 1234567890\""
    override val voiceExampleWork = "\"Add 3 bigha rotavator work for Ram at 800\""
    override val voiceSpeakAgain = "Speak Again"
    override val voiceHeardLabel = "What you said"
    override val voicePreviewFarmerTitle = "Confirm New Farmer"
    override val voicePreviewWorkTitle = "Confirm Work Record"
    override val voiceExistingFarmerMatched = "Existing farmer matched"
    override val voiceNewFarmerWillBeCreated = "New farmer will be created"
    override val voiceNewFarmerBadgeDesc = "This farmer is not in your list yet. Confirming will add the farmer first and save the work record."
    override val voiceSaveFarmerBtn = "Save Farmer"
    override val voiceSaveWorkBtn = "Save Work Record"
    override val voiceCreateFarmerAndSaveWorkBtn = "Create Farmer & Save Work"
    override val voiceSavedFarmerSuccess = "Farmer added successfully via Voice!"
    override val voiceSavedWorkSuccess = "Work record saved successfully via Voice!"
    override val voiceCreatedFarmerAndSavedWorkSuccess = "New farmer created and work record saved!"
    override val voiceErrorNoSpeech = "Didn't catch anything. Please tap the mic and speak clearly."
    override val voiceErrorMicUnavailable = "Speech recognition is not available on this device. You can type your command below."
    override val voiceErrorTimeout = "AI took too long to respond. Please check internet and try again."
    override val voiceErrorGeneric = "Could not process voice command. Please try again."
    override val voiceEditAndRetry = "Edit Text & Retry"
    override val voiceMicContentDesc = "AI Voice Entry Microphone"
    override val voiceSpeechLangAuto = "Auto"
    override val voiceAreaBighaLabel = "Area / Quantity"
    override val voiceRatePerUnitLabel = "Rate (₹)"
    override val voiceCalculatedTotalLabel = "Total Amount"
    override val voiceValidationNameRequired = "Please enter farmer name"
    override val voiceValidationWorkInvalid = "Please enter valid Date, Customer, and Amount (Area & Rate)"
    override val voiceExampleSummary = "\"What is my total earning this month?\""
    override val voiceAssistantReplyBadge = "AI Summary & Reply"
    override val voiceDoneBtn = "Done"
    override val voiceSuggestedFollowUps = "Try asking next:"
    override val voiceMandatoryCheckTitle = "Complete required details before saving"
    override val voiceWorkDateLabel = "Work Date"
    override val voiceTodayLabel = "Today"
    override val voicePreviewUpdateFarmerTitle = "Confirm Farmer Update"
    override val voiceUpdateFarmerBtn = "Update Farmer"
    override val voiceUpdatedFarmerSuccess = "Farmer details updated via AI!"
    override val voicePreviewPaymentTitle = "Confirm Payment Received"
    override val voiceSavePaymentBtn = "Save Payment"
    override val voiceCreateFarmerAndSavePaymentBtn = "Create Farmer & Save Payment"
    override val voiceSavedPaymentSuccess = "Payment recorded successfully via AI!"
    override val voicePreviewExpenseTitle = "Confirm Expense Record"
    override val voiceSaveExpenseBtn = "Save Expense"
    override val voiceSavedExpenseSuccess = "Expense saved successfully via AI!"
    override val voiceRecordDateLabel = "Date"
    override val voiceExampleHinglish = "\"Is mahine ka total earning aur profit batao\""

    // Dynamic Tools & Rates
    override val toolsSectionTitle = "Tools"
    override val toolsSectionSubtitle = "Add custom tractor tools & implements"
    override val addToolBtn = "Add Tool"
    override val editToolTitle = "Edit Tool"
    override val addNewToolTitle = "Add New Tool"
    override val toolNameLabel = "Tool Name"
    override val toolNamePlaceholder = "e.g. Cultivator, Rotavator, Laser Leveler"
    override val toolDefaultRateLabel = "Default Rate (₹, Optional)"
    override val toolBillingTypeLabel = "Billing Mode"
    override val toolBillingAreaShort = "Area Wise (Bigha)"
    override val toolBillingFixedShort = "Fixed Amount"
    override val noToolsAddedTitle = "No tools added yet"
    override val noToolsAddedDesc = "Add your tractor tools here. Only tools you add will appear in Work Entry and Rates."
    override val noToolsForRatesDesc = "No tools added yet. Add your tools in the 'Tools' section above to set their default rates."
    override val noToolsForWorkWarning = "No tools added yet. Add a tool first in Settings → Tools or tap below to add one now."
    override val toolLimitReachedMsg = "Maximum limit of 100 tools reached."
    override val toolAlreadyExistsMsg = "A tool with this name already exists."
    override val toolNameRequiredMsg = "Please enter a tool name."
    override val toolSavedSuccess = "Tool added successfully!"
    override val toolUpdatedSuccess = "Tool updated successfully!"
    override val toolDeletedSuccess = "Tool removed successfully!"
    override val deleteToolConfirmTitle = "Remove Tool?"
    override val searchToolsPlaceholder = "Search tools..."
    override val ratesSectionTitle = "Rates"
    override val voicePreviewAddToolTitle = "Confirm New Tool"
    override val voicePreviewUpdateToolTitle = "Confirm Tool Update"
    override val voicePreviewDeleteToolTitle = "Confirm Remove Tool"
    override val voiceSaveToolBtn = "Save Tool"
    override val voiceUpdateToolBtn = "Update Tool"
    override val voiceDeleteToolBtn = "Remove Tool"
    override val voiceSmartSuggestionsTitle = "Suggested for you:"
    override val selectToolPlaceholder = "Select Tool"

}

object HindiStrings : TranslationStrings {

    override val appName = "TractorMate"
    override val appSubtitle = "आपका विश्वसनीय ट्रैक्टर साथी"
    override val onlineSaved = "ऑनलाइन सुरक्षित"
    override val updating = "अपडेट हो रहा है..."
    override val offlineMode = "ऑफलाइन मोड"
    override val offlineModeBanner = "ऑफलाइन मोड (इंटरनेट आने पर रिकॉर्ड स्वतः सिंक होंगे)"
    override val ok = "ठीक है"
    override val cancel = "रद्द करें"
    override val save = "सुरक्षित करें"
    override val delete = "हटाएं"
    override val edit = "बदलें"
    override val next = "आगे बढ़ें"
    override val back = "पीछे"
    override val confirm = "कन्फर्म करें"
    override val search = "खोजें"
    override val loading = "कृपया प्रतीक्षा करें..."
    override val all = "सभी"
    override val date = "तारीख"
    override val notes = "विवरण/नोट"
    override val amount = "रकम"
    override val total = "कुल"
    override val bigha = "बीघा"
    override val bissa = "बिस्वा"
    override val rate = "दर"
    override val clear = "हटाएं"
    override val apply = "लागू करें"
    override val startDate = "शुरू तारीख"
    override val endDate = "अंतिम तारीख"

    override val backupFolderTitle = "बैकअप फ़ोल्डर आवश्यक"
    override val backupFolderDesc = "ट्रैक्टर मेट को आपके बैकअप रिकॉर्ड सुरक्षित रखने के लिए एक डिफ़ॉल्ट फ़ोल्डर चुनने की आवश्यकता है। यह कदम डेटा सुरक्षा के लिए अनिवार्य है।"
    override val chooseDefaultFolderBtn = "डिफ़ॉल्ट फ़ोल्डर चुनें"

    override val tabHome = "होम"
    override val tabFarmers = "किसान"
    override val tabAdd = "नया जोड़ें"
    override val tabReports = "रिपोर्ट"
    override val tabSettings = "सेटिंग्स"

    override val welcomeTitle = "ट्रैक्टर मेट में आपका स्वागत है"
    override val welcomeSubtitle = "अपने काम और पैसों का हिसाब सुरक्षित रखने के लिए अपनी प्रोफाइल बनाएं।"
    override val yourNameLabel = "आपका नाम (मालिक)"
    override val tractorNameLabel = "ट्रैक्टर का नाम"
    override val tractorNoLabel = "ट्रैक्टर नंबर (वैकल्पिक)"
    override val selectLanguageTitle = "अपनी भाषा चुनें"
    override val selectLanguageSubtitle = "ऐप में उपयोग के लिए भाषा चुनें। आप इसे सेटिंग्स में कभी भी बदल सकते हैं।"
    override val continueInEnglish = "English (अंग्रेजी)"
    override val continueInHindi = "हिन्दी (Hindi)"
    override val createPinTitle = "4-अंकों का सुरक्षा पिन बनाएं"
    override val createPinSubtitle = "अपने बहीखाते को निजी और सुरक्षित रखने के लिए 4 अंकों का गुप्त पिन बनाएं"
    override val createPinLabel = "4-अंकों का सुरक्षा पिन बनाएं"
    override val confirmPinLabel = "पिन दोबारा दर्ज करें (कन्फर्म)"
    override val createProfileBtn = "प्रोफाइल बनाएं और शुरू करें"
    override val continueWithGoogle = "गूगल से जारी रखें"
    override val emailSignInBtn = "या ईमेल द्वारा लॉगिन करें"
    override val restoreBackupBtn = "पहले से बैकअप है? रीस्टोर करें"
    override val signedInAs = "लॉगिन खाता"
    override val signOut = "लॉग आउट"

    override val greetingHello = "नमस्ते"
    override val todaySummary = "आज का सारांश"
    override val todayWork = "आज का काम"
    override val todayCash = "आज की वसूली"
    override val todayCollection = "आज की वसूली"
    override val overview = "कुल विवरण"
    override val totalPending = "कुल बकाया"
    override val pendingPayment = "कुल बकाया"
    override val thisMonthWork = "इस महीने का काम"
    override val totalFarmers = "कुल किसान"
    override val totalIncome = "कुल कमाई"
    override val totalRevenue = "कुल कमाई"
    override val totalExpenses = "कुल खर्च"
    override val netProfit = "शुद्ध मुनाफा"
    override val quickActions = "त्वरित विकल्प"
    override val actionNewWork = "नया काम"
    override val actionPaymentRecv = "वसूली लें"
    override val actionAddFarmer = "नया किसान"
    override val actionRecordWork = "काम दर्ज करें"
    override val actionRecordPayment = "वसूली/जमा"
    override val actionAddExpense = "खर्च जोड़ें"
    override val recentActivity = "हाल की गतिविधियां"
    override val viewAll = "सभी देखें"
    override val noRecentActivity = "अभी तक कोई रिकॉर्ड दर्ज नहीं है"
    override val searchPlaceholderDashboard = "किसान, गाँव या ट्रैक्टर खोजें..."
    override val searchResultsFor = "खोज परिणाम"
    override val noMatchingTransactions = "कोई रिकॉर्ड नहीं मिला"
    override val noRecordsEnteredYet = "अभी तक कोई रिकॉर्ड दर्ज नहीं है"
    override val useBottomButtonsToAdd = "नया रिकॉर्ड जोड़ने के लिए नीचे दिए गए बटन का उपयोग करें"

    override val farmerRecordsDirectory = "किसान ग्राहक डायरेक्टरी"
    override val searchFarmerPlaceholder = "नाम, गाँव या मोबाइल नंबर से खोजें..."
    override val filterAll = "सभी"
    override val filterAllStatus = "सभी"
    override val filterPending = "बकाया"
    override val filterPendingPayments = "बकाया वाले"
    override val filterSettled = "चुकता"
    override val filterFullyPaid = "हिसाब चुकता"
    override val filterAllVillages = "सभी गाँव"
    override val totalOutstanding = "कुल बकाया राशि:"
    override val workTotal = "कुल काम"
    override val paidTotal = "जमा राशि"
    override val pendingDue = "बकाया हिसाब"
    override val villageLabel = "गाँव"
    override val mobileLabel = "मोबाइल"
    override val callBtn = "कॉल करें"
    override val whatsappBtn = "व्हाट्सएप"
    override val reminderBtn = "तकादा"
    override val shareStatement = "शेयर करें"
    override val addNewFarmerBtn = "नया किसान जोड़ें"
    override val noFarmersFound = "कोई किसान नहीं मिला"
    override val noFarmersMatchCriteria = "कोई किसान नहीं मिला"
    override val addFirstCustomerInAddScreen = "'नया जोड़ें' स्क्रीन से अपना पहला किसान ग्राहक जोड़ें"
    override val addFieldForFarmer = "खेत जोड़ें -"
    override val fieldNameLabel = "खेत का नाम"
    override val saveFieldBtn = "खेत सुरक्षित करें"
    override val deleteCustomerTitle = "किसान ग्राहक हटाएं?"
    override val deleteCustomerMsg = "क्या आप वाकई इस किसान और इनके सारे रिकॉर्ड हटाना चाहते हैं? इसे वापस नहीं लाया जा सकता।"
    override val editFarmerDetailsTitle = "किसान जानकारी बदलें"
    override val suggestedVillages = "सुझाए गए गाँव"
    override val saveChangesBtn = "बदलाव सुरक्षित करें"

    override val farmerLedgerTitle = "किसान बहीखाता"
    override val fieldsLabel = "खेत"
    override val addFieldBtn = "खेत जोड़ें"
    override val tabAllLedger = "पूरा बहीखाता"
    override val tabAllTransactions = "पूरा हिसाब"
    override val tabWorkHistory = "काम का हिसाब"
    override val tabPaymentHistory = "भुगतान/वसूली"
    override val downloadPdf = "बहीखाता PDF डाउनलोड"
    override val editFarmer = "जानकारी बदलें"
    override val deleteFarmer = "किसान हटाएं"
    override val deleteFarmerConfirmTitle = "किसान को हटाएं?"
    override val deleteFarmerConfirmMsg = "क्या आप वाकई इस किसान और इनके सारे काम और भुगतान के रिकॉर्ड हटाना चाहते हैं?"
    override val settleBalance = "हिसाब चुकता करें"
    override val addWorkForFarmer = "काम जोड़ें"
    override val addPaymentForFarmer = "भुगतान लें"
    override val sendReminderBtn = "तकादा भेजें"
    override val noTransactionsForFarmer = "इस किसान के लिए अभी कोई रिकॉर्ड नहीं है"
    override val advanceBalance = "अग्रिम जमा"
    override val netDue = "बकाया राशि"

    override val entryHubTitle = "रिकॉर्ड एंट्री हब"
    override val subtabFarmer = "किसान"
    override val subtabWork = "काम की एंट्री"
    override val subtabPayment = "भुगतान/वसूली"
    override val subtabExpense = "खर्च"

    override val registerFarmerTitle = "नया किसान ग्राहक जोड़ें"
    override val farmerNameLabel = "पूरा नाम"
    override val farmerMobileLabel = "मोबाइल नंबर (10 अंक)"
    override val farmerVillageLabel = "गाँव / शहर"
    override val fieldNameOptionalLabel = "खेत का नाम (वैकल्पिक)"
    override val fieldSizeLabel = "खेत का आकार"
    override val importFromContactsBtn = "फ़ोन संपर्कों से जोड़ें"
    override val saveFarmerBtn = "किसान सुरक्षित करें"
    override val selectContactTitle = "फ़ोन संपर्क चुनें"
    override val searchContactPlaceholder = "नाम या नंबर से खोजें..."
    override val noContactsFound = "कोई संपर्क नहीं मिला"

    override val recordWorkTitle = "दैनिक ट्रैक्टर काम दर्ज करें"
    override val selectFarmerPlaceholder = "किसान ग्राहक चुनें"
    override val selectFieldOptional = "खेत चुनें (वैकल्पिक)"
    override val workTypeLabel = "काम का प्रकार"
    override val billingMethodLabel = "हिसाब का तरीका"
    override val billingAreaWise = "बीघा/बिस्वा के हिसाब से"
    override val billingFixedAmount = "सीधा तय रुपया (फिक्स)"
    override val selectTractorLabel = "ट्रैक्टर चुनें"
    override val ratePerBighaLabel = "दर प्रति बीघा (₹)"
    override val fixedAmountLabel = "तय राशि (₹)"
    override val workDetailsLabel = "काम का विवरण / नोट"
    override val confirmWorkBtn = "काम का रिकॉर्ड सुरक्षित करें"
    override val totalWorkCost = "कुल काम का मूल्य: ₹"

    override val recordPaymentTitle = "प्राप्त हुआ भुगतान दर्ज करें"
    override val paymentAmountReceived = "प्राप्त हुई रकम (₹)"
    override val paymentModeLabel = "भुगतान का माध्यम"
    override val paymentModeCash = "नकद (Cash)"
    override val paymentModeUpi = "UPI (Google Pay / PhonePe)"
    override val paymentModeBank = "बैंक ट्रांसफर (Bank)"
    override val paymentReceiptNotes = "रसीद नोट (UPI नंबर, विवरण आदि)"
    override val confirmPaymentBtn = "भुगतान रसीद सुरक्षित करें"
    override val currentPendingBalance = "वर्तमान बकाया राशि: ₹"

    override val recordExpenseTitle = "ट्रैक्टर व व्यापार खर्च दर्ज करें"
    override val expenseCategoryLabel = "खर्च की श्रेणी"
    override val expenseCostAmount = "खर्च राशि (₹)"
    override val expenseDetailsLabel = "खर्च का विवरण (दुकानदार, डीजल लीटर आदि)"
    override val confirmExpenseBtn = "खर्च सुरक्षित करें"
    override val selectTractorOptional = "ट्रैक्टर चुनें (वैकल्पिक)"

    override val reportsTitle = "व्यापार रिपोर्ट व हिसाब-किताब"
    override val timeFilterLabel = "समय अवधि चुनें"
    override val timeFilterAllTime = "सभी समय"
    override val timeFilterThisMonth = "इस महीने"
    override val timeFilterLastMonth = "पिछले महीने"
    override val timeFilterThisYear = "इस वर्ष"
    override val timeFilterCustom = "कस्टम तारीख"
    override val exportPdfReports = "PDF रिपोर्ट डाउनलोड करें"
    override val exportDuesPdf = "सभी बकायादारों की PDF"
    override val exportWorkPdf = "काम के रिकॉर्ड की PDF"
    override val exportExpensePdf = "खर्च रिपोर्ट की PDF"
    override val tabWorkLogs = "काम का रिकॉर्ड"
    override val tabPaymentLogs = "भुगतान रिकॉर्ड"
    override val tabExpenseLogs = "खर्च"
    override val totalWorkRevenueSummary = "कुल काम / कमाई"
    override val totalCollectionsSummary = "कुल वसूली"
    override val totalExpensesSummary = "कुल खर्च"
    override val totalPendingDuesSummary = "कुल बकाया राशि"

    override val settingsTitle = "सेटिंग्स व बैकअप"
    override val languageSettingTitle = "ऐप की भाषा / Language"
    override val languageSettingSubtitle = "हिन्दी या English चुनें"
    override val selectLanguageDialogTitle = "ऐप की भाषा चुनें"
    override val englishOption = "English (अंग्रेजी)"
    override val hindiOption = "हिन्दी (Hindi)"
    override val manageTractorsTitle = "ट्रैक्टर प्रबंधन"
    override val manageTractorsSubtitle = "अपने ट्रैक्टर जोड़ें, बदलें या हटाएं"
    override val addTractorBtn = "नया ट्रैक्टर जोड़ें"
    override val editTractorTitle = "ट्रैक्टर विवरण बदलें"
    override val deleteTractorTitle = "ट्रैक्टर हटाएं?"
    override val defaultRatesTitle = "डिफ़ॉल्ट रेट"
    override val defaultRatesSubtitle = "काम एंट्री के समय स्वतः दर भरने के लिए"
    override val defaultCultivatorRate = "कल्टीवेटर दर (₹/बीघा)"
    override val defaultRotavatorRate = "रोटावेटर दर (₹/बीघा)"
    override val saveRatesBtn = "डिफ़ॉल्ट दरें सुरक्षित करें"
    override val securityPinTitle = "सुरक्षा पिन लॉक"
    override val securityPinSubtitle = "4 अंकों के गुप्त पिन से ऐप सुरक्षित रखें"
    override val changePinBtn = "सुरक्षा पिन बदलें"
    override val removePinBtn = "सुरक्षा पिन हटाएं"
    override val ownerProfileTitle = "मालिक प्रोफाइल विवरण"
    override val ownerProfileSubtitle = "मालिक का नाम अपडेट करें"
    override val editOwnerName = "मालिक का नाम"
    override val saveOwnerNameBtn = "मालिक का नाम सुरक्षित करें"
    override val accountBackupTitle = "खाता और ऑनलाइन बैकअप"
    override val accountBackupSubtitle = "सभी रिकॉर्ड ऑनलाइन सुरक्षित रखें"
    override val connectGoogleBtn = "गूगल खाता जोड़ें"
    override val syncNowBtn = "अभी सिंक करें"
    override val localBackupTitle = "लोकल स्टोरेज बैकअप"
    override val localBackupSubtitle = "एन्क्रिप्टेड बैकअप फ़ाइल एक्सपोर्ट या रीस्टोर करें"
    override val createBackupBtn = "बैकअप बनाएं"
    override val restoreBackupLocalBtn = "बैकअप रीस्टोर करें"
    override val logOutTitle = "लॉग आउट कन्फर्म करें"
    override val logOutConfirmMsg = "क्या आप वाकई ऐप से लॉग आउट करना चाहते हैं?"

    override val enterPinTitle = "ट्रैक्टर मेट"
    override val enterPinSubtitle = "अनलॉक करने के लिए 4-अंकों का सुरक्षा पिन दर्ज करें"
    override val forgotPinBtn = "सुरक्षा पिन भूल गए?"
    override val incorrectPinMsg = "गलत पिन! कृपया पुनः प्रयास करें।"
    override val enterPinToProceed = "आगे बढ़ने के लिए अपना 4 अंकों का सुरक्षा पिन दर्ज करें।"
    override val createNewAppPin = "नया ऐप पिन बनाएं"
    override val new4DigitPin = "नया 4 अंकों का पिन"
    override val confirmNewPin = "नए पिन की पुष्टि करें"
    override val savePinBtn = "पिन सुरक्षित करें"
    override val deviceSecurityRequired = "डिवाइस सुरक्षा आवश्यक"
    override val deviceSecurityDesc = "डिवाइस सुरक्षा सक्रिय नहीं है। पिन रीसेट के लिए कृपया अपनी फ़ोन सेटिंग्स में फिंगरप्रिंट या स्क्रीन लॉक सक्षम करें।"

    override val workCultivator = "कल्टीवेटर"
    override val workRotavator = "रोटावेटर"
    override val workPlough = "हल (जुताई)"
    override val workHarrow = "हैरो"
    override val workSeeder = "सीडर (बुवाई)"
    override val workTrolley = "ट्रॉली"
    override val workThresher = "थ्रेशर"
    override val workLaserLeveler = "लेजर लेवलर"
    override val workOther = "अन्य काम"

    override val expDiesel = "डीजल"
    override val expRepair = "मरम्मत व सर्विस"
    override val expDriverSalary = "ड्राइवर का वेतन"
    override val expSpareParts = "स्पेयर पार्ट्स"
    override val expMobilOil = "मोबिल ऑयल"
    override val expInsuranceTax = "बीमा व टैक्स"
    override val expOther = "अन्य खर्च"

    override val workRecordedSuccess = "काम का रिकॉर्ड सफलतापूर्वक सुरक्षित हो गया!"
    override val paymentRecordedSuccess = "भुगतान सफलतापूर्वक दर्ज हो गया!"
    override val savedExpensePrefix = "खर्च सुरक्षित किया : ₹"
    override val farmerSavedSuccess = "किसान ग्राहक सफलतापूर्वक सुरक्षित हो गया!"
    override val farmerDeletedSuccess = "किसान सफलतापूर्वक हटा दिया गया"
    override val fieldAddedSuccess = "खेत सफलतापूर्वक जोड़ दिया गया!"
    override val defaultRatesSavedSuccess = "डिफ़ॉल्ट दरें सुरक्षित हो गईं!"
    override val ownerNameUpdatedSuccess = "मालिक का नाम अपडेट हो गया!"
    override val pinResetSuccess = "सुरक्षा पिन सफलतापूर्वक रीसेट हो गया!"

    override val tractorHpLabel = "एचपी / मॉडल"
    override val saveTractorSpecsBtn = "ट्रैक्टर विवरण सुरक्षित करें"
    override val removeTractorTitle = "ट्रैक्टर हटाएं?"
    override val removeTractorConfirmMsg = "क्या आप वाकई इस ट्रैक्टर को हटाना चाहते हैं? आगे के कामों के लिए नया ट्रैक्टर पंजीकृत करना होगा।"
    override val removeBtn = "हटाएं"
    override val recordDailyWorkSubtitle = "दैनिक ट्रैक्टर काम का हिसाब दर्ज करें"
    override val noFarmersInDirectoryWarning = "⚠️ डायरेक्टरी में कोई किसान नहीं है। काम दर्ज करने से पहले कृपया नया किसान जोड़ें।"
    override val typeFarmerPlaceholder = "नाम या गाँव से खोजें…"
    override val typeMobilePlaceholder = "नाम या मोबाइल से खोजें…"
    override val noneOption = "कोई नहीं"
    override val enterAmountLabel = "रकम दर्ज करें (₹)"
    override val selectRoundsLabel = "राउंड (फेरे) चुनें"
    override val roundsMore = "अन्य"
    override val totalAmountLabel = "कुल रकम"
    override val confirmRecordWorkBtn = "काम पक्का करें व सुरक्षित करें"
    override val recordPaymentCollectedSubtitle = "प्राप्त भुगतान दर्ज करें"
    override val noFarmersForPaymentWarning = "⚠️ भुगतान दर्ज करने के लिए पहले किसान जोड़ें।"
    override val receiptNotesHint = "रसीद नोट (UPI संदर्भ संख्या, बैंक शाखा आदि)"
    override val confirmPaymentReceiptBtn = "भुगतान रसीद सुरक्षित करें"
    override val recordBusinessExpenseSubtitle = "व्यापार संचालन ख़र्च दर्ज करें"
    override val expenseCostAmountLabel = "ख़र्चे की राशि (₹)"
    override val expenseDetailsHint = "ख़र्च विवरण (दुकानदार, डीज़ल मात्रा आदि)"
    override val confirmExpenseRecordBtn = "ख़र्चा सुरक्षित करें"
    override val chooseStatementTitle = "हिसाब-किताब चुनें"
    override val dateRangeFilterLabel = "तारीख फ़िल्टर"
    override val chooseDateLabel = "तारीख चुनें"
    override val viewReportBtn = "रिपोर्ट देखें"
    override val noFarmerSelectedMsg = "कोई किसान चयनित नहीं है"
    override val perfectNoPendingPayments = "बहुत बढ़िया! कोई उधारी बाक़ी नहीं है"
    override val exportPdfBtn = "PDF डाउनलोड करें"
    override val farmerVillageHeader = "किसान / गाँव"
    override val noDataFound = "कोई डेटा नहीं मिला"
    override val totalBilledLabel = "कुल काम का बिल"
    override val totalCollectedLabel = "कुल प्राप्त राशि"
    override val netCashFlowLabel = "शुद्ध नकद प्रवाह"
    override val billTotalLabel = "कुल बिल"
    override val totalPaidLabel = "कुल मिला"
    override val balanceDueLabel = "बाक़ी उधारी"
    override val statementLedgerHistory = "खाता बही इतिहास"
    override val noTransactionsLoggedYet = "अभी तक कोई लेन-देन दर्ज नहीं है।"
    override val accountAlreadyHasRecordsTitle = "खाते में पहले से डेटा मौजूद है"
    override val cultivatorLabel = "कल्टीवेटर"
    override val rotavatorLabel = "रोटावेटर"
    override val ratePerBighaUnit = "₹/बीघा"
    override val saveRatesBtnLabel = "दरें सुरक्षित करें"
    override val ownerNameTitle = "मालिक का नाम"
    override val enterOwnerNamePlaceholder = "मालिक का नाम दर्ज करें"
    override val saveNameBtn = "नाम सुरक्षित करें"
    override val tractorLabel = "ट्रैक्टर"
    override val googleAccountSyncBanner = "अपने सभी रिकॉर्ड ऑनलाइन सुरक्षित करने के लिए Google खाता जोड़ें।"
    override val connectGoogleAccountBtn = "Google खाता जोड़ें"
    override val aboutTractorMateTitle = "ट्रैक्टर मेट के बारे में"
    override val appVersionLabel = "संस्करण: 1.0.0"
    override val appAboutDescription = "ट्रैक्टर का काम, किसानों के खेत, डीज़ल ख़र्च और बाक़ी उधारी का सरल व्यक्तिगत डिजिटल बहीखाता।"
    override val noFieldsRecordedTouchAdd = "कोई खेत दर्ज नहीं है। खेत जोड़ने के लिए \'खेत जोड़ें\' दबाएं।"
    override val signInTitle = "साइन इन"
    override val registerTitle = "रजिस्टर करें"
    override val fullNameOrOwnerLabel = "पूरा नाम / ट्रैक्टर मालिक"
    override val emailAddressLabel = "ईमेल पता"
    override val passwordLabel = "पासवर्ड"
    override val confirmPasswordLabel = "पासवर्ड दोबारा डालें"
    override val forgotPasswordBtn = "पासवर्ड भूल गए?"
    override val backToSignInBtn = "साइन इन पर वापस जाएं"
    override val continueOfflineCloseBtn = "बिना लॉगिन जारी रखें / बंद करें"
    override val orSignInWithEmail = "या ईमेल से लॉगिन / रजिस्टर करें"
    override val bighaUnit = "बीघा"
    override val bissaUnit = "बिस्वा"
    override val roundUnit = "राउंड"
    override val totalWorkAmountLabel = "कुल काम"
    override val paidAmountLabel = "कुल मिला"
    override val pendingBalanceLabel = "बाक़ी रकम"
    override val balanceShort = "बाकी"
    override val field = "खेत"
    override val feedbackTitle = "सुझाव व प्रतिक्रिया"
    override val feedbackSubtitle = "अपने सुझाव साझा करें या समस्या बताएं"
    override val logOutSuccess = "सफलतापूर्वक लॉग आउट हो गया"
    override val tractorRemovedSuccess = "ट्रैक्टर सफलतापूर्वक हटा दिया गया"
    override val tractorDetailsUpdated = "ट्रैक्टर विवरण सफलतापूर्वक अपडेट हुआ!"
    override val nameAndRegRequired = "नाम और रजिस्ट्रेशन नंबर आवश्यक है"
    override val ownerNameCannotBeEmpty = "मालिक का नाम खाली नहीं हो सकता"
    override val reportPendingBalance = "बकाया राशि"
    override val reportMonthly = "मासिक रिपोर्ट"
    override val reportFarmerStatement = "किसान खाता"
    override val reportIncomeExpenses = "आय और व्यय"
    override val businessReportHeading = "व्यापार रिपोर्ट"
    override val chooseStatementHeading = "स्टेटमेंट का प्रकार चुनें"
    override val statementIsSecuredTitle = "स्टेटमेंट सुरक्षित है"
    override val incomeExpensesSummaryTitle = "आय एवं व्यय सारांश"
    override val transactionHistoryTitle = "लेनदेन इतिहास"
    override val billedWorkLabel = "दर्ज कार्य"
    override val cashCollectionLabel = "नकद वसूली"
    override val expenseSpentLabel = "खर्च"
    override val enterSecurityPinToUnlock = "अनलॉक करने के लिए सुरक्षा पिन दर्ज करें"
    override val incorrectPinTryAgain = "गलत पिन, कृपया पुनः प्रयास करें"
    override val forgotSecurityPin = "सुरक्षा पिन भूल गए?"
    override val securityCheckTitle = "सुरक्षा जांच"
    override val pleaseEnterPinToProceed = "आगे बढ़ने के लिए अपना 4 अंकों का सुरक्षा पिन दर्ज करें।"
    override val createNewAppPinHeading = "नया सुरक्षा पिन बनाएं"
    override val createNewAppPinSubtitle = "कृपया अपने TractorMate ऐप के लिए नया 4 अंकों का सुरक्षा पिन सेट करें।"
    override val deviceSecurityRequiredHeading = "डिवाइस सुरक्षा आवश्यक है"
    override val deviceSecurityRequiredMessage = "डिवाइस सुरक्षा सक्षम नहीं है। कृपया अपना पिन रीसेट करने के लिए फोन सेटिंग में फिंगरप्रिंट, फेस अनलॉक, पिन या पासवर्ड सेट करें।"
    override val pinMustBe4Digits = "पिन ठीक 4 अंकों का होना चाहिए"
    override val pinsDoNotMatch = "दोनों पिन मेल नहीं खाते"
    override val profileCreatedSuccess = "प्रोफ़ाइल सफलतापूर्वक बनाई गई!"
    override val getStartedBtn = "शुरू करें"
    override val allTimeLabel = "सभी समय"
    override val settingsAndBackupTitle = "सेटिंग्स और बैकअप"
    override val editTractorDetailsTitle = "ट्रैक्टर विवरण सुधारें"
    override val hpModelLabel = "HP / मॉडल"
    override val tractorNumberLabel = "ट्रैक्टर नंबर"
    override val removeTractorQuestion = "ट्रैक्टर हटाएं?"
    override val removeTractorWarning = "क्या आप वाकई इस ट्रैक्टर को हटाना चाहते हैं? आगे के सभी कार्यों के लिए नया ट्रैक्टर पंजीकृत करना होगा।"
    override val registerNewTractor = "नया ट्रैक्टर पंजीकृत करें"
    override val saveTractorSpecs = "ट्रैक्टर विवरण सुरक्षित करें"
    override val allRecordsSavedAuto = "सभी रिकॉर्ड अपने आप सुरक्षित हैं"
    override val keepRecordsSafely = "अपने रिकॉर्ड सुरक्षित रखें"
    override val connectGoogleAccountToProtect = "सभी रिकॉर्ड को अपने आप सुरक्षित रखने के लिए अपना गूगल खाता जोड़ें।"
    override val confirmLogOutHeading = "लॉग आउट की पुष्टि करें"
    override val areYouSureLogOut = "क्या आप वाकई लॉग आउट करना चाहते हैं?"

    // Missing UI Strings & Aliases
    override val tabFarmerSub = "1. किसान (ग्राहक)"
    override val tabWorkEntrySub = "2. काम दर्ज करें"
    override val tabPaymentSub = "3. भुगतान जमा"
    override val tabExpenseSub = "4. ख़र्चा"
    override val recordEntryHub = "रिकॉर्ड प्रविष्टि केंद्र"
    override val newFarmerTitle = "नया किसान / ग्राहक जोड़ें"
    override val fullNameMobileVillageRequired = "पूरा नाम, मोबाइल नंबर और गाँव आवश्यक हैं।"
    override val initialFieldNameRequired = "शुरुआती खेत का नाम आवश्यक है।"
    override val enterValidFieldAreaNumeric = "कृपया खेत के क्षेत्रफल के लिए मान्य संख्यात्मक मान दर्ज करें।"
    override val suggestedContacts = "सुझाए गए संपर्क"
    override val selectSuggestion = "चुनें"
    override val addInitialFieldTitle = "शुरुआती खेत का विवरण जोड़ें"
    override val activeTractorTitle = "सक्रिय ट्रैक्टर प्रोफ़ाइल"
    override val savedStatus = "सुरक्षित"
    override val registerNewTractorTitle = "नया ट्रैक्टर पंजीकृत करें"
    override val nameAndRegDetailsRequired = "ट्रैक्टर का नाम और पंजीकरण नंबर आवश्यक हैं।"
    override val savedTractorRegistration = "ट्रैक्टर सफलतापूर्वक पंजीकृत हो गया!"
    override val selectFarmerCustomerLabel = "किसान ग्राहक चुनें"
    override val noFarmerExistsAddBtn = "कोई किसान नहीं मिला। नया जोड़ें?"
    override val villagePrefix = "गाँव"
    override val selectWorkTypePlaceholder = "काम का प्रकार चुनें"
    override val addNewFieldBtn = "नया खेत जोड़ें"
    override val amountRequiredGreaterThanZero = "रकम शून्य से अधिक होनी चाहिए।"
    override val areaAndRateRequired = "खेत का क्षेत्रफल और प्रति बीघा दर आवश्यक हैं।"
    override val roundsLabel = "चक्कर/राउंड"
    override val workRecordedSuccessfully = "काम का रिकॉर्ड सफलतापूर्वक सुरक्षित हो गया!"
    override val pleaseEnterValidFieldDetails = "कृपया खेत का सही विवरण दर्ज करें।"
    override val recordPaymentSubtitle = "प्राप्त भुगतान दर्ज करें"
    override val recordFarmerFirstPaymentWarning = "भुगतान दर्ज करने से पहले कृपया कम से कम एक किसान ग्राहक जोड़ें।"
    override val noFarmerFound = "कोई किसान ग्राहक नहीं मिला।"
    override val pendingLabel = "बाक़ी"
    override val paymentAmountLabel = "प्राप्त भुगतान राशि"
    override val receiptNotesLabel = "रसीद नोट / विवरण (वैकल्पिक)"
    override val farmerAndValidAmountRequired = "कृपया किसान चुनें और मान्य राशि दर्ज करें।"
    override val cannotAcceptPaymentZeroBalance = "इस किसान पर कोई बाक़ी राशि नहीं है।"
    override val paymentRecordedSuccessfully = "भुगतान सफलतापूर्वक सुरक्षित हो गया!"
    override val recordExpenseSubtitle = "व्यापार / ट्रैक्टर ख़र्चा दर्ज करें"
    override val expenseAmountLabel = "ख़र्च की राशि"
    override val validCostRequired = "कृपया मान्य ख़र्च राशि दर्ज करें।"
    override val callFarmerBtn = "कॉल करें"
    override val newPin = "नया 4-अंकीय पिन"
    override val confirmPin = "नए पिन की पुष्टि करें"
    override val savePin = "पिन सुरक्षित करें"
    override val month = "महीना"
    override val selectFarmer = "किसान ग्राहक चुनें"
    override val searchFarmerHint = "किसान का नाम या गाँव खोजें..."
    override val village = "गाँव"
    override val chooseDate = "तारीख चुनें"
    override val reports = "रिपोर्ट्स"
    override val pendingPayments = "बधाई! कोई बाक़ी भुगतान नहीं है"
    override val exportPdf = "PDF शेयर करें"
    override val farmer = "किसान"
    override val noRecordsFound = "कोई रिकॉर्ड नहीं मिला"
    override val work = "काम"
    override val paid = "जमा"
    override val totalPaid = "कुल जमा"
    override val expense = "ख़र्चा"

    override fun formatReminder(farmerName: String, ownerName: String, amount: String): String =
        "आदरणीय $farmerName जी, $ownerName की तरफ से ट्रैक्टर काम के बाक़ी ₹$amount का विनम्र स्मरण। कृपया सुविधानुसार भुगतान कराने का कष्ट करें।"
    override fun formatAccountConflict(email: String): String =
        "इस Google खाते ($email) में पहले से ऑनलाइन रिकॉर्ड हैं। कृपया दूसरा खाता चुनें ताकि आपके मौजूदा रिकॉर्ड सुरक्षित रहें।"
    override fun formatSelectedMonth(month: String): String = "चयनित महीना: $month"
    override fun formatPaymentMode(mode: String): String = "भुगतान माध्यम: $mode"
    override fun formatExpenseCategory(cat: String): String = "ख़र्चे की श्रेणी: $cat"
    override fun formatTotalWorks(count: Int): String = "कुल काम: $count"
    override fun formatLastWork(date: String): String = "अंतिम काम: $date"
    override fun formatDeleteCustomerMsg(name: String): String =
        "क्या आप सच में $name और उनके सभी रिकॉर्ड हमेशा के लिए हटाना चाहते हैं?"
    override fun formatAddFieldFor(name: String): String = "खेत जोड़ें - $name"
    override fun formatWorkFor(workType: String, name: String): String = "काम: $workType - $name"
    override fun formatReceivedFrom(mode: String, name: String): String = "रुपये मिले: $mode - $name"
    override fun formatPaidMode(mode: String): String = "भुगतान: $mode"
    override fun formatSavedFarmerCustomer(name: String): String = "किसान सुरक्षित: $name"
    override fun formatSavedExpense(title: String): String = "ख़र्चा सुरक्षित: $title"

    override val welcomeBack = "वापसी पर स्वागत है"
    override val resetPasswordTitle = "पासवर्ड रीसेट करें"
    override val signInSubtitle = "अपने ट्रैक्टर के सभी रिकॉर्ड सुरक्षित रखने के लिए लॉगिन करें"
    override val signUpSubtitle = "अपने ट्रैक्टर के सभी रिकॉर्ड सुरक्षित रखने के लिए नया खाता बनाएं"
    override val forgotPasswordSubtitle = "पासवर्ड रीसेट लिंक पाने के लिए अपना पंजीकृत ईमेल दर्ज करें"
    override val tabSignIn = "लॉगिन"
    override val tabRegister = "रजिस्टर"
    override val fullNameOwner = "पूरा नाम / ट्रैक्टर मालिक"
    override val passwordMinChars = "पासवर्ड कम से कम 6 अक्षरों का होना चाहिए।"
    override val passwordsDoNotMatch = "दोनों पासवर्ड मेल नहीं खा रहे हैं।"
    override val enterValidEmail = "कृपया मान्य ईमेल पता दर्ज करें।"
    override val enterPassword = "कृपया अपना पासवर्ड दर्ज करें।"
    override val enterYourName = "कृपया अपना नाम दर्ज करें।"
    override val signedInSuccess = "सफलतापूर्वक लॉगिन हुआ!"
    override val failedToSignIn = "लॉगिन विफल रहा। कृपया अपना ईमेल और पासवर्ड जांचें।"
    override val accountCreatedSuccess = "खाता सफलतापूर्वक बन गया!"
    override val failedToCreateAccount = "खाता नहीं बन सका। कृपया पुनः प्रयास करें।"
    override val passwordResetSent = "पासवर्ड रीसेट लिंक आपके ईमेल पर भेज दिया गया है। कृपया इनबॉक्स जांचें।"
    override val failedToSendResetEmail = "रीसेट ईमेल भेजने में विफल रहा।"
    override val sendResetLink = "रीसेट लिंक भेजें"
    override val backToSignIn = "लॉगिन पर वापस जाएं"
    override val continueOfflineOrClose = "बिना लॉगिन जारी रखें / बंद करें"
    override val languageToggleLabel = "भाषा / Language"
    override val stepProfileDetails = "चरण 1/3: प्रोफ़ाइल विवरण"
    override val stepChooseLanguage = "चरण 2/3: भाषा चुनें"
    override val stepSecurityPin = "चरण 3/3: सुरक्षा पिन"
    override val onboardingProfileDesc = "ऑफ़लाइन हिसाब-किताब शुरू करने के लिए अपना विवरण दर्ज करें।"
    override val yourNameOwnerLabel = "आपका नाम (मालिक)"
    override val tractorNameInputLabel = "ट्रैक्टर का नाम"
    override val tractorNoOptionalLabel = "ट्रैक्टर नंबर (वैकल्पिक)"
    override val enterNameAndTractorPrompt = "कृपया अपना नाम और ट्रैक्टर का नाम दर्ज करें"
    override val nextStepLabel = "आगे बढ़ें"
    override val emailAuthPrompt = "या ईमेल द्वारा लॉगिन / रजिस्टर करें"
    override val restoreBackupPrompt = "पुराना बैकअप रीस्टोर करें"
    override val changeLanguageAction = "बदलें"
    override val emailAddress = "ईमेल पता"
    override val password = "पासवर्ड"
    override val confirmPassword = "पासवर्ड की पुष्टि करें"
    override val hidePassword = "पासवर्ड छिपाएं"
    override val showPassword = "पासवर्ड दिखाएं"
    override val forgotPassword = "पासवर्ड भूल गए?"
    override val logOut = "लॉग आउट"
    override val profileUpdatedSuccess = "प्रोफ़ाइल सफलतापूर्वक बनाई गई!"
    override val startUsingApp = "शुरू करें"
    override val changingLanguage = "भाषा बदली जा रही है..."
    override val pleaseWait = "कृपया प्रतीक्षा करें"

    // AI Voice Entry
    override val voiceEntryTitle = "AI आवाज़ एंट्री"
    override val voiceListening = "सुन रहे हैं..."
    override val voiceTapToSpeak = "बोलने के लिए माइक दबाएं"
    override val voiceTapToStop = "बोलना पूरा हुआ"
    override val voiceAnalyzing = "AI आपकी बात समझ रहा है..."
    override val voiceOfflineTitle = "इंटरनेट उपलब्ध नहीं है"
    override val voiceOfflineDesc = "AI आवाज़ एंट्री के लिए इंटरनेट ज़रूरी है। आप अभी भी नीचे 'जोड़ें' से ऑफ़लाइन एंट्री कर सकते हैं।"
    override val voiceOpenManualAdd = "मैन्युअल एंट्री खोलें"
    override val voicePermissionTitle = "माइक्रोफ़ोन की अनुमति चाहिए"
    override val voicePermissionDesc = "बोलकर किसान या ट्रैक्टर का काम जोड़ने के लिए कृपया माइक्रोफ़ोन की अनुमति दें।"
    override val voiceGrantPermission = "माइक्रोफ़ोन अनुमति दें"
    override val voiceTypeInstead = "या लिखकर जोड़ें"
    override val voiceTypeCommandHint = "उदा. राम किसान जोड़ो गांव भारत मोबाइल 1234567890"
    override val voiceParseCommand = "AI से समझें"
    override val voiceTryExamples = "ऐसे बोलकर देखें:"
    override val voiceExampleFarmer = "\"राम किसान जोड़ो, गांव भारत, मोबाइल 1234567890\""
    override val voiceExampleWork = "\"राम का 3 बीघा रोटावेटर 800 के रेट से जोड़ दो\""
    override val voiceSpeakAgain = "फिर से बोलें"
    override val voiceHeardLabel = "आपने कहा"
    override val voicePreviewFarmerTitle = "नए किसान की पुष्टि करें"
    override val voicePreviewWorkTitle = "काम के रिकॉर्ड की पुष्टि करें"
    override val voiceExistingFarmerMatched = "मौजूदा किसान मिल गया"
    override val voiceNewFarmerWillBeCreated = "नया किसान बनाया जाएगा"
    override val voiceNewFarmerBadgeDesc = "यह किसान आपकी सूची में नहीं है। सहेजने पर पहले नया किसान बनेगा और फिर काम दर्ज होगा।"
    override val voiceSaveFarmerBtn = "किसान सहेजें"
    override val voiceSaveWorkBtn = "काम सहेजें"
    override val voiceCreateFarmerAndSaveWorkBtn = "किसान बनाएं और काम सहेजें"
    override val voiceSavedFarmerSuccess = "आवाज़ से किसान सफलतापूर्वक जुड़ गया!"
    override val voiceSavedWorkSuccess = "आवाज़ से काम सफलतापूर्वक दर्ज हो गया!"
    override val voiceCreatedFarmerAndSavedWorkSuccess = "नया किसान बना और काम भी दर्ज हो गया!"
    override val voiceErrorNoSpeech = "कोई आवाज़ सुनाई नहीं दी। कृपया माइक दबाकर साफ़ बोलें।"
    override val voiceErrorMicUnavailable = "इस फ़ोन में वॉइस रिकॉग्निशन उपलब्ध नहीं है। आप नीचे लिखकर भी AI एंट्री कर सकते हैं।"
    override val voiceErrorTimeout = "AI का जवाब आने में समय लग गया। कृपया इंटरनेट जांचें और फिर प्रयास करें।"
    override val voiceErrorGeneric = "आवाज़ समझ नहीं आई। कृपया फिर से प्रयास करें।"
    override val voiceEditAndRetry = "टेक्स्ट सुधारें और फिर प्रयास करें"
    override val voiceMicContentDesc = "AI आवाज़ एंट्री माइक्रोफ़ोन"
    override val voiceSpeechLangAuto = "ऑटो"
    override val voiceAreaBighaLabel = "रकबा / मात्रा"
    override val voiceRatePerUnitLabel = "दर (₹)"
    override val voiceCalculatedTotalLabel = "कुल राशि"
    override val voiceValidationNameRequired = "कृपया किसान का नाम दर्ज करें"
    override val voiceValidationWorkInvalid = "कृपया सही तारीख, किसान और राशि (रकबा व दर) दर्ज करें"
    override val voiceExampleSummary = "\"इस महीने मेरी कुल कमाई कितनी हुई?\""
    override val voiceAssistantReplyBadge = "AI रिपोर्ट व उत्तर"
    override val voiceDoneBtn = "ठीक है"
    override val voiceSuggestedFollowUps = "आगे यह भी पूछें:"
    override val voiceMandatoryCheckTitle = "सहेजने से पहले ज़रूरी जानकारी पूरी करें"
    override val voiceWorkDateLabel = "काम की तारीख"
    override val voiceTodayLabel = "आज"
    override val voicePreviewUpdateFarmerTitle = "किसान अपडेट की पुष्टि करें"
    override val voiceUpdateFarmerBtn = "किसान अपडेट करें"
    override val voiceUpdatedFarmerSuccess = "AI से किसान की जानकारी अपडेट हो गई!"
    override val voicePreviewPaymentTitle = "प्राप्त भुगतान की पुष्टि करें"
    override val voiceSavePaymentBtn = "भुगतान सहेजें"
    override val voiceCreateFarmerAndSavePaymentBtn = "किसान बनाएं और भुगतान सहेजें"
    override val voiceSavedPaymentSuccess = "AI से भुगतान सफलतापूर्वक दर्ज हो गया!"
    override val voicePreviewExpenseTitle = "खर्च रिकॉर्ड की पुष्टि करें"
    override val voiceSaveExpenseBtn = "खर्च सहेजें"
    override val voiceSavedExpenseSuccess = "AI से खर्च सफलतापूर्वक दर्ज हो गया!"
    override val voiceRecordDateLabel = "तारीख"
    override val voiceExampleHinglish = "\"Is mahine ka total earning aur profit batao\""

    // Dynamic Tools & Rates
    override val toolsSectionTitle = "टूल्स (Tools)"
    override val toolsSectionSubtitle = "अपने ट्रैक्टर टूल्स जोड़ें"
    override val addToolBtn = "टूल जोड़ें"
    override val editToolTitle = "टूल बदलें"
    override val addNewToolTitle = "नया टूल जोड़ें"
    override val toolNameLabel = "टूल का नाम"
    override val toolNamePlaceholder = "उदा. कल्टीवेटर, रोटावेटर, लेज़र लेवलर"
    override val toolDefaultRateLabel = "डिफ़ॉल्ट रेट (₹, वैकल्पिक)"
    override val toolBillingTypeLabel = "बिलिंग तरीका"
    override val toolBillingAreaShort = "रकबा अनुसार (बीघा)"
    override val toolBillingFixedShort = "निश्चित राशि"
    override val noToolsAddedTitle = "अभी कोई टूल नहीं जोड़ा गया"
    override val noToolsAddedDesc = "यहाँ अपने ट्रैक्टर टूल्स जोड़ें। केवल आपके जोड़े हुए टूल्स ही काम और रेट्स में दिखेंगे।"
    override val noToolsForRatesDesc = "अभी कोई टूल नहीं जुड़ा है। रेट सेट करने के लिए ऊपर 'टूल्स' सेक्शन में अपने टूल्स जोड़ें।"
    override val noToolsForWorkWarning = "अभी कोई टूल नहीं जुड़ा है। पहले सेटिंग्स → टूल्स में टूल जोड़ें या नीचे बटन से अभी जोड़ें।"
    override val toolLimitReachedMsg = "अधिकतम 100 टूल्स की सीमा पूरी हो चुकी है।"
    override val toolAlreadyExistsMsg = "इस नाम का टूल पहले से मौजूद है।"
    override val toolNameRequiredMsg = "कृपया टूल का नाम दर्ज करें।"
    override val toolSavedSuccess = "टूल सफलतापूर्वक जुड़ गया!"
    override val toolUpdatedSuccess = "टूल सफलतापूर्वक अपडेट हो गया!"
    override val toolDeletedSuccess = "टूल सफलतापूर्वक हट गया!"
    override val deleteToolConfirmTitle = "टूल हटाएं?"
    override val searchToolsPlaceholder = "टूल खोजें..."
    override val ratesSectionTitle = "रेट्स (Rates)"
    override val voicePreviewAddToolTitle = "नए टूल की पुष्टि करें"
    override val voicePreviewUpdateToolTitle = "टूल अपडेट की पुष्टि करें"
    override val voicePreviewDeleteToolTitle = "टूल हटाने की पुष्टि करें"
    override val voiceSaveToolBtn = "टूल सहेजें"
    override val voiceUpdateToolBtn = "टूल अपडेट करें"
    override val voiceDeleteToolBtn = "टूल हटाएं"
    override val voiceSmartSuggestionsTitle = "आपके लिए सुझाव:"
    override val selectToolPlaceholder = "टूल चुनें"

}

val LocalAppStrings = compositionLocalOf<TranslationStrings> { EnglishStrings }
val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }

object LocalizationManager {
    fun getStrings(language: AppLanguage): TranslationStrings {
        return when (language) {
            AppLanguage.HINDI -> HindiStrings
            AppLanguage.ENGLISH -> EnglishStrings
        }
    }

    fun getWorkTypeDisplay(type: String, language: AppLanguage): String {
        val S = getStrings(language)
        return when (type.lowercase().trim()) {
            "cultivator", "कल्टीवेटर" -> S.workCultivator
            "rotavator", "रोटावेटर" -> S.workRotavator
            "plough", "हल", "हल (जुताई)" -> S.workPlough
            "harrow", "हैरो" -> S.workHarrow
            "seeder", "सीडर", "सीडर (बुवाई)" -> S.workSeeder
            "trolley", "ट्रॉली" -> S.workTrolley
            "thresher", "थ्रेशर" -> S.workThresher
            "laser leveler", "laserleveler", "लेजर लेवलर" -> S.workLaserLeveler
            else -> type
        }
    }

    fun getExpenseCategoryDisplay(category: String, language: AppLanguage): String {
        val S = getStrings(language)
        return when (category.lowercase().trim()) {
            "diesel", "डीजल" -> S.expDiesel
            "repair & maintenance", "repair", "मरम्मत व सर्विस", "मरम्मत" -> S.expRepair
            "driver salary", "driver", "ड्राइवर का वेतन" -> S.expDriverSalary
            "spare parts", "parts", "स्पेयर पार्ट्स" -> S.expSpareParts
            "mobil oil", "mobil", "oil", "मोबिल ऑयल" -> S.expMobilOil
            "insurance & tax", "insurance", "बीमा व टैक्स" -> S.expInsuranceTax
            else -> category
        }
    }

    fun getPaymentModeDisplay(mode: String, language: AppLanguage): String {
        val S = getStrings(language)
        return when (mode.lowercase().trim()) {
            "cash", "नकद", "नकद (cash)" -> S.paymentModeCash
            "upi", "upi (google pay / phonepe)" -> S.paymentModeUpi
            "bank", "bank transfer", "बैंक ट्रांसफर", "बैंक ट्रांसफर (bank)" -> S.paymentModeBank
            else -> mode
        }
    }

    fun getPaymentMethodDisplay(method: String, language: AppLanguage): String {
        return getPaymentModeDisplay(method, language)
    }
}
