package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Farmer
import com.example.data.TractorTool
import com.example.services.ai.SUPPORTED_VOICE_EXPENSE_CATEGORIES
import com.example.services.ai.SUPPORTED_VOICE_PAYMENT_METHODS
import com.example.services.ai.VoiceExpenseDraft
import com.example.services.ai.VoicePaymentDraft
import com.example.services.ai.VoiceRecordValidator
import com.example.services.ai.VoiceToolAction
import com.example.services.ai.VoiceToolDraft
import com.example.services.ai.VoiceUpdateFarmerDraft
import com.example.services.ai.VoiceValidationResult
import com.example.ui.screens.capitalizeWords
import com.example.ui.screens.filterDecimal
import com.example.ui.screens.filterInteger
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings
import com.example.utils.LocalizationManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun VoiceTxTranscriptBanner(transcript: String) {
    val S = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = S.voiceHeardLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "\"$transcript\"",
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoiceTxErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceTxDateRow(
    selectedDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    testTagName: String
) {
    val S = LocalAppStrings.current
    var showPicker by remember { mutableStateOf(false) }

    val formattedDate = remember(selectedDateMillis) {
        if (VoiceRecordValidator.isValidDate(selectedDateMillis)) {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(selectedDateMillis))
        } else {
            "—"
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis.takeIf { VoiceRecordValidator.isValidDate(it) }
                ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let(onDateSelected)
                        showPicker = false
                    }
                ) {
                    Text(S.ok, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(S.cancel)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (VoiceRecordValidator.isValidDate(selectedDateMillis)) {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.error
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = S.voiceRecordDateLabel,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = S.voiceRecordDateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(
                text = S.edit,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun VoiceUpdateFarmerPreviewCard(
    draft: VoiceUpdateFarmerDraft,
    originalTranscript: String,
    externalValidationError: String? = null,
    onSave: (VoiceUpdateFarmerDraft) -> Unit,
    onSpeakAgain: () -> Unit
) {
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    var name by remember(draft) { mutableStateOf(draft.name) }
    var village by remember(draft) { mutableStateOf(draft.village) }
    var phone by remember(draft) { mutableStateOf(draft.phone) }
    var notes by remember(draft) { mutableStateOf(draft.notes) }
    var validationError by remember(draft, externalValidationError) { mutableStateOf(externalValidationError) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_update_farmer_preview"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Text(
                text = S.voicePreviewUpdateFarmerTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        VoiceTxTranscriptBanner(originalTranscript)

        OutlinedTextField(
            value = name,
            onValueChange = {
                name = capitalizeWords(it)
                validationError = null
            },
            label = { Text(S.farmerNameLabel) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = village,
            onValueChange = { village = capitalizeWords(it) },
            label = { Text(S.village) },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = filterInteger(it).take(15) },
            label = { Text(S.farmerMobileLabel) },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(S.notes) },
            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        if (validationError != null) {
            VoiceTxErrorBanner(validationError!!)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceSpeakAgain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val candidate = draft.copy(
                        name = name.trim(),
                        village = village.trim(),
                        phone = phone.trim(),
                        notes = notes.trim()
                    )
                    when (val check = VoiceRecordValidator.validateUpdateFarmerForSave(candidate, currentLanguage)) {
                        is VoiceValidationResult.Invalid -> validationError = check.errorMessage
                        is VoiceValidationResult.Valid -> onSave(candidate)
                    }
                },
                modifier = Modifier
                    .weight(1.3f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_update_farmer_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceUpdateFarmerBtn, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoicePaymentPreviewCard(
    draft: VoicePaymentDraft,
    originalTranscript: String,
    existingFarmers: List<Farmer>,
    externalValidationError: String? = null,
    onSave: (VoicePaymentDraft) -> Unit,
    onSpeakAgain: () -> Unit
) {
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    var farmerName by remember(draft) { mutableStateOf(draft.farmerName) }
    var matchedFarmerId by remember(draft) { mutableStateOf(draft.matchedFarmerId) }
    var isNewFarmer by remember(draft) { mutableStateOf(draft.isNewFarmer) }
    var farmerVillage by remember(draft) { mutableStateOf(draft.farmerVillage) }
    var farmerPhone by remember(draft) { mutableStateOf(draft.farmerPhone) }
    var amountText by remember(draft) {
        mutableStateOf(if (draft.amount > 0.0) formatTxNumberClean(draft.amount) else "")
    }
    var paymentMethod by remember(draft) { mutableStateOf(draft.paymentMethod) }
    var selectedDateMillis by remember(draft) { mutableLongStateOf(draft.date) }
    var notes by remember(draft) { mutableStateOf(draft.notes) }
    var farmerMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember(draft, externalValidationError) { mutableStateOf(externalValidationError) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_payment_preview"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Text(
                text = S.voicePreviewPaymentTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        VoiceTxTranscriptBanner(originalTranscript)

        if (isNewFarmer) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(
                        text = S.voiceNewFarmerWillBeCreated,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        if (existingFarmers.isNotEmpty()) {
            ExposedDropdownMenuBox(
                expanded = farmerMenuExpanded,
                onExpandedChange = { farmerMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = farmerName,
                    onValueChange = { typed ->
                        farmerName = capitalizeWords(typed)
                        val exact = existingFarmers.find { it.name.equals(typed.trim(), ignoreCase = true) }
                        if (exact != null) {
                            matchedFarmerId = exact.id
                            farmerVillage = exact.village
                            farmerPhone = exact.phone
                            isNewFarmer = false
                        } else {
                            matchedFarmerId = null
                            isNewFarmer = true
                        }
                        validationError = null
                    },
                    label = { Text(S.farmerNameLabel) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = farmerMenuExpanded) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = farmerMenuExpanded,
                    onDismissRequest = { farmerMenuExpanded = false }
                ) {
                    existingFarmers.take(12).forEach { farmer ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (farmer.village.isNotBlank()) "${farmer.name} (${farmer.village})" else farmer.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            onClick = {
                                farmerName = farmer.name
                                matchedFarmerId = farmer.id
                                farmerVillage = farmer.village
                                farmerPhone = farmer.phone
                                isNewFarmer = false
                                farmerMenuExpanded = false
                                validationError = null
                            }
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = farmerName,
                onValueChange = {
                    farmerName = capitalizeWords(it)
                    isNewFarmer = true
                    matchedFarmerId = null
                    validationError = null
                },
                label = { Text(S.farmerNameLabel) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = filterDecimal(it)
                validationError = null
            },
            label = { Text(S.paymentAmountReceived) },
            leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("voice_payment_amount"),
            shape = RoundedCornerShape(12.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = S.paymentModeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SUPPORTED_VOICE_PAYMENT_METHODS.forEach { method ->
                    FilterChip(
                        selected = paymentMethod.equals(method, ignoreCase = true),
                        onClick = { paymentMethod = method },
                        label = { Text(LocalizationManager.getPaymentModeDisplay(method, currentLanguage)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        VoiceTxDateRow(
            selectedDateMillis = selectedDateMillis,
            onDateSelected = {
                selectedDateMillis = it
                validationError = null
            },
            testTagName = "voice_payment_date_row"
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(S.notes) },
            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        if (validationError != null) {
            VoiceTxErrorBanner(validationError!!)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                modifier = Modifier.weight(0.95f).defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceSpeakAgain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val candidate = draft.copy(
                        farmerName = farmerName.trim(),
                        matchedFarmerId = if (isNewFarmer) null else matchedFarmerId,
                        farmerVillage = farmerVillage.trim(),
                        farmerPhone = farmerPhone.trim(),
                        isNewFarmer = isNewFarmer,
                        amount = amountText.toDoubleOrNull() ?: 0.0,
                        paymentMethod = paymentMethod,
                        notes = notes.trim(),
                        date = selectedDateMillis
                    )
                    when (val check = VoiceRecordValidator.validatePaymentForSave(candidate, currentLanguage)) {
                        is VoiceValidationResult.Invalid -> validationError = check.errorMessage
                        is VoiceValidationResult.Valid -> onSave(candidate)
                    }
                },
                modifier = Modifier
                    .weight(1.4f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_payment_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isNewFarmer) S.voiceCreateFarmerAndSavePaymentBtn else S.voiceSavePaymentBtn,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun VoiceExpensePreviewCard(
    draft: VoiceExpenseDraft,
    originalTranscript: String,
    externalValidationError: String? = null,
    onSave: (VoiceExpenseDraft) -> Unit,
    onSpeakAgain: () -> Unit
) {
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    var category by remember(draft) { mutableStateOf(draft.category) }
    var amountText by remember(draft) {
        mutableStateOf(if (draft.amount > 0.0) formatTxNumberClean(draft.amount) else "")
    }
    var selectedDateMillis by remember(draft) { mutableLongStateOf(draft.date) }
    var notes by remember(draft) { mutableStateOf(draft.notes) }
    var validationError by remember(draft, externalValidationError) { mutableStateOf(externalValidationError) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_expense_preview"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.LocalGasStation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Text(
                text = S.voicePreviewExpenseTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        VoiceTxTranscriptBanner(originalTranscript)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = S.expenseCategoryLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SUPPORTED_VOICE_EXPENSE_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = category.equals(cat, ignoreCase = true),
                        onClick = {
                            category = cat
                            validationError = null
                        },
                        label = { Text(LocalizationManager.getExpenseCategoryDisplay(cat, currentLanguage)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = filterDecimal(it)
                validationError = null
            },
            label = { Text(S.expenseCostAmount) },
            leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("voice_expense_amount"),
            shape = RoundedCornerShape(12.dp)
        )

        VoiceTxDateRow(
            selectedDateMillis = selectedDateMillis,
            onDateSelected = {
                selectedDateMillis = it
                validationError = null
            },
            testTagName = "voice_expense_date_row"
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(S.notes) },
            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        if (validationError != null) {
            VoiceTxErrorBanner(validationError!!)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceSpeakAgain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val candidate = draft.copy(
                        category = category,
                        amount = amountText.toDoubleOrNull() ?: 0.0,
                        notes = notes.trim(),
                        date = selectedDateMillis
                    )
                    when (val check = VoiceRecordValidator.validateExpenseForSave(candidate, currentLanguage)) {
                        is VoiceValidationResult.Invalid -> validationError = check.errorMessage
                        is VoiceValidationResult.Valid -> onSave(candidate)
                    }
                },
                modifier = Modifier
                    .weight(1.3f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_expense_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceSaveExpenseBtn, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun VoiceToolPreviewCard(
    draft: VoiceToolDraft,
    originalTranscript: String,
    existingTools: List<TractorTool>,
    externalValidationError: String? = null,
    onSave: (VoiceToolDraft) -> Unit,
    onSpeakAgain: () -> Unit
) {
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    var toolName by remember(draft) { mutableStateOf(draft.name) }
    var defaultRateText by remember(draft) {
        mutableStateOf(if (draft.defaultRate > 0.0) formatTxNumberClean(draft.defaultRate) else "")
    }
    var billingType by remember(draft) { mutableStateOf(TractorTool.normalizeBillingType(draft.billingType)) }
    var validationError by remember(draft, externalValidationError) { mutableStateOf(externalValidationError) }

    val isDelete = draft.action == VoiceToolAction.DELETE
    val headerTitle = when (draft.action) {
        VoiceToolAction.ADD -> S.voicePreviewAddToolTitle
        VoiceToolAction.UPDATE -> S.voicePreviewUpdateToolTitle
        VoiceToolAction.DELETE -> S.voicePreviewDeleteToolTitle
    }
    val actionBtnLabel = when (draft.action) {
        VoiceToolAction.ADD -> S.voiceSaveToolBtn
        VoiceToolAction.UPDATE -> S.voiceUpdateToolBtn
        VoiceToolAction.DELETE -> S.voiceDeleteToolBtn
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_tool_preview"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDelete) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = if (isDelete) Icons.Default.Delete else Icons.Default.Build,
                    contentDescription = null,
                    tint = if (isDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        VoiceTxTranscriptBanner(originalTranscript)

        OutlinedTextField(
            value = toolName,
            onValueChange = {
                toolName = capitalizeWords(it)
                validationError = null
            },
            label = { Text(S.toolNameLabel) },
            placeholder = { Text(S.toolNamePlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) },
            singleLine = true,
            enabled = !isDelete,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().testTag("voice_tool_name_input"),
            shape = RoundedCornerShape(12.dp)
        )

        if (!isDelete) {
            OutlinedTextField(
                value = defaultRateText,
                onValueChange = {
                    defaultRateText = filterDecimal(it)
                    validationError = null
                },
                label = { Text(S.toolDefaultRateLabel) },
                leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("voice_tool_rate_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = S.toolBillingTypeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = billingType == TractorTool.BILLING_AREA,
                        onClick = { billingType = TractorTool.BILLING_AREA },
                        label = { Text(S.toolBillingAreaShort, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("voice_tool_billing_area")
                    )
                    FilterChip(
                        selected = billingType == TractorTool.BILLING_FIXED,
                        onClick = { billingType = TractorTool.BILLING_FIXED },
                        label = { Text(S.toolBillingFixedShort, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("voice_tool_billing_fixed")
                    )
                }
            }
        }

        if (validationError != null) {
            VoiceTxErrorBanner(validationError!!)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceSpeakAgain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val candidate = draft.copy(
                        name = toolName.trim(),
                        defaultRate = defaultRateText.toDoubleOrNull() ?: 0.0,
                        billingType = billingType
                    )
                    val check = VoiceRecordValidator.validateToolForSave(
                        draft = candidate,
                        existingToolNames = existingTools.map { it.name },
                        appLanguage = currentLanguage
                    )
                    when (check) {
                        is VoiceValidationResult.Invalid -> validationError = check.errorMessage
                        is VoiceValidationResult.Valid -> onSave(candidate)
                    }
                },
                modifier = Modifier
                    .weight(1.3f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_tool_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (isDelete) Icons.Default.Delete else Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionBtnLabel, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun formatTxNumberClean(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
}
