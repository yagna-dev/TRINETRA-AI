package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.background.GuardianSmsSender
import com.example.data.GuardianConfig
import com.example.ui.theme.TrinetraThemeExtras

@Composable
fun FamilyGuardianScreen(
    config: GuardianConfig,
    sendSmsGranted: Boolean,
    lastFallbackPhone: String?,
    lastFallbackBody: String?,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSaveConfig: (userName: String, phoneDigits: String) -> Unit,
    onRequestSendSmsPermission: () -> Unit,
    onSendTestAlert: () -> Unit,
    onOpenFallbackSms: (phone: String, body: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var nameInput by rememberSaveable(config.userName) { mutableStateOf(config.userName) }
    var phoneInput by rememberSaveable(config.phoneDigits10) { mutableStateOf(config.phoneDigits10) }
    var showPermissionRationale by rememberSaveable { mutableStateOf(false) }
    var cachedFallbackPhone by rememberSaveable { mutableStateOf<String?>(null) }
    var cachedFallbackBody by rememberSaveable { mutableStateOf<String?>(null) }

    if (!lastFallbackPhone.isNullOrBlank() && !lastFallbackBody.isNullOrBlank()) {
        cachedFallbackPhone = lastFallbackPhone
        cachedFallbackBody = lastFallbackBody
    }

    val cleanPhone = phoneInput.filter { it.isDigit() }.take(10)
    val isPhoneValid = cleanPhone.length == 10
    val hasUnsavedChanges = nameInput.trim() != config.userName.trim() || cleanPhone != config.phoneDigits10

    val previewText = GuardianSmsSender.buildAlertMessage(
        userName = nameInput.ifBlank { "Amma" },
        scamCategory = "UPI / Bank KYC",
        riskScore = 92
    )

    val activeColor = if (config.isReadyForAlerts && sendSmsGranted) {
        TrinetraThemeExtras.colors.safe
    } else if (config.enabled) {
        TrinetraThemeExtras.colors.suspicious
    } else {
        TrinetraThemeExtras.colors.shieldInactive
    }

    val fallbackPhone = cachedFallbackPhone ?: if (isPhoneValid) "+91$cleanPhone" else ""
    val fallbackBody = cachedFallbackBody ?: GuardianSmsSender.buildTestMessage(nameInput.ifBlank { "Your family member" })

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("guardian_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Shield",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.title_family_guardian),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Trusted Contact Alert",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(activeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                    )
                    Text(
                        text = if (config.enabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = activeColor
                    )
                }
            }

            // Intro Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FamilyRestroom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.subtitle_family_guardian),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Toggle Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.guardian_toggle_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.guardian_toggle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && !sendSmsGranted) {
                                onToggleEnabled(true)
                                showPermissionRationale = true
                            } else {
                                onToggleEnabled(wantEnabled)
                            }
                        },
                        modifier = Modifier.testTag("guardian_alerts_switch")
                    )
                }
            }

            // SEND_SMS Permission Status Row
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (sendSmsGranted) {
                        TrinetraThemeExtras.colors.safe.copy(alpha = 0.4f)
                    } else {
                        TrinetraThemeExtras.colors.suspicious.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = if (sendSmsGranted) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (sendSmsGranted) {
                            TrinetraThemeExtras.colors.safe
                        } else {
                            TrinetraThemeExtras.colors.suspicious
                        },
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (sendSmsGranted) "Auto SMS Ready" else "SEND_SMS Permission Needed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (sendSmsGranted) {
                                "Guardian alerts will send quietly in the background."
                            } else {
                                "Allow SMS to auto-alert, or use the pre-filled SMS button."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!sendSmsGranted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { showPermissionRationale = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("guardian_grant_sms_button")
                        ) {
                            Text(stringResource(R.string.action_allow_sms))
                        }
                    }
                }
            }

            // Trusted Contact Form Card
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
                    Text(
                        text = "TRUSTED CONTACT DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("User Name / Relation") },
                        placeholder = { Text("e.g., Amma, Dad, or Child") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guardian_name_input")
                    )

                    OutlinedTextField(
                        value = cleanPhone,
                        onValueChange = { raw ->
                            phoneInput = raw.filter { it.isDigit() }.take(10)
                        },
                        label = { Text("Trusted Contact Phone Number") },
                        placeholder = { Text("10-digit mobile number") },
                        prefix = {
                            Text(
                                text = "+91 ",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null
                            )
                        },
                        supportingText = {
                            Text(
                                text = if (cleanPhone.isEmpty() || isPhoneValid) {
                                    "Alerts will be sent to +91 ${cleanPhone.ifEmpty { "XXXXXXXXXX" }}"
                                } else {
                                    "Enter all 10 digits (${cleanPhone.length}/10)"
                                }
                            )
                        },
                        isError = cleanPhone.isNotEmpty() && !isPhoneValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guardian_phone_input")
                    )

                    Button(
                        onClick = { onSaveConfig(nameInput, cleanPhone) },
                        enabled = isPhoneValid || cleanPhone.isEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("guardian_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (hasUnsavedChanges) {
                                stringResource(R.string.action_save_contact)
                            } else {
                                "Contact Saved"
                            }
                        )
                    }
                }
            }

            // Live SMS Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ALERT SMS PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Test & Fallback Buttons
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = {
                        if (hasUnsavedChanges && isPhoneValid) {
                            onSaveConfig(nameInput, cleanPhone)
                        }
                        onSendTestAlert()
                    },
                    enabled = isPhoneValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("guardian_send_test_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_send_test_alert))
                }

                AnimatedVisibility(visible = !sendSmsGranted || lastFallbackPhone != null) {
                    OutlinedButton(
                        onClick = { onOpenFallbackSms(fallbackPhone, fallbackBody) },
                        enabled = fallbackPhone.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("guardian_open_sms_fallback_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_open_sms_app))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPermissionRationale = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.FamilyRestroom,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.guardian_perm_rationale_title)) },
            text = { Text(stringResource(R.string.guardian_perm_rationale_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionRationale = false
                        onRequestSendSmsPermission()
                    },
                    modifier = Modifier.testTag("guardian_rationale_allow_button")
                ) {
                    Text(stringResource(R.string.action_allow_sms))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPermissionRationale = false }
                ) {
                    Text("Not Now")
                }
            }
        )
    }
}
