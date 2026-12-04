package com.example.ui.components

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.services.ai.VoiceEntryUiState
import com.example.services.ai.VoiceSuggestionEngine
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.AppLanguage
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceEntryBottomSheet(
    viewModel: AppViewModel,
    onRequestMicPermission: () -> Unit,
    onOpenManualAdd: () -> Unit
) {
    val uiState by viewModel.voiceUiState.collectAsState()
    if (uiState is VoiceEntryUiState.Idle) return

    val context = LocalContext.current
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val farmersWithStats by viewModel.farmersWithStats.collectAsState()
    val tractors by viewModel.rawTractors.collectAsState(initial = emptyList())
    val userTools by viewModel.userTools.collectAsState()
    val workEntries by viewModel.rawWorkEntries.collectAsState(initial = emptyList())
    val expenses by viewModel.rawExpenses.collectAsState(initial = emptyList())
    val dashboardStats by viewModel.dashboardStats.collectAsState()
    val preferredVoiceLanguageStyle by viewModel.preferredVoiceLanguageStyle.collectAsState()

    val existingFarmers = remember(farmersWithStats) {
        farmersWithStats.map { it.farmer }.filter { !it.isDeleted }
    }
    val activeTractors = remember(tractors) {
        tractors.filter { !it.isDeleted }
    }
    val smartSuggestions = remember(
        userTools,
        farmersWithStats,
        workEntries,
        expenses,
        dashboardStats,
        currentLanguage,
        preferredVoiceLanguageStyle
    ) {
        VoiceSuggestionEngine.buildSuggestions(
            userTools = userTools,
            farmers = farmersWithStats,
            workEntries = workEntries,
            expenses = expenses,
            stats = dashboardStats,
            appLanguage = currentLanguage,
            preferredStyle = preferredVoiceLanguageStyle
        )
    }

    var listenRestartKey by remember { mutableIntStateOf(0) }
    var showTypeFallback by remember { mutableStateOf(false) }
    var manualCommandText by remember { mutableStateOf("") }

    val resolvedSpeechLocale = remember(currentLanguage) {
        if (currentLanguage == AppLanguage.HINDI) "hi-IN" else "en-IN"
    }

    val isListening = uiState is VoiceEntryUiState.Listening
    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    // Manage native Android SpeechRecognizer lifecycle cleanly while in Listening state
    DisposableEffect(isListening, resolvedSpeechLocale, listenRestartKey) {
        if (!isListening) {
            onDispose { }
        } else if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            viewModel.setVoiceError(S.voiceErrorMicUnavailable)
            onDispose { }
        } else {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            activeRecognizer = recognizer
            var latestPartial = ""
            var deliveredResult = false

            val listener = object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    viewModel.updateVoiceListening(latestPartial, 0.15f)
                }

                override fun onBeginningOfSpeech() {
                    viewModel.updateVoiceListening(latestPartial, 0.35f)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    viewModel.updateVoiceListening(latestPartial, normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    viewModel.updateVoiceListening(latestPartial, 0.05f)
                }

                override fun onError(error: Int) {
                    if (deliveredResult) return
                    if (latestPartial.isNotBlank() &&
                        (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)
                    ) {
                        deliveredResult = true
                        viewModel.parseVoiceCommand(latestPartial)
                        return
                    }
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> S.voiceErrorNoSpeech
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> S.voiceOfflineDesc
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> S.voicePermissionDesc
                        else -> S.voiceErrorGeneric
                    }
                    viewModel.setVoiceError(message, latestPartial)
                }

                override fun onResults(results: Bundle?) {
                    if (deliveredResult) return
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val finalText = matches?.firstOrNull().orEmpty().ifBlank { latestPartial }
                    deliveredResult = true
                    if (finalText.isNotBlank()) {
                        viewModel.parseVoiceCommand(finalText)
                    } else {
                        viewModel.setVoiceError(S.voiceErrorNoSpeech)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        latestPartial = text
                        val currentRms = (viewModel.voiceUiState.value as? VoiceEntryUiState.Listening)?.rmsLevel ?: 0.4f
                        viewModel.updateVoiceListening(text, currentRms)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            }

            recognizer.setRecognitionListener(listener)

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolvedSpeechLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, resolvedSpeechLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            }

            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                viewModel.setVoiceError(e.localizedMessage ?: S.voiceErrorMicUnavailable)
            }

            onDispose {
                activeRecognizer = null
                try {
                    recognizer.cancel()
                    recognizer.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            showTypeFallback = false
            viewModel.dismissVoiceEntry()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("voice_entry_bottom_sheet")
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = S.voiceEntryTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            showTypeFallback = false
                            viewModel.dismissVoiceEntry()
                        },
                        modifier = Modifier.testTag("voice_sheet_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = S.cancel
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = uiState,
                    contentKey = { it::class },
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "voice_state_content"
                ) { state ->
                    when (state) {
                        is VoiceEntryUiState.OfflineNotice -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = S.voiceOfflineTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = S.voiceOfflineDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = {
                                        viewModel.dismissVoiceEntry()
                                        onOpenManualAdd()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("voice_open_manual_add_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(S.voiceOpenManualAdd, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        is VoiceEntryUiState.PermissionDenied -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MicOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = S.voicePermissionTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = S.voicePermissionDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRequestMicPermission,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("voice_grant_permission_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(S.voiceGrantPermission, fontWeight = FontWeight.Bold)
                                }

                                TypeCommandFallbackBlock(
                                    text = manualCommandText,
                                    onTextChange = { manualCommandText = it },
                                    onSubmit = { viewModel.parseVoiceCommand(manualCommandText) }
                                )
                            }
                        }

                        is VoiceEntryUiState.Listening -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Audio-reactive listening bars animation
                                VoiceListeningBars(
                                    rmsLevel = state.rmsLevel,
                                    isActive = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = S.voiceListening,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                // Live streaming transcript box
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 60.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (state.partialText.isNotBlank()) {
                                                "\"${state.partialText}\""
                                            } else {
                                                S.voiceTapToSpeak
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (state.partialText.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                                            fontStyle = if (state.partialText.isNotBlank()) FontStyle.Italic else FontStyle.Normal,
                                            color = if (state.partialText.isNotBlank()) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                // Done / Stop Listening Action
                                Button(
                                    onClick = {
                                        try {
                                            activeRecognizer?.stopListening()
                                        } catch (_: Exception) {
                                        }
                                        if (state.partialText.isNotBlank()) {
                                            viewModel.parseVoiceCommand(state.partialText)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("voice_stop_listening_btn"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(S.voiceTapToStop, fontWeight = FontWeight.Bold)
                                }

                                // Context-aware suggestions adapted to user's Tools, Farmers, & spoken language
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = S.voiceSmartSuggestionsTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    smartSuggestions.forEach { suggestion ->
                                        ExampleVoiceChip(
                                            text = "\"$suggestion\"",
                                            onClick = {
                                                viewModel.parseVoiceCommand(suggestion)
                                            }
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = { showTypeFallback = !showTypeFallback },
                                    modifier = Modifier.testTag("voice_toggle_type_fallback")
                                ) {
                                    Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(S.voiceTypeInstead, fontSize = 13.sp)
                                }

                                if (showTypeFallback) {
                                    TypeCommandFallbackBlock(
                                        text = manualCommandText,
                                        onTextChange = { manualCommandText = it },
                                        onSubmit = { viewModel.parseVoiceCommand(manualCommandText) }
                                    )
                                }
                            }
                        }

                        is VoiceEntryUiState.Analyzing -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(48.dp).testTag("voice_analyzing_spinner"),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 4.dp
                                )
                                Text(
                                    text = S.voiceAnalyzing,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "\"${state.transcript}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        is VoiceEntryUiState.PreviewFarmer -> {
                            VoiceFarmerPreviewCard(
                                draft = state.draft,
                                originalTranscript = state.originalTranscript,
                                externalValidationError = state.validationError,
                                onSave = { name, village, phone, notes ->
                                    viewModel.confirmVoiceFarmer(name, village, phone, notes) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                }
                            )
                        }

                        is VoiceEntryUiState.PreviewUpdateFarmer -> {
                            VoiceUpdateFarmerPreviewCard(
                                draft = state.draft,
                                originalTranscript = state.originalTranscript,
                                externalValidationError = state.validationError,
                                onSave = { editedDraft ->
                                    viewModel.confirmVoiceUpdateFarmer(editedDraft) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                }
                            )
                        }

                        is VoiceEntryUiState.PreviewWork -> {
                            VoiceWorkPreviewCard(
                                draft = state.draft,
                                originalTranscript = state.originalTranscript,
                                existingFarmers = existingFarmers,
                                tractors = activeTractors,
                                userTools = userTools,
                                externalValidationError = state.validationError,
                                onSave = { editedDraft ->
                                    viewModel.confirmVoiceWork(editedDraft) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                }
                            )
                        }

                        is VoiceEntryUiState.PreviewPayment -> {
                            VoicePaymentPreviewCard(
                                draft = state.draft,
                                originalTranscript = state.originalTranscript,
                                existingFarmers = existingFarmers,
                                externalValidationError = state.validationError,
                                onSave = { editedDraft ->
                                    viewModel.confirmVoicePayment(editedDraft) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                }
                            )
                        }

                        is VoiceEntryUiState.PreviewExpense -> {
                            VoiceExpensePreviewCard(
                                draft = state.draft,
                                originalTranscript = state.originalTranscript,
                                externalValidationError = state.validationError,
                                onSave = { editedDraft ->
                                    viewModel.confirmVoiceExpense(editedDraft) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                }
                            )
                        }

                        is VoiceEntryUiState.PreviewTool -> {
                            VoiceToolPreviewCard(
                                draft = state.draft,
                                originalTranscript = state.originalTranscript,
                                existingTools = userTools,
                                externalValidationError = state.validationError,
                                onSave = { editedDraft ->
                                    viewModel.confirmVoiceTool(editedDraft) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                }
                            )
                        }

                        is VoiceEntryUiState.AssistantReply -> {
                            VoiceAssistantReplyCard(
                                title = state.title,
                                answer = state.answer,
                                originalTranscript = state.originalTranscript,
                                suggestedFollowUps = state.suggestedFollowUps,
                                onFollowUpClick = { followUp ->
                                    viewModel.parseVoiceCommand(followUp)
                                },
                                onSpeakAgain = {
                                    listenRestartKey++
                                    viewModel.startVoiceListeningState()
                                },
                                onDone = {
                                    showTypeFallback = false
                                    viewModel.dismissVoiceEntry()
                                }
                            )
                        }

                        is VoiceEntryUiState.Saving -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(44.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = S.updating,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        is VoiceEntryUiState.Error -> {
                            var editableRetryText by remember(state.transcript) {
                                mutableStateOf(state.transcript)
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = editableRetryText,
                                    onValueChange = { editableRetryText = it },
                                    label = { Text(S.voiceEditAndRetry) },
                                    placeholder = { Text(S.voiceTypeCommandHint, fontSize = 12.sp) },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    modifier = Modifier.fillMaxWidth().testTag("voice_error_edit_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    maxLines = 3
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            listenRestartKey++
                                            viewModel.startVoiceListeningState()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("voice_error_retry_mic_btn"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(S.voiceSpeakAgain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    Button(
                                        onClick = { viewModel.parseVoiceCommand(editableRetryText) },
                                        enabled = editableRetryText.isNotBlank(),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("voice_error_parse_btn"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            S.voiceParseCommand,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        is VoiceEntryUiState.Idle -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ExampleVoiceChip(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TypeCommandFallbackBlock(
    text: String,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val S = LocalAppStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text(S.voiceTypeInstead) },
            placeholder = { Text(S.voiceTypeCommandHint, fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth().testTag("voice_manual_text_input"),
            shape = RoundedCornerShape(12.dp),
            maxLines = 3
        )
        Button(
            onClick = onSubmit,
            enabled = text.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("voice_manual_parse_btn"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(S.voiceParseCommand, fontWeight = FontWeight.Bold)
        }
    }
}
