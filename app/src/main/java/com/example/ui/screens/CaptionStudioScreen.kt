package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.VideoFrameExtractor
import com.example.model.AutomationConfig
import com.example.model.CaptionLanguage
import com.example.model.CaptionStyle
import com.example.model.PublishLog
import com.example.model.Reel
import com.example.model.ReelStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.ReelThumbnailView
import com.example.ui.components.StatusPill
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
import com.example.ui.viewmodel.CaptionDraftState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CaptionStudioScreen(
    reels: List<Reel>,
    logs: List<PublishLog>,
    config: AutomationConfig,
    draft: CaptionDraftState,
    frameExtractor: VideoFrameExtractor,
    onSelectReel: (Reel) -> Unit,
    onUpdateDraft: (
        captionText: String?,
        hashtags: List<String>?,
        language: CaptionLanguage?,
        style: CaptionStyle?,
        hashtagCount: Int?
    ) -> Unit,
    onGenerateWithGemini: (Reel, List<String>, Boolean) -> Unit,
    onSaveCaption: (reelId: String, scheduleForQueue: Boolean) -> Unit
) {
    val editableReels = remember(reels) {
        reels.filter { it.parsedStatus != ReelStatus.PUBLISHED }
    }
    val selectedReel = remember(editableReels, draft.selectedReelId) {
        editableReels.firstOrNull { it.id == draft.selectedReelId } ?: editableReels.firstOrNull()
    }
    val recentCaptions = remember(logs) {
        logs.map { it.caption }.filter { it.isNotBlank() }.take(5)
    }

    LaunchedEffect(selectedReel?.id) {
        if (selectedReel != null && draft.selectedReelId != selectedReel.id) {
            onSelectReel(selectedReel)
        }
    }

    var reelDropdownExpanded by remember { mutableStateOf(false) }
    var customTagInput by remember { mutableStateOf("") }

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
                        Text("AI Caption Studio", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            text = "Gemini 3.8 Flash analyzes video frames & avoids repetitive phrasing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    StatusPill(
                        text = if (config.avoidRepetitiveCaptions) "UNIQUE HOOKS ON" else "STANDARD",
                        color = EmeraldSuccess,
                        containerColor = EmeraldContainer
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (editableReels.isEmpty()) {
                    Text(
                        text = "No Pending or Scheduled Reels available. Upload an MP4 in the Reel Library to generate captions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    ExposedDropdownMenuBox(
                        expanded = reelDropdownExpanded,
                        onExpandedChange = { reelDropdownExpanded = !reelDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedReel?.title ?: "Select a Reel",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Target Reel (Pending / Scheduled)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = reelDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = reelDropdownExpanded,
                            onDismissRequest = { reelDropdownExpanded = false }
                        ) {
                            editableReels.forEach { reel ->
                                DropdownMenuItem(
                                    text = { Text("${reel.title} (${reel.category})") },
                                    onClick = {
                                        onSelectReel(reel)
                                        reelDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedReel?.let { reel ->
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReelThumbnailView(
                                videoUri = reel.videoUri,
                                thumbnailResKey = reel.thumbnailResKey,
                                frameExtractor = frameExtractor,
                                modifier = Modifier.size(width = 64.dp, height = 84.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(reel.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "${reel.category} • ${reel.durationSec}s • ${reel.fileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                if (reel.description.isNotBlank()) {
                                    Text(
                                        text = reel.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedReel != null) {
            // Controls Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Language", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CaptionLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = draft.language == lang,
                                onClick = { onUpdateDraft(null, null, lang, null, null) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Caption Style", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptionStyle.entries.forEach { st ->
                            FilterChip(
                                selected = draft.style == st,
                                onClick = { onUpdateDraft(null, null, null, st, null) },
                                label = { Text(st.displayName) }
                            )
                        }
                    }
                    Text(
                        text = draft.style.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Hashtags Count", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${draft.hashtagCount} tags", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                    }
                    Slider(
                        value = draft.hashtagCount.toFloat(),
                        onValueChange = { onUpdateDraft(null, null, null, null, it.toInt()) },
                        valueRange = 5f..25f
                    )

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onGenerateWithGemini(selectedReel, recentCaptions, config.avoidRepetitiveCaptions)
                        },
                        enabled = !draft.isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_ai_caption_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletPrimary,
                            contentColor = Color(0xFF140730)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (draft.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color(0xFF140730),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Analyzing Video & Generating...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyze Video & Generate with Gemini", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (draft.error != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = CoralContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = draft.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Output & Editor Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Editable Caption", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        if (draft.analyzedFramesCount > 0) {
                            StatusPill(
                                text = "${draft.analyzedFramesCount} FRAME(S) ANALYZED",
                                color = VioletPrimary,
                                containerColor = VioletContainer
                            )
                        }
                    }

                    if (draft.visualSummary.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Visual Context: ${draft.visualSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.captionText,
                        onValueChange = { onUpdateDraft(it, null, null, null, null) },
                        label = { Text("Instagram Reel Caption") },
                        placeholder = { Text("Tap Generate above or write your own caption...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caption_editor_field"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("Hashtags (${draft.hashtags.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))

                    if (draft.hashtags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            draft.hashtags.forEach { tag ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        onUpdateDraft(null, draft.hashtags - tag, null, null, null)
                                    },
                                    label = { Text(tag, style = MaterialTheme.typography.labelMedium) },
                                    trailingIcon = {
                                        Icon(Icons.Default.Close, contentDescription = "Remove hashtag", modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customTagInput,
                            onValueChange = { customTagInput = it },
                            placeholder = { Text("Add #hashtag") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedButton(
                            onClick = {
                                val cleaned = customTagInput.trim().replace(" ", "")
                                if (cleaned.isNotBlank()) {
                                    val formatted = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                                    if (!draft.hashtags.contains(formatted)) {
                                        onUpdateDraft(null, draft.hashtags + formatted, null, null, null)
                                    }
                                    customTagInput = ""
                                }
                            }
                        ) {
                            Text("Add")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveCaption(selectedReel.id, false) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }

                        Button(
                            onClick = { onSaveCaption(selectedReel.id, true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("queue_reel_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = Color(0xFF061E38)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ScheduleSend, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Queue Next", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
