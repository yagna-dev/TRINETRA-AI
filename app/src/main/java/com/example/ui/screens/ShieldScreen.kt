package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ScamVerdict
import com.example.data.CaptureStatus
import com.example.data.ThreatRecord
import com.example.ui.ShieldDashboardState
import com.example.ui.components.ImageScanCard
import com.example.ui.components.PermissionStatusRow
import com.example.ui.components.ShieldOrbButton
import com.example.ui.components.StatMetricCard
import com.example.ui.components.formatThreatTime
import com.example.ui.components.verdictAccentColor
import com.example.ui.components.verdictContainerColor
import com.example.ui.components.verdictIcon
import com.example.ui.theme.TrinetraThemeExtras

@Composable
fun ShieldScreen(
    state: ShieldDashboardState,
    captureStatus: CaptureStatus,
    isTestingAlert: Boolean,
    isScanningImage: Boolean,
    isGuardianActive: Boolean,
    userInitial: String,
    imageScanError: String?,
    onToggleShield: () -> Unit,
    onTestAlertSound: () -> Unit,
    onOpenGuardian: () -> Unit,
    onOpenAccount: () -> Unit,
    onUploadScreenshot: () -> Unit,
    onCapturePhoto: () -> Unit,
    onDismissImageError: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenThreat: (ThreatRecord) -> Unit,
    onViewAllLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent = if (state.isShieldActive) {
        TrinetraThemeExtras.colors.glowTeal
    } else {
        TrinetraThemeExtras.colors.shieldInactive
    }
    val latestAlert = state.allThreats.firstOrNull { it.scamVerdict != ScamVerdict.SAFE }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Top Brand Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_trinetra_foreground_1798009991975),
                    contentDescription = "Trinetra AI Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(activeAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(activeAccent)
                            )
                            Text(
                                text = if (state.isShieldActive) "LIVE" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = activeAccent
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Family Guardian Quick Access Button
                IconButton(
                    onClick = onOpenGuardian,
                    modifier = Modifier.testTag("open_family_guardian_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Filled.FamilyRestroom,
                            contentDescription = stringResource(R.string.title_family_guardian),
                            tint = if (isGuardianActive) {
                                TrinetraThemeExtras.colors.safe
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(24.dp)
                        )
                        if (isGuardianActive) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TrinetraThemeExtras.colors.safe)
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
                // Account & Cloud Sync Button
                IconButton(
                    onClick = onOpenAccount,
                    modifier = Modifier.testTag("open_account_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = userInitial,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Central Glowing Toggle Orb
            ShieldOrbButton(
                isActive = state.isShieldActive,
                onToggle = onToggleShield
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (state.isShieldActive) {
                    stringResource(R.string.shield_status_active)
                } else {
                    stringResource(R.string.shield_status_disabled)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (state.isShieldActive) {
                    stringResource(R.string.shield_hint_active)
                } else {
                    stringResource(R.string.shield_hint_disabled)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Compact Stats Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatMetricCard(
                    label = stringResource(R.string.stat_messages_scanned),
                    value = state.messagesScanned.toString(),
                    icon = Icons.Outlined.RemoveRedEye,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    label = stringResource(R.string.stat_threats_blocked),
                    value = state.threatsBlocked.toString(),
                    icon = Icons.Filled.Shield,
                    accentColor = if (state.threatsBlocked > 0) {
                        TrinetraThemeExtras.colors.highRisk
                    } else {
                        TrinetraThemeExtras.colors.safe
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Screenshot / Photo Scam Scanner
            ImageScanCard(
                isScanning = isScanningImage,
                errorMessage = imageScanError,
                onUploadScreenshot = onUploadScreenshot,
                onCapturePhoto = onCapturePhoto,
                onDismissError = onDismissImageError,
                compact = true
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Permission Status Section + Test Alert Sound Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Text(
                    text = "PROTECTION SENSORS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val highRiskColor = TrinetraThemeExtras.colors.highRisk
                OutlinedButton(
                    onClick = onTestAlertSound,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isTestingAlert) highRiskColor else MaterialTheme.colorScheme.outline
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isTestingAlert) {
                            TrinetraThemeExtras.colors.highRiskContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        contentColor = if (isTestingAlert) {
                            TrinetraThemeExtras.colors.onHighRiskContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("test_alert_sound_button")
                ) {
                    Icon(
                        imageVector = if (isTestingAlert) Icons.Filled.StopCircle else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (isTestingAlert) highRiskColor else TrinetraThemeExtras.colors.suspicious,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTestingAlert) {
                            stringResource(R.string.action_stop_alert_sound)
                        } else {
                            stringResource(R.string.action_test_alert_sound)
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionStatusRow(
                    title = stringResource(R.string.perm_sms_title),
                    description = stringResource(R.string.perm_sms_desc),
                    icon = Icons.Filled.Sms,
                    isGranted = state.permissions.smsGranted,
                    onEnableClick = onRequestSmsPermission,
                    testTag = "enable_sms_button"
                )
                PermissionStatusRow(
                    title = stringResource(R.string.perm_notif_access_title),
                    description = stringResource(R.string.perm_notif_access_desc),
                    icon = Icons.Filled.NotificationsActive,
                    isGranted = state.permissions.notificationAccessGranted,
                    onEnableClick = onOpenNotificationAccess,
                    testTag = "enable_notification_access_button"
                )
                if (!state.permissions.postNotificationsGranted) {
                    PermissionStatusRow(
                        title = stringResource(R.string.perm_post_notif_title),
                        description = stringResource(R.string.perm_post_notif_desc),
                        icon = Icons.Filled.NotificationsNone,
                        isGranted = false,
                        onEnableClick = onRequestPostNotifications,
                        testTag = "enable_post_notifications_button"
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Background Capture Debug Status & Last-Captured Timestamp
            val listenerOk = captureStatus.isListenerConnected || state.permissions.notificationAccessGranted
            val statusDotColor = if (listenerOk || state.permissions.smsGranted) {
                TrinetraThemeExtras.colors.safe
            } else {
                TrinetraThemeExtras.colors.suspicious
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("capture_status_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = "CAPTURE STATUS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (captureStatus.isListenerConnected) {
                                "Listener Active"
                            } else if (state.permissions.notificationAccessGranted) {
                                "Access Granted"
                            } else {
                                "Access Missing"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (listenerOk) {
                                TrinetraThemeExtras.colors.safe
                            } else {
                                TrinetraThemeExtras.colors.suspicious
                            }
                        )
                    }
                    if (captureStatus.lastTimestamp > 0L) {
                        Text(
                            text = "Last: ${captureStatus.lastSource} • ${captureStatus.lastSender} • ${formatThreatTime(captureStatus.lastTimestamp)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = captureStatus.lastStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Recent Flagged Alert Banner (if any threats were caught)
            AnimatedVisibility(visible = latestAlert != null) {
                latestAlert?.let { alert ->
                    val accent = verdictAccentColor(alert.scamVerdict)
                    val container = verdictContainerColor(alert.scamVerdict)
                    Column {
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "LATEST FLAGGED ALERT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "View All",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onViewAllLogs)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = container,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenThreat(alert) }
                                .testTag("latest_alert_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = verdictIcon(alert.scamVerdict),
                                    contentDescription = alert.scamVerdict.label,
                                    tint = accent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${alert.scamCategory} • ${alert.riskScore}/100",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = alert.messageText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Inspect threat",
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
