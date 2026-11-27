package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.VideoFrameExtractor
import com.example.model.AppNotification
import com.example.model.AutomationConfig
import com.example.model.AutomationStatus
import com.example.model.IgConnectionMode
import com.example.model.IgTokenStatus
import com.example.model.PublishLog
import com.example.model.PublishLogStatus
import com.example.model.Reel
import com.example.model.ReelStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.ReelAnalyticsDashboard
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
fun DashboardScreen(
    reels: List<Reel>,
    logs: List<PublishLog>,
    config: AutomationConfig,
    notifications: List<AppNotification>,
    isBusy: Boolean,
    frameExtractor: VideoFrameExtractor,
    onRunAutomationNow: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToCaptionStudio: () -> Unit,
    onNavigateToAutomation: () -> Unit,
    onNavigateToInstagram: () -> Unit,
    onNavigateToNotifications: () -> Unit
) {
    val totalReels = reels.size
    val pendingCount = reels.count { it.parsedStatus == ReelStatus.PENDING || it.parsedStatus == ReelStatus.SCHEDULED }
    val publishedCount = reels.count { it.parsedStatus == ReelStatus.PUBLISHED }
    val failedCount = logs.count { it.parsedStatus == PublishLogStatus.FAILED }

    val nextReel = reels
        .filter { it.parsedStatus == ReelStatus.SCHEDULED || it.parsedStatus == ReelStatus.PENDING }
        .sortedWith(
            compareBy<Reel> { if (it.parsedStatus == ReelStatus.SCHEDULED) 0 else 1 }
                .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
        )
        .firstOrNull()

    val unreadCount = notifications.count { !it.read }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_studio),
                    contentDescription = "InstaPilot Studio Banner",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xEE080712),
                                    Color(0xAA160E2E),
                                    Color(0x55122147)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (config.parsedConnectionMode == IgConnectionMode.DEMO_MODE) {
                                "DEMO MODE ACTIVE"
                            } else {
                                config.parsedConnectionMode.label.uppercase()
                            },
                            color = ElectricBlue,
                            containerColor = BlueContainer
                        )
                        StatusPill(
                            text = "AUTOPILOT: ${config.parsedAutomationStatus.label.uppercase()}",
                            color = when (config.parsedAutomationStatus) {
                                AutomationStatus.ACTIVE -> EmeraldSuccess
                                AutomationStatus.PAUSED -> AmberWarning
                                AutomationStatus.STOPPED -> CoralError
                            },
                            containerColor = when (config.parsedAutomationStatus) {
                                AutomationStatus.ACTIVE -> EmeraldContainer
                                AutomationStatus.PAUSED -> AmberContainer
                                AutomationStatus.STOPPED -> CoralContainer
                            }
                        )
                    }

                    Text(
                        text = "Reel Command Center",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Daily schedule: ${formatTimeHm(config.dailyPostHour, config.dailyPostMinute)} • ${config.dailyReelQuantity} Reel/day • ${config.parsedLanguage.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRunAutomationNow,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("dashboard_run_now_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletPrimary,
                                contentColor = Color(0xFF140730)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color(0xFF140730),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Run Daily Publish", fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = onNavigateToCaptionStudio,
                            modifier = Modifier.testTag("dashboard_ai_studio_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Captions")
                        }
                    }
                }
            }
        }

        // KPI 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = "Total Reels",
                        value = totalReels.toString(),
                        subtitle = "In vault",
                        icon = Icons.Default.VideoLibrary,
                        accent = VioletPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToLibrary() }
                    )
                    MetricCard(
                        title = "Pending Queue",
                        value = pendingCount.toString(),
                        subtitle = "Ready to post",
                        icon = Icons.Default.HourglassTop,
                        accent = AmberWarning,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToLibrary() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = "Published",
                        value = publishedCount.toString(),
                        subtitle = "Never reused",
                        icon = Icons.Default.CheckCircle,
                        accent = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Failed Posts",
                        value = failedCount.toString(),
                        subtitle = "Check alerts",
                        icon = Icons.Default.ErrorOutline,
                        accent = CoralError,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToNotifications() }
                    )
                }
            }
        }

        // Visual Data Analytics Dashboard (Views, Engagement Growth & Posts Over Time)
        item {
            ReelAnalyticsDashboard(
                reels = reels,
                logs = logs,
                config = config
            )
        }

        // Next Scheduled Reel Card
        item {
            GlassCard(
                highlightBorder = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
                        Text("Next Scheduled Reel", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(
                        text = "Manage Queue",
                        style = MaterialTheme.typography.labelLarge,
                        color = VioletPrimary,
                        modifier = Modifier.clickable { onNavigateToAutomation() }
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (nextReel == null) {
                    Text(
                        text = "No unused Reels in queue. Upload MP4 videos in your Reel Library to feed daily automation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(onClick = onNavigateToLibrary) {
                        Text("Upload Reels")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReelThumbnailView(
                            videoUri = nextReel.videoUri,
                            thumbnailResKey = nextReel.thumbnailResKey,
                            frameExtractor = frameExtractor,
                            modifier = Modifier.size(width = 68.dp, height = 92.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ReelStatusBadge(status = nextReel.parsedStatus)
                            Text(
                                text = nextReel.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = nextReel.aiCaption?.takeIf { it.isNotBlank() }
                                    ?: "Caption will be auto-generated by Gemini before posting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Slot: ${formatEpochDateTime(config.nextRunEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                        }
                    }
                }
            }
        }

        // Daily Status + Instagram Connection Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToInstagram() }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VioletContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = VioletPrimary)
                        }
                        Column {
                            Text("Instagram Integration", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            val subtitle = when {
                                config.parsedTokenStatus == IgTokenStatus.EXPIRED ->
                                    "Session expired — Tap to reconnect"
                                config.parsedConnectionMode == IgConnectionMode.DEMO_MODE ->
                                    "${config.igHandle ?: "@instapilot.demo"} • Demo Mode (Simulated)"
                                config.parsedConnectionMode == IgConnectionMode.NOT_CONNECTED ->
                                    "Not Connected — Tap to enable Demo Mode"
                                else ->
                                    "Meta Graph API adapter pending OAuth credentials"
                            }
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open Instagram page", tint = TextMuted)
                }

                if (!config.lastRunResult.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Last Daily Status: ${config.lastRunResult}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Alerts shortcut if unread
        if (unreadCount > 0) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToNotifications() }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AmberWarning)
                            Column {
                                Text("$unreadCount unread alert(s)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = notifications.firstOrNull { !it.read }?.title ?: "Tap to review",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open notifications", tint = TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
    }
}
