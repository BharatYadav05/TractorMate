package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.DeviceContact
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings
import com.example.utils.LocalizationManager
import com.example.utils.fetchContacts
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(viewModel: AppViewModel, initialTab: Int) {
    val S = LocalAppStrings.current
    var selectedTab by remember { mutableStateOf(initialTab) }
    val tabTitles = listOf(S.tabFarmerSub, S.tabWorkEntrySub, S.tabPaymentSub, S.tabExpenseSub)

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
                text = S.recordEntryHub,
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
    val S = LocalAppStrings.current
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
            Text(S.newFarmerTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            Button(
                onClick = {
                    if (name.isBlank() || phone.isBlank() || village.isBlank()) {
                        Toast.makeText(context, S.fullNameMobileVillageRequired, Toast.LENGTH_SHORT).show()
                    } else if (fieldName.isBlank()) {
                        Toast.makeText(context, S.initialFieldNameRequired, Toast.LENGTH_SHORT).show()
                    } else {
                        val bigha = fieldBighaInput.toDoubleOrNull() ?: 0.0
                        val bissa = fieldBissaInput.toDoubleOrNull() ?: 0.0
                        val areaParsed = bigha + (bissa / 20.0)
                        if (areaParsed <= 0) {
                            Toast.makeText(context, S.enterValidFieldAreaNumeric, Toast.LENGTH_SHORT).show()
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
                            Toast.makeText(context, S.formatSavedFarmerCustomer(name), Toast.LENGTH_SHORT).show()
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
                Text(S.save, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                label = { Text(S.farmerNameLabel) },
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
                            text = S.suggestedContacts,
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
                                contentDescription = S.selectSuggestion,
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
                label = { Text(S.farmerMobileLabel) },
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
                            text = S.suggestedContacts,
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
                                contentDescription = S.selectSuggestion,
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
                label = { Text(S.farmerVillageLabel) },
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
                            text = S.suggestedVillages,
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
                                    contentDescription = S.selectSuggestion,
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
                    text = S.addInitialFieldTitle, 
                    fontWeight = FontWeight.Bold, 
                    fontSize = 14.sp, 
                    color = MaterialTheme.colorScheme.primary
                )
                
                OutlinedTextField(
                    value = fieldName,
                    onValueChange = { if (it.length <= 20) fieldName = capitalizeWords(filterNoDigits(it)) },
                    label = { Text(S.fieldNameLabel) },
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
                        label = { Text(S.bigha) },
                        modifier = Modifier.weight(1f).testTag("add_farmer_field_bigha"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fieldBissaInput,
                        onValueChange = { fieldBissaInput = filterDecimal(it) },
                        label = { Text(S.bissa) },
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
    val S = LocalAppStrings.current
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
            Text(S.activeTractorTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            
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
                            Text(S.tractorNumberLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                            Text(tractor.registrationNumber, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        
                        Text(
                            text = S.savedStatus,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer,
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
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(S.removeTractorTitle, fontWeight = FontWeight.Bold)
            }
        }

        if (showDeleteConfirmation != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmation = null },
                title = { Text(S.removeTractorTitle) },
                text = { Text(S.removeTractorConfirmMsg) },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteTractor(tractor.id)
                            Toast.makeText(context, S.tractorRemovedSuccess, Toast.LENGTH_SHORT).show()
                            showDeleteConfirmation = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text(S.removeBtn)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmation = null }) {
                        Text(S.cancel)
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
            Text(S.registerNewTractorTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            var name by remember { mutableStateOf("") }
            var model by remember { mutableStateOf("") }
            var regNo by remember { mutableStateOf("") }

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = capitalizeWords(it) },
                label = { Text(S.tractorNameLabel) },
                modifier = Modifier.fillMaxWidth().testTag("tractor_name_input"),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true
            )
            OutlinedTextField(
                value = model,
                onValueChange = { if (it.length <= 20) model = capitalizeWords(it) },
                label = { Text(S.tractorHpLabel) },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true
            )
            OutlinedTextField(
                value = regNo,
                onValueChange = { regNo = formatTractorNo(it) },
                label = { Text(S.tractorNumberLabel) },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true
            )

            Button(
                onClick = {
                    if (name.isBlank() || regNo.isBlank()) {
                        Toast.makeText(context, S.nameAndRegDetailsRequired, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.addTractor(name, model, regNo)
                        Toast.makeText(context, S.savedTractorRegistration, Toast.LENGTH_SHORT).show()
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
                Text(S.saveTractorSpecsBtn, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

// Subform 3: Work Entry
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWorkEntryForm(viewModel: AppViewModel, onAddNewFarmer: () -> Unit = {}) {
    val S = LocalAppStrings.current
    val currentLang = LocalAppLanguage.current
    val farmers by viewModel.farmersWithStats.collectAsState()
    val tractors by viewModel.rawTractors.collectAsState(initial = emptyList())
    val userTools by viewModel.userTools.collectAsState()

    var selectedFarmerId by remember { mutableStateOf<Long?>(null) }
    var selectedFieldId by remember { mutableStateOf<Long?>(null) }
    var selectedTractorId by remember { mutableStateOf<Long?>(null) }

    var workType by remember { mutableStateOf("") }
    var showQuickAddToolDialog by remember { mutableStateOf(false) }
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

    val selectedTool = remember(workType, userTools) {
        userTools.find { it.name.equals(workType, ignoreCase = true) }
    }

    LaunchedEffect(userTools) {
        if (workType.isNotBlank() && userTools.none { it.name.equals(workType, ignoreCase = true) }) {
            workType = ""
            rateInput = ""
            trolleyAmountInput = ""
        }
    }

    LaunchedEffect(selectedTool?.id, selectedTool?.defaultRate, selectedTool?.billingType) {
        val tool = selectedTool
        if (tool == null) {
            rateInput = ""
            trolleyAmountInput = ""
        } else {
            val formattedDef = if (tool.defaultRate > 0.0) {
                if (tool.defaultRate % 1.0 == 0.0) {
                    tool.defaultRate.toLong().toString()
                } else {
                    String.format(Locale.US, "%.2f", tool.defaultRate)
                }
            } else {
                ""
            }
            if (tool.isFixedBilling) {
                selectedFieldId = null
                rateInput = ""
                trolleyAmountInput = formattedDef
            } else {
                trolleyAmountInput = ""
                rateInput = formattedDef
            }
        }
    }

    val isFixedBillingTool = selectedTool?.isFixedBilling == true
    val isAreaWiseTool = selectedTool != null && !selectedTool.isFixedBilling

    val currentRounds = when (roundOption) {
        "1" -> 1
        "2" -> 2
        else -> customRoundsInput.toIntOrNull()?.coerceAtLeast(3) ?: 3
    }

    // Instant Interactive Amount Calculation
    val computedAmount by remember(workType, selectedTool, bighaInput, bissaInput, rateInput, trolleyAmountInput, roundOption, customRoundsInput) {
        derivedStateOf {
            if (isFixedBillingTool) {
                trolleyAmountInput.toDoubleOrNull() ?: 0.0
            } else {
                val bigha = bighaInput.toDoubleOrNull() ?: 0.0
                val bissa = bissaInput.toDoubleOrNull() ?: 0.0
                val rate = rateInput.toDoubleOrNull() ?: 0.0
                val base = (bigha + (bissa / 20.0)) * rate
                if (isAreaWiseTool) {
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
    var workTypeExp by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(S.recordDailyWorkSubtitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)

        if (farmers.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(S.noFarmersInDirectoryWarning, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    Button(
                        onClick = onAddNewFarmer,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(S.addNewFarmerBtn)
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
                    label = { Text(S.selectFarmerCustomerLabel) },
                    placeholder = { Text(S.typeFarmerPlaceholder) },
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
                                    text = S.noFarmerExistsAddBtn, 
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
                                        Text("${S.villagePrefix}: ${fw.farmer.village}", fontSize = 11.sp, color = Color.Gray)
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
                            text = { Text(S.addNewFarmerBtn, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                            onClick = {
                                farmExp = false
                                onAddNewFarmer()
                            }
                        )
                    }
                }
            }

            if (selectedFarmerId != null) {
                if (userTools.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("no_tools_for_work_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = S.noToolsForWorkWarning,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontSize = 13.sp
                            )
                            Button(
                                onClick = { showQuickAddToolDialog = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("work_quick_add_tool_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(S.addToolBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Dynamic Tool / Work Type Selection from user's configured Tools
                    Box {
                        val workBtnText = if (workType.isEmpty()) S.selectToolPlaceholder else LocalizationManager.getWorkTypeDisplay(workType, currentLang)
                        OutlinedButton(
                            onClick = { workTypeExp = true },
                            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("select_work_type_trigger")
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(workBtnText, color = if (workType.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = workTypeExp, onDismissRequest = { workTypeExp = false }) {
                            userTools.forEach { tool ->
                                val localizedName = LocalizationManager.getWorkTypeDisplay(tool.name, currentLang)
                                val rateSuffix = if (tool.defaultRate > 0.0) {
                                    val r = if (tool.defaultRate % 1.0 == 0.0) tool.defaultRate.toLong().toString() else tool.defaultRate.toString()
                                    if (tool.isFixedBilling) " • ₹$r" else " • ₹$r/${S.bigha}"
                                } else ""
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(localizedName, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = (if (tool.isFixedBilling) S.toolBillingFixedShort else S.toolBillingAreaShort) + rateSuffix,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        if (tool.isFixedBilling) {
                                            selectedFieldId = null
                                        }
                                        workType = tool.name
                                        workTypeExp = false
                                    }
                                )
                            }
                            if (userTools.size < com.example.data.MAX_USER_TOOLS) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("+ ${S.addToolBtn}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        workTypeExp = false
                                        showQuickAddToolDialog = true
                                    }
                                )
                            }
                        }
                    }

                    // Show field selector for Area-wise tools
                    if (isAreaWiseTool) {
                        val selectedFarmerFields = farmers.find { it.farmer.id == selectedFarmerId }?.fields ?: emptyList()
                        Box {
                            val buttonText = selectedFarmerFields.find { it.id == selectedFieldId }?.name ?: S.selectFieldOptional
                            OutlinedButton(onClick = { fieldExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(buttonText)
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            }
                            DropdownMenu(expanded = fieldExp, onDismissRequest = { fieldExp = false }) {
                                DropdownMenuItem(text = { Text(S.noneOption) }, onClick = { selectedFieldId = null; fieldExp = false })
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
                                    text = { Text(S.addNewFieldBtn, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        fieldExp = false
                                        showQuickAddField = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Only show other inputs when a tool/work type is selected
            if (selectedFarmerId != null && workType.isNotEmpty() && selectedTool != null) {
                if (isFixedBillingTool) {
                    OutlinedTextField(
                        value = trolleyAmountInput,
                        onValueChange = { trolleyAmountInput = filterDecimal(it) },
                        label = { Text(S.enterAmountLabel) },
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
                            label = { Text(S.bigha) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            modifier = Modifier.weight(1f).height(72.dp).testTag("work_bigha_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = bissaInput,
                            onValueChange = { if (selectedFieldId == null) bissaInput = filterDecimal(it) },
                            enabled = selectedFieldId == null,
                            label = { Text(S.bissa) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            modifier = Modifier.weight(1f).height(72.dp).testTag("work_bissa_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = rateInput,
                            onValueChange = { rateInput = filterDecimal(it) },
                            label = { Text(S.rate) },
                            placeholder = { Text(S.rate) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            modifier = Modifier.weight(1.3f).height(72.dp).testTag("work_rate_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                }

                // Rounds option for Area-wise tools
                if (isAreaWiseTool) {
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
                        Text(S.selectRoundsLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        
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
                                Text(S.roundsMore, fontSize = 13.sp)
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

                // Display Interactive Calculation (only shown for Area-wise tools)
                if (!isFixedBillingTool) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(S.totalAmountLabel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("₹${formatCurrency(computedAmount)}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Button(
                    onClick = {
                        val finalArea: Double
                        val finalRate: Double
                        val finalNotes: String

                        if (isFixedBillingTool) {
                            val amt = trolleyAmountInput.toDoubleOrNull() ?: 0.0
                            if (amt <= 0) {
                                Toast.makeText(context, S.amountRequiredGreaterThanZero, Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(context, S.areaAndRateRequired, Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            if (isAreaWiseTool) {
                                finalArea = baseArea * currentRounds
                                finalRate = dRate
                                finalNotes = if (currentRounds > 1) {
                                    if (notes.isNotBlank()) "$notes (${S.roundsLabel}: $currentRounds)" else "${S.roundsLabel}: $currentRounds"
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
                        Toast.makeText(context, S.workRecordedSuccessfully, Toast.LENGTH_SHORT).show()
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
                    Text(S.confirmRecordWorkBtn, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    if (showQuickAddToolDialog) {
        com.example.ui.components.AddEditToolDialog(
            initialTool = null,
            onDismiss = { showQuickAddToolDialog = false },
            onConfirm = { name, rate, billing ->
                val error = viewModel.addUserTool(name = name, defaultRate = rate, billingType = billing)
                if (error == null) {
                    workType = name.trim()
                    Toast.makeText(context, S.toolSavedSuccess, Toast.LENGTH_SHORT).show()
                }
                error
            }
        )
    }

    if (showQuickAddField && selectedFarmerId != null) {
        val farmerName = farmers.find { it.farmer.id == selectedFarmerId }?.farmer?.name ?: ""
        Dialog(onDismissRequest = { showQuickAddField = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(S.formatAddFieldFor(farmerName), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = quickFieldName,
                        onValueChange = { if (it.length <= 20) quickFieldName = capitalizeWords(filterNoDigits(it)) },
                        label = { Text(S.fieldNameLabel) },
                        modifier = Modifier.fillMaxWidth().testTag("quick_field_name_input"),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quickBighaInput,
                            onValueChange = { quickBighaInput = filterDecimal(it) },
                            label = { Text(S.bigha) },
                            modifier = Modifier.weight(1f).testTag("quick_field_bigha_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = quickBissaInput,
                            onValueChange = { quickBissaInput = filterDecimal(it) },
                            label = { Text(S.bissa) },
                            modifier = Modifier.weight(1f).testTag("quick_field_bissa_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showQuickAddField = false }, modifier = Modifier.weight(1f)) {
                            Text(S.cancel)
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
                                    Toast.makeText(context, S.pleaseEnterValidFieldDetails, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("quick_field_save_btn")
                        ) {
                            Text(S.saveFieldBtn)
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
    val S = LocalAppStrings.current
    val currentLang = LocalAppLanguage.current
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
        Text(S.recordPaymentSubtitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)

        if (farmers.isEmpty()) {
            Text(S.recordFarmerFirstPaymentWarning, color = Color.Gray, fontSize = 13.sp)
        } else {
            // Select Farmer Customer via Searchable Autocomplete Text Field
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
                        farmerExp = true
                    },
                    label = { Text(S.selectFarmerCustomerLabel) },
                    placeholder = { Text(S.typeFarmerPlaceholder) },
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
                                    text = S.noFarmerFound, 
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
                                        Text("${S.villagePrefix}: ${fw.farmer.village} | ${S.pendingLabel}: ₹${formatCurrency(balance)}", fontSize = 11.sp, color = Color.Gray)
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
                label = { Text(S.paymentAmountLabel) },
                modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                leadingIcon = { Text("₹", modifier = Modifier.padding(start = 12.dp)) },
                singleLine = true
            )

            // Select payment method
            Box {
                val methodDisplay = LocalizationManager.getPaymentMethodDisplay(paymentMethod, currentLang)
                OutlinedButton(onClick = { methodExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${S.paymentModeLabel}: $methodDisplay")
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                }
                DropdownMenu(expanded = methodExp, onDismissRequest = { methodExp = false }) {
                    methods.forEach { m ->
                        val itemDisplay = LocalizationManager.getPaymentMethodDisplay(m, currentLang)
                        DropdownMenuItem(text = { Text(itemDisplay) }, onClick = { paymentMethod = m; methodExp = false })
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 50) notes = capitalizeSentences(filterNoDigits(it)) },
                label = { Text(S.receiptNotesLabel) },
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
                        Toast.makeText(context, S.farmerAndValidAmountRequired, Toast.LENGTH_SHORT).show()
                    } else if (selectedFarmer != null && selectedFarmer.pendingAmount <= 0.0) {
                        Toast.makeText(context, S.cannotAcceptPaymentZeroBalance, Toast.LENGTH_LONG).show()
                    } else {
                        viewModel.addPayment(
                            date = System.currentTimeMillis(),
                            farmerId = selectedFarmerId!!,
                            amount = dAmt,
                            method = paymentMethod,
                            notes = notes
                        )
                        Toast.makeText(context, S.paymentRecordedSuccessfully, Toast.LENGTH_SHORT).show()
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
                Text(S.confirmPaymentReceiptBtn, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

// Subform 5: Expense
@Composable
fun AddExpenseForm(viewModel: AppViewModel) {
    val S = LocalAppStrings.current
    val currentLang = LocalAppLanguage.current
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
        Text(S.recordExpenseSubtitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)

        Box {
            val catDisplay = LocalizationManager.getExpenseCategoryDisplay(category, currentLang)
            OutlinedButton(onClick = { catExp = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("select_expense_category_trigger")) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${S.expenseCategoryLabel}: $catDisplay")
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = catExp, onDismissRequest = { catExp = false }) {
                categories.forEach { c ->
                    val itemDisplay = LocalizationManager.getExpenseCategoryDisplay(c, currentLang)
                    DropdownMenuItem(text = { Text(itemDisplay) }, onClick = { category = c; catExp = false })
                }
            }
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = filterDecimal(it) },
            label = { Text(S.expenseAmountLabel) },
            modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            leadingIcon = { Text("₹", modifier = Modifier.padding(start = 12.dp)) },
            singleLine = true
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { if (it.length <= 50) notes = capitalizeSentences(filterNoDigits(it)) },
            label = { Text(S.expenseDetailsLabel) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            singleLine = true,
            maxLines = 1
        )

        Button(
            onClick = {
                val dAmt = amountInput.toDoubleOrNull() ?: 0.0
                if (dAmt <= 0) {
                    Toast.makeText(context, S.validCostRequired, Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.addExpense(
                        date = System.currentTimeMillis(),
                        category = category,
                        amount = dAmt,
                        notes = notes
                    )
                    val displayAmt = if (dAmt % 1.0 == 0.0) dAmt.toLong().toString() else String.format(Locale.getDefault(), "%.2f", dAmt)
                    Toast.makeText(context, S.formatSavedExpense(displayAmt), Toast.LENGTH_SHORT).show()
                    amountInput = ""
                    notes = ""
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_expense_btn")
        ) {
            Text(S.confirmExpenseBtn, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}
