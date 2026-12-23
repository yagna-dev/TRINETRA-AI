package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ScamVerdict
import com.example.data.ThreatRecord
import com.example.ui.ManualScanState
import com.example.ui.components.HighlightedMessageText
import com.example.ui.components.ImageScanCard
import com.example.ui.components.verdictAccentColor
import com.example.ui.components.verdictContainerColor
import com.example.ui.components.verdictIcon
import com.example.ui.components.verdictOnContainerColor
import com.example.ui.theme.TrinetraThemeExtras

private data class SamplePrompt(
    val label: String,
    val sender: String,
    val body: String
)

private val SAMPLE_TEST_MESSAGES = listOf(
    SamplePrompt(
        label = "Tenglish KYC",
        sender = "VK-SBIINF",
        body = "URGENT: Mee SBI YONO account ee roju block avutundi. Ventane KYC update cheyandi: http://sbi-kyc-verify.top lekapothe Mee OTP share cheyandi."
    ),
    SamplePrompt(
        label = "Telugu Current Bill",
        sender = "+91 98480 00123",
        body = "హెచ్చరిక: ఈ రాత్రి 9:30 గంటలకు మీ కరెంట్ బిల్లు అప్‌డేట్ కానందున విద్యుత్ కనెక్షన్ కట్ చేయబడుతుంది. వెంటనే మా అధికారికి కాల్ చేయండి."
    ),
    SamplePrompt(
        label = "WhatsApp Job",
        sender = "+91 81234 56789",
        body = "Part-time WFH offer! Roju YouTube videos like chesi Rs.3,000-8,000 sampadinchandi. Join our Telegram task group now."
    ),
    SamplePrompt(
        label = "Safe Bank Alert",
        sender = "AD-HDFCBK",
        body = "Rs 450.00 debited from a/c **4821 on 22-12-26 via UPI to Swiggy. Not you? Call HDFC Bank official helpline."
    )
)

@Composable
fun ManualScanScreen(
    scanState: ManualScanState,
    isScanningImage: Boolean,
    imageScanError: String?,
    isSpeaking: Boolean,
    activeUtteranceText: String?,
    voiceStatusMessage: String?,
    onAnalyze: (sender: String, message: String) -> Unit,
    onUploadScreenshot: () -> Unit,
    onCapturePhoto: () -> Unit,
    onDismissImageError: () -> Unit,
    onReset: () -> Unit,
    onSpeakTelugu: (String) -> Unit,
    onReport1930: () -> Unit,
    modifier: Modifier = Modifier
) {
    var senderInput by rememberSaveable { mutableStateOf("") }
    var messageInput by rememberSaveable { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Quick Manual Scan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Paste any Telugu, Tenglish, or English SMS or WhatsApp text to check it with Gemini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Screenshot / Photo Multimodal Scanner Card
            ImageScanCard(
                isScanning = isScanningImage,
                errorMessage = imageScanError,
                onUploadScreenshot = onUploadScreenshot,
                onCapturePhoto = onCapturePhoto,
                onDismissError = onDismissImageError
            )

            // Input Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = senderInput,
                        onValueChange = { senderInput = it },
                        label = { Text("Sender (optional)") },
                        placeholder = { Text("e.g., +91 98480... or VK-SBIKYC") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_sender_input")
                    )

                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        label = { Text("Message Text") },
                        placeholder = { Text("Paste suspicious SMS or WhatsApp message here...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_message_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val clipped = clipboardManager.getText()?.text
                                if (!clipped.isNullOrBlank()) {
                                    messageInput = clipped
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("paste_clipboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Paste")
                        }
                        if (messageInput.isNotEmpty() || senderInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    senderInput = ""
                                    messageInput = ""
                                    onReset()
                                },
                                modifier = Modifier.testTag("clear_scan_inputs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Clear inputs",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Button(
                        onClick = { onAnalyze(senderInput, messageInput) },
                        enabled = scanState !is ManualScanState.Scanning && messageInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("analyze_message_button")
                    ) {
                        if (scanState is ManualScanState.Scanning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Analyzing Telugu/Tenglish context...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_analyze))
                        }
                    }
                }
            }

            // Quick Try Sample Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "TRY SAMPLE TEST MESSAGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    SAMPLE_TEST_MESSAGES.forEach { sample ->
                        AssistChip(
                            onClick = {
                                senderInput = sample.sender
                                messageInput = sample.body
                                onReset()
                            },
                            label = { Text(sample.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Error State
            AnimatedVisibility(visible = scanState is ManualScanState.Error) {
                val errorMessage = (scanState as? ManualScanState.Error)?.message.orEmpty()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_scan_error_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Scan error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Analysis Result Card
            AnimatedVisibility(visible = scanState is ManualScanState.Result) {
                val record = (scanState as? ManualScanState.Result)?.record
                record?.let {
                    ManualScanResultCard(
                        record = it,
                        isSpeaking = isSpeaking,
                        activeUtteranceText = activeUtteranceText,
                        voiceStatusMessage = voiceStatusMessage,
                        onSpeakTelugu = onSpeakTelugu,
                        onReport1930 = onReport1930,
                        onReset = onReset
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualScanResultCard(
    record: ThreatRecord,
    isSpeaking: Boolean,
    activeUtteranceText: String?,
    voiceStatusMessage: String?,
    onSpeakTelugu: (String) -> Unit,
    onReport1930: () -> Unit,
    onReset: () -> Unit
) {
    val verdict = record.scamVerdict
    val accent = verdictAccentColor(verdict)
    val container = verdictContainerColor(verdict)
    val onContainer = verdictOnContainerColor(verdict)
    val phrases = record.flaggedPhrases
    val isSpeakingThis = isSpeaking && activeUtteranceText == record.explanationTelugu.trim()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manual_scan_result_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(container)
                    .padding(14.dp)
            ) {
                Icon(
                    imageVector = verdictIcon(verdict),
                    contentDescription = verdict.label,
                    tint = accent,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = verdict.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = onContainer
                    )
                    Text(
                        text = record.scamCategory,
                        style = MaterialTheme.typography.bodySmall,
                        color = onContainer.copy(alpha = 0.85f)
                    )
                }
                Text(
                    text = "${record.riskScore}/100",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }

            HighlightedMessageText(
                messageText = record.messageText,
                flaggedPhrases = phrases,
                verdict = verdict
            )

            if (phrases.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    phrases.forEach { phrase ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(container)
                                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = phrase,
                                style = MaterialTheme.typography.labelSmall,
                                color = onContainer
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "తెలుగు వివరణ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = record.explanationTelugu,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = record.explanationEnglish,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!voiceStatusMessage.isNullOrBlank()) {
                Text(
                    text = voiceStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TrinetraThemeExtras.colors.suspicious
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = { onSpeakTelugu(record.explanationTelugu) },
                    enabled = record.explanationTelugu.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (isSpeakingThis) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSpeakingThis) "Stop" else "Listen TE")
                }

                if (verdict != ScamVerdict.SAFE) {
                    Button(
                        onClick = onReport1930,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrinetraThemeExtras.colors.highRisk,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_report_1930))
                    }
                }
            }

            TextButton(
                onClick = onReset,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Dismiss Result")
            }
        }
    }
}
