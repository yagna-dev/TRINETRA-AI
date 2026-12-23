package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ScamVerdict
import com.example.data.ThreatRecord
import com.example.ui.theme.TrinetraThemeExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun verdictAccentColor(verdict: ScamVerdict): Color = when (verdict) {
    ScamVerdict.HIGH_RISK -> TrinetraThemeExtras.colors.highRisk
    ScamVerdict.SUSPICIOUS -> TrinetraThemeExtras.colors.suspicious
    ScamVerdict.SAFE -> TrinetraThemeExtras.colors.safe
}

@Composable
fun verdictContainerColor(verdict: ScamVerdict): Color = when (verdict) {
    ScamVerdict.HIGH_RISK -> TrinetraThemeExtras.colors.highRiskContainer
    ScamVerdict.SUSPICIOUS -> TrinetraThemeExtras.colors.suspiciousContainer
    ScamVerdict.SAFE -> TrinetraThemeExtras.colors.safeContainer
}

@Composable
fun verdictOnContainerColor(verdict: ScamVerdict): Color = when (verdict) {
    ScamVerdict.HIGH_RISK -> TrinetraThemeExtras.colors.onHighRiskContainer
    ScamVerdict.SUSPICIOUS -> TrinetraThemeExtras.colors.onSuspiciousContainer
    ScamVerdict.SAFE -> TrinetraThemeExtras.colors.onSafeContainer
}

fun verdictIcon(verdict: ScamVerdict): ImageVector = when (verdict) {
    ScamVerdict.HIGH_RISK -> Icons.Filled.GppBad
    ScamVerdict.SUSPICIOUS -> Icons.Filled.GppMaybe
    ScamVerdict.SAFE -> Icons.Filled.GppGood
}

fun formatThreatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM • hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@Composable
fun ShieldOrbButton(
    isActive: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = TrinetraThemeExtras.colors.glowTeal
    val inactiveColor = TrinetraThemeExtras.colors.shieldInactive
    val primaryAccent by animateColorAsState(
        targetValue = if (isActive) activeColor else inactiveColor,
        animationSpec = tween(400),
        label = "shield_accent"
    )
    val orbScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.96f,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "orb_scale"
    )

    val infinite = rememberInfiniteTransition(label = "radar_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )

    val toggleDescription = if (isActive) {
        "Auto-Protect Shield is active. Tap to pause protection."
    } else {
        "Auto-Protect Shield is paused. Tap to activate protection."
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(236.dp)
            .semantics { contentDescription = toggleDescription }
            .testTag("shield_toggle_button")
    ) {
        // Ambient radar rings drawn on Canvas
        Canvas(modifier = Modifier.size(236.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f

            if (isActive) {
                val r1 = maxRadius * (0.62f + 0.36f * pulse)
                val alpha1 = (1f - pulse) * 0.35f
                drawCircle(
                    color = primaryAccent.copy(alpha = alpha1),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                val p2 = (pulse + 0.5f) % 1f
                val r2 = maxRadius * (0.62f + 0.36f * p2)
                val alpha2 = (1f - p2) * 0.25f
                drawCircle(
                    color = primaryAccent.copy(alpha = alpha2),
                    radius = r2,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Soft glowing backdrop
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.24f),
                            primaryAccent.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius * 0.96f
                    ),
                    radius = maxRadius * 0.96f,
                    center = center
                )
            }

            // Outer precision ring
            drawCircle(
                color = primaryAccent.copy(alpha = if (isActive) 0.45f else 0.25f),
                radius = maxRadius * 0.72f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Rotating scan arc when active
            if (isActive) {
                drawArc(
                    color = primaryAccent,
                    startAngle = sweepAngle,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(center.x - maxRadius * 0.72f, center.y - maxRadius * 0.72f),
                    size = androidx.compose.ui.geometry.Size(maxRadius * 1.44f, maxRadius * 1.44f),
                    style = Stroke(width = 3.5.dp.toPx())
                )
            }
        }

        // Tactile circular core button
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = if (isActive) 6.dp else 1.dp,
            border = BorderStroke(
                width = 2.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = if (isActive) 0.9f else 0.35f),
                        primaryAccent.copy(alpha = if (isActive) 0.25f else 0.12f)
                    )
                )
            ),
            modifier = Modifier
                .size(148.dp)
                .scale(orbScale)
                .clip(CircleShape)
                .clickable(role = Role.Switch, onClick = onToggle)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_trinetra_foreground_1798009991975),
                        contentDescription = "Trinetra AI Eye Shield Logo",
                        contentScale = ContentScale.Crop,
                        alpha = if (isActive) 1f else 0.42f,
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isActive) "ON" else "OFF",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PermissionStatusRow(
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    onEnableClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val safeColor = TrinetraThemeExtras.colors.safe
    val safeContainer = TrinetraThemeExtras.colors.safeContainer
    val onSafeContainer = TrinetraThemeExtras.colors.onSafeContainer

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (isGranted) safeColor.copy(alpha = 0.35f) else TrinetraThemeExtras.colors.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isGranted) safeContainer else MaterialTheme.colorScheme.surfaceContainer
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) onSafeContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (isGranted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(safeContainer)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "$title active",
                        tint = safeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_active),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSafeContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onEnableClick,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(testTag)
                ) {
                    Text(
                        text = stringResource(R.string.action_enable),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun HighlightedMessageText(
    messageText: String,
    flaggedPhrases: List<String>,
    verdict: ScamVerdict,
    modifier: Modifier = Modifier
) {
    val highlightBg = when (verdict) {
        ScamVerdict.HIGH_RISK -> TrinetraThemeExtras.colors.highRiskContainer
        ScamVerdict.SUSPICIOUS -> TrinetraThemeExtras.colors.suspiciousContainer
        ScamVerdict.SAFE -> Color.Transparent
    }
    val highlightFg = when (verdict) {
        ScamVerdict.HIGH_RISK -> TrinetraThemeExtras.colors.onHighRiskContainer
        ScamVerdict.SUSPICIOUS -> TrinetraThemeExtras.colors.onSuspiciousContainer
        ScamVerdict.SAFE -> MaterialTheme.colorScheme.onSurface
    }

    val annotated = buildAnnotatedString {
        append(messageText)
        if (verdict != ScamVerdict.SAFE) {
            flaggedPhrases.filter { it.isNotBlank() }.forEach { phrase ->
                var startIndex = 0
                while (startIndex < messageText.length) {
                    val matchIndex = messageText.indexOf(phrase, startIndex = startIndex, ignoreCase = true)
                    if (matchIndex < 0) break
                    addStyle(
                        style = SpanStyle(
                            background = highlightBg,
                            color = highlightFg,
                            fontWeight = FontWeight.Bold
                        ),
                        start = matchIndex,
                        end = matchIndex + phrase.length
                    )
                    startIndex = matchIndex + phrase.length
                }
            }
        }
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThreatDetailSheet(
    record: ThreatRecord,
    isSpeaking: Boolean,
    activeUtteranceText: String?,
    voiceStatusMessage: String?,
    onSpeakTelugu: (String) -> Unit,
    onReport1930: () -> Unit,
    onDismissAlert: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val verdict = record.scamVerdict
    val accent = verdictAccentColor(verdict)
    val container = verdictContainerColor(verdict)
    val onContainer = verdictOnContainerColor(verdict)
    val phrases = record.flaggedPhrases
    val isSpeakingThis = isSpeaking && activeUtteranceText == record.explanationTelugu.trim()

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Verdict Banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = container,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = verdictIcon(verdict),
                            contentDescription = verdict.label,
                            tint = accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = verdict.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = onContainer
                        )
                        Text(
                            text = "${record.scamCategory} • ${record.threatSource.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = onContainer.copy(alpha = 0.85f)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${record.riskScore}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = accent
                        )
                        Text(
                            text = "RISK/100",
                            style = MaterialTheme.typography.labelSmall,
                            color = onContainer.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            // Risk gauge bar
            LinearProgressIndicator(
                progress = { (record.riskScore / 100f).coerceIn(0f, 1f) },
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            // Sender & timestamp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = record.sender,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = formatThreatTime(record.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Original message with highlighted phrases
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "INTERCEPTED MESSAGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HighlightedMessageText(
                        messageText = record.messageText,
                        flaggedPhrases = phrases,
                        verdict = verdict
                    )
                }
            }

            // Flagged Trigger Phrases
            if (phrases.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "FLAGGED TRIGGER WORDS",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        phrases.forEach { phrase ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(container)
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = phrase,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onContainer
                                )
                            }
                        }
                    }
                }
            }

            // Telugu Explanation + Listen in Telugu button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "తెలుగులో వివరణ (TELUGU EXPLANATION)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = record.explanationTelugu.ifBlank { "వివరణ అందుబాటులో లేదు." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilledTonalButton(
                        onClick = { onSpeakTelugu(record.explanationTelugu) },
                        enabled = record.explanationTelugu.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("listen_telugu_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeakingThis) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSpeakingThis) {
                                stringResource(R.string.action_stop_voice)
                            } else {
                                stringResource(R.string.action_listen_telugu)
                            }
                        )
                    }
                    if (!voiceStatusMessage.isNullOrBlank()) {
                        Text(
                            text = voiceStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TrinetraThemeExtras.colors.suspicious
                        )
                    }
                }
            }

            // English Explanation
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, TrinetraThemeExtras.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ENGLISH EXPLANATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = record.explanationEnglish.ifBlank { "No additional explanation provided." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action Buttons: Report 1930, Dismiss, Delete
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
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
                            .testTag("report_1930_button")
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
                OutlinedButton(
                    onClick = onDismissAlert,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("dismiss_alert_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_dismiss))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_threat_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
