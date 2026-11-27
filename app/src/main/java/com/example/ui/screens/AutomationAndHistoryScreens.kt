package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.VideoFrameExtractor
import com.example.data.repository.AutomationExecutionReport
import com.example.model.AutomationConfig
import com.example.model.AutomationStatus
import com.example.model.PublishLog
import com.example.model.PublishLogStatus
import com.example.model.Reel
import com.example.model.ReelStatus
import com.example.scheduler.DailyAutomationScheduler
import com.example.ui.components.GlassCard
import com.example.ui.components.ReelStatusBadge
import com.example.ui.components.ReelThumbnailView
import com.example.ui.components.StatusPill
import com.example.ui.components.formatEpochDateTime
import com.example.ui.components.formatTimeHm
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary

@Composable
fun AutomationScreen(
    reels: List<Reel>,
    config: AutomationConfig,
    isBusy: Boolean,
    lastReport: AutomationExecutionReport?,
    frameExtractor: VideoFrameExtractor,
    onSetStatus: (AutomationStatus) -> Unit,
    onUpdateTime: (hour: Long, minute: Long) -> Unit,
    onRunCycleNow: () -> Unit
) {
    val queuedReels = remember(reels) {
        reels.filter { it.parsedStatus == ReelStatus.SCHEDULED || it.parsedStatus == ReelStatus.PENDING }
            .sortedWith(
                compareBy<Reel> { if (it.parsedStatus == ReelStatus.SCHEDULED) 0 else 1 }
                    .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            )
    }

    val presetTimes = listOf(
        9L to 0L,
        12L to 30L,
        18L to 30L,
        20L to 0L,
        21L to 30L
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Automation", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            text = "Selects 1 unused Reel daily, generates unique Gemini caption, and publishes without duplicates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    val status = config.parsedAutomationStatus
                    StatusPill(
                        text = status.label.uppercase(),
                        color = when (status) {
                            AutomationStatus.ACTIVE -> EmeraldSuccess
                            AutomationStatus.PAUSED -> AmberWarning
                            AutomationStatus.STOPPED -> CoralError
                        },
                        containerColor = when (status) {
                            AutomationStatus.ACTIVE -> EmeraldContainer
                            AutomationStatus.PAUSED -> AmberContainer
                            AutomationStatus.STOPPED -> CoralContainer
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Pause / Resume / Stop Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSetStatus(AutomationStatus.ACTIVE) },
                        enabled = config.parsedAutomationStatus != AutomationStatus.ACTIVE,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("automation_resume_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSuccess,
                            contentColor = Color(0xFF032117)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resume", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onSetStatus(AutomationStatus.PAUSED) },
                        enabled = config.parsedAutomationStatus != AutomationStatus.PAUSED,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("automation_pause_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pause")
                    }

                    OutlinedButton(
                        onClick = { onSetStatus(AutomationStatus.STOPPED) },
                        enabled = config.parsedAutomationStatus != AutomationStatus.STOPPED,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("automation_stop_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp), tint = CoralError)
                        Spacer(Modifier.width(4.dp))
                        Text("Stop", color = CoralError)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.AccessTime, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Daily Posting Time: ${formatTimeHm(config.dailyPostHour, config.dailyPostMinute)} (${config.dailyReelQuantity}/day)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetTimes.forEach { (h, m) ->
                        FilterChip(
                            selected = config.dailyPostHour == h && config.dailyPostMinute == m,
                            onClick = { onUpdateTime(h, m) },
                            label = { Text(formatTimeHm(h, m)) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRunCycleNow,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("automation_run_cycle_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletPrimary,
                        contentColor = Color(0xFF140730)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF140730),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Running Autopilot Cycle...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Bolt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Trigger 1 Automation Cycle Now", fontWeight = FontWeight.Bold)
                    }
                }

                if (lastReport != null) {
                    Spacer(Modifier.height(10.dp))
                    val fg = if (lastReport.success) EmeraldSuccess else CoralError
                    val bg = if (lastReport.success) EmeraldContainer else CoralContainer
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (lastReport.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = fg
                            )
                            Column {
                                Text(lastReport.title, style = MaterialTheme.typography.titleSmall, color = fg)
                                Text(lastReport.detail, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Publishing Queue
        item {
            Text(
                text = "Publishing Queue (${queuedReels.size} unused Reels)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }

        if (queuedReels.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Your queue is empty. All existing Reels are published or failed. Upload new MP4s in Reel Library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(queuedReels, key = { it.id }) { reel ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReelThumbnailView(
                            videoUri = reel.videoUri,
                            thumbnailResKey = reel.thumbnailResKey,
                            frameExtractor = frameExtractor,
                            modifier = Modifier.size(width = 56.dp, height = 74.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ReelStatusBadge(status = reel.parsedStatus)
                                Text(reel.category, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Text(
                                text = reel.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (!reel.aiCaption.isNullOrBlank()) {
                                    "Caption ready"
                                } else {
                                    "Auto-caption on publish"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!reel.aiCaption.isNullOrBlank()) EmeraldSuccess else ElectricBlue
                            )
                        }
                    }
                }
            }
        }

        // Server-Side Scheduling Architecture Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = VioletPrimary)
                    Text("Cloud Scheduler Architecture", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Designed for always-on server execution even when your phone is off:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                DailyAutomationScheduler.serverArchitectureSteps.forEach { step ->
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PostingHistoryScreen(
    logs: List<PublishLog>,
    frameExtractor: VideoFrameExtractor
) {
    var statusFilter by remember { mutableStateOf<PublishLogStatus?>(null) }
    val filteredLogs = remember(logs, statusFilter) {
        logs.filter { statusFilter == null || it.parsedStatus == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Text("Posting History", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text(
                    text = "Permanent audit log clearly distinguishing Simulated Demo posts from Live Meta Graph API posts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${logs.size})") }
                    )
                    PublishLogStatus.entries.forEach { st ->
                        val count = logs.count { it.parsedStatus == st }
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text("${st.label} ($count)") }
                        )
                    }
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No posting history records match this filter yet. Run an automation cycle to record a post.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        ReelThumbnailView(
                            videoUri = log.videoUri ?: "demo://sample_tech",
                            thumbnailResKey = log.thumbnailResKey,
                            frameExtractor = frameExtractor,
                            modifier = Modifier.size(width = 64.dp, height = 88.dp)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val (fg, bg) = when (log.parsedStatus) {
                                    PublishLogStatus.PUBLISHED -> EmeraldSuccess to EmeraldContainer
                                    PublishLogStatus.SCHEDULED -> ElectricBlue to BlueContainer
                                    PublishLogStatus.FAILED -> CoralError to CoralContainer
                                }
                                StatusPill(text = log.parsedStatus.label.uppercase(), color = fg, containerColor = bg)
                                StatusPill(
                                    text = if (log.simulated) "SIMULATED (DEMO)" else "LIVE META API",
                                    color = if (log.simulated) VioletPrimary else EmeraldSuccess,
                                    containerColor = if (log.simulated) VioletContainer else EmeraldContainer
                                )
                            }

                            Text(
                                text = log.reelTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (log.caption.isNotBlank()) {
                                Text(
                                    text = log.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (log.hashtags.isNotEmpty()) {
                                Text(
                                    text = log.hashtags.take(5).joinToString(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = "Date: ${formatEpochDateTime(log.executedAtEpochMs ?: log.scheduledAtEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )

                            if (!log.instagramMediaId.isNullOrBlank()) {
                                Text(
                                    text = "Media ID: ${log.instagramMediaId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            if (!log.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = "Error: ${log.errorMessage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralError
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
