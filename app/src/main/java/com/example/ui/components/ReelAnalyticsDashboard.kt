package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AutomationConfig
import com.example.model.IgConnectionMode
import com.example.model.PublishLog
import com.example.model.PublishLogStatus
import com.example.model.Reel
import com.example.model.ReelStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedCardDark
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class AnalyticsMetric(val label: String, val icon: ImageVector) {
    VIEWS("Views", Icons.Default.Visibility),
    ENGAGEMENT("Engagement", Icons.AutoMirrored.Filled.TrendingUp),
    POSTS("Posts", Icons.Default.BarChart)
}

enum class AnalyticsRange(val label: String, val days: Int) {
    DAYS_7("7D", 7),
    DAYS_14("14D", 14),
    DAYS_30("30D", 30)
}

data class DailyAnalyticsPoint(
    val dayStartMs: Long,
    val dateLabel: String,
    val shortLabel: String,
    val views: Int,
    val engagementRate: Float,
    val postsPublished: Int,
    val cumulativePosts: Int
)

/**
 * Native Jetpack Compose performance analytics dashboard component inspired by Recharts
 * multi-series area & bar charts with interactive tap tooltips, metric tabs, and range selectors.
 */
@Composable
fun ReelAnalyticsDashboard(
    reels: List<Reel>,
    logs: List<PublishLog>,
    config: AutomationConfig,
    modifier: Modifier = Modifier
) {
    var selectedMetric by remember { mutableStateOf(AnalyticsMetric.VIEWS) }
    var selectedRange by remember { mutableStateOf(AnalyticsRange.DAYS_7) }

    val isDemoMode = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE
    val publishedLogs = remember(logs) {
        logs.filter { it.parsedStatus == PublishLogStatus.PUBLISHED }
    }

    val points = remember(reels, publishedLogs, selectedRange, isDemoMode) {
        buildDailySeries(
            days = selectedRange.days,
            publishedLogs = publishedLogs,
            totalPublishedReels = reels.count { it.parsedStatus == ReelStatus.PUBLISHED },
            isDemoMode = isDemoMode
        )
    }

    var selectedIndex by remember(points) {
        mutableIntStateOf((points.size - 1).coerceAtLeast(0))
    }

    val animProgress = remember(selectedMetric, selectedRange, points.size) { Animatable(0f) }
    LaunchedEffect(selectedMetric, selectedRange, points.size) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
    }

    val totalViews = points.sumOf { it.views }
    val avgEngagement = if (points.isNotEmpty()) {
        (points.map { it.engagementRate }.average() * 10.0).roundToInt() / 10.0
    } else 0.0
    val totalPostsInRange = points.sumOf { it.postsPublished }
    val activePoint = points.getOrNull(selectedIndex)

    GlassCard(
        highlightBorder = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reel_analytics_dashboard")
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Performance Analytics",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Views, engagement growth & published Reels",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPill(
                text = if (isDemoMode) "DEMO INSIGHTS" else "META INSIGHTS PENDING",
                color = if (isDemoMode) ElectricBlue else AmberWarning,
                containerColor = if (isDemoMode) BlueContainer else AmberContainer
            )
        }

        Spacer(Modifier.height(12.dp))

        // Summary KPI Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalyticsStatTile(
                label = "Total Views",
                value = formatCompactNumber(totalViews),
                delta = if (isDemoMode) "+18.4%" else "Live",
                deltaColor = EmeraldSuccess,
                modifier = Modifier.weight(1f)
            )
            AnalyticsStatTile(
                label = "Engagement",
                value = "${avgEngagement}%",
                delta = if (isDemoMode) "+2.1%" else "Live",
                deltaColor = ElectricBlue,
                modifier = Modifier.weight(1f)
            )
            AnalyticsStatTile(
                label = "Published",
                value = "$totalPostsInRange",
                delta = "${selectedRange.label} Posts",
                deltaColor = VioletPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        // Metric Selector + Range Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnalyticsMetric.entries.forEach { metric ->
                FilterChip(
                    selected = selectedMetric == metric,
                    onClick = { selectedMetric = metric },
                    leadingIcon = {
                        Icon(metric.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(metric.label) },
                    modifier = Modifier.testTag("analytics_metric_${metric.name.lowercase()}")
                )
            }
            Spacer(Modifier.width(4.dp))
            AnalyticsRange.entries.forEach { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { selectedRange = range },
                    label = { Text(range.label) },
                    modifier = Modifier.testTag("analytics_range_${range.label.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Interactive Recharts-style Tooltip Readout for Selected Point
        if (activePoint != null) {
            Surface(
                color = ElevatedCardDark,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activePoint.dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendDotValue(VioletPrimary, "${formatCompactNumber(activePoint.views)} views")
                        LegendDotValue(EmeraldSuccess, "${activePoint.engagementRate}%")
                        LegendDotValue(ElectricBlue, "${activePoint.postsPublished} post(s)")
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Chart Canvas
        val primarySeriesColor = when (selectedMetric) {
            AnalyticsMetric.VIEWS -> VioletPrimary
            AnalyticsMetric.ENGAGEMENT -> EmeraldSuccess
            AnalyticsMetric.POSTS -> ElectricBlue
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0A0A14))
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            val values: List<Float> = remember(points, selectedMetric) {
                points.map { pt ->
                    when (selectedMetric) {
                        AnalyticsMetric.VIEWS -> pt.views.toFloat()
                        AnalyticsMetric.ENGAGEMENT -> pt.engagementRate
                        AnalyticsMetric.POSTS -> pt.postsPublished.toFloat()
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (fraction * (points.size - 1)).roundToInt()
                                    .coerceIn(0, points.size - 1)
                                selectedIndex = idx
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 12f
                val bottomPad = 12f
                val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)
                val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
                val progress = animProgress.value

                // Horizontal dashed gridlines
                val gridLines = 4
                for (i in 0..gridLines) {
                    val y = topPad + (usableH / gridLines) * i
                    drawLine(
                        color = GlassBorderSubtle.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )
                }

                if (values.isEmpty()) return@Canvas

                if (selectedMetric == AnalyticsMetric.POSTS) {
                    // Bar Chart for Posts Published Over Time
                    val count = values.size
                    val slotW = w / count.coerceAtLeast(1)
                    val barW = (slotW * 0.52f).coerceIn(8f, 36f)
                    values.forEachIndexed { idx, value ->
                        val ratio = (value / maxVal) * progress
                        val barH = (usableH * ratio).coerceAtLeast(if (value > 0f) 6f else 2f)
                        val left = idx * slotW + (slotW - barW) / 2f
                        val top = topPad + usableH - barH
                        val isSelected = idx == selectedIndex
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = if (isSelected) {
                                    listOf(VioletPrimary, ElectricBlue)
                                } else {
                                    listOf(ElectricBlue.copy(alpha = 0.85f), ElectricBlue.copy(alpha = 0.25f))
                                }
                            ),
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                } else {
                    // Smooth Cubic Bezier Area + Line Chart (Views & Engagement Growth)
                    val stepX = if (values.size > 1) w / (values.size - 1) else w
                    val coords = values.mapIndexed { idx, v ->
                        val x = if (values.size == 1) w / 2f else idx * stepX
                        val normY = (v / maxVal) * progress
                        val y = topPad + usableH * (1f - normY)
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.size - 1) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, topPad + usableH)
                        lineTo(coords.first().x, topPad + usableH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primarySeriesColor.copy(alpha = 0.36f),
                                primarySeriesColor.copy(alpha = 0.02f)
                            ),
                            startY = topPad,
                            endY = topPad + usableH
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = primarySeriesColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )

                    // Crosshair & Active Point Ring
                    val selCoord = coords.getOrNull(selectedIndex)
                    if (selCoord != null) {
                        drawLine(
                            color = TextMuted.copy(alpha = 0.7f),
                            start = Offset(selCoord.x, topPad),
                            end = Offset(selCoord.x, topPad + usableH),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                        drawCircle(
                            color = primarySeriesColor.copy(alpha = 0.28f),
                            radius = 14f,
                            center = selCoord
                        )
                        drawCircle(
                            color = primarySeriesColor,
                            radius = 7f,
                            center = selCoord
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-Axis Labels
        if (points.isNotEmpty()) {
            val first = points.first().shortLabel
            val mid = points[points.size / 2].shortLabel
            val last = points.last().shortLabel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(first, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(mid, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(last, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isDemoMode) {
                "Tap chart points to inspect daily metrics. Views & engagement reflect Demo Mode insights combined with your actual published logs."
            } else {
                "Posts track live Firestore publish history; connect Meta Graph API Insights for real-time Instagram views & reach."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
    }
}

@Composable
private fun AnalyticsStatTile(
    label: String,
    value: String,
    delta: String,
    deltaColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ElevatedCardDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, GlassBorderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(delta, style = MaterialTheme.typography.labelSmall, color = deltaColor, maxLines = 1)
        }
    }
}

@Composable
private fun LegendDotValue(color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

private fun buildDailySeries(
    days: Int,
    publishedLogs: List<PublishLog>,
    totalPublishedReels: Int,
    isDemoMode: Boolean
): List<DailyAnalyticsPoint> {
    val fullFmt = SimpleDateFormat("MMM dd", Locale.getDefault())
    val shortFmt = SimpleDateFormat("dd/MM", Locale.getDefault())
    val dayMs = 86_400_000L

    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStartMs = cal.timeInMillis

    val countsByDay = mutableMapOf<Long, Int>()
    publishedLogs.forEach { log ->
        val ts = log.executedAtEpochMs ?: log.scheduledAtEpochMs
        if (ts > 0L) {
            val c = Calendar.getInstance().apply {
                timeInMillis = ts
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val key = c.timeInMillis
            countsByDay[key] = (countsByDay[key] ?: 0) + 1
        }
    }

    var runningTotal = 0
    return (0 until days).map { offset ->
        val dayStart = todayStartMs - (days - 1 - offset) * dayMs
        val postsOnDay = countsByDay[dayStart] ?: 0
        runningTotal += postsOnDay

        val viewsForDay = if (isDemoMode) {
            val baseline = 650 + ((offset * 193) % 720) + (offset * 42)
            val publishBoost = postsOnDay * 1850 + (totalPublishedReels * 90)
            baseline + publishBoost
        } else {
            postsOnDay * 100
        }

        val engagementForDay = if (isDemoMode) {
            val raw = 4.2f + (offset * 0.14f) + (postsOnDay * 0.95f) + ((offset % 3) * 0.35f)
            ((raw * 10f).roundToInt() / 10f).coerceAtMost(16.5f)
        } else {
            if (postsOnDay > 0) 5.0f else 0.0f
        }

        val date = Date(dayStart)
        DailyAnalyticsPoint(
            dayStartMs = dayStart,
            dateLabel = fullFmt.format(date),
            shortLabel = shortFmt.format(date),
            views = viewsForDay,
            engagementRate = engagementForDay,
            postsPublished = postsOnDay,
            cumulativePosts = runningTotal
        )
    }
}

private fun formatCompactNumber(value: Int): String {
    return when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }
}
