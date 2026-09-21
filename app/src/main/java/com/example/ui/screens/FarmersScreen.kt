package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.Farmer
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.FarmerWithStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmersScreen(viewModel: AppViewModel) {
    val S = com.example.utils.LocalAppStrings.current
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
                text = S.farmerRecordsDirectory,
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
                placeholder = { Text(S.searchFarmerPlaceholder, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                    label = { Text(S.filterAllStatus) }
                )
                FilterChip(
                    selected = selectedStatus == "Pending",
                    onClick = { viewModel.selectedFilterStatus.value = "Pending" },
                    label = { Text(S.filterPendingPayments) }
                )
                FilterChip(
                    selected = selectedStatus == "Paid",
                    onClick = { viewModel.selectedFilterStatus.value = "Paid" },
                    label = { Text(S.filterFullyPaid) }
                )

                if (uniqueVillages.isNotEmpty()) {
                    VerticalDivider(modifier = Modifier.height(20.dp))
                    
                    // Village Filters
                    FilterChip(
                        selected = selectedVillage == null,
                        onClick = { viewModel.selectedVillageFilter.value = null },
                        label = { Text(S.filterAllVillages) }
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
                    Text(S.noFarmersMatchCriteria, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    Text(S.addFirstCustomerInAddScreen, fontSize = 12.sp, color = Color.Gray)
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
                    Text(S.formatAddFieldFor(farmerName), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = fieldName,
                        onValueChange = { if (it.length <= 20) fieldName = capitalizeWords(filterNoDigits(it)) },
                        label = { Text(S.fieldNameLabel) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bighaInput,
                            onValueChange = { bighaInput = filterDecimal(it) },
                            label = { Text(S.bigha) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = bissaInput,
                            onValueChange = { bissaInput = filterDecimal(it) },
                            label = { Text(S.bissa) },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showAddFieldsDialogForFarmerId = null }, modifier = Modifier.weight(1f)) {
                            Text(S.cancel)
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
                            Text(S.saveFieldBtn)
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
            title = { Text(S.deleteCustomerTitle) },
            text = { Text(S.formatDeleteCustomerMsg(farmerWithStats.farmer.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteFarmer(farmerWithStats.farmer.id, farmerWithStats.farmer.name)
                        Toast.makeText(context, "Deleted ${farmerWithStats.farmer.name}", Toast.LENGTH_SHORT).show()
                        pendingDeleteFarmer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(S.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFarmer = null }) {
                    Text(S.cancel)
                }
            }
        )
    }

    if (editingFarmer != null) {
        val original = editingFarmer!!
        var editName by remember(original) { mutableStateOf(original.name) }
        var editPhone by remember(original) { mutableStateOf(original.phone) }
        var editVillage by remember(original) { mutableStateOf(original.village) }
        var showEditPinCheck by remember { mutableStateOf(false) }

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
                    Text(S.editFarmerDetailsTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { if (it.length <= 20) editName = capitalizeWords(filterTextOnly(it)) },
                        label = { Text(S.farmerNameLabel) },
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
                        label = { Text(S.farmerMobileLabel) },
                        modifier = Modifier.fillMaxWidth().testTag("edit_farmer_phone"),
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editVillage,
                        onValueChange = { if (it.length <= 20) editVillage = capitalizeWords(filterTextOnly(it)) },
                        label = { Text(S.farmerVillageLabel) },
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
                                    text = S.suggestedVillages,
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
                            Text(S.cancel)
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
                                        Toast.makeText(context, S.farmerSavedSuccess, Toast.LENGTH_SHORT).show()
                                        editingFarmer = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("edit_farmer_save_btn")
                        ) {
                            Text(S.save)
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
                    Toast.makeText(context, S.farmerSavedSuccess, Toast.LENGTH_SHORT).show()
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
    val S = com.example.utils.LocalAppStrings.current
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
                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = item.farmer.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(24.dp).testTag("farmer_edit_${item.farmer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = S.edit,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.farmer.village,
                            fontSize = 12.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                        Icon(Icons.Default.Call, contentDescription = S.callFarmerBtn, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = S.delete, tint = Color.Red, modifier = Modifier.size(18.dp))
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
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(S.totalWorkAmountLabel, fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("₹${formatCurrency(item.totalWorkAmount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(S.paidAmountLabel, fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("₹${formatCurrency(item.totalPaidAmount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(S.pendingBalanceLabel, fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val color = if (item.pendingAmount > 0) Color(0xFFC62828) else Color.DarkGray
                    Text("₹${formatCurrency(item.pendingAmount)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Expanded view containing Fields list, work logs, past payments
            if (isExpanded) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                // Fields summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${S.fieldsLabel} (${item.fields.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = onAddField) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(S.addFieldBtn, fontSize = 11.sp)
                    }
                }

                if (item.fields.isEmpty()) {
                    Text(S.noFieldsRecordedTouchAdd, fontSize = 11.sp, color = Color.Gray)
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
                    Text(S.formatTotalWorks(item.workCount), fontSize = 11.sp, color = Color.Gray)
                    Text(item.lastActivityDate?.let { S.formatLastWork(formatDate(it)) } ?: S.formatLastWork("—"), fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
    }
}
