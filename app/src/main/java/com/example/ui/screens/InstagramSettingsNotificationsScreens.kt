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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.instagram.ApiConfigurationStatus
import com.example.model.AppNotification
import com.example.model.AutomationConfig
import com.example.model.AutomationStatus
import com.example.model.CaptionLanguage
import com.example.model.CaptionStyle
import com.example.model.IgConnectionMode
import com.example.model.IgTokenStatus
import com.example.model.NotificationType
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeHm
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary

@Composable
fun InstagramIntegrationScreen(
    config: AutomationConfig,
    apiStatus: ApiConfigurationStatus,
    onConnectDemo: () -> Unit,
    onSelectMetaGraphApi: () -> Unit,
    onDisconnect: () -> Unit,
    onSimulateExpiredToken: () -> Unit
) {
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
                        Text("Instagram Integration", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            text = "Plug-and-play adapter for official Meta Instagram Graph API.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    val (fg, bg) = when {
                        config.parsedTokenStatus == IgTokenStatus.EXPIRED -> CoralError to CoralContainer
                        config.parsedConnectionMode == IgConnectionMode.DEMO_MODE -> ElectricBlue to BlueContainer
                        config.parsedConnectionMode == IgConnectionMode.NOT_CONNECTED -> AmberWarning to AmberContainer
                        else -> VioletPrimary to VioletContainer
                    }
                    StatusPill(
                        text = if (config.parsedTokenStatus == IgTokenStatus.EXPIRED) {
                            "TOKEN EXPIRED"
                        } else {
                            config.parsedConnectionMode.label.uppercase()
                        },
                        color = fg,
                        containerColor = bg
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (config.parsedConnectionMode != IgConnectionMode.NOT_CONNECTED && !config.igHandle.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF101020),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(44.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = config.igAccountName ?: "Instagram Creator",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${config.igHandle} • ${config.igFollowersCount ?: 0} followers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricBlue
                                )
                                Text(
                                    text = "Token Status: ${config.parsedTokenStatus.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (config.parsedTokenStatus == IgTokenStatus.EXPIRED) CoralError else EmeraldSuccess
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                } else {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Status: Not Connected. Enable Demo Mode below to test Reel scheduling and simulated publishing right away without an Instagram account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onConnectDemo,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("connect_demo_ig_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletPrimary,
                            contentColor = Color(0xFF140730)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (config.parsedConnectionMode == IgConnectionMode.DEMO_MODE && config.parsedTokenStatus != IgTokenStatus.EXPIRED) {
                                "Demo Connected"
                            } else {
                                "Connect Demo Mode"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (config.parsedConnectionMode != IgConnectionMode.NOT_CONNECTED) {
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier.testTag("disconnect_ig_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.LinkOff, contentDescription = null, tint = CoralError, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Disconnect", color = CoralError)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSelectMetaGraphApi,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Api, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Connect Instagram (Meta API)")
                    }
                    OutlinedButton(
                        onClick = onSimulateExpiredToken,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Test Expiry")
                    }
                }
            }
        }

        // API Configuration Status Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Api, contentDescription = null, tint = ElectricBlue)
                    Text("API Configuration Status", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(apiStatus.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Meta App Credentials: ${if (apiStatus.metaAppConfigured) "Configured" else "Not Required Yet (Demo Mode)"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
                Spacer(Modifier.height(8.dp))
                Text("Adapter Target Endpoints:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                apiStatus.endpointsPlanned.forEach { ep ->
                    Text(ep, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        // Security Guarantees Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = EmeraldSuccess)
                    Text("Official Policy & Security Guarantees", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                listOf(
                    "No Instagram passwords are ever collected or stored.",
                    "No unofficial browser or WebView automation is used.",
                    "Meta App Secrets remain exclusively on your future backend server (never in APK).",
                    "Demo Mode posts are strictly labeled simulated=true and never faked as live."
                ).forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    config: AutomationConfig,
    userEmail: String?,
    onUpdateConfig: (AutomationConfig, Boolean) -> Unit,
    onLoadDemoSamples: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Text("Automation & Studio Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text(
                    text = "Signed in as ${userEmail ?: "Creator"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Master Automation + Schedule
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Master Automation Switch", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Enable daily automated Reel selection & publishing",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = config.automationEnabled && config.parsedAutomationStatus == AutomationStatus.ACTIVE,
                        onCheckedChange = { enabled ->
                            onUpdateConfig(
                                config.copy(
                                    automationEnabled = enabled,
                                    automationStatus = if (enabled) AutomationStatus.ACTIVE.name else AutomationStatus.PAUSED.name
                                ),
                                true
                            )
                        },
                        modifier = Modifier.testTag("settings_automation_switch")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = GlassBorderSubtle)

                Text(
                    text = "Daily Posting Time: ${formatTimeHm(config.dailyPostHour, config.dailyPostMinute)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(9L to 0L, 12L to 30L, 18L to 30L, 20L to 0L, 21L to 30L).forEach { (h, m) ->
                        FilterChip(
                            selected = config.dailyPostHour == h && config.dailyPostMinute == m,
                            onClick = {
                                onUpdateConfig(config.copy(dailyPostHour = h, dailyPostMinute = m), true)
                            },
                            label = { Text(formatTimeHm(h, m)) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Daily Reel Quantity", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("${config.dailyReelQuantity} Reel(s)/day", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                }
                Slider(
                    value = config.dailyReelQuantity.toFloat(),
                    onValueChange = { qty ->
                        onUpdateConfig(config.copy(dailyReelQuantity = qty.toLong().coerceIn(1L, 5L)), false)
                    },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }
        }

        // Caption & Hashtag Defaults
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Caption & Hashtag Defaults", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))

                Text("Default Language", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CaptionLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = config.parsedLanguage == lang,
                            onClick = { onUpdateConfig(config.copy(defaultLanguage = lang.displayName), false) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Default Style", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptionStyle.entries.forEach { style ->
                        FilterChip(
                            selected = config.parsedStyle == style,
                            onClick = { onUpdateConfig(config.copy(defaultCaptionStyle = style.displayName), false) },
                            label = { Text(style.displayName) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Default Hashtag Count", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("${config.hashtagCount} tags", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                }
                Slider(
                    value = config.hashtagCount.toFloat(),
                    onValueChange = { count ->
                        onUpdateConfig(config.copy(hashtagCount = count.toLong().coerceIn(3L, 30L)), false)
                    },
                    valueRange = 3f..30f
                )

                SettingToggleRow(
                    title = "Avoid Repetitive Captions",
                    subtitle = "Pass recent caption history to Gemini so hooks stay unique",
                    checked = config.avoidRepetitiveCaptions,
                    onCheckedChange = { onUpdateConfig(config.copy(avoidRepetitiveCaptions = it), false) }
                )
            }
        }

        // Notification Preferences
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Notification Preferences", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                SettingToggleRow(
                    title = "Reel Successfully Published",
                    subtitle = "Alert when daily Reel goes live (or simulated in Demo)",
                    checked = config.notifyOnPublish,
                    onCheckedChange = { onUpdateConfig(config.copy(notifyOnPublish = it), false) }
                )
                SettingToggleRow(
                    title = "Publishing Failed",
                    subtitle = "Immediate alert on API or generation failure",
                    checked = config.notifyOnFailure,
                    onCheckedChange = { onUpdateConfig(config.copy(notifyOnFailure = it), false) }
                )
                SettingToggleRow(
                    title = "No Pending Reels",
                    subtitle = "Remind me when the unused Reel vault runs dry",
                    checked = config.notifyOnEmptyQueue,
                    onCheckedChange = { onUpdateConfig(config.copy(notifyOnEmptyQueue = it), false) }
                )
                SettingToggleRow(
                    title = "Instagram Connection Expired",
                    subtitle = "Alert when OAuth session needs renewal",
                    checked = config.notifyOnTokenExpiry,
                    onCheckedChange = { onUpdateConfig(config.copy(notifyOnTokenExpiry = it), false) }
                )
            }
        }

        // Account & Demo Tools
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLoadDemoSamples,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Demo Samples")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CoralError, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out", color = CoralError)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notifications", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        val unread = notifications.count { !it.read }
                        Text("$unread unread alert(s)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (notifications.any { !it.read }) {
                        TextButton(onClick = onMarkAllRead) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark all read")
                        }
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "All caught up! Alerts for published Reels, errors, empty queues, and Instagram token expiry appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                val (icon, tint, container) = when (notif.parsedType) {
                    NotificationType.PUBLISHED -> Triple(Icons.Default.CheckCircle, EmeraldSuccess, EmeraldContainer)
                    NotificationType.FAILED -> Triple(Icons.Default.ErrorOutline, CoralError, CoralContainer)
                    NotificationType.NO_PENDING_REELS -> Triple(Icons.Default.HourglassEmpty, AmberWarning, AmberContainer)
                    NotificationType.CONNECTION_EXPIRED -> Triple(Icons.Default.WarningAmber, CoralError, CoralContainer)
                    NotificationType.SYSTEM -> Triple(Icons.Default.Notifications, VioletPrimary, VioletContainer)
                }

                GlassCard(
                    highlightBorder = !notif.read,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            color = container,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                if (notif.simulated) {
                                    StatusPill(text = "DEMO", color = ElectricBlue, containerColor = BlueContainer)
                                }
                            }
                            Text(notif.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            if (!notif.read) {
                                TextButton(
                                    onClick = { onMarkRead(notif.id) },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Mark as read", style = MaterialTheme.typography.labelLarge, color = VioletPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
