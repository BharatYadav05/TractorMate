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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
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
import com.example.data.Tractor
import com.example.data.TractorTool
import com.example.services.ai.VoiceFarmerDraft
import com.example.services.ai.VoiceRecordValidator
import com.example.services.ai.VoiceValidationResult
import com.example.services.ai.VoiceWorkDraft
import com.example.ui.screens.capitalizeWords
import com.example.ui.screens.filterDecimal
import com.example.ui.screens.filterInteger
import com.example.ui.screens.formatCurrency
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings
import com.example.utils.LocalizationManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun TranscriptBanner(transcript: String) {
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
private fun ValidationErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_validation_error_banner")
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

@Composable
fun VoiceFarmerPreviewCard(
    draft: VoiceFarmerDraft,
    originalTranscript: String,
    externalValidationError: String? = null,
    onSave: (name: String, village: String, phone: String, notes: String) -> Unit,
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
            .testTag("voice_farmer_preview"),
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
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Text(
                text = S.voicePreviewFarmerTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        TranscriptBanner(originalTranscript)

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
            modifier = Modifier.fillMaxWidth().testTag("voice_preview_farmer_name"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = village,
            onValueChange = { village = capitalizeWords(it) },
            label = { Text(S.village) },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().testTag("voice_preview_farmer_village"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = filterInteger(it).take(15) },
            label = { Text(S.farmerMobileLabel) },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().testTag("voice_preview_farmer_phone"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(S.notes) },
            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("voice_preview_farmer_notes"),
            shape = RoundedCornerShape(12.dp)
        )

        if (validationError != null) {
            ValidationErrorBanner(validationError!!)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_farmer_speak_again_btn"),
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
                    when (val check = VoiceRecordValidator.validateFarmerForSave(candidate, currentLanguage)) {
                        is VoiceValidationResult.Invalid -> {
                            validationError = check.errorMessage
                        }
                        is VoiceValidationResult.Valid -> {
                            onSave(candidate.name, candidate.village, candidate.phone, candidate.notes)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1.3f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_farmer_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    S.voiceSaveFarmerBtn,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceWorkPreviewCard(
    draft: VoiceWorkDraft,
    originalTranscript: String,
    existingFarmers: List<Farmer>,
    tractors: List<Tractor>,
    userTools: List<TractorTool> = emptyList(),
    externalValidationError: String? = null,
    onSave: (VoiceWorkDraft) -> Unit,
    onSpeakAgain: () -> Unit
) {
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    var farmerName by remember(draft) { mutableStateOf(draft.farmerName) }
    var matchedFarmerId by remember(draft) { mutableStateOf(draft.matchedFarmerId) }
    var isNewFarmer by remember(draft) { mutableStateOf(draft.isNewFarmer) }
    var farmerVillage by remember(draft) { mutableStateOf(draft.farmerVillage) }
    var farmerPhone by remember(draft) { mutableStateOf(draft.farmerPhone) }
    var workType by remember(draft) { mutableStateOf(draft.workType) }
    var areaText by remember(draft) {
        mutableStateOf(if (draft.area > 0.0) formatNumberClean(draft.area) else "")
    }
    var rateText by remember(draft) {
        mutableStateOf(if (draft.rate > 0.0) formatNumberClean(draft.rate) else "")
    }
    var selectedDateMillis by remember(draft) { mutableLongStateOf(draft.date) }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedTractorId by remember(draft) { mutableStateOf(draft.tractorId) }
    var notes by remember(draft) { mutableStateOf(draft.notes) }
    var tractorMenuExpanded by remember { mutableStateOf(false) }
    var farmerMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember(draft, externalValidationError) { mutableStateOf(externalValidationError) }

    val formattedDate = remember(selectedDateMillis) {
        if (VoiceRecordValidator.isValidDate(selectedDateMillis)) {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(selectedDateMillis))
        } else {
            "—"
        }
    }

    val parsedArea = areaText.toDoubleOrNull() ?: 0.0
    val parsedRate = rateText.toDoubleOrNull() ?: 0.0
    val calculatedTotal = parsedArea * parsedRate

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis.takeIf { VoiceRecordValidator.isValidDate(it) }
                ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            selectedDateMillis = picked
                            validationError = null
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(S.ok, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(S.cancel)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_work_preview"),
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
                    imageVector = Icons.Default.Agriculture,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Text(
                text = S.voicePreviewWorkTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        TranscriptBanner(originalTranscript)

        // Highlight whether farmer already exists OR a new farmer is about to be created
        if (isNewFarmer) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_new_farmer_notice")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = S.voiceNewFarmerWillBeCreated,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = S.voiceNewFarmerBadgeDesc,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_existing_farmer_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = S.voiceExistingFarmerMatched,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (farmerVillage.isNotBlank()) "$farmerName ($farmerVillage)" else farmerName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Editable farmer selector / new farmer inputs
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                        .testTag("voice_work_farmer_name"),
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
                modifier = Modifier.fillMaxWidth().testTag("voice_work_farmer_name"),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Extra editable farmer fields when creating a new farmer
        if (isNewFarmer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = farmerVillage,
                    onValueChange = { farmerVillage = capitalizeWords(it) },
                    label = { Text(S.village) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("voice_work_new_farmer_village"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = farmerPhone,
                    onValueChange = { farmerPhone = filterInteger(it).take(15) },
                    label = { Text(S.mobileLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f).testTag("voice_work_new_farmer_phone"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Dynamic user tools chips + editable tool/work type field
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = S.workTypeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (userTools.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    userTools.forEach { tool ->
                        val selected = workType.equals(tool.name, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                workType = tool.name
                                if ((rateText.isBlank() || (rateText.toDoubleOrNull() ?: 0.0) <= 0.0) && tool.defaultRate > 0.0) {
                                    rateText = formatNumberClean(tool.defaultRate)
                                }
                                validationError = null
                            },
                            label = {
                                Text(
                                    text = LocalizationManager.getWorkTypeDisplay(tool.name, currentLanguage),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("voice_work_type_${tool.name.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }
            OutlinedTextField(
                value = workType,
                onValueChange = {
                    workType = capitalizeWords(it)
                    validationError = null
                },
                label = { Text(S.toolNameLabel) },
                placeholder = { Text(S.toolNamePlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Default.Agriculture, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().testTag("voice_work_type_input"),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Area & Rate fields
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = areaText,
                onValueChange = {
                    areaText = filterDecimal(it)
                    validationError = null
                },
                label = { Text(S.voiceAreaBighaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("voice_work_area"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = rateText,
                onValueChange = {
                    rateText = filterDecimal(it)
                    validationError = null
                },
                label = { Text(S.voiceRatePerUnitLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("voice_work_rate"),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Live Total Summary Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = S.voiceCalculatedTotalLabel,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "₹${formatCurrency(calculatedTotal)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Mandatory Work Date Row (clickable DatePicker)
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
                .clickable { showDatePicker = true }
                .testTag("voice_work_date_picker_row")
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
                        contentDescription = S.voiceWorkDateLabel,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = S.voiceWorkDateLabel,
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

        // Optional Tractor Selector if more than 1 tractor
        if (tractors.size > 1) {
            val selectedTractorName = tractors.find { it.id == selectedTractorId }?.name
                ?: tractors.firstOrNull()?.name.orEmpty()
            ExposedDropdownMenuBox(
                expanded = tractorMenuExpanded,
                onExpandedChange = { tractorMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedTractorName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(S.tractorLabel) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tractorMenuExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = tractorMenuExpanded,
                    onDismissRequest = { tractorMenuExpanded = false }
                ) {
                    tractors.forEach { tr ->
                        DropdownMenuItem(
                            text = { Text(tr.name) },
                            onClick = {
                                selectedTractorId = tr.id
                                tractorMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(S.notes) },
            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("voice_work_notes"),
            shape = RoundedCornerShape(12.dp)
        )

        if (validationError != null) {
            ValidationErrorBanner(validationError!!)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                modifier = Modifier
                    .weight(0.95f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_work_speak_again_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(S.voiceSpeakAgain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = {
                    val candidateDraft = draft.copy(
                        farmerName = farmerName.trim(),
                        matchedFarmerId = if (isNewFarmer) null else matchedFarmerId,
                        farmerVillage = farmerVillage.trim(),
                        farmerPhone = farmerPhone.trim(),
                        isNewFarmer = isNewFarmer,
                        workType = workType,
                        area = parsedArea,
                        rate = parsedRate,
                        tractorId = selectedTractorId,
                        notes = notes.trim(),
                        date = selectedDateMillis
                    )
                    when (val check = VoiceRecordValidator.validateWorkForSave(candidateDraft, currentLanguage)) {
                        is VoiceValidationResult.Invalid -> {
                            validationError = check.errorMessage
                        }
                        is VoiceValidationResult.Valid -> {
                            onSave(candidateDraft)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1.45f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("voice_work_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isNewFarmer) S.voiceCreateFarmerAndSaveWorkBtn else S.voiceSaveWorkBtn,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatNumberClean(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        value.toString()
    }
}
