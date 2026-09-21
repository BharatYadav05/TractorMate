package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Expense
import com.example.data.Payment
import com.example.data.WorkEntry
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.FarmerWithStats
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings
import com.example.utils.LocalizationManager
import com.example.utils.PdfExporter
import com.example.utils.TranslationStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(viewModel: AppViewModel) {
    val S = LocalAppStrings.current
    val language = LocalAppLanguage.current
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

    fun getReportTypeName(type: String): String = when (type) {
        "Pending Balance" -> S.reportPendingBalance
        "Monthly Report" -> S.reportMonthly
        "Farmer Statement" -> S.reportFarmerStatement
        "Income & Expenses" -> S.reportIncomeExpenses
        else -> type
    }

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
        val rTime = viewModel.getRegistrationTime()
        val defaultTime = maxOf(startDate ?: System.currentTimeMillis(), rTime)
        cal.timeInMillis = defaultTime
        val dialog = android.app.DatePickerDialog(
            context,
            { _, year, month, day ->
                val selCal = Calendar.getInstance()
                selCal.set(year, month, day, 0, 0, 0)
                selCal.set(Calendar.MILLISECOND, 0)
                startDate = maxOf(selCal.timeInMillis, rTime)
                showStartDatePicker = false
                showEndDatePicker = true // Auto-chain to end date!
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
        dialog.datePicker.minDate = rTime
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
                text = S.businessReportHeading,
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
                Text(S.chooseStatementHeading, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Report type selector
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { repTypeMenu = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("select_report_trigger")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(getReportTypeName(selectedReportType), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = repTypeMenu, onDismissRequest = { repTypeMenu = false }) {
                            reportTypes.forEach { rt ->
                                DropdownMenuItem(text = { Text(getReportTypeName(rt)) }, onClick = { selectedReportType = rt; repTypeMenu = false })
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
                                Text("${S.month}: $selectedMonthStr", fontSize = 13.sp)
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
                            label = { Text(S.selectFarmer) },
                            placeholder = { Text(S.searchFarmerHint) },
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
                                            text = S.noFarmersFound, 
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
                                                Text("${S.village}: ${fw.farmer.village} | ${S.balanceShort}: ₹${formatCurrency(fw.pendingAmount)}", fontSize = 11.sp, color = Color.Gray)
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
                    Text(S.date, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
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
                            Text(S.allTimeLabel, fontSize = 13.sp)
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
                            Text(S.chooseDate, fontSize = 13.sp)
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
                                        Text(S.startDate, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                        Text(startDate?.let { formatDate(it) } ?: S.startDate, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
                                        Text(S.endDate, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                        Text(endDate?.let { formatDate(it) } ?: S.endDate, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
                            text = S.statementIsSecuredTitle,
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
                            Text(S.reports, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
    val S = LocalAppStrings.current
    val pendingList = farmers.filter { it.pendingAmount > 0 }.sortedByDescending { it.pendingAmount }
    val context = LocalContext.current

    if (pendingList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(S.pendingPayments, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pendingList.size} ${S.reportPendingBalance}",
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
                    Text(S.exportPdf, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)).padding(10.dp)) {
                Text("${S.farmer} / ${S.village}", modifier = Modifier.weight(1.4f), fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(S.total, modifier = Modifier.weight(0.8f), fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(S.pendingBalanceLabel, modifier = Modifier.weight(1.1f), fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(pendingList) { item ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1.4f).padding(end = 4.dp)) {
                                Text(item.farmer.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.farmer.village, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("₹${formatCurrency(item.totalWorkAmount)}", modifier = Modifier.weight(0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("₹${formatCurrency(item.pendingAmount)}", modifier = Modifier.weight(1.1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFC62828), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val S = LocalAppStrings.current
    val combinedList = (works.map { "WORK" to it.date } + payments.map { "PAYMENT" to it.date })
        .sortedByDescending { it.second }

    if (combinedList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(S.noRecordsFound, color = Color.Gray, fontSize = 14.sp)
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
                        Text(S.exportPdf, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(combinedList) { pair ->
                    if (pair.first == "WORK") {
                        val work = works.find { it.date == pair.second }
                        if (work != null) {
                            val name = farmers.find { it.farmer.id == work.farmerId }?.farmer?.name ?: ""
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("${S.work}: ${work.workType}", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(name, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("₹${formatCurrency(work.amount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatDate(work.date), fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    } else {
                        val pay = payments.find { it.date == pair.second }
                        if (pay != null) {
                            val name = farmers.find { it.farmer.id == pay.farmerId }?.farmer?.name ?: ""
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("${S.paid}: ${pay.paymentMethod}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(name, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("+ ₹${formatCurrency(pay.amount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatDate(pay.date), fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val S = LocalAppStrings.current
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
                    text = S.incomeExpensesSummaryTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (startDate != null && endDate != null) {
                        "${formatDate(startDate)} - ${formatDate(endDate)}"
                    } else S.allTimeLabel,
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
                Text(S.exportPdf, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                            Text(S.totalWorkAmountLabel, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("₹${formatCurrency(totalBilled)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(S.totalPaid, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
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
                            Text(S.expense, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("₹${formatCurrency(totalExpenses)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(S.netProfit, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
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
            text = "${S.transactionHistoryTitle} (${combinedList.size})",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.primary
        )

        if (combinedList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(S.noRecordsFound, color = Color.Gray, fontSize = 13.sp)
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
                                    "WORK" -> S.billedWorkLabel
                                    "PAYMENT" -> S.cashCollectionLabel
                                    else -> S.expenseSpentLabel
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
